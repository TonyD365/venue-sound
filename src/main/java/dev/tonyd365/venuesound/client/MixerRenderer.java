package dev.tonyd365.venuesound.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.tonyd365.venuesound.block.MixerBlockEntity;
import dev.tonyd365.venuesound.block.MixerLayout;
import net.minecraft.client.renderer.MultiBufferSource;

/** Draws every control of the console from {@link MixerLayout} and the console's current settings. */
public class MixerRenderer extends CableRenderer<MixerBlockEntity> {

    @Override
    public void render(MixerBlockEntity mixer, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        super.render(mixer, partialTick, pose, buffers, light, overlay);
    }

    @Override
    protected void renderPanel(MixerBlockEntity m, PanelDraw d, MultiBufferSource buffers, int light) {
        double top = MixerLayout.TOP;
        MixerLayout layout = m.layout();
        // raised rear jack field
        double master = layout.stripsEnd();
        d.box(0.4, layout.aux > 2 ? master : layout.width - 12.4, 28.4, 31.9, top, top + 1.2, 0x1C1D20, light);
        for (MixerLayout.Control c : layout.controls()) {
            double u = c.u(), dd = c.depth();
            switch (c.kind()) {
                case KNOB -> {
                    float v = m.get(c.param());
                    double r = c.w() / 2;
                    d.box(u - r, u + r, dd - r, dd + r, top, top + 0.45, 0x141518, light);
                    d.box(u - r * 0.68, u + r * 0.68, dd - r * 0.68, dd + r * 0.68, top + 0.45, top + 1.0, c.color(), light);
                    double a = MixerLayout.knobAngle(c, v);
                    double pu = u + Math.sin(a) * r * 0.55, pd = dd + Math.cos(a) * r * 0.55;
                    d.box(pu - 0.12, pu + 0.12, pd - 0.12, pd + 0.12, top + 1.0, top + 1.08, 0xFFFFFF, light);
                    if (r < 0.7 && u < master) {
                        // small strip AUX/EFX/PAN knobs come in pairs: a tiny tag above each instead
                        String tag = c.label().startsWith("AUX") ? c.label().substring(3) : c.label();
                        d.topText(buffers, tag, u - 0.18 * tag.length(), dd + r + 0.32, top, 0.26, 0xFFB8BEC4);
                    } else if (u > (layout.aux > 2 ? master : layout.width - 12)) {
                        d.topText(buffers, c.label(), u - 1.0, dd - 1.0, top, 0.45, 0xFFB8BEC4); // master: under the knob
                    } else {
                        d.topText(buffers, c.label(), u + 0.9, dd + 0.18, top, 0.34, 0xFFB8BEC4); // strips: right of the knob
                    }
                }
                case FADER -> {
                    float v = m.get(c.param());
                    d.box(u - 0.14, u + 0.14, MixerLayout.FADER_MIN - 0.4, MixerLayout.FADER_MAX + 0.4, top, top + 0.02, 0x050506, light);
                    for (double db : MixerLayout.SCALE_DB) {
                        double tick = MixerLayout.faderDepth(MixerLayout.dbPos(db));
                        d.box(u - 0.75, u - 0.42, tick - 0.04, tick + 0.04, top, top + 0.02, db == 0 ? 0xE8B84A : 0x6B7178, light);
                    }
                    double fd = MixerLayout.faderDepth(MixerLayout.faderPos(v));
                    d.box(u - 0.62, u + 0.62, fd - 0.5, fd + 0.5, top, top + 0.55, 0x1A1B1E, light);
                    d.box(u - 0.6, u + 0.6, fd - 0.42, fd + 0.42, top + 0.55, top + 1.15, c.color(), light);
                    d.box(u - 0.6, u + 0.6, fd - 0.05, fd + 0.05, top + 1.15, top + 1.18, 0x111111, light);
                    d.topText(buffers, c.label(), u - 0.5, 0.95, top, 0.5, 0xFFE8E8E8);
                }
                case BUTTON -> {
                    boolean on = c.param().startsWith("usb.")
                            ? c.param().equals("usb.play") && m.isUsbPlaying()
                            : m.get(c.param()) > 0.5F;
                    double hw = c.w() / 2, hd = c.d() / 2;
                    d.box(u - hw, u + hw, dd - hd, dd + hd, top, top + (on ? 0.3 : 0.5),
                            on ? c.color() : 0x3A3D42, on ? PanelDraw.FULL_BRIGHT : light);
                    d.topText(buffers, c.label(), u - hw + 0.15, dd + 0.25, top + (on ? 0.3 : 0.5), 0.42, on ? 0xFF111111 : 0xFFDDDDDD);
                }
                case LED -> {
                    // lit by live levels: see renderLive
                }
                case JACK -> {
                    double r = c.w() / 2, h = top + 1.2;
                    d.box(u - r, u + r, dd - r, dd + r, h, h + 0.15, 0x9AA0A6, light);
                    d.box(u - r * 0.6, u + r * 0.6, dd - r * 0.6, dd + r * 0.6, h + 0.15, h + 0.18, 0x050506, light);
                }
                case SCREEN -> renderScreen(m, c, d, buffers, top);
                case DISPLAY -> {
                    double hw = c.w() / 2, hd = c.d() / 2;
                    d.box(u - hw - 0.3, u + hw + 0.3, dd - hd - 0.3, dd + hd + 0.3, top, top + 0.1, 0x111111, light);
                    d.box(u - hw, u + hw, dd - hd, dd + hd, top, top + 0.15, 0x0B2A12, PanelDraw.FULL_BRIGHT);
                    String track = m.getUsbTrack().isEmpty() ? "NO USB TRACK" : m.getUsbTrack();
                    boolean small = c.w() < 6;
                    int max = small ? 15 : 22;
                    if (track.length() > max) {
                        track = track.substring(0, max - 1) + "~";
                    }
                    double ts = small ? 0.5 : 0.7;
                    d.topText(buffers, (small ? "USB " : "USB PLAYER  ") + (m.isUsbPlaying() ? "> PLAY" : "[] STOP"), u - hw + 0.3, dd + hd - (small ? 0.4 : 0.6), top + 0.15, ts, 0xFF3DDC84);
                    d.topText(buffers, track, u - hw + 0.3, dd + (small ? -0.1 : 0.2), top + 0.15, ts, 0xFF3DDC84);
                }
            }
        }
        // strip numbers along the front edge
        for (int i = 0; i < layout.strips; i++) {
            d.topText(buffers, layout.stripName(i), layout.stripU(i) - 1.4, 28.9, MixerLayout.TOP + 1.2, 0.5, 0xFFE8B84A);
        }
        d.topText(buffers, "VENUESOUND  " + layout.model, layout.width - 10.4, 31.2, MixerLayout.TOP, 0.75, 0xFFE8B84A);
    }

    /** The scene touch screen: title bar, two columns of scenes, STORE and RECALL keys (geometry from MixerLayout.screenAt). */
    private static void renderScreen(MixerBlockEntity m, MixerLayout.Control c, PanelDraw d, MultiBufferSource buffers, double top) {
        double hw = c.w() / 2, hd = c.d() / 2, u0 = c.u() - hw, d1 = c.depth() + hd, h = top + 0.15, lit = h + 0.01;
        int full = PanelDraw.FULL_BRIGHT;
        d.box(u0 - 0.35, u0 + c.w() + 0.35, d1 - c.d() - 0.35, d1 + 0.35, top, top + 0.1, 0x111111, full);
        d.box(u0, u0 + c.w(), d1 - c.d(), d1, top, h, c.color(), full);
        int sel = m.selectedScene(), act = m.activeScene();
        d.topText(buffers, "SCENES", u0 + 0.3, d1 - 0.35, lit, 0.55, 0xFF7FD3FF);
        String status = act >= 0 ? "ACTIVE " + (act + 1) : "NO SCENE";
        d.topText(buffers, status, u0 + c.w() - 0.3 - status.length() * 0.27, d1 - 0.35, lit, 0.5, 0xFFB8BEC4);
        double colW = c.w() / 2;
        for (int i = 0; i < m.layout().scenes; i++) {
            double cu = u0 + (i < 4 ? 0 : colW), rd = d1 - MixerLayout.SCREEN_TITLE_D - (i % 4) * MixerLayout.SCREEN_ROW_D;
            int bg = i == sel ? 0x2F6FB0 : i == act ? 0x1E4A2E : 0x13283F;
            d.box(cu + 0.15, cu + colW - 0.15, rd - MixerLayout.SCREEN_ROW_D + 0.12, rd - 0.08, h, lit, bg, full);
            int fg = m.hasScene(i) || i == sel ? 0xFFFFFFFF : 0xFF6B7B8C;
            d.topText(buffers, "Scene " + (i + 1) + (m.hasScene(i) ? "" : " -"), cu + 0.4, rd - 0.45, lit + 0.01, 0.5, fg);
        }
        double bd = d1 - c.d();
        d.box(u0 + 0.2, u0 + colW - 0.15, bd + 0.2, bd + MixerLayout.SCREEN_BTN_D - 0.15, h, lit, 0x9C2A22, full);
        d.box(u0 + colW + 0.15, u0 + c.w() - 0.2, bd + 0.2, bd + MixerLayout.SCREEN_BTN_D - 0.15, h, lit, 0x1F8A4C, full);
        d.topText(buffers, "STORE", u0 + 1.1, bd + 0.95, lit + 0.01, 0.55, 0xFFFFFFFF);
        d.topText(buffers, "RECALL", u0 + colW + 0.95, bd + 0.95, lit + 0.01, 0.55, 0xFFFFFFFF);
    }

    @Override
    protected Object shows(MixerBlockEntity m) {
        MixerLayout layout = m.layout();
        boolean[] scenes = new boolean[Math.max(0, layout.scenes)];
        int has = 0;
        for (int i = 0; i < scenes.length; i++) {
            has |= m.hasScene(i) ? 1 << i : 0;
        }
        java.util.List<Object> l = new java.util.ArrayList<>(java.util.List.of(layout.model, m.isUsbPlaying(), m.getUsbTrack(), has, m.selectedScene(), m.activeScene()));
        for (MixerLayout.Control c : layout.controls()) {
            switch (c.kind()) {
                case KNOB, FADER, BUTTON -> l.add(m.get(c.param()));
                default -> {
                }
            }
        }
        for (int i = 0; i < layout.strips; i++) {
            l.add(layout.stripName(i));
        }
        return l;
    }

    private static boolean lit(MixerBlockEntity m, MixerLayout.Control c) {
        // live levels from the server (see ConsoleMeters)
        if (c.param().startsWith("peak.")) {
            return ConsoleMeters.peak(m.getBlockPos(), Integer.parseInt(c.param().substring(5)));
        }
        int step = Integer.parseInt(c.param().substring(c.param().lastIndexOf('.') + 1));
        return step < ConsoleMeters.leds(ConsoleMeters.main(m.getBlockPos(), c.param().startsWith("meter.l") ? 0 : 1));
    }

    @Override
    protected void renderLive(MixerBlockEntity m, net.minecraft.core.Direction facing, PoseStack pose, MultiBufferSource buffers, int light, int tier) {
        java.util.BitSet on = new java.util.BitSet();
        java.util.List<MixerLayout.Control> leds = new java.util.ArrayList<>();
        for (MixerLayout.Control c : m.layout().controls()) {
            if (c.kind() == MixerLayout.Kind.LED) {
                on.set(leds.size(), lit(m, c));
                leds.add(c);
            }
        }
        double top = MixerLayout.TOP;
        Baked.draw(java.util.List.of(m, "leds"), java.util.List.of(facing, light, tier, on), pose, buffers, (p, out) -> {
            PanelDraw d = PanelDraw.begin(p, out, facing).detail(Math.min(tier, 1));
            for (int i = 0; i < leds.size(); i++) {
                MixerLayout.Control c = leds.get(i);
                d.box(c.u() - 0.22, c.u() + 0.22, c.depth() - 0.22, c.depth() + 0.22, top, top + 0.12, on.get(i) ? c.color() : 0x2A2C30, on.get(i) ? PanelDraw.FULL_BRIGHT : light);
            }
            d.end();
        });
    }

    @Override
    protected double reach(MixerBlockEntity m) {
        return m.layout().width / 16 + 2;
    }

    @Override
    public boolean shouldRenderOffScreen(MixerBlockEntity be) {
        return true;
    }
}
