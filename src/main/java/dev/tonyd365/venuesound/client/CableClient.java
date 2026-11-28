package dev.tonyd365.venuesound.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tonyd365.venuesound.block.CableType;
import dev.tonyd365.venuesound.block.PortLayout;
import dev.tonyd365.venuesound.cable.Cable;
import dev.tonyd365.venuesound.cable.CableMath;
import dev.tonyd365.venuesound.compat.ClientNet;
import dev.tonyd365.venuesound.item.AudioCableItem;
import dev.tonyd365.venuesound.net.CablePackets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The client side of physical cables: keeps the state the server sends, eases the nodes toward
 * it so cables move smoothly, turns right-clicks on cables into grab / place packets, and draws
 * the cables with real connector heads (and a carried wired mic).
 */
public final class CableClient {

    /** One cable as the client knows it. */
    static final class View {
        CableType type;
        /** The trunk of a bundle: no heads of its own, its members fan out at the ends. */
        boolean trunk;
        final Cable.State[] state = {Cable.State.FREE, Cable.State.FREE};
        final Vec3[] normal = {new Vec3(0, 1, 0), new Vec3(0, 1, 0)};
        final UUID[] micPlayer = new UUID[2];
        UUID holder;
        int heldNode;
        Vec3[] target;
        Vec3[] shown;
        Vec3[] before;
        java.util.List<Cable.Label> labels = java.util.List.of();

        int last() {
            return target.length - 1;
        }
    }

    private static final Map<Integer, View> CABLES = new HashMap<>();
    private static ClientLevel lastLevel;

    private CableClient() {
    }

    public static void register() {
        ClientNet.receive(CablePackets.STATE, (client, buf) -> {
            int id = buf.readVarInt();
            CableType type = CableType.byId(buf.readUtf());
            boolean trunk = buf.readBoolean();
            Cable.State[] st = new Cable.State[2];
            Vec3[] nm = new Vec3[2];
            UUID[] mic = new UUID[2];
            for (int e = 0; e < 2; e++) {
                st[e] = Cable.State.values()[buf.readByte()];
                nm[e] = new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat());
                mic[e] = buf.readBoolean() ? buf.readUUID() : null;
            }
            UUID holder = buf.readBoolean() ? buf.readUUID() : null;
            int held = holder != null ? buf.readVarInt() : 0;
            int n = buf.readVarInt();
            Vec3 o = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            Vec3[] nodes = new Vec3[n];
            for (int i = 0; i < n; i++) {
                nodes[i] = o.add(buf.readFloat(), buf.readFloat(), buf.readFloat());
            }
            int nl = buf.readVarInt();
            java.util.List<Cable.Label> labels = new java.util.ArrayList<>(nl);
            for (int i = 0; i < nl; i++) {
                labels.add(new Cable.Label(buf.readVarInt(), buf.readUtf(64)));
            }
            client.execute(() -> {
                View v = CABLES.get(id);
                if (v == null || v.target.length != n) {
                    v = new View();
                    v.shown = nodes.clone();
                    v.before = nodes.clone();
                    CABLES.put(id, v);
                }
                v.type = type;
                v.trunk = trunk;
                for (int e = 0; e < 2; e++) {
                    v.state[e] = st[e];
                    v.normal[e] = nm[e];
                    v.micPlayer[e] = mic[e];
                }
                v.holder = holder;
                v.heldNode = held;
                v.target = nodes;
                v.labels = labels;
            });
        });
        ClientNet.receive(CablePackets.REMOVE, (client, buf) -> {
            int id = buf.readVarInt();
            client.execute(() -> CABLES.remove(id));
        });
        ClientTickEvents.END_CLIENT_TICK.register(CableClient::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(CableClient::render);
    }

    private static void tick(Minecraft mc) {
        if (mc.level != lastLevel) {
            CABLES.clear();
            lastLevel = mc.level;
        }
        for (View v : CABLES.values()) {
            for (int i = 0; i < v.target.length; i++) {
                v.before[i] = v.shown[i];
                Vec3 d = v.target[i].subtract(v.shown[i]);
                v.shown[i] = d.lengthSqr() > 16 ? v.target[i] : v.shown[i].add(d.scale(0.55));
            }
        }
    }

    // ------------------------------------------------------------------ input

    private record Hit(int id, int node, double distance) {
    }

    /** The cable point under the crosshair, nearer than the block looked at; null if none. */
    @Nullable
    private static Hit pick(Minecraft mc, int skipId, int skipNode) {
        Player p = mc.player;
        Vec3 eye = p.getEyePosition(1F);
        Vec3 look = p.getViewVector(1F);
        double max = 5.0;
        if (mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS) {
            max = Math.min(max, mc.hitResult.getLocation().distanceTo(eye) + 0.1);
        }
        Hit best = null;
        for (Map.Entry<Integer, View> en : CABLES.entrySet()) {
            View v = en.getValue();
            Vec3[] pts = positions(v, 1F, mc);
            for (int i = 0; i < pts.length; i++) {
                boolean end = i == 0 || i == v.last();
                int samples = i < v.last() ? Math.max(1, (int) Math.ceil(pts[i].distanceTo(pts[i + 1]) / 0.2)) : 1;
                for (int s = 0; s < samples; s++) {
                    Vec3 q = i < v.last() ? pts[i].lerp(pts[i + 1], s / (double) samples) : pts[i];
                    double t = q.subtract(eye).dot(look);
                    if (t <= 0 || t > max) {
                        continue;
                    }
                    double d = eye.add(look.scale(t)).distanceTo(q);
                    int node = s * 2 < samples || i == v.last() ? i : i + 1;
                    if (pts[0].distanceTo(q) < 0.3) {
                        node = 0;
                    } else if (pts[v.last()].distanceTo(q) < 0.3) {
                        node = v.last();
                    }
                    boolean head = node == 0 || node == v.last();
                    if (d < (head || end ? 0.2 : 0.13) && !(en.getKey() == skipId && node == skipNode)
                            && (best == null || t < best.distance())) {
                        best = new Hit(en.getKey(), node, t);
                    }
                }
            }
        }
        return best;
    }

    private static int armedCable = -1, armedLabel = -1;
    private static long armedAt;

    /** Where a label sits: on the cable at its node. */
    private static Vec3 labelPos(View v, Vec3[] p, Cable.Label l) {
        return p[Math.max(0, Math.min(v.last(), l.node()))];
    }

    /** {cable id, label index} of the label under the crosshair, or null. */
    @Nullable
    private static int[] pickLabel(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition(1F);
        Vec3 look = mc.player.getViewVector(1F);
        int[] best = null;
        double bestT = 5.0;
        for (Map.Entry<Integer, View> en : CABLES.entrySet()) {
            View v = en.getValue();
            if (v.labels.isEmpty()) {
                continue;
            }
            Vec3[] p = positions(v, 1F, mc);
            for (int i = 0; i < v.labels.size(); i++) {
                Vec3 q = labelPos(v, p, v.labels.get(i)).add(0, 0.12, 0);
                double t = q.subtract(eye).dot(look);
                if (t > 0 && t < bestT && eye.add(look.scale(t)).distanceTo(q) < 0.22) {
                    bestT = t;
                    best = new int[] {en.getKey(), i};
                }
            }
        }
        return best;
    }

    /** Text entry for a new Line Label. */
    private static final class LabelScreen extends net.minecraft.client.gui.screens.Screen {
        private final int id, node;
        private net.minecraft.client.gui.components.EditBox box;

        LabelScreen(int id, int node) {
            super(Component.translatable("screen.venuesound.line_label"));
            this.id = id;
            this.node = node;
        }

        @Override
        protected void init() {
            box = new net.minecraft.client.gui.components.EditBox(font, width / 2 - 100, height / 2 - 10, 200, 20, getTitle());
            box.setMaxLength(32);
            box.setHint(getTitle());
            ItemStack held = Minecraft.getInstance().player.getMainHandItem();
            //? if >=1.21 {
            /*if (held.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            *///?} else
            if (held.hasCustomHoverName()) {
                box.setValue(held.getHoverName().getString());
            }
            addRenderableWidget(box);
            setInitialFocus(box);
            addRenderableWidget(net.minecraft.client.gui.components.Button.builder(net.minecraft.network.chat.CommonComponents.GUI_DONE, b -> done())
                    .bounds(width / 2 - 50, height / 2 + 16, 100, 20).build());
        }

        private void done() {
            String t = box.getValue().strip();
            if (!t.isEmpty()) {
                FriendlyByteBuf buf = PacketByteBufs.create();
                buf.writeVarInt(id);
                buf.writeVarInt(node);
                buf.writeUtf(t, 64);
                ClientNet.send(CablePackets.LABEL, buf);
            }
            onClose();
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            if (key == 257 || key == 335) { // Enter
                done();
                return true;
            }
            return super.keyPressed(key, scan, mods);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    @Nullable
    private static Map.Entry<Integer, View> mine(Minecraft mc) {
        for (Map.Entry<Integer, View> en : CABLES.entrySet()) {
            if (mc.player.getUUID().equals(en.getValue().holder)) {
                return en;
            }
        }
        return null;
    }

    /**
     * A right-click (from {@code MinecraftUseMixin}, before Minecraft handles it): true if it was
     * about a cable and was sent to the server.
     */
    public static boolean onUse(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) {
            return false;
        }
        Map.Entry<Integer, View> held = mine(mc);
        if (held != null) {
            View hv = held.getValue();
            Hit h = pick(mc, held.getKey(), hv.heldNode);
            FriendlyByteBuf buf = PacketByteBufs.create();
            if (h != null && (h.node() == 0 || h.node() == CABLES.get(h.id()).last())) {
                buf.writeByte(2);
                buf.writeVarInt(h.id());
                buf.writeByte(h.node() == 0 ? 0 : 1);
            } else if (mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
                buf.writeByte(1);
                buf.writeBlockPos(bh.getBlockPos());
                buf.writeEnum(bh.getDirection());
                buf.writeDouble(bh.getLocation().x);
                buf.writeDouble(bh.getLocation().y);
                buf.writeDouble(bh.getLocation().z);
            } else {
                buf.writeByte(0);
            }
            ClientNet.send(CablePackets.PLACE, buf);
            mc.player.swing(InteractionHand.MAIN_HAND);
            return true;
        }
        if (mc.player.isShiftKeyDown()) {
            int[] lb = pickLabel(mc);
            if (lb != null) {
                // sneak + right-click twice (within 2 s) takes a label off
                long now = mc.level.getGameTime();
                if (lb[0] == armedCable && lb[1] == armedLabel && now - armedAt < 40) {
                    FriendlyByteBuf buf = PacketByteBufs.create();
                    buf.writeVarInt(lb[0]);
                    buf.writeVarInt(lb[1]);
                    ClientNet.send(CablePackets.UNLABEL, buf);
                    armedCable = -1;
                } else {
                    armedCable = lb[0];
                    armedLabel = lb[1];
                    armedAt = now;
                    mc.player.displayClientMessage(Component.translatable("message.venuesound.label_again"), true);
                }
                mc.player.swing(InteractionHand.MAIN_HAND);
                return true;
            }
        }
        Hit h = pick(mc, -1, -1);
        if (h == null) {
            return false;
        }
        if (!mc.player.isShiftKeyDown() && mc.player.getMainHandItem().getItem() instanceof dev.tonyd365.venuesound.item.LineLabelItem) {
            mc.setScreen(new LabelScreen(h.id(), h.node()));
            mc.player.swing(InteractionHand.MAIN_HAND);
            return true;
        }
        View v = CABLES.get(h.id());
        boolean head = h.node() == 0 || h.node() == v.last();
        FriendlyByteBuf buf = PacketByteBufs.create();
        if (head && !v.trunk && !mc.player.isShiftKeyDown() && mc.player.getMainHandItem().getItem() instanceof AudioCableItem
                && v.state[h.node() == 0 ? 0 : 1] != Cable.State.JOINED) {
            buf.writeVarInt(h.id());
            buf.writeByte(h.node() == 0 ? 0 : 1);
            ClientNet.send(CablePackets.ATTACH, buf);
        } else {
            buf.writeVarInt(h.id());
            buf.writeVarInt(h.node());
            buf.writeBoolean(mc.player.isShiftKeyDown());
            ClientNet.send(CablePackets.GRAB, buf);
        }
        mc.player.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    // ------------------------------------------------------------------ positions

    private static Vec3[] positions(View v, float pt, Minecraft mc) {
        Vec3[] p = new Vec3[v.shown.length];
        for (int i = 0; i < p.length; i++) {
            p[i] = v.before[i].lerp(v.shown[i], pt);
        }
        if (v.holder != null && mc.level != null) {
            Player h = mc.level.getPlayerByUUID(v.holder);
            if (h != null && v.heldNode < p.length) {
                Vec3 hand = CableMath.hold(h.getEyePosition(pt), h.getViewYRot(pt), h.getViewXRot(pt));
                Vec3 delta = hand.subtract(p[v.heldNode]);
                p[v.heldNode] = hand;
                // carry the nearby nodes along so the client doesn't show a kink while the server catches up
                for (int k = 1; k < 4; k++) {
                    double w = (4 - k) / 4.0 * 0.5;
                    if (v.heldNode - k >= 0) {
                        p[v.heldNode - k] = p[v.heldNode - k].add(delta.scale(w));
                    }
                    if (v.heldNode + k < p.length) {
                        p[v.heldNode + k] = p[v.heldNode + k].add(delta.scale(w));
                    }
                }
            }
        }
        for (int e = 0; e < 2; e++) {
            if (v.state[e] == Cable.State.MIC && v.micPlayer[e] != null && mc.level != null) {
                Player h = mc.level.getPlayerByUUID(v.micPlayer[e]);
                if (h != null) {
                    p[e == 0 ? 0 : p.length - 1] = CableMath.mic(h.getPosition(pt), Mth.lerp(pt, h.yBodyRotO, h.yBodyRot), h.isCrouching());
                }
            }
        }
        return p;
    }

    // ------------------------------------------------------------------ rendering

    private static void render(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || CABLES.isEmpty()) {
            return;
        }
        //? if >=1.21 {
        /*float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
        *///?} else
        float pt = ctx.tickDelta();
        MultiBufferSource buffers = ctx.consumers();
        if (buffers == null) {
            return;
        }
        PoseStack pose = ctx.matrixStack();
        Vec3 cam = ctx.camera().getPosition();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = pose.last().pose();
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        java.util.List<Object[]> tags = new java.util.ArrayList<>();
        for (View v : CABLES.values()) {
            if (cam.distanceToSqr(v.shown[0]) > 256 * 256 && cam.distanceToSqr(v.shown[v.last()]) > 256 * 256) {
                continue;
            }
            Vec3[] p = positions(v, pt, mc);
            if (!v.type.adapter()) {
                wire(vc, m, p, v.type);
            }
            for (int e = 0; e < 2 && !v.trunk; e++) {
                int i = e == 0 ? 0 : v.last();
                int j = e == 0 ? 1 : v.last() - 1;
                Vec3 out = p[i].subtract(p[j]);
                Vec3 f = switch (v.state[e]) {
                    case SOCKET, ANCHORED -> v.normal[e].scale(-1);
                    default -> out.lengthSqr() < 1e-8 ? new Vec3(0, -1, 0) : out.normalize();
                };
                if (v.state[e] == Cable.State.MIC) {
                    Player h = v.micPlayer[e] == null ? null : mc.level.getPlayerByUUID(v.micPlayer[e]);
                    boolean firstPerson = h == mc.player && mc.options.getCameraType().isFirstPerson();
                    float yaw = h != null ? Mth.lerp(pt, h.yBodyRotO, h.yBodyRot) : 0;
                    if (!firstPerson) {
                        mic(vc, m, p[i], h != null ? CableMath.micAxis(yaw) : new Vec3(0, 1, 0));
                    }
                    continue;
                }
                boolean plugged = v.state[e] == Cable.State.SOCKET || v.state[e] == Cable.State.JOINED;
                head(vc, m, p[i], f, v.type.connector(e), v.type.male(e), plugged, v.state[e], v.type.adapter() ? 0.5 : 1.0);
            }
            for (Cable.Label l : v.labels) {
                Vec3 at = labelPos(v, p, l);
                int k = Math.max(0, Math.min(v.last(), l.node()));
                Vec3 along = p[Math.min(v.last(), k + 1)].subtract(p[Math.max(0, k - 1)]);
                Vec3 ax = along.lengthSqr() < 1e-8 ? new Vec3(1, 0, 0) : along.normalize();
                // a white sleeve round the cable, and a flag standing up from it
                cylinder(vc, m, at.subtract(ax.scale(0.07)), at.add(ax.scale(0.07)), 0.055, 0.055, 0xF2EEE2, true, true);
                tags.add(new Object[] {at, l.text()});
            }
        }
        for (Object[] tg : tags) {
            Vec3 at = (Vec3) tg[0];
            String text = (String) tg[1];
            pose.pushPose();
            pose.translate(at.x, at.y + 0.18, at.z);
            pose.mulPose(ctx.camera().rotation());
            float k = 0.012F;
            pose.scale(-k, -k, k);
            net.minecraft.client.gui.Font font = mc.font;
            float w = font.width(text) / 2F;
            font.drawInBatch(text, -w, 0, 0xFF1B1B1E, false, pose.last().pose(), buffers,
                    net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0xF0F2EEE2, 0xF000F0);
            pose.popPose();
        }
        pose.popPose();
    }

    private static final Vec3 LIGHT = new Vec3(0.35, 1, 0.55).normalize();

    private static int shade(int rgb, Vec3 n) {
        double k = 0.55 + 0.45 * Math.max(0, n.dot(LIGHT));
        int r = (int) (((rgb >> 16) & 0xFF) * k), g = (int) (((rgb >> 8) & 0xFF) * k), b = (int) ((rgb & 0xFF) * k);
        return (r << 16) | (g << 8) | b;
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb) {
        CableRenderer.vertex(vc, m, a, rgb);
        CableRenderer.vertex(vc, m, b, rgb);
        CableRenderer.vertex(vc, m, c, rgb);
        CableRenderer.vertex(vc, m, d, rgb);
    }

    /** Two unit vectors perpendicular to {@code axis}. */
    private static Vec3[] frame(Vec3 axis) {
        Vec3 ref = Math.abs(axis.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 s = axis.cross(ref).normalize();
        Vec3 u = s.cross(axis).normalize();
        return new Vec3[]{s, u};
    }

    private static final int SIDES = 8;

    /** A (tapered) cylinder from {@code a} to {@code b}, with flat caps where asked. */
    private static void cylinder(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, double r0, double r1, int rgb, boolean capA, boolean capB) {
        Vec3 axis = b.subtract(a);
        if (axis.lengthSqr() < 1e-10) {
            return;
        }
        axis = axis.normalize();
        Vec3[] f = frame(axis);
        Vec3[] ring = new Vec3[SIDES];
        for (int k = 0; k < SIDES; k++) {
            double ang = Math.PI * 2 * k / SIDES;
            ring[k] = f[0].scale(Math.cos(ang)).add(f[1].scale(Math.sin(ang)));
        }
        for (int k = 0; k < SIDES; k++) {
            Vec3 n0 = ring[k], n1 = ring[(k + 1) % SIDES];
            Vec3 n = n0.add(n1).normalize();
            quad(vc, m, a.add(n0.scale(r0)), b.add(n0.scale(r1)), b.add(n1.scale(r1)), a.add(n1.scale(r0)), shade(rgb, n));
        }
        if (capA) {
            cap(vc, m, a, ring, r0, rgb, axis.scale(-1));
        }
        if (capB) {
            cap(vc, m, b, ring, r1, rgb, axis);
        }
    }

    private static void cap(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3[] ring, double r, int rgb, Vec3 n) {
        int col = shade(rgb, n);
        Vec3[] v = new Vec3[SIDES];
        for (int k = 0; k < SIDES; k++) {
            v[k] = c.add(ring[k].scale(r));
        }
        quad(vc, m, v[0], v[1], v[2], v[3], col);
        quad(vc, m, v[0], v[3], v[4], v[7], col);
        quad(vc, m, v[4], v[5], v[6], v[7], col);
    }

    /** The cable itself: a round tube through the nodes, smoothed with a Catmull-Rom spline. */
    private static void wire(VertexConsumer vc, Matrix4f m, Vec3[] p, CableType type) {
        int sub = p.length > 64 ? 2 : 3;
        Vec3 prev = p[0];
        double r = type.halfWidth;
        for (int i = 0; i + 1 < p.length; i++) {
            Vec3 p0 = p[Math.max(0, i - 1)], p1 = p[i], p2 = p[i + 1], p3 = p[Math.min(p.length - 1, i + 2)];
            for (int s = 1; s <= sub; s++) {
                double t = s / (double) sub;
                Vec3 q = catmull(p0, p1, p2, p3, t);
                if (q.distanceToSqr(prev) > 1e-6) {
                    int rgb = ((i * sub + s) % 2 == 0) ? type.rgb : lighter(type.rgb);
                    cylinder(vc, m, prev, q, r, r, rgb, false, false);
                    prev = q;
                }
            }
        }
    }

    private static int lighter(int rgb) {
        int r = Math.min(255, ((rgb >> 16) & 0xFF) + 12), g = Math.min(255, ((rgb >> 8) & 0xFF) + 12), b = Math.min(255, (rgb & 0xFF) + 12);
        return (r << 16) | (g << 8) | b;
    }

    private static Vec3 catmull(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, double t) {
        double t2 = t * t, t3 = t2 * t;
        return p1.scale(2).add(p2.subtract(p0).scale(t)).add(p0.scale(2).subtract(p1.scale(5)).add(p2.scale(4)).subtract(p3).scale(t2))
                .add(p3.subtract(p0).add(p1.scale(3)).subtract(p2.scale(3)).scale(t3)).scale(0.5);
    }

    private static final int SILVER = 0xC9CDD3, BLACK = 0x1B1B1E, DARK = 0x3A3B40, HOLE = 0x050505, GREEN = 0x3BD16F, RED = 0xD8443A,
            AMBER = 0xE0A030, BLUE = 0x2D6BD6;

    /**
     * A connector head whose front face is at {@code front}, pointing along {@code f} (into the
     * socket it plugs into); the body and boot run back along the cable. A coloured band at the
     * boot shows the state: green plugged in / joined, amber laid on a surface, red loose.
     */
    private static void head(VertexConsumer vc, Matrix4f m, Vec3 front, Vec3 f, PortLayout.Connector c, boolean male, boolean plugged,
                             Cable.State state, double scale) {
        Vec3 back = f.scale(-1);
        double s = scale;
        double barrelR, barrelL, bootR0, bootR1, bootL;
        int barrel, boot = BLACK;
        switch (c) {
            case TRS -> {
                barrelR = 0.038; barrelL = 0.10; bootR0 = 0.034; bootR1 = 0.022; bootL = 0.09; barrel = BLACK;
            }
            case SPEAKON -> {
                barrelR = 0.06; barrelL = 0.12; bootR0 = 0.05; bootR1 = 0.03; bootL = 0.10; barrel = BLACK;
            }
            case MULTIPIN -> {
                barrelR = 0.075; barrelL = 0.2; bootR0 = 0.062; bootR1 = 0.045; bootL = 0.12; barrel = SILVER;
            }
            default -> {
                barrelR = 0.055; barrelL = 0.15; bootR0 = 0.05; bootR1 = 0.03; bootL = 0.12; barrel = SILVER;
            }
        }
        barrelR *= Math.max(0.8, s);
        barrelL *= s;
        bootL *= s;
        bootR0 *= Math.max(0.8, s);
        bootR1 *= Math.max(0.8, s);
        Vec3 a = front;
        // TRS male: the jack shaft sticks out in front of the barrel (hidden inside when plugged in)
        if (c == PortLayout.Connector.TRS && male) {
            double shaft = 0.075 * s;
            Vec3 tip = a;
            a = a.add(back.scale(plugged ? 0.0 : shaft));
            if (!plugged) {
                cylinder(vc, m, tip, a, 0.0165, 0.0165, SILVER, true, false);
                cylinder(vc, m, tip.add(back.scale(shaft * 0.3)), tip.add(back.scale(shaft * 0.38)), 0.0172, 0.0172, BLACK, false, false);
                cylinder(vc, m, tip.add(back.scale(shaft * 0.6)), tip.add(back.scale(shaft * 0.68)), 0.0172, 0.0172, BLACK, false, false);
            }
            cylinder(vc, m, a, a.add(back.scale(0.015)), 0.028, 0.028, SILVER, true, false);
            a = a.add(back.scale(0.015));
        }
        Vec3 b = a.add(back.scale(barrelL));
        cylinder(vc, m, a, b, barrelR, barrelR, barrel, true, false);
        Vec3[] fr = frame(f);
        Vec3 face = a.add(f.scale(0.002));
        if (c == PortLayout.Connector.SPEAKON) {
            cylinder(vc, m, a.add(back.scale(0.005)), a.add(back.scale(0.025)), barrelR * 1.04, barrelR * 1.04, BLUE, false, false);
        }
        if (c != PortLayout.Connector.TRS || !male) {
            int pins = c == PortLayout.Connector.MULTIPIN ? 6 : c == PortLayout.Connector.SPEAKON ? 4 : c == PortLayout.Connector.TRS ? 1 : 3;
            double pr = c == PortLayout.Connector.TRS ? 0 : barrelR * 0.45;
            // the face: dark insert, with pins (male) or holes (female)
            cylinder(vc, m, face, face.add(back.scale(0.003)), barrelR * 0.85, barrelR * 0.85, male ? DARK : 0x2A2A2E, true, false);
            for (int k = 0; k < pins; k++) {
                double ang = Math.PI * 2 * k / pins + Math.PI / 2;
                Vec3 at = face.add(fr[0].scale(Math.cos(ang) * pr)).add(fr[1].scale(Math.sin(ang) * pr));
                if (male) {
                    if (!plugged) {
                        cylinder(vc, m, at, at.add(f.scale(0.035 * s)), 0.0075, 0.0075, SILVER, false, true);
                    }
                } else {
                    double hr = c == PortLayout.Connector.TRS ? 0.017 : 0.009;
                    cylinder(vc, m, at.add(f.scale(0.001)), at.add(f.scale(0.0015)), hr, hr, HOLE, false, true);
                }
            }
        }
        int band = plugged ? GREEN : state == Cable.State.ANCHORED ? AMBER : RED;
        Vec3 bandEnd = b.add(back.scale(0.012));
        cylinder(vc, m, b, bandEnd, barrelR * 1.03, barrelR * 1.03, band, false, false);
        cylinder(vc, m, bandEnd, bandEnd.add(back.scale(bootL)), bootR0, bootR1, boot, true, true);
    }

    /** A handheld condenser mic: black handle, silver grille, cable out of the bottom. */
    private static void mic(VertexConsumer vc, Matrix4f m, Vec3 bottom, Vec3 axis) {
        Vec3 h1 = bottom.add(axis.scale(0.05));
        Vec3 h2 = bottom.add(axis.scale(0.17));
        Vec3 g1 = bottom.add(axis.scale(0.19));
        Vec3 g2 = bottom.add(axis.scale(0.26));
        cylinder(vc, m, bottom, h1, 0.024, 0.026, SILVER, true, false);
        cylinder(vc, m, h1, h2, 0.026, 0.034, BLACK, false, false);
        cylinder(vc, m, h2, g1, 0.036, 0.045, SILVER, false, false);
        cylinder(vc, m, g1, g2, 0.046, 0.046, 0x9DA2A8, false, false);
        cylinder(vc, m, g2, g2.add(axis.scale(0.012)), 0.046, 0.03, 0x9DA2A8, false, true);
    }
}
