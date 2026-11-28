package dev.tonyd365.venuesound.block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every control on the 3x2 mixing console, styled after a real 10-channel analogue console:
 * 8 mono strips, 2 stereo strips (9/10 is the built-in USB player) and a master section.
 *
 * Coordinates are panel units (see {@link PanelMath}): u 0-48 across the three blocks from the
 * operator's left, depth 0-32 from the front edge, on the flat top at height {@link #TOP}.
 * This one table drives clicks in game, the in-game renderer and the Workbench.
 */
public final class MixerLayout {

    /** Cap colours of the AUX sends, one per mix. */
    private static final int[] AUX_COLORS = {0xF1C40F, 0xE67E22, 0x16A085, 0x2980B9, 0xC0392B, 0xD35400, 0x7F8C8D, 0xBDC3C7};

    /** VS-12: 8 mono + 2 stereo strips on 3x2 blocks. */
    public static final MixerLayout VS12 = new MixerLayout("mixer", "VS-12", 8, 2);
    /** VS-24: 16 mono + 4 stereo strips on 5x2 blocks, 8 AUX buses and a scene touch screen. */
    public static final MixerLayout VS24 = new MixerLayout("mixer24", "VS-24", 16, 4);
    /** Most strips any console has (sizes input arrays). */
    public static final int MAX_STRIPS = 20;

    public static MixerLayout of(String deviceKey) {
        return "mixer24".equals(deviceKey) ? VS24 : VS12;
    }

    public final String key;
    public final String model;
    public final double width;
    public final int mono;
    public final int strips;
    /** The first stereo strip is fed by the console's own USB player. */
    public final int usbStrip;
    /** Blocks across. */
    public final int cols;

    public static final double DEPTH = 32.0;
    public static final double TOP = 8.0;

    public static final double FADER_MIN = 1.5;
    public static final double FADER_MAX = 10.5;
    public static final double KNOB_R = 0.85;

    public enum Kind { KNOB, FADER, BUTTON, LED, DISPLAY, JACK, SCREEN }

    /**
     * @param param  the setting this control changes (a key into {@link #defaults()}), or an action id for buttons
     * @param min    lowest value (knobs, faders)
     * @param max    highest value
     * @param step   change per click on a knob half
     * @param color  cap colour (0xRRGGBB)
     */
    public record Control(String param, Kind kind, String label, double u, double depth, double w, double d,
                          double min, double max, double step, int color) {

        public boolean hit(double pu, double pd) {
            return switch (kind) {
                case KNOB -> Math.hypot(pu - u, pd - depth) <= w / 2 + (w < 1.6 ? 0.1 : 0.3);
                case FADER -> Math.abs(pu - u) <= 1.0 && pd >= FADER_MIN - 0.7 && pd <= FADER_MAX + 0.7;
                case BUTTON, SCREEN -> Math.abs(pu - u) <= w / 2 + 0.15 && Math.abs(pd - depth) <= d / 2 + 0.15;
                default -> false;
            };
        }
    }

    /** Across position of strip i: the VS-24 packs its strips tighter to leave room for its master section. */
    public double stripU(int i) {
        return aux > 2 ? 2.0 + 3.2 * i : 2.2 + 3.5 * i;
    }

    /** Number of AUX buses (monitor mixes): 2 on the VS-12, 8 on the VS-24. */
    public final int aux;
    /** Scene memories on the touch screen (0 = no screen). */
    public final int scenes;

    /** Output socket / bus index of AUX n (1-based): MAIN L 0, MAIN R 1, AUX 1 2 ... AUX 8 9. */
    public static int busAux(int n) {
        return n + 1;
    }

    // ---- scene touch screen: the list is two columns of four rows, STORE and RECALL underneath
    public static final int SCREEN_TITLE = -1, SCREEN_STORE = -2, SCREEN_RECALL = -3, SCREEN_NONE = -4;
    public static final double SCREEN_TITLE_D = 1.2, SCREEN_ROW_D = 1.35, SCREEN_BTN_D = 1.5;

    /** What a tap at (u, depth) on the screen control hits: a scene index, or one of the SCREEN_ constants. */
    public static int screenAt(Control c, double u, double depth) {
        double lu = u - (c.u() - c.w() / 2), ld = (c.depth() + c.d() / 2) - depth;
        if (lu < 0 || lu > c.w() || ld < 0 || ld > c.d()) {
            return SCREEN_NONE;
        }
        if (ld < SCREEN_TITLE_D) {
            return SCREEN_TITLE;
        }
        if (ld >= c.d() - SCREEN_BTN_D) {
            return lu < c.w() / 2 ? SCREEN_STORE : SCREEN_RECALL;
        }
        int row = (int) ((ld - SCREEN_TITLE_D) / SCREEN_ROW_D);
        return row < 4 ? (lu < c.w() / 2 ? 0 : 4) + row : SCREEN_NONE;
    }

    /** Whether a setting is part of a scene (everything an engineer mixes with; not +48V, phones or the layout). */
    public static boolean inScene(String param) {
        return !param.startsWith("layout.") && !param.startsWith("scene.") && !param.equals("phantom") && !param.equals("phones");
    }

    public String stripName(int i) {
        if (i < mono) {
            return String.valueOf(i + 1);
        }
        int ch = mono + 2 * (i - mono) + 1;
        return ch + "/" + (ch + 1) + (i == usbStrip ? " USB" : "");
    }

    /** Fader position of unity gain (0 dB): three quarters up, as on a real console. */
    public static final double UNITY = 0.75;
    /** Positions and dB of the taper's corners, bottom to top (like a real console's fader law). */
    private static final double[] TAPER_POS = {0.0625, 0.25, 0.5, UNITY, 1.0};
    private static final double[] TAPER_DB = {-60, -30, -10, 0, 6};
    /** dB marks printed beside each fader. */
    public static final double[] SCALE_DB = {6, 0, -5, -10, -20, -30, -40, -60};

    /**
     * A fader position (0 bottom, 1 top) as a level (the setting's value, linear gain 0-2): 0 dB
     * at {@link #UNITY}, +6 dB at the top, then -10, -30, -60 dB further down and off at the bottom.
     */
    public static double faderGain(double pos) {
        pos = Math.max(0, Math.min(1, pos));
        if (pos < TAPER_POS[0]) {
            return Math.pow(10, TAPER_DB[0] / 20) * pos / TAPER_POS[0];
        }
        for (int i = 1; i < TAPER_POS.length; i++) {
            if (pos <= TAPER_POS[i]) {
                double t = (pos - TAPER_POS[i - 1]) / (TAPER_POS[i] - TAPER_POS[i - 1]);
                return Math.pow(10, (TAPER_DB[i - 1] + t * (TAPER_DB[i] - TAPER_DB[i - 1])) / 20);
            }
        }
        return 2.0;
    }

    /** The fader position (0-1) of a level; the inverse of {@link #faderGain}. */
    public static double faderPos(double gain) {
        if (gain <= 0) {
            return 0;
        }
        double low = Math.pow(10, TAPER_DB[0] / 20);
        if (gain < low) {
            return gain / low * TAPER_POS[0];
        }
        double db = 20 * Math.log10(gain);
        for (int i = 1; i < TAPER_POS.length; i++) {
            if (db <= TAPER_DB[i]) {
                double t = (db - TAPER_DB[i - 1]) / (TAPER_DB[i] - TAPER_DB[i - 1]);
                return TAPER_POS[i - 1] + t * (TAPER_POS[i] - TAPER_POS[i - 1]);
            }
        }
        return 1;
    }

    /** Fader position of a dB mark. */
    public static double dbPos(double db) {
        return faderPos(Math.pow(10, db / 20));
    }

    public static double faderDepth(double value01) {
        return FADER_MIN + value01 * (FADER_MAX - FADER_MIN);
    }

    public static double faderValue(double depth) {
        return Math.max(0, Math.min(1, (depth - FADER_MIN) / (FADER_MAX - FADER_MIN)));
    }

    private final List<Control> CONTROLS = new ArrayList<>();
    private final Map<String, Float> DEFAULTS = new LinkedHashMap<>();

    private void knob(String param, String label, double u, double depth, double min, double max, double step, double def, int color) {
        knob(param, label, u, depth, KNOB_R, min, max, step, def, color);
    }

    private void knob(String param, String label, double u, double depth, double r, double min, double max, double step, double def, int color) {
        CONTROLS.add(new Control(param, Kind.KNOB, label, u, depth, r * 2, r * 2, min, max, step, color));
        DEFAULTS.put(param, (float) def);
    }

    private void fader(String param, String label, double u, double def, int color) {
        CONTROLS.add(new Control(param, Kind.FADER, label, u, FADER_MIN, 1.6, FADER_MAX - FADER_MIN, 0, 2, 0, color));
        DEFAULTS.put(param, (float) def);
    }

    private void button(String param, String label, double u, double depth, int color, boolean toggle) {
        CONTROLS.add(new Control(param, Kind.BUTTON, label, u, depth, 1.5, 1.0, 0, 1, 0, color));
        if (toggle) {
            DEFAULTS.put(param, 0F);
        }
    }

    private void smallButton(String param, String label, double u, double depth, int color) {
        CONTROLS.add(new Control(param, Kind.BUTTON, label, u, depth, 1.15, 0.9, 0, 1, 0, color));
    }

    private MixerLayout(String key, String model, int mono, int stereo) {
        this.key = key;
        this.model = model;
        this.mono = mono;
        this.strips = mono + stereo;
        this.usbStrip = mono;
        this.cols = mono == 8 ? 3 : 5;
        this.aux = mono == 8 ? 2 : 8;
        this.scenes = mono == 8 ? 0 : 8;
        this.width = cols * 16.0;
        if (aux > 2) {
            buildLarge();
            return;
        }
        double m = width - 48.0; // master section sits at the right end
        DEFAULTS.put("layout.usb", (float) usbStrip);
        DEFAULTS.put("layout.strips", (float) strips);
        DEFAULTS.put("layout.aux", (float) aux);
        // TH-014 style: raised rear jack field (XLR over 6.35), then GAIN, EQ, sends, PEAK, buttons, fader
        for (int i = 0; i < strips; i++) {
            double u = stripU(i);
            if (i < mono) {
                CONTROLS.add(new Control("jack.xlr." + i, Kind.JACK, "XLR", u, 31.0, 1.6, 1.6, 0, 0, 0, 0x2B2D31));
            }
            CONTROLS.add(new Control("jack.trs." + i, Kind.JACK, "LINE", u, 29.4, 1.1, 1.1, 0, 0, 0, 0x2B2D31));
            knob("gain." + i, "GAIN", u, 27.4, 0, 2, 0.1, 1, 0xD0312B);
            knob("high." + i, "HI", u, 25.5, -12, 12, 2, 0, 0x2E86C1);
            knob("mid." + i, "MID", u, 23.7, -12, 12, 2, 0, 0x27AE60);
            knob("low." + i, "LOW", u, 21.9, -12, 12, 2, 0, 0x1F618D);
            knob("aux1." + i, "AUX1", u, 20.1, 0, 1, 0.1, 0, 0xF1C40F);
            knob("aux2." + i, "AUX2", u, 18.3, 0, 1, 0.1, 0, 0xE67E22);
            knob("efx." + i, "EFX", u, 16.5, 0, 1, 0.1, 0, 0x8E44AD);
            knob("pan." + i, "PAN", u, 14.7, -1, 1, 0.2, 0, 0xECF0F1);
            CONTROLS.add(new Control("peak." + i, Kind.LED, "PEAK", u, 13.4, 0.5, 0.5, 0, 1, 0, 0xFF3030));
            button("mute." + i, "MUTE", u, 12.5, 0xE74C3C, true);
            button("pfl." + i, "PFL", u, 11.4, 0xF39C12, true);
            fader("fader." + i, stripName(i), u, 1, 0xF2F2F2);
        }
        // master section: LCD (USB player) flanked by two knobs, button row, meter column, coloured faders
        CONTROLS.add(new Control("display", Kind.DISPLAY, "USB PLAYER", m + 42.5, 27.6, 7.0, 4.4, 0, 0, 0, 0x0B2A12));
        knob("efx.time", "DELAY", m + 37.6, 27.6, 0, 1, 0.1, 0.4, 0x8E44AD);
        knob("phones", "PHONES", m + 47.4, 27.6, 0, 1, 0.1, 0.5, 0xECF0F1);
        button("usb.prev", "|<", m + 38.6, 23.8, 0x3A3D42, false);
        button("usb.play", ">", m + 41.2, 23.8, 0x2ECC71, false);
        button("usb.stop", "[]", m + 43.8, 23.8, 0x3A3D42, false);
        button("usb.next", ">|", m + 46.4, 23.8, 0x3A3D42, false);
        // +48V phantom power for every input (condenser mics need it)
        button("phantom", "+48V", m + 39.0, 21.2, 0xD0312B, true);
        for (int s = 0; s < 8; s++) {
            CONTROLS.add(new Control("meter.l." + s, Kind.LED, "", m + 42.75, 11.0 + s * 1.1, 0.5, 0.5, 0, 1, 0, s < 5 ? 0x3DDC84 : s < 7 ? 0xF1C40F : 0xE74C3C));
            CONTROLS.add(new Control("meter.r." + s, Kind.LED, "", m + 43.45, 11.0 + s * 1.1, 0.5, 0.5, 0, 1, 0, s < 5 ? 0x3DDC84 : s < 7 ? 0xF1C40F : 0xE74C3C));
        }
        fader("efx.m", "EFX", m + 37.4, 0.5, 0xF1C40F);
        fader("aux1.m", "AUX1", m + 39.3, 1, 0x2E86C1);
        fader("aux2.m", "AUX2", m + 41.2, 1, 0x2E86C1);
        fader("main.l", "L", m + 45.1, 1, 0xD0312B);
        fader("main.r", "R", m + 47.0, 1, 0xD0312B);
    }

    /**
     * VS-24 surface: strips at a 3.2 pitch; each has GAIN and a 3-band EQ, then eight small AUX
     * send knobs in pairs (1/2, 3/4, 5/6, 7/8), EFX and PAN side by side, PEAK, MUTE, PFL and the
     * fader. The master section on the right has the scene touch screen at the top right, the USB
     * player, the eight AUX master knobs, the meters and the EFX / MAIN faders.
     */
    private void buildLarge() {
        double sr = 0.62, off = 0.78;
        DEFAULTS.put("layout.usb", (float) usbStrip);
        DEFAULTS.put("layout.strips", (float) strips);
        DEFAULTS.put("layout.aux", (float) aux);
        DEFAULTS.put("scene.sel", 0F);
        for (int i = 0; i < strips; i++) {
            double u = stripU(i);
            if (i < mono) {
                CONTROLS.add(new Control("jack.xlr." + i, Kind.JACK, "XLR", u, 31.0, 1.6, 1.6, 0, 0, 0, 0x2B2D31));
            }
            CONTROLS.add(new Control("jack.trs." + i, Kind.JACK, "LINE", u, 29.4, 1.1, 1.1, 0, 0, 0, 0x2B2D31));
            knob("gain." + i, "GAIN", u, 27.4, 0, 2, 0.1, 1, 0xD0312B);
            knob("high." + i, "HI", u, 25.6, -12, 12, 2, 0, 0x2E86C1);
            knob("mid." + i, "MID", u, 23.8, -12, 12, 2, 0, 0x27AE60);
            knob("low." + i, "LOW", u, 22.0, -12, 12, 2, 0, 0x1F618D);
            for (int a = 0; a < aux; a++) {
                double ku = u + (a % 2 == 0 ? -off : off), kd = 20.4 - (a / 2) * 1.4;
                knob("aux" + (a + 1) + "." + i, "AUX" + (a + 1), ku, kd, sr, 0, 1, 0.1, 0, AUX_COLORS[a]);
            }
            knob("efx." + i, "EFX", u - off, 14.8, sr, 0, 1, 0.1, 0, 0x8E44AD);
            knob("pan." + i, "PAN", u + off, 14.8, sr, -1, 1, 0.2, 0, 0xECF0F1);
            CONTROLS.add(new Control("peak." + i, Kind.LED, "PEAK", u, 13.4, 0.5, 0.5, 0, 1, 0, 0xFF3030));
            button("mute." + i, "MUTE", u, 12.5, 0xE74C3C, true);
            button("pfl." + i, "PFL", u, 11.4, 0xF39C12, true);
            fader("fader." + i, stripName(i), u, 1, 0xF2F2F2);
        }
        // master section, u 65-80
        CONTROLS.add(new Control("scenes", Kind.SCREEN, "SCENES", 75.4, 25.7, 8.6, 8.4, 0, 0, 0, 0x0A1A2E));
        CONTROLS.add(new Control("display", Kind.DISPLAY, "USB PLAYER", 68.0, 29.4, 5.2, 2.4, 0, 0, 0, 0x0B2A12));
        smallButton("usb.prev", "|<", 66.0, 27.2, 0x3A3D42);
        smallButton("usb.play", ">", 67.35, 27.2, 0x2ECC71);
        smallButton("usb.stop", "[]", 68.7, 27.2, 0x3A3D42);
        smallButton("usb.next", ">|", 70.05, 27.2, 0x3A3D42);
        knob("efx.time", "DELAY", 66.6, 24.9, 0, 1, 0.1, 0.4, 0x8E44AD);
        knob("phones", "PHONES", 69.4, 24.9, 0, 1, 0.1, 0.5, 0xECF0F1);
        button("phantom", "+48V", 68.0, 22.6, 0xD0312B, true);
        // AUX masters: two rows of four small knobs
        for (int a = 0; a < aux; a++) {
            knob("aux" + (a + 1) + ".m", "AUX" + (a + 1), 66.2 + (a % 4) * 1.9, 20.3 - (a / 4) * 2.7, 0.7, 0, 1, 0.1, 1, AUX_COLORS[a]);
        }
        for (int s = 0; s < 8; s++) {
            int col = s < 5 ? 0x3DDC84 : s < 7 ? 0xF1C40F : 0xE74C3C;
            CONTROLS.add(new Control("meter.l." + s, Kind.LED, "", 74.3, 11.0 + s * 1.1, 0.5, 0.5, 0, 1, 0, col));
            CONTROLS.add(new Control("meter.r." + s, Kind.LED, "", 75.0, 11.0 + s * 1.1, 0.5, 0.5, 0, 1, 0, col));
        }
        fader("efx.m", "EFX", 67.0, 0.5, 0xF1C40F);
        fader("main.l", "L", 77.2, 1, 0xD0312B);
        fader("main.r", "R", 79.0, 1, 0xD0312B);
    }

    public List<Control> controls() {
        return Collections.unmodifiableList(CONTROLS);
    }

    /** Default value of every setting. */
    public Map<String, Float> defaults() {
        return Collections.unmodifiableMap(DEFAULTS);
    }

    /** The control under panel point (u, depth) on the top surface, or null. */
    public Control at(double u, double depth) {
        for (Control c : CONTROLS) {
            if (c.hit(u, depth)) {
                return c;
            }
        }
        return null;
    }

    public Control byParam(String param) {
        for (Control c : CONTROLS) {
            if (c.param().equals(param)) {
                return c;
            }
        }
        return null;
    }

    /**
     * What a click does to a setting: faders follow the click; knobs turn one step down on their
     * left half and up on their right half. Returns the new value.
     */
    public static float apply(Control c, float current, double u, double depth) {
        return switch (c.kind()) {
            case FADER -> {
                double v = faderValue(depth);
                if (Math.abs(v - UNITY) < 0.03) {
                    v = UNITY; // the 0 dB mark
                }
                yield (float) Math.min(2.0, faderGain(v));
            }
            case KNOB -> {
                double next = current + (u < c.u() ? -c.step() : c.step());
                next = Math.round(next / c.step()) * c.step();
                yield (float) Math.max(c.min(), Math.min(c.max(), next));
            }
            case BUTTON -> current > 0.5F ? 0F : 1F;
            default -> current;
        };
    }

    /** Knob pointer angle in radians: -135 deg at the minimum, +135 deg at the maximum. */
    public static double knobAngle(Control c, float value) {
        double t = (value - c.min()) / (c.max() - c.min());
        return Math.toRadians(-135 + t * 270);
    }

    /** Right edge of the channel strips (the master section starts after it). */
    public double stripsEnd() {
        return stripU(strips - 1) + 1.7;
    }

    /** Output buses, by MAIN/AUX OUT socket index (AUX n is {@link #busAux}). */
    public static final int BUS_MAIN_L = 0, BUS_MAIN_R = 1, BUS_AUX1 = 2, BUS_AUX2 = 3;
}
