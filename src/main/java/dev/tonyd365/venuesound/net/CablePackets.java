package dev.tonyd365.venuesound.net;

import dev.tonyd365.venuesound.VenueSound;
import dev.tonyd365.venuesound.block.CableType;
import dev.tonyd365.venuesound.cable.Cable;
import dev.tonyd365.venuesound.cable.CableManager;
import dev.tonyd365.venuesound.compat.Net;
import dev.tonyd365.venuesound.item.AudioCableItem;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Physical cables: the client's clicks on them, and their state sent to the players who see them. */
public final class CablePackets {

    /** C2S: grab node N of cable ID (sneak: coil up the whole cable). */
    public static final ResourceLocation GRAB = VenueSound.id("cable_grab");
    /** C2S: put down what you drag: 0 air, 1 block face, 2 another cable's head. */
    public static final ResourceLocation PLACE = VenueSound.id("cable_place");
    /** C2S: the cable item in the main hand used on a cable's head. */
    public static final ResourceLocation ATTACH = VenueSound.id("cable_attach");
    /** C2S: a Line Label from the main hand clipped onto node N of cable ID, with its text. */
    public static final ResourceLocation LABEL = VenueSound.id("cable_label");
    /** C2S: take label I off cable ID. */
    public static final ResourceLocation UNLABEL = VenueSound.id("cable_unlabel");
    /** C2S: adventure mode, cable item used on a block face: lay a new cable (vanilla blocks item use there). */
    public static final ResourceLocation CREATE = VenueSound.id("cable_create");
    /** S2C: one cable's whole state. */
    public static final ResourceLocation STATE = VenueSound.id("cable_state");
    /** S2C: a cable is gone (or out of sight). */
    public static final ResourceLocation REMOVE = VenueSound.id("cable_remove");

    private CablePackets() {
    }

    public static void registerCommon() {
        Net.toServer(GRAB);
        Net.toServer(PLACE);
        Net.toServer(ATTACH);
        Net.toServer(LABEL);
        Net.toServer(CREATE);
        Net.toServer(UNLABEL);
        Net.toClient(STATE);
        Net.toClient(REMOVE);
    }

    public static void registerServer() {
        Net.receive(GRAB, (server, player, buf) -> {
            int id = buf.readVarInt(), node = buf.readVarInt();
            boolean sneak = buf.readBoolean();
            server.execute(() -> {
                if (!dev.tonyd365.venuesound.cable.AdventureCables.denied(player)) {
                    manager(player).grab(player, id, node, sneak);
                }
            });
        });
        Net.receive(PLACE, (server, player, buf) -> {
            int kind = buf.readByte();
            if (kind == 2) {
                int id = buf.readVarInt(), end = buf.readByte();
                server.execute(() -> {
                if (!dev.tonyd365.venuesound.cable.AdventureCables.denied(player)) {
                    manager(player).placeOnHead(player, id, end);
                }
            });
            } else if (kind == 1) {
                var pos = buf.readBlockPos();
                Direction face = buf.readEnum(Direction.class);
                Vec3 hit = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
                server.execute(() -> {
                if (!dev.tonyd365.venuesound.cable.AdventureCables.denied(player)) {
                    manager(player).placeOnBlock(player, pos, face, hit);
                }
            });
            } else {
                server.execute(() -> {
                if (!dev.tonyd365.venuesound.cable.AdventureCables.denied(player)) {
                    manager(player).placeOnBlock(player, null, Direction.UP, player.position());
                }
            });
            }
        });
        Net.receive(LABEL, (server, player, buf) -> {
            int id = buf.readVarInt(), node = buf.readVarInt();
            String text = buf.readUtf(64);
            int color = buf.readInt();
            server.execute(() -> {
                if (!dev.tonyd365.venuesound.cable.AdventureCables.denied(player)) {
                    manager(player).addLabel(player, id, node, text, color);
                }
            });
        });
        Net.receive(UNLABEL, (server, player, buf) -> {
            int id = buf.readVarInt(), index = buf.readVarInt();
            server.execute(() -> {
                if (!dev.tonyd365.venuesound.cable.AdventureCables.denied(player)) {
                    manager(player).removeLabel(player, id, index);
                }
            });
        });
        Net.receive(CREATE, (server, player, buf) -> {
            var pos = buf.readBlockPos();
            Direction face = buf.readEnum(Direction.class);
            Vec3 hit = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            server.execute(() -> {
                ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
                if (!dev.tonyd365.venuesound.cable.AdventureCables.adventure(player) || dev.tonyd365.venuesound.cable.AdventureCables.denied(player)
                        || !(stack.getItem() instanceof AudioCableItem item) || player.position().distanceTo(hit) > 8) {
                    return;
                }
                manager(player).create(player, stack, item.cableType(), pos, face, hit);
            });
        });
        Net.receive(ATTACH, (server, player, buf) -> {
            int id = buf.readVarInt(), end = buf.readByte();
            server.execute(() -> {
                if (dev.tonyd365.venuesound.cable.AdventureCables.denied(player)) {
                    return;
                }
                ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
                if (stack.getItem() instanceof AudioCableItem item) {
                    manager(player).attach(player, stack, item.cableType(), id, end);
                }
            });
        });
    }

    private static CableManager manager(ServerPlayer player) {
        return CableManager.get((ServerLevel) player.level());
    }

    public static void sendCable(ServerPlayer player, Cable c) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(c.id);
        buf.writeUtf(c.type.id);
        buf.writeBoolean(c.trunk());
        for (Cable.End e : c.ends) {
            buf.writeByte(e.state.ordinal());
            buf.writeFloat((float) e.normal.x);
            buf.writeFloat((float) e.normal.y);
            buf.writeFloat((float) e.normal.z);
            buf.writeBoolean(e.player != null);
            if (e.player != null) {
                buf.writeUUID(e.player);
            }
        }
        buf.writeBoolean(c.holder != null);
        if (c.holder != null) {
            buf.writeUUID(c.holder);
            buf.writeVarInt(c.heldNode);
        }
        buf.writeVarInt(c.nodes.length);
        Vec3 o = c.nodes[0];
        buf.writeDouble(o.x);
        buf.writeDouble(o.y);
        buf.writeDouble(o.z);
        for (Vec3 n : c.nodes) {
            buf.writeFloat((float) (n.x - o.x));
            buf.writeFloat((float) (n.y - o.y));
            buf.writeFloat((float) (n.z - o.z));
        }
        buf.writeVarInt(c.labels.size());
        for (Cable.Label l : c.labels) {
            buf.writeVarInt(l.node());
            buf.writeUtf(l.text(), 64);
            buf.writeInt(l.color());
        }
        Net.send(player, STATE, buf);
    }

    public static void sendRemove(ServerPlayer player, int id) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(id);
        Net.send(player, REMOVE, buf);
    }

    /** Unused on the server: the type of a cable id string. */
    public static CableType type(String id) {
        return CableType.byId(id);
    }
}
