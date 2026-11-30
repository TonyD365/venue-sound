package dev.tonyd365.venuesound.client;

import java.util.List;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tonyd365.venuesound.block.AudioNodeBlockEntity;
import dev.tonyd365.venuesound.block.DeviceBlock;
import dev.tonyd365.venuesound.block.PortLayout;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Draws every cable a device sends out as a thick black wire that sags between the two blocks. */
public class CableRenderer<T extends AudioNodeBlockEntity> implements BlockEntityRenderer<T> {

    private static final int SEGMENTS = 20;

    @Override
    public void render(T be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        long t0 = System.nanoTime();
        if (be.getBlockState().hasProperty(DeviceBlock.FACING) && Culling.visible(be.getBlockPos(), reach(be))) {
            double dist = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(Vec3.atCenterOf(be.getBlockPos()));
            int tier = dist < 16 ? 0 : dist < 32 ? 1 : 2;
            var facing = be.getBlockState().getValue(DeviceBlock.FACING);
            Baked.draw(be, List.of(facing, light, tier, be.deviceKey(), shows(be)), pose, buffers, (p, out) -> {
                PanelDraw d = PanelDraw.begin(p, out, facing).detail(tier);
                d.sockets(out, be.deviceKey(), light);
                renderPanel(be, d, out, light);
                d.end();
            });
            renderLive(be, facing, pose, buffers, light, tier);
        }
        RENDER_NS += System.nanoTime() - t0;
        RENDERS++;
        if (be.getLinks().isEmpty()) {
            return;
        }
        Level level = be.getLevel();
        BlockPos origin = be.getBlockPos();
        VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        Vec3 base = Vec3.atLowerCornerOf(origin);
        for (AudioNodeBlockEntity.Link link : be.getLinks()) {
            if (link.physical()) {
                continue; // a physical cable draws itself (CableClient)
            }
            java.util.List<Vec3> points = new java.util.ArrayList<>();
            points.add(socket(level, origin, be.deviceKey(), PortLayout.Dir.OUT, link.fromPort()));
            for (BlockPos clip : link.via()) {
                BlockState cs = level.getBlockState(clip);
                if (cs.getBlock() instanceof dev.tonyd365.venuesound.block.CableClipBlock) {
                    points.add(dev.tonyd365.venuesound.block.CableClipBlock.anchor(cs, clip));
                }
            }
            String targetKey = level.getBlockEntity(link.target()) instanceof AudioNodeBlockEntity t ? t.deviceKey() : "";
            points.add(socket(level, link.target(), targetKey, PortLayout.Dir.IN, link.toPort()));
            for (List<Vec3> path : paths(level, points)) {
                drawPath(vc, m, path, base, link.cable());
            }
        }
    }

    /** World position of a socket on the device at {@code pos}. */
    private static Vec3 socket(Level level, BlockPos pos, String key, PortLayout.Dir dir, int index) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(DeviceBlock.FACING)) {
            return Vec3.atCenterOf(pos);
        }
        org.joml.Vector3f a = PanelDraw.anchor(state.getValue(DeviceBlock.FACING), PortLayout.byIndex(key, dir, index));
        return new Vec3(pos.getX() + a.x(), pos.getY() + a.y(), pos.getZ() + a.z());
    }

    /** Time spent on panels (for the self-test's performance line). */
    static long RENDER_NS, RENDERS;

    /** What {@link #renderPanel} depends on: the panel is drawn again when this changes. */
    protected Object shows(T be) {
        return 0;
    }

    /** Parts that change all the time (meters), kept apart from the panel. */
    protected void renderLive(T be, net.minecraft.core.Direction facing, PoseStack pose, MultiBufferSource buffers, int light, int tier) {
    }

    /** How far the device reaches from its block, in blocks. */
    protected double reach(T be) {
        return 2;
    }

    /** Extra live parts drawn on the device, in panel coordinates. */
    protected void renderPanel(T be, PanelDraw d, MultiBufferSource buffers, int light) {
    }

    /** Draws a cable through {@code points} (sockets and clips), hanging and draped over obstacles. */
    public static void drawRun(Level level, VertexConsumer vc, Matrix4f m, java.util.List<Vec3> points, Vec3 base) {
        drawRun(level, vc, m, points, base, dev.tonyd365.venuesound.block.CableType.AUDIO);
    }

    /** Draws a cable of the given type: its colour and thickness. */
    public static void drawRun(Level level, VertexConsumer vc, Matrix4f m, java.util.List<Vec3> points, Vec3 base,
                               dev.tonyd365.venuesound.block.CableType type) {
        for (List<Vec3> path : route(level, points)) {
            drawPath(vc, m, path, base, type);
        }
    }

    private record Routed(long until, List<List<Vec3>> paths) {
    }

    /** How cables lie, kept for half a second: finding it looks at every block on the way. */
    private static final java.util.Map<List<Vec3>, Routed> ROUTES = new java.util.HashMap<>();

    private static List<List<Vec3>> paths(Level level, List<Vec3> points) {
        long now = System.currentTimeMillis();
        Routed r = ROUTES.get(points);
        if (r == null || r.until < now) {
            if (ROUTES.size() > 512) {
                ROUTES.values().removeIf(x -> x.until < now);
            }
            r = new Routed(now + 500, route(level, points));
            ROUTES.put(List.copyOf(points), r);
        }
        return r.paths;
    }

    private static List<List<Vec3>> route(Level level, List<Vec3> points) {
        List<List<Vec3>> out = new java.util.ArrayList<>();
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 a = points.get(i), b = points.get(i + 1);
            double sag = Math.min(2.5D, 0.12D * a.distanceTo(b) + 0.15D);
            java.util.List<Vec3> path = dev.tonyd365.venuesound.block.CableRoute.path(level, a, b, sag);
            if (path == null) {
                path = java.util.List.of(a, b);
            }
            out.add(path);
        }
        return out;
    }

    private static void drawPath(VertexConsumer vc, Matrix4f m, java.util.List<Vec3> path, Vec3 base,
                                 dev.tonyd365.venuesound.block.CableType type) {
        float w = type.halfWidth;
        for (int i = 0; i + 1 < path.size(); i++) {
            Vec3 p0 = path.get(i).subtract(base), p1 = path.get(i + 1).subtract(base);
            Vec3 d = p1.subtract(p0);
            double horizontal = Math.sqrt(d.x * d.x + d.z * d.z);
            // two crossed ribbons so the cable looks round from every angle
            Vec3 side = horizontal < 1.0E-4 ? new Vec3(1, 0, 0) : new Vec3(-d.z / horizontal, 0, d.x / horizontal);
            // alternate segments slightly lighter so the cable reads as a twisted, round cable
            int rgb = (i % 2 == 0) ? type.rgb : lighter(type.rgb);
            quad(vc, m, p0, p1, side.scale(w), rgb);
            quad(vc, m, p0, p1, new Vec3(0, w, 0), rgb);
        }
    }

    private static Vec3 point(Vec3 a, Vec3 d, double sag, float t) {
        return new Vec3(a.x + d.x * t, a.y + d.y * t - sag * 4 * t * (1 - t), a.z + d.z * t);
    }

    private static int lighter(int rgb) {
        int r = Math.min(255, ((rgb >> 16) & 0xFF) + 10), g = Math.min(255, ((rgb >> 8) & 0xFF) + 10), b = Math.min(255, (rgb & 0xFF) + 10);
        return (r << 16) | (g << 8) | b;
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 p0, Vec3 p1, Vec3 off, int shade) {
        vertex(vc, m, p0.subtract(off), shade);
        vertex(vc, m, p0.add(off), shade);
        vertex(vc, m, p1.add(off), shade);
        vertex(vc, m, p1.subtract(off), shade);
    }

    public static void vertex(VertexConsumer vc, Matrix4f m, Vec3 p, int rgb) {
        //? if >=1.21 {
        /*vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 255);
        *///?} else
        vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 255).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(T be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
