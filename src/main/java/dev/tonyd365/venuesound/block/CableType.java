package dev.tonyd365.venuesound.block;

import dev.tonyd365.venuesound.audio.NodeKind;
import org.jetbrains.annotations.Nullable;

/**
 * The kinds of cable, each with the plugs real cables have. A cable plugs into a socket only if
 * the socket takes its plug (see {@link PortLayout.Connector}): XLR into XLR and combo sockets,
 * TRS into TRS and combo sockets, Speakon only into amplifier outputs and passive speakers, the
 * multicore snake from a stage box into console inputs. Each type also has its own reach and
 * colour.
 */
public enum CableType {
    /** 6.35 mm TRS line / instrument cable: a jack plug on both ends. */
    AUDIO("audio_cable", 64, 0x16161A, 0.035F, C.TRS, true, C.TRS, true, 24),
    /** XLR mic cable: female end into an output (male pins), male end into an input. */
    XLR("xlr_cable", 96, 0x2B3A55, 0.035F, C.XLR, false, C.XLR, true, 32),
    SPEAKER("speaker_cable", 96, 0xD9822B, 0.045F, C.SPEAKON, true, C.SPEAKON, true, 32),
    SNAKE("snake_cable", 128, 0x23262B, 0.07F, C.MULTIPIN, false, C.MULTIPIN, true, 48),
    /** A long XLR cable on a drum. */
    REEL("cable_reel", 128, 0xE0B526, 0.035F, C.XLR, false, C.XLR, true, 64),
    /** TRS extension: a jack socket on one end, a jack plug on the other. */
    TRS_EXTENSION("trs_extension", 64, 0x3A3A40, 0.035F, C.TRS, false, C.TRS, true, 12),
    /** Short XLR extension / patch cable. */
    XLR_EXTENSION("xlr_extension", 96, 0x4A5A75, 0.035F, C.XLR, false, C.XLR, true, 8),
    // ---- the same cables at a quarter of the length
    SHORT_AUDIO("short_audio_cable", 16, 0x16161A, 0.035F, C.TRS, true, C.TRS, true, 6),
    SHORT_XLR("short_xlr_cable", 24, 0x2B3A55, 0.035F, C.XLR, false, C.XLR, true, 8),
    SHORT_SPEAKER("short_speaker_cable", 24, 0xD9822B, 0.045F, C.SPEAKON, true, C.SPEAKON, true, 8),
    SHORT_SNAKE("short_snake_cable", 32, 0x23262B, 0.07F, C.MULTIPIN, false, C.MULTIPIN, true, 12),
    SHORT_REEL("short_cable_reel", 32, 0xE0B526, 0.035F, C.XLR, false, C.XLR, true, 16),
    // ---- adapters: rigid, two heads back to back
    /** XLR female to 1/4" TRS male. */
    ADAPTER_XLR_TRS("adapter_xlr_trs", 1, 0x9AA0A8, 0.03F, C.XLR, false, C.TRS, true, 0),
    /** 1/4" TRS female to XLR male. */
    ADAPTER_TRS_XLR("adapter_trs_xlr", 1, 0x9AA0A8, 0.03F, C.TRS, false, C.XLR, true, 0),
    /** XLR male-male turnaround (gender changer). */
    ADAPTER_XLR_MM("adapter_xlr_mm", 1, 0x9AA0A8, 0.03F, C.XLR, true, C.XLR, true, 0),
    /** XLR female-female turnaround (barrel coupler). */
    ADAPTER_XLR_FF("adapter_xlr_ff", 1, 0x9AA0A8, 0.03F, C.XLR, false, C.XLR, false, 0),
    /** Speakon female to 1/4" TRS male. */
    ADAPTER_SPEAKON_TRS("adapter_speakon_trs", 1, 0x2A2A2E, 0.03F, C.SPEAKON, false, C.TRS, true, 0),
    /** 1/4" TRS female to Speakon male. */
    ADAPTER_TRS_SPEAKON("adapter_trs_speakon", 1, 0x2A2A2E, 0.03F, C.TRS, false, C.SPEAKON, true, 0),
    /** Speakon coupler (female-female): joins two speaker cables. */
    SPEAKON_COUPLER("speakon_coupler", 1, 0x2A2A2E, 0.03F, C.SPEAKON, false, C.SPEAKON, false, 0);

    private interface C {
        PortLayout.Connector XLR = PortLayout.Connector.XLR, TRS = PortLayout.Connector.TRS, SPEAKON = PortLayout.Connector.SPEAKON,
                MULTIPIN = PortLayout.Connector.MULTIPIN;
    }

    /** Item id without the namespace. */
    public final String id;
    /** Longest single run of the old clip-routed cables, in blocks (legacy links). */
    public final int maxLength;
    /** Colour in the world, 0xRRGGBB. */
    public final int rgb;
    /** Half the drawn thickness, in blocks. */
    public final float halfWidth;
    /** The plug on end 0 (kept for older code: the plug the cable is named after). */
    public final PortLayout.Connector plug;
    /** Connector of each end. */
    private final PortLayout.Connector[] ends;
    /** Whether each end is male (pins / jack plug) or female (socket). */
    private final boolean[] male;
    /** Physical length of the rope, in blocks; 0 for an adapter. */
    public final float length;

    CableType(String id, int maxLength, int rgb, float halfWidth, PortLayout.Connector end0, boolean male0,
              PortLayout.Connector end1, boolean male1, float length) {
        this.id = id;
        this.maxLength = maxLength;
        this.rgb = rgb;
        this.halfWidth = halfWidth;
        this.plug = end0;
        this.ends = new PortLayout.Connector[]{end0, end1};
        this.male = new boolean[]{male0, male1};
        this.length = length;
    }

    public PortLayout.Connector connector(int end) {
        return ends[end];
    }

    public boolean male(int end) {
        return male[end];
    }

    /** The multicore snake, of either length. */
    public boolean snake() {
        return this == SNAKE || this == SHORT_SNAKE;
    }

    /** A rigid adapter rather than a length of cable. */
    public boolean adapter() {
        return length <= 0;
    }

    /** Whether end {@code end} plugs into a socket of connector {@code socket} and gender {@code socketMale}. */
    public boolean endFits(int end, PortLayout.Connector socket, boolean socketMale) {
        return socket.takes(ends[end]) && (socket == PortLayout.Connector.ANY || socketMale != male[end]);
    }

    /** Whether end {@code a} of this cable mates with end {@code b} of {@code other} (male into female, same connector). */
    public boolean mates(int a, CableType other, int b) {
        return ends[a] == other.ends[b] && male[a] != other.male[b];
    }

    public static CableType byId(String id) {
        for (CableType t : values()) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return AUDIO;
    }

    /** Whether this cable's plug goes into a socket of the given connector. */
    public boolean fits(PortLayout.Connector socket) {
        return socket.takes(plug);
    }

    /** The multicore snake fans out into a console (or a wall outlet), nothing else: a message key, or null. */
    @Nullable
    public String refuseTarget(NodeKind toKind) {
        return snake() && toKind != NodeKind.MIXER && toKind != NodeKind.OUTLET ? "message.venuesound.cable_snake_only" : null;
    }
}
