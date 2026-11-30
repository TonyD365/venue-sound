package dev.tonyd365.venuesound.cable;

import dev.tonyd365.venuesound.VenueSound;
import dev.tonyd365.venuesound.audio.DimPos;
import dev.tonyd365.venuesound.audio.NodeKind;
import dev.tonyd365.venuesound.audio.SoundRouter;
import dev.tonyd365.venuesound.block.AudioNodeBlockEntity;
import dev.tonyd365.venuesound.block.CableType;
import dev.tonyd365.venuesound.block.DeviceBlock;
import dev.tonyd365.venuesound.block.MixerBlockEntity;
import dev.tonyd365.venuesound.block.PortLayout;
import dev.tonyd365.venuesound.compat.StackData;
import dev.tonyd365.venuesound.item.AudioCableItem;
import dev.tonyd365.venuesound.item.WiredMicItem;
import dev.tonyd365.venuesound.net.CablePackets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Every physical cable in one dimension: owns their state, runs their physics each server tick,
 * turns plugged-in cable chains into signal links for the {@code SignalEngine}, and sends the
 * cables to the players who can see them. Saved with the level.
 */
public final class CableManager extends SavedData {

    private static final String NAME = "venuesound_cables";
    /** How far from a player cables are sent (cables with a wired mic go everywhere in the dimension). */
    private static final double VIEW = 160;
    /** How far a player may reach to grab or place, in blocks. */
    private static final double REACH = 7.5;
    /** Stretch at which a dragging player is held back, and at which a plug gives way. */
    private static final double HOLD_BACK = 0.3, POP = 2.5;
    /** Ticks of steady pulling before the plug pops out. */
    private static final int STRAIN_POP = 40;
    /** Blocks of stretch round corners (not in a straight line) that count as pulling. */
    private static final double SNAG = 4;

    private final Map<Integer, Cable> cables = new LinkedHashMap<>();
    private int nextId = 1;
    private transient ServerLevel level;
    private final transient Map<Integer, Set<UUID>> watchers = new HashMap<>();
    private final transient Set<Integer> moved = new HashSet<>();
    private transient Set<Applied> applied = new HashSet<>();
    private transient UUID actor;
    private transient int ticks;
    private transient boolean topology = true;

    /** A signal link made by a cable chain: a device output into a device input, or a wired mic into an input. */
    private record Applied(BlockPos src, int srcPort, BlockPos dst, int dstPort, @Nullable UUID mic, boolean phantom, CableType type, float gain) {
    }

    public CableManager() {
    }

    // ------------------------------------------------------------------ access / persistence

    public static CableManager get(ServerLevel level) {
        //? if >=1.20.5 {
        /*CableManager m = level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(CableManager::new,
                (tag, registries) -> load(tag), net.minecraft.util.datafix.DataFixTypes.LEVEL), NAME);
        *///?} else
        CableManager m = level.getDataStorage().computeIfAbsent(CableManager::load, CableManager::new, NAME);
        m.level = level;
        return m;
    }

    private static CableManager load(CompoundTag tag) {
        CableManager m = new CableManager();
        m.nextId = Math.max(1, tag.getInt("NextId"));
        ListTag list = tag.getList("Cables", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            Cable c = Cable.load(list.getCompound(i));
            m.cables.put(c.id, c);
            m.nextId = Math.max(m.nextId, c.id + 1);
        }
        return m;
    }

    //? if >=1.20.5 {
    /*@Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        return write(tag);
    }
    *///?} else {
    @Override
    public CompoundTag save(CompoundTag tag) {
        return write(tag);
    }
    //?}

    private CompoundTag write(CompoundTag tag) {
        tag.putInt("NextId", nextId);
        ListTag list = new ListTag();
        for (Cable c : cables.values()) {
            list.add(c.save());
        }
        tag.put("Cables", list);
        return tag;
    }

    @Nullable
    public Cable cable(int id) {
        return cables.get(id);
    }

    // ------------------------------------------------------------------ messages

    private static void say(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }

    private static void warn(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.YELLOW), true);
    }

    private void click(Vec3 at, float pitch) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIPWIRE_ATTACH, SoundSource.BLOCKS, 0.6F, pitch);
    }

    private void changed(Cable c) {
        c.still = 0;
        c.dirtyTopology = true;
        topology = true;
        moved.add(c.id);
        setDirty();
    }

    // ------------------------------------------------------------------ creating and picking up

    /**
     * A cable item used on a block: lays a new cable whose first end goes into the socket clicked
     * (or lies on the face clicked) and puts the other end in the player's hand. Adapters are
     * placed whole. One item makes one cable outside creative mode.
     */
    @Nullable
    public Cable create(ServerPlayer player, ItemStack stack, CableType type, BlockPos clicked, Direction face, Vec3 hit) {
        actor = player.getUUID();
        releaseHeld(player);
        boolean creative = player.getAbilities().instabuild;
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
        Cable c = new Cable(nextId++, type, !creative, hit.add(normal.scale(0.03)), player.getLookAngle().multiply(1, 0, 1));
        BlockPos device = AudioCableItem.devicePos(level, clicked);
        int first = 0;
        boolean plugged = false;
        if (level.getBlockEntity(device) instanceof AudioNodeBlockEntity node) {
            PortLayout.Port port = AudioCableItem.portAt(level, device, node.deviceKey(), face, hit);
            if (port != null) {
                PortLayout.Connector socket = PortLayout.connector(node.deviceKey(), port);
                boolean male = PortLayout.socketMale(node.deviceKey(), port);
                first = type.endFits(0, socket, male) ? 0 : type.endFits(1, socket, male) ? 1 : -1;
                if (first < 0) {
                    warn(player, "message.venuesound.cable_wrong_plug", port.label(), socket.label, type.connector(0).label + "/" + type.connector(1).label,
                            Component.translatable(suggest(socket)));
                    return null;
                }
                if (!plug(player, c, first, device, node, port)) {
                    return null;
                }
                plugged = true;
            }
        }
        if (!plugged) {
            c.ends[first].state = Cable.State.ANCHORED;
            c.ends[first].point = hit.add(normal.scale(0.03));
            c.ends[first].normal = normal;
        }
        Vec3 start = c.ends[first].point;
        if (plugged && !type.adapter()) {
            // the coil lies on the floor in front of the socket, not inside the device
            Vec3 floor = start.add(c.ends[first].normal.multiply(0.7, 0, 0.7));
            Cable laid = new Cable(c.id, type, c.consumed, new Vec3(floor.x, Math.min(start.y, player.getY()) + 0.05, floor.z),
                    player.getLookAngle().multiply(1, 0, 1));
            System.arraycopy(c.ends, 0, laid.ends, 0, 2);
            c = laid;
        }
        if (type.adapter()) {
            Vec3 dir = c.ends[first].normal;
            c.teleport(start, dir);
            if (first == 1) {
                c.teleport(start.add(dir.scale(c.segment)), dir.scale(-1));
            }
        }
        if (!type.adapter()) {
            c.layWithin(new CableSolids(level));
        }
        cables.put(c.id, c);
        if (!type.adapter()) {
            hold(player, c, c.endNode(1 - first));
        }
        if (!creative) {
            stack.shrink(1);
        }
        changed(c);
        click(start, 1.3F);
        if (!type.adapter()) {
            say(player, "message.venuesound.cable_laid");
        }
        return c;
    }

    /** A cable or adapter item used on the head of a cable: the new one's matching end goes onto it. */
    public void attach(ServerPlayer player, ItemStack stack, CableType type, int targetId, int targetEnd) {
        Cable t = cables.get(targetId);
        if (t == null || targetEnd < 0 || targetEnd > 1 || !near(player, t.nodes[t.endNode(targetEnd)])) {
            return;
        }
        actor = player.getUUID();
        if (bundleClick(player, stack, type, t, false)) {
            return;
        }
        Cable.End te = t.ends[targetEnd];
        if (te.state == Cable.State.JOINED) {
            warn(player, "message.venuesound.cable_end_busy");
            return;
        }
        int mine = type.mates(0, t.type, targetEnd) ? 0 : type.mates(1, t.type, targetEnd) ? 1 : -1;
        if (mine < 0) {
            warn(player, "message.venuesound.cable_no_mate", connectorName(t.type, targetEnd), connectorName(type, 0) + " / " + connectorName(type, 1));
            return;
        }
        releaseHeld(player);
        boolean creative = player.getAbilities().instabuild;
        Vec3 at = t.nodes[t.endNode(targetEnd)];
        Vec3 out = t.nodes[t.endNode(targetEnd)].subtract(t.nodes[targetEnd == 0 ? 1 : t.last() - 1]);
        out = out.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : out.normalize();
        Cable c = new Cable(nextId++, type, !creative, at, out);
        if (type.adapter()) {
            c.teleport(at, mine == 0 ? out : out.scale(-1));
            if (mine == 1) {
                c.teleport(at.add(out.scale(c.segment)), out.scale(-1));
            }
        }
        cables.put(c.id, c);
        if (te.state == Cable.State.ANCHORED) {
            free(t, targetEnd);
        }
        join(c, mine, t, targetEnd);
        hold(player, c, c.endNode(1 - mine));
        if (!creative) {
            stack.shrink(1);
        }
        changed(c);
        changed(t);
        click(at, 1.5F);
    }

    /** Coils the whole cable up and gives the item back if one was used to make it. */
    private void pickUp(ServerPlayer player, Cable c) {
        for (int e = 0; e < 2; e++) {
            free(c, e);
        }
        if (c.holder != null) {
            c.holder = null;
        }
        // labels come off with it (outside creative they drop as items)
        if (!player.getAbilities().instabuild) {
            for (Cable.Label l : c.labels) {
                player.getInventory().placeItemBackInInventory(new ItemStack(dev.tonyd365.venuesound.Registration.LINE_LABEL));
            }
        }
        c.labels.clear();
        cables.remove(c.id);
        topology = true;
        setDirty();
        Set<UUID> w = watchers.remove(c.id);
        if (w != null) {
            for (UUID u : w) {
                if (level.getPlayerByUUID(u) instanceof ServerPlayer sp) {
                    CablePackets.sendRemove(sp, c.id);
                }
            }
        }
        if (c.consumed) {
            ItemStack back = new ItemStack(BuiltInRegistries.ITEM.get(VenueSound.id(c.type.id)));
            if (!player.getInventory().add(back)) {
                player.drop(back, false);
            }
        }
        click(player.position(), 0.8F);
        say(player, "message.venuesound.cable_picked_up");
    }

    // ------------------------------------------------------------------ grabbing and placing

    private boolean near(ServerPlayer player, Vec3 p) {
        return player.level() == level && player.getEyePosition().distanceTo(p) <= REACH;
    }

    @Nullable
    private Cable heldBy(UUID player) {
        for (Cable c : cables.values()) {
            if (player.equals(c.holder)) {
                return c;
            }
        }
        return null;
    }

    private void hold(ServerPlayer player, Cable c, int node) {
        c.holder = player.getUUID();
        c.heldNode = node;
        c.holdTarget = CableMath.hold(player.getEyePosition(), player.getYRot(), player.getXRot());
        changed(c);
    }

    /** Lets go of whatever the player drags: it drops where it is. */
    public void releaseHeld(ServerPlayer player) {
        Cable c = heldBy(player.getUUID());
        if (c != null) {
            c.holder = null;
            changed(c);
        }
    }

    /** Right-click on a cable: pick up the head or the point of the cable clicked (sneak: coil up the whole cable). */
    /** A cable with an end plugged into {@code device} (self-test). */
    @org.jetbrains.annotations.Nullable
    public Cable cableAt(net.minecraft.core.BlockPos device) {
        for (Cable c : cables.values()) {
            for (Cable.End e : c.ends) {
                if (device.equals(e.device)) {
                    return c;
                }
            }
        }
        return null;
    }

    /** Clips the Line Label in the main hand onto a cable (one item per label). */
    public void addLabel(ServerPlayer player, int id, int node, String text, int color) {
        Cable c = cables.get(id);
        ItemStack stack = player.getMainHandItem();
        if (c == null || !(stack.getItem() instanceof dev.tonyd365.venuesound.item.LineLabelItem)
                || player.position().distanceTo(c.nodes[Math.max(0, Math.min(c.last(), node))]) > 8) {
            return;
        }
        String t = text.strip();
        if (t.isEmpty()) {
            return;
        }
        if (t.length() > 32) {
            t = t.substring(0, 32);
        }
        c.labels.add(new Cable.Label(Math.max(0, Math.min(c.last(), node)), t, color & 0xFFFFFF));
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        changed(c);
    }

    /** Takes a Line Label off a cable; outside creative it drops as an item. */
    public void removeLabel(ServerPlayer player, int id, int index) {
        Cable c = cables.get(id);
        if (c == null || index < 0 || index >= c.labels.size()) {
            return;
        }
        Cable.Label l = c.labels.remove(index);
        Vec3 at = c.nodes[Math.max(0, Math.min(c.last(), l.node()))];
        if (!player.getAbilities().instabuild) {
            ItemStack drop = new ItemStack(dev.tonyd365.venuesound.Registration.LINE_LABEL);
            level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, at.x, at.y + 0.2, at.z, drop));
        }
        changed(c);
    }

    public void grab(ServerPlayer player, int id, int node, boolean sneak) {
        Cable c = cables.get(id);
        if (c == null || node < 0 || node > c.last() || !near(player, c.nodes[node])) {
            return;
        }
        actor = player.getUUID();
        if (c.holder != null && !c.holder.equals(player.getUUID()) && level.getPlayerByUUID(c.holder) != null) {
            warn(player, "message.venuesound.cable_held_by_other");
            return;
        }
        ItemStack hand = player.getMainHandItem();
        if (hand.getItem() instanceof AudioCableItem item && bundleClick(player, hand, item.cableType(), c, sneak)) {
            return;
        }
        if (c.trunk()) {
            if (sneak) {
                unbundle(c, player);
                return;
            }
            // the trunk is dragged by its middle: its ends belong to the breakouts
            node = Math.max(1, Math.min(c.last() - 1, node));
        }
        if (sneak) {
            int fixedEnd = -1;
            for (int e = 0; e < 2; e++) {
                Cable.State st = c.ends[e].state;
                if (st == Cable.State.SOCKET || st == Cable.State.ANCHORED || st == Cable.State.JOINED) {
                    fixedEnd = e;
                }
            }
            if (fixedEnd >= 0 && !c.type.adapter() && ticks - c.relaidAt > 60) {
                // first sneak-click on a cable that's plugged in: straighten it out from the plug
                releaseHeld(player);
                if (c.holder != null) {
                    c.holder = null;
                }
                c.relay(fixedEnd, player.position().subtract(c.nodes[c.endNode(fixedEnd)]), new CableSolids(level));
                c.relaidAt = ticks;
                player.displayClientMessage(Component.translatable("message.venuesound.cable_relaid").withStyle(ChatFormatting.AQUA), true);
                changed(c);
                return;
            }
            pickUp(player, c);
            return;
        }
        releaseHeld(player);
        int end = node == 0 ? 0 : node == c.last() ? 1 : -1;
        if (c.type.adapter()) {
            // an adapter comes off its socket or floor in one piece, with the cables joined to it
            for (int e = 0; e < 2; e++) {
                if (c.ends[e].state != Cable.State.JOINED && c.ends[e].state != Cable.State.FREE) {
                    click(c.nodes[c.endNode(e)], 0.9F);
                    free(c, e);
                }
            }
            if (end >= 0 && c.ends[end].state == Cable.State.JOINED && c.ends[1 - end].state != Cable.State.JOINED) {
                node = c.endNode(1 - end);
            }
        } else if (end >= 0) {
            if (c.ends[end].state != Cable.State.FREE) {
                click(c.nodes[node], 0.9F);
            }
            free(c, end);
        } else {
            c.pins[node] = null;
        }
        hold(player, c, node);
    }

    /** The player clicked a block (or the air) while dragging. */
    public void placeOnBlock(ServerPlayer player, @Nullable BlockPos clicked, Direction face, Vec3 hit) {
        Cable c = heldBy(player.getUUID());
        if (c == null) {
            return;
        }
        actor = player.getUUID();
        int node = c.heldNode;
        int end = node == 0 ? 0 : node == c.last() ? 1 : -1;
        if (end >= 0 && WiredMicItem.inMainHand(player)) {
            plugIntoMic(player, c, end);
            return;
        }
        if (clicked == null || !near(player, hit)) {
            c.holder = null;
            changed(c);
            return;
        }
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
        BlockPos device = AudioCableItem.devicePos(level, clicked);
        if (end >= 0 && level.getBlockEntity(device) instanceof AudioNodeBlockEntity node2) {
            PortLayout.Port port = AudioCableItem.portAt(level, device, node2.deviceKey(), face, hit);
            if (port != null) {
                if (c.ends[end].state == Cable.State.JOINED) {
                    warn(player, "message.venuesound.cable_end_busy");
                    return;
                }
                end = otherIfAdapter(c, end, c.type.endFits(end, PortLayout.connector(node2.deviceKey(), port),
                        PortLayout.socketMale(node2.deviceKey(), port)), c.type.endFits(1 - end,
                        PortLayout.connector(node2.deviceKey(), port), PortLayout.socketMale(node2.deviceKey(), port)));
                if (plug(player, c, end, device, node2, port)) {
                    c.holder = null;
                    changed(c);
                }
                return;
            }
        }
        c.holder = null;
        if (end >= 0 && c.ends[end].state == Cable.State.JOINED) {
            changed(c); // an adapter between two cables is just put down
            return;
        }
        if (end >= 0) {
            Cable.End e = c.ends[end];
            e.state = Cable.State.ANCHORED;
            e.point = hit.add(normal.scale(0.03));
            e.normal = normal;
        } else {
            c.pins[node] = hit.add(normal.scale(0.05));
        }
        click(hit, 1.1F);
        changed(c);
    }

    /** The player clicked another cable's head while dragging one: join male into female. */
    public void placeOnHead(ServerPlayer player, int targetId, int targetEnd) {
        Cable c = heldBy(player.getUUID());
        Cable t = cables.get(targetId);
        if (c == null || t == null || targetEnd < 0 || targetEnd > 1 || !near(player, t.nodes[t.endNode(targetEnd)])) {
            return;
        }
        actor = player.getUUID();
        int node = c.heldNode;
        int end = node == 0 ? 0 : node == c.last() ? 1 : -1;
        if (end < 0) {
            warn(player, "message.venuesound.cable_join_head");
            return;
        }
        if (t == c && targetEnd == end || t.trunk()) {
            return;
        }
        if (t.ends[targetEnd].state == Cable.State.JOINED) {
            warn(player, "message.venuesound.cable_end_busy");
            return;
        }
        if (t != c) {
            end = otherIfAdapter(c, end, c.type.mates(end, t.type, targetEnd), c.type.mates(1 - end, t.type, targetEnd));
        }
        if (c.ends[end].state == Cable.State.JOINED) {
            warn(player, "message.venuesound.cable_end_busy");
            return;
        }
        if (!c.type.mates(end, t.type, targetEnd)) {
            warn(player, "message.venuesound.cable_no_mate", connectorName(t.type, targetEnd), connectorName(c.type, end));
            return;
        }
        free(t, targetEnd);
        c.holder = null;
        join(c, end, t, targetEnd);
        changed(c);
        changed(t);
        click(t.nodes[t.endNode(targetEnd)], 1.5F);
        say(player, "message.venuesound.cable_joined");
    }

    /** An adapter in hand turns round by itself if only its other end fits and that end is free. */
    private static int otherIfAdapter(Cable c, int end, boolean fits, boolean otherFits) {
        return c.type.adapter() && !fits && otherFits && c.ends[1 - end].state == Cable.State.FREE ? 1 - end : end;
    }

    private static String connectorName(CableType type, int end) {
        return type.connector(end).label + (type.connector(end) == PortLayout.Connector.TRS || type.connector(end) == PortLayout.Connector.SPEAKON
                ? (type.male(end) ? " plug" : " jack") : (type.male(end) ? " male" : " female"));
    }

    private void join(Cable a, int ea, Cable b, int eb) {
        a.ends[ea].state = Cable.State.JOINED;
        a.ends[ea].partner = b.id;
        a.ends[ea].partnerEnd = eb;
        b.ends[eb].state = Cable.State.JOINED;
        b.ends[eb].partner = a.id;
        b.ends[eb].partnerEnd = ea;
        a.nodes[a.endNode(ea)] = b.nodes[b.endNode(eb)];
    }

    /** Unplugs an end (from a socket, a mic, another cable, or the face it lay on). */
    private void free(Cable c, int end) {
        Cable.End e = c.ends[end];
        if (e.state == Cable.State.JOINED) {
            Cable p = cables.get(e.partner);
            if (p != null && p.ends[e.partnerEnd].state == Cable.State.JOINED && p.ends[e.partnerEnd].partner == c.id) {
                p.ends[e.partnerEnd].state = Cable.State.FREE;
                changed(p);
            }
        }
        e.state = Cable.State.FREE;
        e.player = null;
        e.partner = -1;
        changed(c);
    }

    private static String suggest(PortLayout.Connector socket) {
        return switch (socket) {
            case XLR, COMBO -> "item.venuesound.xlr_cable";
            case SPEAKON -> "item.venuesound.speaker_cable";
            case MULTIPIN -> "item.venuesound.snake_cable";
            default -> "item.venuesound.audio_cable";
        };
    }

    /** Plugs end {@code end} into a device socket; false (with a message) if it doesn't fit or is taken. */
    private boolean plug(ServerPlayer player, Cable c, int end, BlockPos device, AudioNodeBlockEntity node, PortLayout.Port port) {
        PortLayout.Connector socket = PortLayout.connector(node.deviceKey(), port);
        boolean male = PortLayout.socketMale(node.deviceKey(), port);
        if (!c.type.endFits(end, socket, male)) {
            warn(player, "message.venuesound.cable_wrong_plug", port.label(), socket.label + (socket == PortLayout.Connector.XLR ? (male ? " male" : " female") : ""),
                    connectorName(c.type, end), Component.translatable(suggest(socket)));
            return false;
        }
        for (Cable o : cables.values()) {
            for (int e = 0; e < 2; e++) {
                Cable.End oe = o.ends[e];
                if ((o != c || e != end) && oe.state == Cable.State.SOCKET && oe.device.equals(device) && oe.port == port.index() && oe.out == port.givesOut()) {
                    warn(player, "message.venuesound.cable_port_busy", port.label());
                    return false;
                }
            }
        }
        if (port.givesOut() && !port.acceptsIn() && node.portInUse(port.index()) && !physicalAt(node, port.index())) {
            warn(player, "message.venuesound.cable_port_busy", port.label());
            return false;
        }
        Cable.End e = c.ends[end];
        e.state = Cable.State.SOCKET;
        e.device = device.immutable();
        e.port = port.index();
        e.out = port.givesOut();
        e.point = AudioCableItem.socketWorld(level, device, node.deviceKey(), port.dir(), port.index());
        BlockState state = level.getBlockState(device);
        Direction facing = state.hasProperty(DeviceBlock.FACING) ? state.getValue(DeviceBlock.FACING) : Direction.UP;
        Direction out = port.face() == PortLayout.Face.BACK ? facing.getOpposite() : port.face() == PortLayout.Face.FRONT ? facing : Direction.UP;
        e.normal = Vec3.atLowerCornerOf(out.getNormal());
        e.point = e.point.add(e.normal.scale(0.02));
        c.nodes[c.endNode(end)] = e.point;
        click(e.point, 1.4F);
        say(player, "message.venuesound.cable_plugged", port.label());
        changed(c);
        return true;
    }

    private static boolean physicalAt(AudioNodeBlockEntity node, int fromPort) {
        for (AudioNodeBlockEntity.Link l : node.getLinks()) {
            if (l.fromPort() == fromPort) {
                return l.physical();
            }
        }
        return false;
    }

    private void plugIntoMic(ServerPlayer player, Cable c, int end) {
        if (c.type.connector(end) != PortLayout.Connector.XLR || c.type.male(end)) {
            warn(player, "message.venuesound.wired_mic_needs_xlr");
            return;
        }
        for (Cable o : cables.values()) {
            for (Cable.End oe : o.ends) {
                if (oe.state == Cable.State.MIC && player.getUUID().equals(oe.player)) {
                    warn(player, "message.venuesound.wired_mic_has_cable");
                    return;
                }
            }
        }
        c.holder = null;
        c.ends[end].state = Cable.State.MIC;
        c.ends[end].player = player.getUUID();
        click(player.position(), 1.4F);
        say(player, "message.venuesound.wired_mic_plugged");
        changed(c);
    }

    // ------------------------------------------------------------------ tick

    public void tick() {
        ticks++;
        // hands and mics
        for (Cable c : cables.values()) {
            if (c.holder != null) {
                Player p = level.getPlayerByUUID(c.holder);
                if (p == null || !p.isAlive() || p.position().distanceTo(c.nodes[c.heldNode]) > 24) {
                    c.holder = null;
                    changed(c);
                } else {
                    c.holdTarget = new CableSolids(level).move(p.getEyePosition(), CableMath.hold(p.getEyePosition(), p.getYRot(), p.getXRot()));
                }
            }
            for (int e = 0; e < 2; e++) {
                Cable.End end = c.ends[e];
                if (end.state == Cable.State.MIC) {
                    Player p = end.player == null ? null : level.getPlayerByUUID(end.player);
                    if (p == null || !p.isAlive() || !WiredMicItem.carried(p)) {
                        free(c, e);
                    } else {
                        c.micTarget[e] = CableMath.mic(p.position(), p.yBodyRot, p.isCrouching());
                    }
                } else if (end.state == Cable.State.SOCKET && ticks % 20 == c.id % 20 && level.isLoaded(end.device)
                        && !(level.getBlockEntity(end.device) instanceof AudioNodeBlockEntity)) {
                    free(c, e); // the device was broken
                } else if (end.state == Cable.State.ANCHORED && ticks % 20 == c.id % 20 && level.isLoaded(BlockPos.containing(end.point))) {
                    BlockPos behind = BlockPos.containing(end.point.subtract(end.normal.scale(0.1)));
                    if (level.getBlockState(behind).getCollisionShape(level, behind).isEmpty()) {
                        free(c, e); // the block it lay on is gone
                    }
                }
            }
        }
        couple();
        // physics
        for (Cable c : cables.values()) {
            boolean active = c.holder != null || c.still < 40 || c.ends[0].state == Cable.State.MIC || c.ends[1].state == Cable.State.MIC
                    || ticks % 20 == c.id % 20;
            if (!active || !level.isLoaded(BlockPos.containing(c.nodes[0])) || !level.isLoaded(BlockPos.containing(c.nodes[c.last()]))) {
                continue;
            }
            double m = c.trunk() ? c.step(level, breakoutTarget(c, 0), breakoutTarget(c, 1))
                    : c.step(level, joinedTarget(c, 0), joinedTarget(c, 1));
            if (m > 0.002) {
                if (c.still >= 40) {
                    c.still = 0;
                }
                moved.add(c.id);
            }
            c.still = m > 0.002 ? 0 : c.still + 1;
            if (c.still == 40) {
                setDirty(); // came to rest: save where it lies
                moved.add(c.id);
            }
            tension(c);
            for (int e = 0; e < 2 && c.holder != null && c.type.adapter(); e++) {
                Cable p = c.ends[e].state == Cable.State.JOINED ? cables.get(c.ends[e].partner) : null;
                if (p != null && !p.type.adapter() && (p.taut(p.endNode(c.ends[e].partnerEnd)) > POP
                        || p.overstretch(p.endNode(c.ends[e].partnerEnd)) > SNAG)) {
                    c.holder = null; // the cable on it is at its end: the adapter slips out of the hand
                    changed(c);
                }
            }
        }
        if (topology || ticks % 100 == 0) {
            boolean report = topology;
            topology = false;
            relink(report);
        }
        if (ticks % 10 == 0) {
            updateWatchers();
        }
        if (ticks % 2 == 0 && !moved.isEmpty()) {
            for (int id : moved) {
                Cable c = cables.get(id);
                Set<UUID> w = watchers.get(id);
                if (c != null && w != null) {
                    for (UUID u : w) {
                        if (level.getPlayerByUUID(u) instanceof ServerPlayer sp) {
                            CablePackets.sendCable(sp, c);
                        }
                    }
                }
            }
            moved.clear();
        }
    }

    @Nullable
    private Vec3 joinedTarget(Cable c, int end) {
        Cable.End e = c.ends[end];
        if (e.state != Cable.State.JOINED) {
            return null;
        }
        Cable p = cables.get(e.partner);
        if (p == null || p.ends[e.partnerEnd].state != Cable.State.JOINED || p.ends[e.partnerEnd].partner != c.id) {
            e.state = Cable.State.FREE;
            changed(c);
            return null;
        }
        Vec3 mine = c.nodes[c.endNode(end)], theirs = p.nodes[p.endNode(e.partnerEnd)];
        // an adapter sitting in a socket is rigid: the joint stays where the adapter holds it
        Vec3 r = rigid(c, end);
        if (r == null) {
            r = rigid(p, e.partnerEnd);
        }
        if (r != null) {
            return r;
        }
        if (theirs.distanceToSqr(mine) > 1e-6) {
            p.still = 0;
            moved.add(p.id);
        }
        return mine.add(theirs).scale(0.5);
    }

    /** Where end {@code e} of an adapter is when its other end is plugged in, laid down or carried; else null. */
    @Nullable
    private static Vec3 rigid(Cable x, int e) {
        Cable.End other = x.ends[1 - e];
        if (x.type.adapter() && x.holder != null && x.heldNode == x.endNode(1 - e)) {
            // carried: the cable on it comes along
            Vec3 d = x.nodes[x.endNode(e)].subtract(x.holdTarget);
            return x.holdTarget.add(d.lengthSqr() < 1e-6 ? new Vec3(0, -x.segment, 0) : d.normalize().scale(x.segment));
        }
        if (!x.type.adapter() || !(other.state == Cable.State.SOCKET || other.state == Cable.State.ANCHORED)) {
            return null;
        }
        return other.point.add(other.normal.scale(x.segment));
    }

    /**
     * A taut cable held back by a plug: the player dragging it (or carrying the mic on it) is
     * pulled back and can't walk on; yanked much further (a teleport, a fall), the plug gives way.
     */
    private void tension(Cable c) {
        List<Integer> drivers = new ArrayList<>();
        List<Player> who = new ArrayList<>();
        if (c.holder != null && level.getPlayerByUUID(c.holder) != null) {
            drivers.add(c.heldNode);
            who.add(level.getPlayerByUUID(c.holder));
        }
        for (int e = 0; e < 2; e++) {
            if (c.ends[e].state == Cable.State.MIC && c.ends[e].player != null && level.getPlayerByUUID(c.ends[e].player) != null) {
                drivers.add(c.endNode(e));
                who.add(level.getPlayerByUUID(c.ends[e].player));
            }
        }
        boolean pulling = false;
        for (int i = 0; i < drivers.size(); i++) {
            int node = drivers.get(i);
            Player p = who.get(i);
            double straight = c.taut(node);
            if (straight <= HOLD_BACK) {
                // caught on a block or wrapped round something: only a real pull counts, the cable never passes the block
                if (c.overstretch(node) < SNAG) {
                    continue;
                }
            }
            pulling = true;
            c.strain++;
            if (straight > POP || c.strain > STRAIN_POP) {
                // gives way: every plug and pin on this cable lets go
                for (int e = 0; e < 2; e++) {
                    if (c.ends[e].state == Cable.State.SOCKET || c.ends[e].state == Cable.State.ANCHORED) {
                        click(c.nodes[c.endNode(e)], 0.6F);
                        free(c, e);
                    }
                }
                java.util.Arrays.fill(c.pins, null);
                c.strain = 0;
                p.displayClientMessage(Component.translatable("message.venuesound.cable_yanked").withStyle(ChatFormatting.RED), true);
                changed(c);
                return;
            }
            int toward = node == 0 ? 1 : node == c.last() ? c.last() - 1 : (c.nodes[node - 1].distanceTo(c.nodes[node]) > c.nodes[node + 1].distanceTo(c.nodes[node]) ? node - 1 : node + 1);
            Vec3 pull = c.nodes[toward].subtract(c.nodes[node]).multiply(1, 0, 1);
            if (pull.lengthSqr() > 1e-6) {
                Vec3 v = p.getDeltaMovement();
                Vec3 dir = pull.normalize();
                double away = v.dot(dir);
                // resistance, never a wall: slows walking away to about a third, the player can still go on
                Vec3 nv = v.subtract(dir.scale(Math.min(0, away) * 0.65)).add(dir.scale(Math.min(0.05, straight * 0.04)));
                p.setDeltaMovement(nv);
                p.hurtMarked = true;
            }
            if (ticks % 30 == 0) {
                p.displayClientMessage(Component.translatable("message.venuesound.cable_taut").withStyle(ChatFormatting.GOLD), true);
            }
        }
        if (!pulling && c.strain > 0) {
            c.strain = Math.max(0, c.strain - 2);
        }
    }

    // ------------------------------------------------------------------ signal

    /** Follows a cable chain from end {@code end} of {@code c} to its far end; null on a loop. */
    @Nullable
    private Object[] walk(Cable c, int end, List<CableType> types) {
        Cable cur = c;
        int far = 1 - end;
        for (int hop = 0; hop < 64; hop++) {
            types.add(cur.type);
            Cable.End e = cur.ends[far];
            if (e.state != Cable.State.JOINED) {
                return new Object[]{cur, far};
            }
            Cable next = cables.get(e.partner);
            if (next == null) {
                return new Object[]{cur, far};
            }
            far = 1 - e.partnerEnd;
            cur = next;
        }
        return null;
    }

    /** Turns plugged-in chains into links: adds the new ones, removes the ones unplugged. */
    private void relink(boolean report) {
        Set<Applied> wanted = new HashSet<>();
        Map<Applied, Cable> owner = new HashMap<>();
        for (Cable c : cables.values()) {
            for (int e = 0; e < 2; e++) {
                Cable.End start = c.ends[e];
                boolean mic = start.state == Cable.State.MIC;
                if (!(mic || start.state == Cable.State.SOCKET && start.out)) {
                    continue;
                }
                List<CableType> types = new ArrayList<>();
                Object[] term = walk(c, e, types);
                if (term == null) {
                    continue;
                }
                Cable tc = (Cable) term[0];
                Cable.End t = tc.ends[(int) term[1]];
                if (t.state != Cable.State.SOCKET || (t.out && !(level.getBlockEntity(t.device) instanceof AudioNodeBlockEntity a && portIsBoth(a, t.port)))) {
                    if (t.state == Cable.State.SOCKET && report && !mic) {
                        tell("message.venuesound.cable_wrong_way");
                    }
                    continue;
                }
                boolean phantom = true, balanced = true;
                CableType kind = types.get(types.size() - 1);
                for (CableType ty : types) {
                    for (int k = 0; k < 2; k++) {
                        phantom &= PortLayout.carriesPhantom(ty.connector(k));
                        balanced &= PortLayout.balanced(ty.connector(k));
                    }
                    if (ty.snake()) {
                        kind = CableType.SNAKE;
                    }
                }
                // signal levels: what the source sends against what the input expects with this plug in it
                PortLayout.Level from = PortLayout.Level.MIC;
                if (!mic && level.getBlockEntity(start.device) instanceof AudioNodeBlockEntity sb) {
                    PortLayout.Port sp = PortLayout.byIndex(sb.deviceKey(), PortLayout.Dir.OUT, start.port);
                    from = sp == null ? null : PortLayout.sends(sb.deviceKey(), sp);
                }
                PortLayout.Level to = null;
                if (level.getBlockEntity(t.device) instanceof AudioNodeBlockEntity db) {
                    PortLayout.Port dp = PortLayout.byIndex(db.deviceKey(), PortLayout.Dir.IN, t.port);
                    to = dp == null ? null : PortLayout.expects(db.deviceKey(), dp, tc.type.connector((int) term[1]));
                }
                float gain = PortLayout.transfer(from, to, balanced);
                if (gain == PortLayout.REFUSED) {
                    if (report) {
                        tell("message.venuesound.cable_speaker_level");
                    }
                    continue;
                }
                Applied a = mic ? new Applied(SoundRouter.micPos(start.player), 0, t.device, t.port, start.player, phantom, kind, gain)
                        : new Applied(start.device, start.port, t.device, t.port, null, phantom, kind, gain);
                wanted.add(a);
                owner.put(a, c);
            }
        }
        // unplugged
        for (Applied a : applied) {
            if (!wanted.contains(a)) {
                if (a.mic() != null) {
                    if (level.getBlockEntity(a.dst()) instanceof MixerBlockEntity mixer) {
                        mixer.releaseInput(a.src());
                    }
                } else if (level.getBlockEntity(a.src()) instanceof AudioNodeBlockEntity src) {
                    src.removePhysicalLink(a.dst(), a.srcPort(), a.dstPort());
                }
            }
        }
        Set<Applied> now = new HashSet<>();
        List<SoundRouter.WiredMic> mics = new ArrayList<>();
        for (Applied a : wanted) {
            if (!level.isLoaded(a.dst()) || !(level.getBlockEntity(a.dst()) instanceof AudioNodeBlockEntity dst)) {
                continue;
            }
            boolean isNew = !applied.contains(a);
            if (a.mic() != null) {
                if (!NodeKind.STAND_MIC.canFeed(dst.kind())) {
                    if (report && isNew) {
                        tell("message.venuesound.cable_wrong_way");
                    }
                    continue;
                }
                if (dst instanceof MixerBlockEntity mixer && !mixer.assignInput(a.src(), a.dstPort())) {
                    if (report && isNew) {
                        tell("message.venuesound.cable_port_busy", PortLayout.byIndex(dst.deviceKey(), PortLayout.Dir.IN, a.dstPort()).label());
                    }
                    continue;
                }
                mics.add(new SoundRouter.WiredMic(a.mic(), new DimPos(level.dimension(), a.dst()), a.dstPort(), a.phantom(), a.gain()));
                now.add(a);
                if (report && isNew) {
                    tell(a.phantom() ? "message.venuesound.wired_mic_connected" : "message.venuesound.wired_mic_no_phantom");
                }
                continue;
            }
            if (!(level.getBlockEntity(a.src()) instanceof AudioNodeBlockEntity src)) {
                continue;
            }
            if (src.hasLink(a.dst(), a.dstPort())) {
                if (applied.contains(a)) {
                    now.add(a);
                    continue;
                }
                src.removePhysicalLink(a.dst(), a.srcPort(), a.dstPort());
            }
            if (!src.kind().canFeed(dst.kind())) {
                if (report) {
                    tell("message.venuesound.cable_wrong_way");
                }
                continue;
            }
            String refused = a.type().refuseTarget(dst.kind());
            if (refused != null) {
                if (report) {
                    tell(refused);
                }
                continue;
            }
            if (dst instanceof MixerBlockEntity mixer && !mixer.assignInput(a.src(), a.dstPort())) {
                if (report) {
                    tell("message.venuesound.cable_port_busy", "IN " + (a.dstPort() + 1));
                }
                continue;
            }
            if (src.addPhysicalLink(a.dst(), a.srcPort(), a.dstPort(), a.type(), a.gain())) {
                now.add(a);
                if (report) {
                    tell(a.gain() < 0.1F ? "message.venuesound.cable_level_low" : a.gain() > 1.5F ? "message.venuesound.cable_level_hot" : "message.venuesound.cable_signal");
                }
            } else if (report) {
                tell("message.venuesound.cable_outputs_full");
            }
        }
        applied = now;
        SoundRouter.get().setWiredMics(level.dimension(), mics);
    }

    private static boolean portIsBoth(AudioNodeBlockEntity node, int port) {
        PortLayout.Port p = PortLayout.byIndex(node.deviceKey(), PortLayout.Dir.IN, port);
        return p != null && p.acceptsIn() && p.givesOut();
    }

    private void tell(String key, Object... args) {
        Player p = actor == null ? null : level.getPlayerByUUID(actor);
        if (p != null) {
            p.displayClientMessage(Component.translatable(key, args), true);
        }
    }

    // ------------------------------------------------------------------ sync

    private void updateWatchers() {
        List<ServerPlayer> players = level.players();
        for (Cable c : cables.values()) {
            Set<UUID> w = watchers.computeIfAbsent(c.id, k -> new HashSet<>());
            boolean everywhere = c.ends[0].state == Cable.State.MIC || c.ends[1].state == Cable.State.MIC;
            Vec3 mid = c.nodes[c.nodes.length / 2];
            Set<UUID> seen = new HashSet<>();
            for (ServerPlayer p : players) {
                boolean in = everywhere || p.distanceToSqr(c.nodes[0]) < VIEW * VIEW || p.distanceToSqr(mid) < VIEW * VIEW
                        || p.distanceToSqr(c.nodes[c.last()]) < VIEW * VIEW;
                if (in) {
                    seen.add(p.getUUID());
                    if (w.add(p.getUUID())) {
                        CablePackets.sendCable(p, c);
                    }
                } else if (w.remove(p.getUUID())) {
                    CablePackets.sendRemove(p, c.id);
                }
            }
            w.retainAll(seen);
        }
        watchers.keySet().retainAll(cables.keySet());
    }

    /** A player left (or changed dimension): drop what they held. */
    public void forget(ServerPlayer player) {
        for (Cable c : cables.values()) {
            if (player.getUUID().equals(c.holder)) {
                c.holder = null;
                changed(c);
            }
        }
        for (Set<UUID> w : watchers.values()) {
            w.remove(player.getUUID());
        }
    }

    /** Tells clients everything again (after a player joins). */
    public void resend(ServerPlayer player) {
        for (Set<UUID> w : watchers.values()) {
            w.remove(player.getUUID());
        }
    }

    // ------------------------------------------------------------------ bundles (multicore snake round several cables)

    /** Tail lengths the multicore snake offers at each breakout, in blocks. */
    private static final double[] TAILS = {1, 2, 3, 4, 6, 8};

    /** The trunk a cable is bundled into, or null. */
    @Nullable
    public Cable bundleOf(Cable c) {
        if (c.trunk()) {
            return c;
        }
        for (Cable t : cables.values()) {
            if (t.trunk()) {
                for (int m : t.members) {
                    if (m == c.id) {
                        return t;
                    }
                }
            }
        }
        return null;
    }

    /**
     * The multicore snake used on a cable: sneak-click unbundles the bundle it is in; a click
     * sleeves it into the bundle this snake is building (a new one if none). Only for cables
     * (not adapters, not snakes); false if the click is not about bundling.
     */
    private boolean bundleClick(ServerPlayer player, ItemStack stack, CableType tool, Cable c, boolean sneak) {
        if (!tool.snake() || c.type.snake() && !c.trunk()) {
            return false;
        }
        Cable b = bundleOf(c);
        if (sneak) {
            if (b == null) {
                return false;
            }
            unbundle(b, player);
            return true;
        }
        if (c.trunk()) {
            return false; // drag the trunk
        }
        if (b != null) {
            say(player, "message.venuesound.bundle_already", b.members.length);
            return true;
        }
        if (c.type.adapter()) {
            warn(player, "message.venuesound.bundle_no_adapter");
            return true;
        }
        Cable building = StackData.read(stack).contains("Bundle") ? cables.get(StackData.read(stack).getInt("Bundle")) : null;
        if (building != null && building.trunk() && cables.containsKey(building.members[0]) && cables.get(building.members[0]).type == c.type
                && near(player, building.nodes[building.nodes.length / 2])) {
            int[] more = java.util.Arrays.copyOf(building.members, building.members.length + 1);
            more[more.length - 1] = c.id;
            Cable t = bundle(building.id, more, building.tail0, building.tail1);
            if (t == null) {
                warn(player, "message.venuesound.bundle_tails_long");
            } else {
                say(player, "message.venuesound.bundle_added", more.length);
                click(c.nodes[c.nodes.length / 2], 1.2F);
            }
            return true;
        }
        if (building != null && building.trunk() && cables.containsKey(building.members[0]) && cables.get(building.members[0]).type != c.type) {
            warn(player, "message.venuesound.bundle_same_type");
            return true;
        }
        double tail = Math.min(2, c.restLength() / 4);
        Cable t = bundle(nextId++, new int[]{c.id}, tail, tail);
        if (t == null) {
            warn(player, "message.venuesound.bundle_tails_long");
            return true;
        }
        StackData.edit(stack, tag -> tag.putInt("Bundle", t.id));
        say(player, "message.venuesound.bundle_started");
        click(c.nodes[c.nodes.length / 2], 1.2F);
        return true;
    }

    /**
     * Makes (or remakes) the trunk {@code id} round {@code members}, every member keeping
     * {@code tail0} / {@code tail1} blocks free at its ends. Null (nothing changed) if the tails leave no core.
     */
    @Nullable
    public Cable bundle(int id, int[] members, double tail0, double tail1) {
        Cable first = cables.get(members[0]);
        if (first == null) {
            return null;
        }
        int a = Cable.breakout(first, 0, tail0), b = Cable.breakout(first, 1, tail1);
        if (b - a < 2) {
            return null;
        }
        Cable old = cables.get(id);
        Vec3[] path = new Vec3[b - a + 1];
        for (int k = 0; k < path.length; k++) {
            Vec3 sum = Vec3.ZERO;
            for (int m : members) {
                Cable mc = cables.get(m);
                sum = sum.add(mc.nodes[Math.min(mc.last(), a + k)]);
            }
            path[k] = sum.scale(1.0 / members.length);
        }
        Cable t = new Cable(id, CableType.SNAKE, path, first.segment);
        t.members = members;
        t.tail0 = tail0;
        t.tail1 = tail1;
        if (old != null && old.trunk()) {
            for (int m : old.members) {
                Cable mc = cables.get(m);
                if (mc != null) {
                    java.util.Arrays.fill(mc.pins, null);
                }
            }
        }
        cables.put(id, t);
        changed(t);
        couple();
        return t;
    }

    /** Takes the snake off: the cables inside lie loose again, each still plugged in as it was. */
    public void unbundle(Cable trunk, @Nullable ServerPlayer player) {
        if (!trunk.trunk()) {
            return;
        }
        for (int m : trunk.members) {
            Cable mc = cables.get(m);
            if (mc != null) {
                java.util.Arrays.fill(mc.pins, null);
                changed(mc);
            }
        }
        cables.remove(trunk.id);
        topology = true;
        setDirty();
        Set<UUID> w = watchers.remove(trunk.id);
        if (w != null) {
            for (UUID u : w) {
                if (level.getPlayerByUUID(u) instanceof ServerPlayer sp) {
                    CablePackets.sendRemove(sp, trunk.id);
                }
            }
        }
        if (player != null) {
            click(trunk.nodes[trunk.nodes.length / 2], 0.8F);
            say(player, "message.venuesound.bundle_removed", trunk.members.length);
        }
    }

    /** The multicore snake used in the air: sets the tail length at one breakout (sneak: the other) of the bundle it builds. */
    public void cycleTail(ServerPlayer player, ItemStack stack, boolean otherEnd) {
        Cable t = StackData.read(stack).contains("Bundle") ? cables.get(StackData.read(stack).getInt("Bundle")) : null;
        if (t == null || !t.trunk()) {
            say(player, "message.venuesound.bundle_none");
            return;
        }
        double cur = otherEnd ? t.tail1 : t.tail0;
        double next = TAILS[0];
        for (double v : TAILS) {
            if (v > cur + 1e-6) {
                next = v;
                break;
            }
        }
        Cable n = bundle(t.id, t.members, otherEnd ? t.tail0 : next, otherEnd ? next : t.tail1);
        if (n == null) {
            n = bundle(t.id, t.members, otherEnd ? t.tail0 : TAILS[0], otherEnd ? TAILS[0] : t.tail1);
        }
        if (n != null) {
            say(player, "message.venuesound.bundle_tails", fmt(n.tail0), fmt(n.tail1));
        }
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((int) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    /** Each member's core follows the trunk; a bundle whose cables are gone falls apart. */
    private void couple() {
        List<Cable> trunks = new ArrayList<>();
        for (Cable c : cables.values()) {
            if (c.trunk()) {
                trunks.add(c);
            }
        }
        for (Cable t : trunks) {
            int[] alive = java.util.Arrays.stream(t.members).filter(cables::containsKey).toArray();
            if (alive.length == 0) {
                unbundle(t, null);
                continue;
            }
            t.members = alive;
            boolean awake = t.still < 40 || t.holder != null;
            for (int m : alive) {
                Cable mc = cables.get(m);
                awake |= mc.still < 40 || mc.holder != null;
                int a = Cable.breakout(mc, 0, t.tail0);
                for (int k = 1; k < t.last(); k++) {
                    if (a + k < mc.last()) {
                        mc.pins[a + k] = t.nodes[k];
                    }
                }
            }
            if (awake) {
                t.still = Math.min(t.still, 39);
                for (int m : alive) {
                    Cable mc = cables.get(m);
                    mc.still = Math.min(mc.still, 39);
                    moved.add(m);
                }
            }
        }
    }

    /** Where a trunk's end sits: in the middle of its members' breakout points. */
    @Nullable
    private Vec3 breakoutTarget(Cable t, int end) {
        Vec3 sum = Vec3.ZERO;
        int n = 0;
        for (int m : t.members) {
            Cable mc = cables.get(m);
            if (mc != null) {
                sum = sum.add(mc.nodes[Cable.breakout(mc, end, end == 0 ? t.tail0 : t.tail1)]);
                n++;
            }
        }
        return n == 0 ? null : sum.scale(1.0 / n);
    }

    // ------------------------------------------------------------------ self-test hooks

    /** Bundles cables straight away with given tails (self-test). */
    @Nullable
    public Cable testBundle(int[] members, double tail0, double tail1) {
        return bundle(nextId++, members, tail0, tail1);
    }

    /** Runs the cable physics for a number of ticks (self-test). */
    public void testTicks(int n) {
        for (int i = 0; i < n; i++) {
            tick();
        }
    }

    /**
     * Tangle test: walks a player holding the free end in circles around the plug, then away.
     * Returns {held back while looped (must be false), popped or walkable after a full pull, straightened}.
     */
    public boolean[] testTangle(ServerPlayer player, Cable c) {
        c.holder = player.getUUID();
        c.heldNode = 0;
        Vec3 plug = c.nodes[c.last()];
        // circles: the rope lies in loops and knots round the plug, its whole length used up
        double r = 0.6;
        for (int i = 0; i <= c.last(); i++) {
            double a = i * c.segment / r;
            c.nodes[i] = plug.add(Math.cos(a) * r, 0.05, Math.sin(a) * r);
        }
        // let go and let it settle: bending stiffness should open the loops, nothing left crossing
        c.holder = null;
        for (int t = 0; t < 200; t++) {
            c.step(level, null, null);
        }
        int crossings = 0;
        for (int i = 0; i <= c.last(); i++) {
            for (int j = i + 4; j <= c.last(); j++) {
                if (c.nodes[i].distanceTo(c.nodes[j]) < c.segment * 0.5) {
                    crossings++;
                }
            }
        }
        VenueSound.LOGGER.info("selftest: cable settled after circles, crossings={}", crossings);
        c.holder = player.getUUID();
        for (int i = 0; i <= c.last(); i++) {
            double a = i * c.segment / r;
            c.nodes[i] = plug.add(Math.cos(a) * r, 0.05, Math.sin(a) * r);
        }
        boolean heldWhileLooped = false;
        for (int t = 0; t < 10; t++) {
            c.strain = 0;
            tension(c);
            heldWhileLooped |= c.strain > 0;
        }
        // walk off: the held end goes past full length
        Vec3 dir = new Vec3(1, 0, 0);
        int steps = 0;
        while (c.ends[1].state == Cable.State.SOCKET && steps++ < 200) {
            for (int i = 0; i <= c.last(); i++) {
                c.nodes[i] = plug.add(dir.scale((c.last() - i) * c.segment * (1.0 + 0.012 * Math.min(steps, 40))));
            }
            tension(c);
        }
        boolean freed = c.ends[1].state != Cable.State.SOCKET;
        c.holder = null;
        c.relay(1, dir, new CableSolids(level));
        boolean straight = c.nodes[0].distanceTo(c.nodes[c.last()]) > c.restLength() * 0.95;
        return new boolean[]{heldWhileLooped, freed, straight};
    }

    /** Coils a cable up again (development self-test). */
    public void testRemove(ServerPlayer player, Cable c) {
        pickUp(player, c);
    }

    /** Plugs an end straight into a device socket (development self-test). */
    public boolean testPlug(ServerPlayer player, Cable c, int end, BlockPos device, PortLayout.Dir dir, int index) {
        if (!(level.getBlockEntity(device) instanceof AudioNodeBlockEntity node)) {
            return false;
        }
        if (player.getUUID().equals(c.holder)) {
            c.holder = null;
        }
        if (c.ends[end].state != Cable.State.FREE) {
            free(c, end);
        }
        return plug(player, c, end, device, node, PortLayout.byIndex(node.deviceKey(), dir, index));
    }

    /** Joins two ends directly (self-test). */
    public boolean testJoin(Cable a, int ea, Cable b, int eb) {
        if (!a.type.mates(ea, b.type, eb)) {
            return false;
        }
        a.holder = null;
        b.holder = null;
        join(a, ea, b, eb);
        changed(a);
        changed(b);
        return true;
    }

    /** Plugs an end into the player's wired mic (self-test). */
    public void testMic(ServerPlayer player, Cable c, int end) {
        free(c, end);
        plugIntoMic(player, c, end);
    }

    public void relinkNow() {
        relink(false);
    }

    public boolean holds(UUID player) {
        return heldBy(player) != null;
    }
}
