package dev.tonyd365.venuesound.block;

import java.util.ArrayList;
import java.util.List;

/**
 * The sockets on every device, in panel units (see {@link PanelMath}): which face they are on,
 * where, and whether a cable plugged in there carries signal in or out. Pure constants with no
 * Minecraft types, shared with the Workbench app.
 */
public final class PortLayout {

    private PortLayout() {
    }

    public enum Face { FRONT, BACK, ANY }

    public enum Dir { IN, OUT, BOTH }

    /**
     * The physical connector of a socket, as on real equipment. A cable only plugs into a socket
     * that takes its plug.
     */
    public enum Connector {
        /** 3-pin XLR: microphones and balanced line signal. */
        XLR("XLR"),
        /** 6.35 mm (1/4") TRS jack: line and instrument signal. */
        TRS("TRS"),
        /** Combo jack: takes an XLR or a TRS plug (console and amplifier inputs). */
        COMBO("XLR/TRS"),
        /** Speakon NL4: speaker level, amplifier outputs and passive speakers only. */
        SPEAKON("Speakon"),
        /** Multipin snake connector on a stage box; its fan-out goes into console inputs. */
        MULTIPIN("Multipin"),
        /** Patch plate that takes anything (wall outlet). */
        ANY("any");

        public final String label;

        Connector(String label) {
            this.label = label;
        }

        /** Whether a plug of type {@code plug} goes into this socket. */
        public boolean takes(Connector plug) {
            return switch (this) {
                case ANY -> true;
                case COMBO -> plug == XLR || plug == TRS || plug == MULTIPIN;
                default -> this == plug;
            };
        }
    }

    /** Signal level, as on real equipment. */
    public enum Level {
        /** Microphone level (about -50 dBu): needs a mic preamp. */
        MIC,
        /** Line level (+4 dBu balanced): consoles, processors, players, amplifier inputs. */
        LINE,
        /** Speaker level: tens of volts from an amplifier output, only for passive speakers. */
        SPEAKER
    }

    /** What a socket sends out; null for a patch point that passes on whatever it gets (outlet, snake). */

    public static Level sends(String device, Port port) {
        return switch (device) {
            case "receiver", "stand_mic", "gooseneck_mic", "choir_mic", "di_box", "stage_box", "stage_box_16" ->
                    "SNAKE".equals(port.label()) ? null : Level.MIC;
            case "amplifier" -> Level.SPEAKER;
            case "outlet" -> null;
            default -> Level.LINE;
        };
    }

    /**
     * What an input expects, given the plug in it: a console's combo input is a mic preamp for an
     * XLR plug and a line input for a jack; passive speakers take speaker level; everything else
     * is a line input. Null for a patch point.
     */

    public static Level expects(String device, Port port, Connector plug) {
        Connector socket = connector(device, port);
        if (socket == Connector.ANY || socket == Connector.MULTIPIN) {
            return null;
        }
        if (socket == Connector.SPEAKON) {
            return Level.SPEAKER;
        }
        if ((device.equals("mixer") || device.equals("mixer24")) && socket == Connector.COMBO) {
            return plug == Connector.TRS ? Level.LINE : Level.MIC;
        }
        return Level.LINE;
    }

    /** No signal can be made: speaker level into a mic or line input (it would burn it). */
    public static final float REFUSED = -1F;

    /**
     * The level change of a connection: 1 when matched; mic level into a line input is very quiet;
     * line level into a mic preamp is hot (it clips unless you turn the gain down); line or mic
     * level into a passive speaker is nearly inaudible; speaker level into anything else is
     * refused. An unbalanced run (any Speakon-TRS adapter in the chain) loses a little level.
     */
    public static float transfer(Level from, Level to, boolean balanced) {
        float g = 1F;
        if (from != null && to != null && from != to) {
            if (from == Level.SPEAKER) {
                return REFUSED;
            }
            if (to == Level.SPEAKER) {
                g = 0.02F;
            } else if (from == Level.MIC) {
                g = 0.05F;      // about -26 dB: mic into a line input
            } else {
                g = 4F;         // about +12 dB: line into a mic preamp, hot
            }
        }
        return balanced ? g : g * 0.8F;
    }

    /**
     * Whether a connector carries a balanced signal: XLR and TRS (tip hot, ring cold) and the
     * multipin snake do; Speakon is a 2-wire speaker connection.
     */
    public static boolean balanced(Connector c) {
        return c == Connector.XLR || c == Connector.TRS || c == Connector.MULTIPIN || c == Connector.COMBO;
    }

    /** Whether +48V phantom power passes a connector: only XLR (on pins 2 and 3), and the snake's XLR channels. */
    public static boolean carriesPhantom(Connector c) {
        return c == Connector.XLR || c == Connector.MULTIPIN;
    }

    /**
     * Whether a socket has male pins: XLR and multipin outputs do (a mic, a stage box's snake
     * socket), every input and every jack / Speakon socket is female.
     */
    public static boolean socketMale(String device, Port port) {
        Connector c = connector(device, port);
        return (c == Connector.XLR || c == Connector.MULTIPIN) && port.dir() == Dir.OUT;
    }

    /** The connector of a socket on a device. */
    public static Connector connector(String device, Port port) {
        return switch (device) {
            case "receiver", "stand_mic", "gooseneck_mic", "choir_mic" -> Connector.XLR;
            case "stage_box", "stage_box_16" -> "SNAKE".equals(port.label()) ? Connector.MULTIPIN : Connector.XLR;
            case "media_deck", "video_capture" -> Connector.TRS;
            case "outlet" -> Connector.ANY;
            case "mixer", "mixer24" -> port.dir() == Dir.OUT
                    ? (port.label().startsWith("MAIN") ? Connector.XLR : Connector.TRS)
                    : (port.label().contains("/") ? Connector.TRS : Connector.COMBO);
            case "amplifier" -> port.dir() == Dir.OUT ? Connector.SPEAKON : Connector.COMBO;
            case "di_box" -> port.dir() == Dir.OUT ? Connector.XLR : Connector.TRS;
            case "graphic_eq", "compressor", "fx_processor", "crossover" -> port.dir() == Dir.OUT ? Connector.XLR : Connector.COMBO;
            case "speaker", "floor_wedge", "subwoofer", "flown_array", "pa_speaker", "concert_speaker" -> Connector.SPEAKON;
            case "iem_transmitter", "intercom_station" -> Connector.COMBO;
            default -> Connector.ANY;
        };
    }

    /**
     * @param index  for mixer inputs, the input number (0-7); otherwise the socket's own number
     * @param depth  depth of the face the socket sits on (0 = front edge, 16 = back edge)
     */
    public record Port(String label, Dir dir, Face face, int index, double u0, double u1, double h0, double h1, double depth) {

        public double u() {
            return (u0 + u1) / 2;
        }

        public double h() {
            return (h0 + h1) / 2;
        }

        public boolean contains(double u, double h) {
            return u >= u0 - 0.25 && u <= u1 + 0.25 && h >= h0 - 0.25 && h <= h1 + 0.25;
        }

        public boolean acceptsIn() {
            return dir != Dir.OUT;
        }

        public boolean givesOut() {
            return dir != Dir.IN;
        }
    }

    /** Device keys match the block ids: receiver, stand_mic, media_deck, outlet, mixer, amplifier, speaker, pa_speaker. */
    public static List<Port> ports(String device) {
        List<Port> p = new ArrayList<>();
        switch (device) {
            case "receiver" -> p.add(new Port("OUT", Dir.OUT, Face.BACK, 0, 7.0, 9.0, 1.2, 3.4, 13.0));
            case "stage_box" -> {
                for (int i = 0; i < 8; i++) {
                    double u = 1.5 + (i % 4) * 3.4, h = i < 4 ? 10.0 : 5.5;
                    p.add(new Port("CH " + (i + 1), Dir.IN, Face.FRONT, i, u, u + 2.4, h, h + 2.4, 14.0));
                }
                p.add(new Port("SNAKE", Dir.OUT, Face.FRONT, 0, 6.0, 10.0, 1.0, 4.0, 14.0));
            }
            case "stage_box_16" -> {
                for (int i = 0; i < 16; i++) {
                    double u = 0.8 + (i % 8) * 1.8, h = i < 8 ? 11.0 : 7.5;
                    p.add(new Port("CH " + (i + 1), Dir.IN, Face.FRONT, i, u, u + 1.4, h, h + 1.4, 14.0));
                }
                p.add(new Port("SNAKE", Dir.OUT, Face.FRONT, 0, 6.0, 10.0, 1.0, 4.0, 14.0));
            }
            case "stand_mic", "gooseneck_mic", "choir_mic" -> p.add(new Port("OUT", Dir.OUT, Face.ANY, 0, 0, 16, 0, 16, 8.0));
            case "media_deck", "video_capture" -> p.add(new Port("OUT", Dir.OUT, Face.BACK, 0, 6.5, 9.5, 2.0, 5.0, 16.0));
            case "outlet" -> {
                // four sockets on the plate; each can take a cable in or send one on
                int n = 0;
                for (double h : new double[] {9.0, 4.5}) {
                    for (double u : new double[] {4.0, 9.0}) {
                        p.add(new Port("S" + (n + 1), Dir.BOTH, Face.FRONT, n, u, u + 3.0, h, h + 3.0, 14.0));
                        // the same line on the back of the plate, reached through the hole in the wall
                        p.add(new Port("S" + (n + 1) + " rear", Dir.BOTH, Face.BACK, n + 4, u, u + 3.0, h, h + 3.0, 16.0));
                        n++;
                    }
                }
            }
            case "mixer", "mixer24" -> {
                MixerLayout L = MixerLayout.of(device);
                // on the rear side facing the stage, behind each channel strip, so cables don't hang in
                // front of the operator (ST1 is the built-in USB player: no socket)
                for (int i = 0; i < L.strips; i++) {
                    if (i == L.usbStrip) {
                        continue;
                    }
                    double u = L.stripU(i);
                    p.add(new Port(i < L.mono ? "IN " + (i + 1) : "IN " + L.stripName(i), Dir.IN, Face.BACK, i, u - 1.1, u + 1.1, 2.4, 5.6, MixerLayout.DEPTH));
                }
                if (L.aux == 2) {
                    String[] outs = {"MAIN L", "MAIN R", "AUX 1", "AUX 2"};
                    double[] us = {45.1, 47.0, 39.3, 41.2};
                    for (int b = 0; b < 4; b++) {
                        p.add(new Port(outs[b], Dir.OUT, Face.BACK, b, L.width - 48 + us[b] - 0.9, L.width - 48 + us[b] + 0.9, 2.4, 5.6, MixerLayout.DEPTH));
                    }
                } else {
                    // VS-24: MAIN L/R and AUX OUT 1-8 in two rows of five behind the master section,
                    // one AUX OUT per performer's wedge or in-ear transmitter
                    for (int b = 0; b < 2 + L.aux; b++) {
                        String name = b == 0 ? "MAIN L" : b == 1 ? "MAIN R" : "AUX " + (b - 1);
                        double u = 65.6 + (b % 5) * 2.9, h = b < 5 ? 4.6 : 1.0;
                        p.add(new Port(name, Dir.OUT, Face.BACK, b, u, u + 1.8, h, h + 2.4, MixerLayout.DEPTH));
                    }
                }
            }
            case "amplifier", "graphic_eq", "compressor", "di_box", "fx_processor", "crossover" -> {
                p.add(new Port("IN A", Dir.IN, Face.BACK, 0, 2.0, 4.6, 9.5, 12.5, 16.0));
                p.add(new Port("IN B", Dir.IN, Face.BACK, 1, 5.2, 7.8, 9.5, 12.5, 16.0));
                for (int i = 0; i < 4; i++) {
                    double u = 6.5 + i * 2.3;
                    p.add(new Port("OUT " + (i + 1), Dir.OUT, Face.BACK, i, u, u + 1.9, 3.0, 6.0, 16.0));
                }
            }
            case "speaker", "floor_wedge", "subwoofer", "flown_array" -> p.add(new Port("INPUT", Dir.IN, Face.BACK, 0, 6.5, 9.5, 2.5, 5.5, 16.0));
            case "iem_transmitter" -> p.add(new Port("INPUT", Dir.IN, Face.BACK, 0, 6.5, 9.5, 1.0, 4.0, 13.0));
            case "intercom_station" -> p.add(new Port("PGM IN", Dir.IN, Face.BACK, 0, 6.5, 9.5, 1.5, 4.5, 16.0));
            case "pa_speaker" -> p.add(new Port("INPUT", Dir.IN, Face.BACK, 0, 6.0, 10.0, 2.0, 6.0, 15.0));
            case "concert_speaker" -> p.add(new Port("INPUT", Dir.IN, Face.BACK, 0, 6.0, 10.0, 2.0, 6.0, 32.0));
            default -> {
            }
        }
        return p;
    }

    /** The socket at panel point (u, h) on the given face, or null. */
    public static Port at(String device, Face face, double u, double h) {
        for (Port port : ports(device)) {
            if ((port.face() == face || port.face() == Face.ANY) && port.contains(u, h)) {
                return port;
            }
        }
        return null;
    }

    public static Port byIndex(String device, Dir wanted, int index) {
        for (Port port : ports(device)) {
            boolean ok = wanted == Dir.IN ? port.acceptsIn() : port.givesOut();
            if (ok && port.index() == index) {
                return port;
            }
        }
        return null;
    }

    /** Speaker rear panel: power switch and coverage knob (panel units, back face). */
    /**
     * The speaker's rear panel (power switch and coverage knob), sized to each cabinet: a full-height
     * speaker has it high up, the low floor wedge and the small in-ear transmitter lower down.
     */
    public record SpeakerPanel(double switchU0, double switchU1, double switchH0, double switchH1,
                               double knobU, double knobH, double knobR, double depth, double ledU, double ledH) {

        private static final SpeakerPanel TALL = new SpeakerPanel(2.5, 4.5, 9.0, 12.0, 11.0, 10.5, 1.8, 16.0, 13.8, 13.4);
        private static final SpeakerPanel WEDGE = new SpeakerPanel(2.5, 4.5, 5.0, 8.0, 11.5, 6.3, 1.5, 16.0, 14.4, 8.2);
        private static final SpeakerPanel IEM = new SpeakerPanel(2.5, 4.5, 1.6, 4.4, 11.5, 2.8, 1.3, 13.0, 14.0, 4.2);

        /** In-ear transmitter front: channel display, then the - and + buttons (u ranges, height 1.2-3.6). */
        public static final double IEM_DISPLAY_U0 = 2.4, IEM_DISPLAY_U1 = 8.6, IEM_FRONT_H0 = 1.2, IEM_FRONT_H1 = 3.6;
        public static final double IEM_DOWN_U0 = 9.4, IEM_UP_U0 = 11.8, IEM_BUTTON_W = 1.9, IEM_FRONT_DEPTH = 3.0;

        public static SpeakerPanel of(String deviceKey) {
            return switch (deviceKey) {
                case "floor_wedge" -> WEDGE;
                case "iem_transmitter" -> IEM;
                case "intercom_station" -> new SpeakerPanel(2.5, 4.5, 3.6, 6.6, 12.0, 4.6, 1.4, 16.0, 14.6, 7.2);
                case "pa_speaker" -> new SpeakerPanel(2.5, 4.5, 9.0, 12.0, 11.0, 10.5, 1.8, 15.0, 13.8, 13.4);
                case "concert_speaker" -> new SpeakerPanel(2.5, 4.5, 9.0, 12.0, 11.0, 10.5, 1.8, 32.0, 13.8, 13.4);
                default -> TALL;
            };
        }

        public boolean onSwitch(double u, double h) {
            return u >= switchU0 && u <= switchU1 && h >= switchH0 && h <= switchH1;
        }

        public boolean onKnob(double u, double h) {
            return Math.hypot(u - knobU, h - knobH) <= knobR + 0.4;
        }
    }
}
