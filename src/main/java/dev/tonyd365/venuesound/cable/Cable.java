package dev.tonyd365.venuesound.cable;

import dev.tonyd365.venuesound.block.CableType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.UUID;

/**
 * One physical cable (or adapter): a rope of {@link #nodes} point masses joined by segments of a
 * fixed rest length, simulated with Verlet integration and distance constraints that only resist
 * stretching. Slack rope therefore lies where it is, and only a taut run passes a pull along.
 * Server-owned; clients get the node positions through {@code CablePackets}.
 */
public final class Cable {

    /** What an end is doing. */
    public enum State { FREE, ANCHORED, SOCKET, JOINED, MIC }

    /** One end of the cable. */
    public static final class End {
        public State state = State.FREE;
        /** SOCKET: the device; ANCHORED: unused. */
        public BlockPos device = BlockPos.ZERO;
        /** SOCKET: the port index and whether it is an output port. */
        public int port;
        public boolean out;
        /** SOCKET / ANCHORED: the point and the outward normal of the face. */
        public Vec3 point = Vec3.ZERO;
        public Vec3 normal = new Vec3(0, 1, 0);
        /** JOINED: the other cable and its end. */
        public int partner = -1;
        public int partnerEnd;
        /** MIC: the player carrying the wired microphone. */
        public UUID player;

        void write(CompoundTag t) {
            t.putString("State", state.name());
            t.putLong("Device", device.asLong());
            t.putInt("Port", port);
            t.putBoolean("Out", out);
            t.putDouble("PX", point.x);
            t.putDouble("PY", point.y);
            t.putDouble("PZ", point.z);
            t.putDouble("NX", normal.x);
            t.putDouble("NY", normal.y);
            t.putDouble("NZ", normal.z);
            t.putInt("Partner", partner);
            t.putInt("PartnerEnd", partnerEnd);
            if (player != null) {
                t.putUUID("Player", player);
            }
        }

        void read(CompoundTag t) {
            try {
                state = State.valueOf(t.getString("State"));
            } catch (IllegalArgumentException e) {
                state = State.FREE;
            }
            device = BlockPos.of(t.getLong("Device"));
            port = t.getInt("Port");
            out = t.getBoolean("Out");
            point = new Vec3(t.getDouble("PX"), t.getDouble("PY"), t.getDouble("PZ"));
            normal = new Vec3(t.getDouble("NX"), t.getDouble("NY"), t.getDouble("NZ"));
            partner = t.getInt("Partner");
            partnerEnd = t.getInt("PartnerEnd");
            player = t.hasUUID("Player") ? t.getUUID("Player") : null;
        }

        /** Pinned in place by something other than a player's hand. */
        public boolean fixed() {
            return state == State.ANCHORED || state == State.SOCKET || state == State.MIC;
        }
    }

    private static final double GRAVITY = 0.035;
    private static final double RADIUS = 0.04;
    private static final int ITERATIONS = 10;

    public final int id;
    public final CableType type;
    /** The item was used up making this cable (survival), so picking it up gives it back. */
    public final boolean consumed;
    public final End[] ends = {new End(), new End()};
    public final double segment;
    public final Vec3[] nodes;
    private final Vec3[] previous;
    /** Middle nodes hung on a block face (like a cable clip), by index; null when none. */
    public final Vec3[] pins;

    /** Player dragging a node of this cable, and which node. */
    public UUID holder;
    public int heldNode;
    /** Where the holder's hand is this tick (server), set before {@link #step}. */
    public Vec3 holdTarget;
    /** MIC end target this tick. */
    public final Vec3[] micTarget = new Vec3[2];

    /** Ticks without movement; the cable sleeps after a while. */
    public int still;
    public boolean dirtyTopology = true;
    /** Ticks the rope ignores blocks for, so a snag around a block slides free. */
    public int ghost;
    /** Ticks a driver has kept the cable taut against a plug. */
    public int strain;
    /** Tick of the last sneak-click straighten. */
    public long relaidAt = -1000;

    /**
     * Set on the trunk of a bundle (a multicore snake sleeved round several cables of one type):
     * the ids of the cables inside. Each member's core nodes follow this trunk; its tails stay
     * free and fan out at both ends. Null on an ordinary cable.
     */
    public int[] members;

    /** A Line Label clipped onto the cable at node {@code node}. */
    public record Label(int node, String text, int color) {
        /** The default tag colour: light blue, like a hook-and-loop cable tag. */
        public static final int BLUE = 0x5AA9E6;
    }

    /** Line Labels on this cable, any number, anywhere along it. */
    public final java.util.List<Label> labels = new java.util.ArrayList<>();
    /** Trunk only: how long each member's tail is at end 0 and end 1 of the members, in blocks. */
    public double tail0, tail1;

    public Cable(int id, CableType type, boolean consumed, Vec3 start, Vec3 lay) {
        this.id = id;
        this.type = type;
        this.consumed = consumed;
        int count;
        if (type.adapter()) {
            count = 2;
            segment = 0.24;
        } else {
            count = Math.max(8, Math.min(128, (int) Math.ceil(type.length / 0.75)));
            segment = type.length / (count - 1);
        }
        nodes = new Vec3[count];
        previous = new Vec3[count];
        pins = new Vec3[count];
        // lay the slack out in loose S-curves in front of the start
        Vec3 dir = lay.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : lay.normalize();
        for (int i = 0; i < count; i++) {
            Vec3 p;
            if (type.adapter()) {
                p = start.add(dir.scale(segment * i));
            } else {
                // gentle S-curves away from the plug, never crossing itself
                Vec3 side = new Vec3(-dir.z, 0, dir.x);
                double along = segment * i * 0.55;
                p = start.add(dir.scale(along)).add(side.scale(Math.sin(along * 1.4) * 0.45)).add(0, 0.02, 0);
            }
            nodes[i] = p;
            previous[i] = p;
        }
    }

    /** A bundle trunk laid along {@code path}, with the members' segment length. */
    public Cable(int id, CableType type, Vec3[] path, double segment) {
        this.id = id;
        this.type = type;
        this.consumed = false;
        this.segment = segment;
        nodes = path.clone();
        previous = path.clone();
        pins = new Vec3[path.length];
        ends[0].state = State.JOINED;
        ends[1].state = State.JOINED;
    }

    public boolean trunk() {
        return members != null;
    }

    /** Node of a member cable where the bundle starts ({@code end} 0) or ends (1), for these tail lengths. */
    public static int breakout(Cable member, int end, double tail) {
        int k = (int) Math.round(tail / member.segment);
        return end == 0 ? k : member.last() - k;
    }

    public int last() {
        return nodes.length - 1;
    }

    public int endNode(int end) {
        return end == 0 ? 0 : last();
    }

    public double restLength() {
        return segment * last();
    }

    // ------------------------------------------------------------------ physics

    /** Positions forced this tick (ends and pins); {@code joined} gives a JOINED end's mate position. */
    private Vec3 forced(int i, Vec3 joinedTarget0, Vec3 joinedTarget1) {
        if (holder != null && heldNode == i && holdTarget != null) {
            return holdTarget;
        }
        if (pins[i] != null) {
            return pins[i];
        }
        for (int e = 0; e < 2; e++) {
            if (endNode(e) != i) {
                continue;
            }
            End end = ends[e];
            switch (end.state) {
                case SOCKET, ANCHORED -> {
                    return end.point;
                }
                case MIC -> {
                    return micTarget[e];
                }
                case JOINED -> {
                    return e == 0 ? joinedTarget0 : joinedTarget1;
                }
                default -> {
                }
            }
        }
        return null;
    }

    /** Whether a node is held in place this tick. */
    public boolean pinned(int i) {
        return forced(i, null, null) != null;
    }

    /**
     * One physics tick. {@code joined0}/{@code joined1} are where the mate of a JOINED end is
     * (or null): both cables pull the shared point halfway.
     *
     * @return how far the furthest node moved
     */
    public double step(Level level, Vec3 joined0, Vec3 joined1) {
        int n = nodes.length;
        // the first segment of a plugged end comes straight out of the socket
        Vec3[] lead = new Vec3[n];
        for (int e = 0; e < 2; e++) {
            End end = ends[e];
            if ((end.state == State.SOCKET || end.state == State.ANCHORED) && !(holder != null && heldNode == endNode(e))) {
                int next = e == 0 ? 1 : last() - 1;
                if (next > 0 && next < last() || n == 2) {
                    if (!(n == 2 && ends[1 - e].fixed())) {
                        lead[next] = end.point.add(end.normal.scale(Math.min(segment, 0.3)));
                    }
                }
            }
        }
        double moved = 0;
        for (int i = 0; i < n; i++) {
            Vec3 p = nodes[i];
            Vec3 v = p.subtract(previous[i]).scale(0.9);
            previous[i] = p;
            if (resting(level, p)) {
                // friction: a cable on the floor doesn't slide on by itself
                v = new Vec3(v.x * 0.15, v.y, v.z * 0.15);
            }
            nodes[i] = p.add(v).subtract(0, GRAVITY, 0);
        }
        for (int it = 0; it < ITERATIONS; it++) {
            pinAll(lead, joined0, joined1);
            for (int i = 0; i + 1 < n; i++) {
                relax(i, i + 1, lead, joined0, joined1);
            }
            for (int i = n - 2; i >= 0; i--) {
                relax(i, i + 1, lead, joined0, joined1);
            }
            for (int i = 0; i + 2 < n; i++) {
                bend(i, i + 2, lead, joined0, joined1);
            }
        }
        pinAll(lead, joined0, joined1);
        boolean solid = ghost <= 0;
        if (ghost > 0) {
            ghost--;
        }
        for (int i = 0; i < n; i++) {
            if (solid && forced(i, joined0, joined1) == null && lead[i] == null) {
                nodes[i] = collide(level, previous[i], nodes[i]);
            }
            moved = Math.max(moved, nodes[i].distanceToSqr(previous[i]));
        }
        return Math.sqrt(moved);
    }

    private void pinAll(Vec3[] lead, Vec3 j0, Vec3 j1) {
        for (int i = 0; i < nodes.length; i++) {
            Vec3 f = forced(i, j0, j1);
            if (f != null) {
                nodes[i] = f;
            } else if (lead[i] != null) {
                nodes[i] = lead[i];
            }
        }
    }

    /** Bending stiffness: two nodes one apart stay at least 1.6 segments apart (a bend of about 70 degrees at most). */
    private void bend(int a, int b, Vec3[] lead, Vec3 j0, Vec3 j1) {
        Vec3 d = nodes[b].subtract(nodes[a]);
        double len = d.length(), min = segment * 1.6;
        if (len >= min || len < 1e-9) {
            return;
        }
        boolean fa = forced(a, j0, j1) != null || lead[a] != null;
        boolean fb = forced(b, j0, j1) != null || lead[b] != null;
        if (fa && fb) {
            return;
        }
        Vec3 corr = d.scale((min - len) / len * 0.5);
        if (fa) {
            nodes[b] = nodes[b].add(corr);
        } else if (fb) {
            nodes[a] = nodes[a].subtract(corr);
        } else {
            nodes[a] = nodes[a].subtract(corr.scale(0.5));
            nodes[b] = nodes[b].add(corr.scale(0.5));
        }
    }

    private void relax(int a, int b, Vec3[] lead, Vec3 j0, Vec3 j1) {
        Vec3 pa = nodes[a], pb = nodes[b];
        Vec3 d = pb.subtract(pa);
        double len = d.length();
        if (len <= segment || len < 1e-9) {
            return; // rope: slack never pushes
        }
        boolean fa = forced(a, j0, j1) != null || lead[a] != null;
        boolean fb = forced(b, j0, j1) != null || lead[b] != null;
        if (fa && fb) {
            return;
        }
        Vec3 corr = d.scale((len - segment) / len);
        if (fa) {
            nodes[b] = pb.subtract(corr);
        } else if (fb) {
            nodes[a] = pa.add(corr);
        } else {
            nodes[a] = pa.add(corr.scale(0.5));
            nodes[b] = pb.subtract(corr.scale(0.5));
        }
    }

    /** How far the rope between pinned points is stretched beyond its length, in blocks. */
    public double overstretch(int from) {
        double worst = 0;
        for (int dir = -1; dir <= 1; dir += 2) {
            double poly = 0;
            int steps = 0;
            for (int i = from; i + dir >= 0 && i + dir < nodes.length; i += dir) {
                poly += nodes[i].distanceTo(nodes[i + dir]);
                steps++;
                int j = i + dir;
                if (pins[j] != null || (j == 0 && ends[0].fixed()) || (j == last() && ends[1].fixed())
                        || (j == 0 && ends[0].state == State.JOINED) || (j == last() && ends[1].state == State.JOINED)) {
                    worst = Math.max(worst, poly - steps * segment);
                    break;
                }
            }
        }
        return worst;
    }

    /**
     * How much further the straight line from node {@code from} to the nearest pinned point is than
     * the rope between them: loops and knots lying on the floor don't count, only a really full-length pull.
     */
    public double taut(int from) {
        double worst = 0;
        for (int dir = -1; dir <= 1; dir += 2) {
            for (int j = from + dir; j >= 0 && j < nodes.length; j += dir) {
                if (pins[j] != null || (j == 0 && (ends[0].fixed() || ends[0].state == State.JOINED))
                        || (j == last() && (ends[1].fixed() || ends[1].state == State.JOINED))) {
                    worst = Math.max(worst, nodes[from].distanceTo(nodes[j]) - Math.abs(j - from) * segment);
                    break;
                }
            }
        }
        return worst;
    }

    /** Lays the whole cable out straight from end {@code end}'s node along {@code dir}, untangling it. */
    public void relay(int end, Vec3 dir) {
        Vec3 start = nodes[endNode(end)];
        Vec3 d = dir.multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : d.normalize();
        for (int k = 0; k < nodes.length; k++) {
            int i = end == 0 ? k : last() - k;
            nodes[i] = start.add(d.scale(segment * k)).add(0, k == 0 ? 0 : 0.05, 0);
            previous[i] = nodes[i];
            pins[i] = null;
        }
        strain = 0;
        ghost = 0;
    }

    private static boolean resting(Level level, Vec3 p) {
        return solidAt(level, new Vec3(p.x, p.y - RADIUS - 0.03, p.z)) != null;
    }

    /** Top of the collision box containing {@code p}, or null. */
    private static Double solidAt(Level level, Vec3 p) {
        BlockPos pos = BlockPos.containing(p);
        if (!level.isLoaded(pos)) {
            return (double) pos.getY() + 1; // hold still at unloaded edges
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return null;
        }
        VoxelShape shape = state.getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return null;
        }
        Vec3 local = p.subtract(pos.getX(), pos.getY(), pos.getZ());
        for (var box : shape.toAabbs()) {
            if (box.contains(local)) {
                return pos.getY() + box.maxY;
            }
        }
        return null;
    }

    /** Keeps a node out of blocks: lifts it onto a low surface, or stops it where it came from. */
    private static Vec3 collide(Level level, Vec3 from, Vec3 to) {
        Vec3 low = new Vec3(to.x, to.y - RADIUS, to.z);
        Double top = solidAt(level, low);
        if (top == null) {
            return to;
        }
        if (top - low.y < 0.55 && solidAt(level, new Vec3(to.x, top + RADIUS + 0.01, to.z)) == null) {
            return new Vec3(to.x, top + RADIUS, to.z);
        }
        // moved sideways into a wall: keep the old horizontal position, still allowed to fall onto it
        Vec3 back = new Vec3(from.x, to.y, from.z);
        Double t2 = solidAt(level, new Vec3(back.x, back.y - RADIUS, back.z));
        return t2 == null ? back : new Vec3(from.x, Math.max(from.y, t2 + RADIUS), from.z);
    }

    // ------------------------------------------------------------------ persistence

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("Id", id);
        t.putString("Type", type.id);
        t.putBoolean("Consumed", consumed);
        ListTag e = new ListTag();
        for (End end : ends) {
            CompoundTag c = new CompoundTag();
            end.write(c);
            e.add(c);
        }
        t.put("Ends", e);
        int[] xyz = new int[nodes.length * 3];
        for (int i = 0; i < nodes.length; i++) {
            xyz[i * 3] = Float.floatToIntBits((float) nodes[i].x);
            xyz[i * 3 + 1] = Float.floatToIntBits((float) nodes[i].y);
            xyz[i * 3 + 2] = Float.floatToIntBits((float) nodes[i].z);
        }
        t.putIntArray("Nodes", xyz);
        ListTag p = new ListTag();
        for (int i = 0; i < pins.length; i++) {
            if (pins[i] != null) {
                CompoundTag c = new CompoundTag();
                c.putInt("I", i);
                c.putDouble("X", pins[i].x);
                c.putDouble("Y", pins[i].y);
                c.putDouble("Z", pins[i].z);
                p.add(c);
            }
        }
        t.put("Pins", p);
        if (members != null) {
            t.putIntArray("Members", members);
            t.putDouble("Tail0", tail0);
            t.putDouble("Tail1", tail1);
            t.putDouble("Segment", segment);
        }
        if (!labels.isEmpty()) {
            ListTag l = new ListTag();
            for (Label lb : labels) {
                CompoundTag c = new CompoundTag();
                c.putInt("N", lb.node());
                c.putString("T", lb.text());
                c.putInt("C", lb.color());
                l.add(c);
            }
            t.put("Labels", l);
        }
        return t;
    }

    public static Cable load(CompoundTag t) {
        Cable c;
        if (t.contains("Members")) {
            Vec3[] path = new Vec3[Math.max(2, t.getIntArray("Nodes").length / 3)];
            java.util.Arrays.fill(path, Vec3.ZERO);
            c = new Cable(t.getInt("Id"), CableType.byId(t.getString("Type")), path, t.getDouble("Segment"));
            c.members = t.getIntArray("Members");
            c.tail0 = t.getDouble("Tail0");
            c.tail1 = t.getDouble("Tail1");
        } else {
            c = new Cable(t.getInt("Id"), CableType.byId(t.getString("Type")), t.getBoolean("Consumed"), Vec3.ZERO, Vec3.ZERO);
        }
        ListTag e = t.getList("Ends", Tag.TAG_COMPOUND);
        for (int i = 0; i < 2 && i < e.size(); i++) {
            c.ends[i].read(e.getCompound(i));
        }
        int[] xyz = t.getIntArray("Nodes");
        for (int i = 0; i < c.nodes.length && i * 3 + 2 < xyz.length; i++) {
            Vec3 v = new Vec3(Float.intBitsToFloat(xyz[i * 3]), Float.intBitsToFloat(xyz[i * 3 + 1]), Float.intBitsToFloat(xyz[i * 3 + 2]));
            c.nodes[i] = v;
            c.previous[i] = v;
        }
        ListTag p = t.getList("Pins", Tag.TAG_COMPOUND);
        for (int i = 0; i < p.size(); i++) {
            CompoundTag pt = p.getCompound(i);
            int idx = pt.getInt("I");
            if (idx > 0 && idx < c.last()) {
                c.pins[idx] = new Vec3(pt.getDouble("X"), pt.getDouble("Y"), pt.getDouble("Z"));
            }
        }
        ListTag l = t.getList("Labels", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag lt = l.getCompound(i);
            c.labels.add(new Label(Math.max(0, Math.min(c.last(), lt.getInt("N"))), lt.getString("T"),
                    lt.contains("C") ? lt.getInt("C") : Label.BLUE));
        }
        return c;
    }

    /** Moves every node by {@code by} (used when an adapter is placed whole). */
    public void teleport(Vec3 to, Vec3 dir) {
        for (int i = 0; i < nodes.length; i++) {
            nodes[i] = to.add(dir.scale(segment * i));
            previous[i] = nodes[i];
        }
    }
}
