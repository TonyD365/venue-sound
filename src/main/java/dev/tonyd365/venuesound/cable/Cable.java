package dev.tonyd365.venuesound.cable;

import dev.tonyd365.venuesound.block.CableType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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

    /** The furthest a loose node goes in one tick (16 blocks a second): nothing is flung about. */
    private static final double MAX_MOVE = 0.8;

    /**
     * One physics tick. {@code joined0}/{@code joined1} are where the mate of a JOINED end is
     * (or null): both cables pull the shared point halfway.
     *
     * @return how far the furthest node moved
     */
    public double step(Level level, Vec3 joined0, Vec3 joined1) {
        return step(new CableSolids(level), joined0, joined1);
    }

    public double step(CableSolids solids, Vec3 joined0, Vec3 joined1) {
        int n = nodes.length;
        // the first segment of a plugged end comes straight out of the socket, as far as there is room
        Vec3[] lead = new Vec3[n];
        for (int e = 0; e < 2; e++) {
            End end = ends[e];
            if ((end.state == State.SOCKET || end.state == State.ANCHORED) && !(holder != null && heldNode == endNode(e))) {
                int next = e == 0 ? 1 : last() - 1;
                if (next > 0 && next < last() || n == 2) {
                    if (!(n == 2 && ends[1 - e].fixed())) {
                        lead[next] = solids.move(end.point, end.point.add(end.normal.scale(Math.min(segment, 0.3))));
                    }
                }
            }
        }
        // a joint or a bundle's breakout is pulled along, but not through a wall
        if (joined0 != null && !type.adapter()) {
            joined0 = solids.move(nodes[0], joined0);
        }
        if (joined1 != null && !type.adapter()) {
            joined1 = solids.move(nodes[last()], joined1);
        }
        Vec3[] start = new Vec3[n];
        double[] speed = new double[n];
        AABB[][] boxes = new AABB[n][];
        boolean[] held = new boolean[n];
        for (int i = 0; i < n; i++) {
            held[i] = forced(i, joined0, joined1) != null || lead[i] != null;
            boxes[i] = solids.near(nodes[i], nodes[i], MAX_MOVE);
            Vec3 p = nodes[i];
            if (held[i] || !solids.loaded(p)) {
                start[i] = p;
                previous[i] = p;
                continue;
            }
            Vec3 v = p.subtract(previous[i]).scale(0.9);
            p = CableSolids.eject(p, boxes[i]); // a block was put on it
            start[i] = p;
            if (CableSolids.inside(p.add(0, -0.03, 0), boxes[i])) {
                // friction: a cable on the floor doesn't slide on by itself
                v = new Vec3(v.x * 0.15, v.y, v.z * 0.15);
            }
            v = v.subtract(0, GRAVITY, 0);
            speed[i] = v.length();
            nodes[i] = limit(p, p.add(v), boxes[i]);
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
            // blocks are part of the solution, not a correction afterwards that stretches the rope again
            for (int i = 0; i < n; i++) {
                if (!held[i]) {
                    nodes[i] = solids.loaded(start[i]) ? limit(start[i], nodes[i], boxes[i]) : start[i];
                }
            }
            if (it >= ITERATIONS - 3) {
                for (int i = 0; i + 1 < n; i++) {
                    edge(i, start, boxes, held);
                }
            }
        }
        pinAll(lead, joined0, joined1);
        // whatever the pulls came to: a stretch that lay clear of every block never ends up inside one
        boolean[] through = new boolean[n];
        for (int i = 0; i + 1 < n; i++) {
            through[i] = CableSolids.crosses(start[i], start[i + 1], boxes[i], boxes[i + 1]);
        }
        for (int pass = 0; pass < 6; pass++) {
            boolean again = false;
            for (int i = 0; i + 1 < n; i++) {
                if (!through[i] && !(held[i] && held[i + 1]) && CableSolids.crosses(nodes[i], nodes[i + 1], boxes[i], boxes[i + 1])) {
                    again = true;
                    for (int j = i; j <= i + 1; j++) {
                        if (!held[j]) {
                            nodes[j] = pass < 4 ? nodes[j].lerp(start[j], 0.5) : start[j];
                        }
                    }
                }
            }
            if (!again) {
                break;
            }
        }
        double moved = 0;
        for (int i = 0; i < n; i++) {
            Vec3 d = nodes[i].subtract(start[i]);
            double len = d.length();
            moved = Math.max(moved, len);
            // pulls and pushes move the cable but give it no speed of their own: it can't bounce
            double keep = len < 1.0E-9 ? 0 : Math.min(1, speed[i] / len);
            previous[i] = nodes[i].subtract(d.scale(len < 0.004 ? 0 : keep));
        }
        return moved;
    }

    /** A node's way this tick: no further than {@link #MAX_MOVE}, and not through blocks. */
    private static Vec3 limit(Vec3 from, Vec3 to, AABB[] boxes) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        return CableSolids.sweep(from, len > MAX_MOVE ? from.add(d.scale(MAX_MOVE / len)) : to, boxes);
    }

    /** The stretch of cable between two nodes doesn't pass through blocks either: points along it are swept the same way. */
    private void edge(int i, Vec3[] start, AABB[][] boxes, boolean[] held) {
        if (held[i] && held[i + 1] || boxes[i].length == 0 && boxes[i + 1].length == 0) {
            return;
        }
        for (int k = 1; k <= 3; k++) {
            double t = k / 4.0;
            Vec3 from = start[i].lerp(start[i + 1], t), to = nodes[i].lerp(nodes[i + 1], t);
            Vec3 at = CableSolids.sweep(from, to, boxes[i]);
            if (at.equals(to)) {
                at = CableSolids.sweep(from, to, boxes[i + 1]);
            }
            Vec3 d = at.subtract(to);
            if (d.lengthSqr() < 1.0E-10) {
                continue;
            }
            double a = held[i] ? 0 : 1 - t, b = held[i + 1] ? 0 : t, w = a * (1 - t) + b * t;
            if (!held[i]) {
                nodes[i] = limit(start[i], nodes[i].add(d.scale(a / w)), boxes[i]);
            }
            if (!held[i + 1]) {
                nodes[i + 1] = limit(start[i + 1], nodes[i + 1].add(d.scale(b / w)), boxes[i + 1]);
            }
        }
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
    public void relay(int end, Vec3 dir, CableSolids solids) {
        Vec3 start = nodes[endNode(end)];
        Vec3 d = dir.multiply(1, 0, 1);
        d = d.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : d.normalize();
        for (int k = 0; k < nodes.length; k++) {
            int i = end == 0 ? k : last() - k;
            Vec3 to = start.add(d.scale(segment * k)).add(0, k == 0 ? 0 : 0.05, 0);
            nodes[i] = k == 0 ? start : solids.move(nodes[end == 0 ? i - 1 : i + 1], to);
            previous[i] = nodes[i];
            pins[i] = null;
        }
        strain = 0;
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

    /** A new cable is laid out no further than the first wall. */
    public void layWithin(CableSolids solids) {
        for (int i = 1; i < nodes.length; i++) {
            nodes[i] = solids.move(nodes[i - 1], nodes[i]);
            previous[i] = nodes[i];
        }
    }

    /** Moves every node by {@code by} (used when an adapter is placed whole). */
    public void teleport(Vec3 to, Vec3 dir) {
        for (int i = 0; i < nodes.length; i++) {
            nodes[i] = to.add(dir.scale(segment * i));
            previous[i] = nodes[i];
        }
    }
}
