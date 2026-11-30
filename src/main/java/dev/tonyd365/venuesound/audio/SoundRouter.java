package dev.tonyd365.venuesound.audio;

import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import dev.tonyd365.venuesound.VenueSound;
import dev.tonyd365.venuesound.VenueSoundVoicechatPlugin;
import dev.tonyd365.venuesound.item.WirelessMicItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds the snapshots of every device and feeds audio from voice chat and media players through
 * the {@link SignalEngine} to the speakers' voice chat channels.
 */
public final class SoundRouter {

    /** How far a wireless mic reaches its receivers, in blocks. */
    public static final double WIRELESS_RANGE = 1024.0D;
    /** How close a player must stand to a stand mic to be picked up, in blocks. */
    public static final double STAND_MIC_RANGE = 3.0D;

    private static final SoundRouter INSTANCE = new SoundRouter();

    public static SoundRouter get() {
        return INSTANCE;
    }

    private final Map<DimPos, RouterState.Node> nodes = new ConcurrentHashMap<>();
    private final Map<DimPos, SpeakerOutput> outputs = new ConcurrentHashMap<>();
    private final Map<UUID, OpusDecoder> decoders = new ConcurrentHashMap<>();
    private final SignalEngine<RouterState.Node> engine = new SignalEngine<>();
    {
        engine.setMeter((console, strip, input, l, r) ->
                dev.tonyd365.venuesound.net.MeterPackets.report(console.pos(), strip, input, l, r));
    }

    /** The engine's view of the snapshots. */
    private final SignalEngine.Graph<RouterState.Node> graph = new SignalEngine.Graph<>() {
        @Override
        public NodeKind kind(RouterState.Node node) {
            return node.kind();
        }

        @Override
        public List<SignalEngine.Edge<RouterState.Node>> outputs(RouterState.Node node) {
            List<SignalEngine.Edge<RouterState.Node>> edges = new ArrayList<>(node.outputs().size());
            for (RouterState.Out o : node.outputs()) {
                RouterState.Node target = nodes.get(o.target());
                if (target != null) {
                    edges.add(new SignalEngine.Edge<>(target, o.fromPort(), o.toPort(), o.gain()));
                }
            }
            return edges;
        }

        @Override
        public float param(RouterState.Node console, String key) {
            return console.mixer() == null ? 0F : console.mixer().get(key);
        }

        @Override
        public boolean multichannel(RouterState.Node node) {
            return node.kind() == NodeKind.OUTLET && node.channel() == 1;
        }

        @Override
        public boolean condenser(RouterState.Node node) {
            return node.kind() == NodeKind.STAND_MIC && node.channel() == 1;
        }

        @Override
        public int inputSlot(RouterState.Node console, RouterState.Node upstream) {
            return console.mixer() == null ? -1 : console.mixer().slotOf(upstream.pos());
        }

        @Override
        public float ampLevel(RouterState.Node amp) {
            return amp.ampLevel();
        }

        @Override
        public boolean speakerOn(RouterState.Node speaker) {
            return speaker.range() > 0;
        }

        @Override
        public Object id(RouterState.Node node) {
            return node.pos();
        }
    };

    private SoundRouter() {
    }

    // ------------------------------------------------------------------ wired microphones

    /** A wired mic a player carries, whose cable ends in input {@code toPort} of {@code target}. */
    public record WiredMic(java.util.UUID player, DimPos target, int toPort, boolean phantom, float gain) {
    }

    private volatile Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, List<WiredMic>> wired = Map.of();

    public List<WiredMic> wiredMics(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim) {
        return wired.getOrDefault(dim, List.of());
    }

    /** Replaces the wired mics of one dimension (server thread). */
    public void setWiredMics(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, List<WiredMic> mics) {
        List<WiredMic> old = wired.get(dim);
        if ((old == null ? List.of() : old).equals(mics)) {
            return;
        }
        Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, List<WiredMic>> next = new HashMap<>(wired);
        next.put(dim, List.copyOf(mics));
        wired = Map.copyOf(next);
    }

    /**
     * Where a player's wired mic sits in the device graph: a position no block can have (y =
     * -2048), stable per player, so a console remembers which input the mic is plugged into.
     */
    public static net.minecraft.core.BlockPos micPos(java.util.UUID player) {
        int x = (int) (player.getMostSignificantBits() & 0xFFFFFF) - 0x800000;
        int z = (int) (player.getLeastSignificantBits() & 0xFFFFFF) - 0x800000;
        return new net.minecraft.core.BlockPos(x, -2048, z);
    }

    // ------------------------------------------------------------------ registry (server thread)

    public void put(ServerLevel level, RouterState.Node node) {
        RouterState.Node previous = nodes.put(node.pos(), node);
        if (node.kind() == NodeKind.SPEAKER) {
            SpeakerOutput output = outputs.get(node.pos());
            if (output == null) {
                outputs.put(node.pos(), new SpeakerOutput(level, node.pos(), node.range(), node.heightOff()));
            } else if (previous != null && previous.range() != node.range()) {
                output.setRange(node.range());
            }
            outputs.get(node.pos()).setChannel(node.channel());
        }
    }

    public void remove(DimPos pos) {
        nodes.remove(pos);
        SpeakerOutput output = outputs.remove(pos);
        if (output != null) {
            output.close();
        }
    }

    @Nullable
    public RouterState.Node node(DimPos pos) {
        return nodes.get(pos);
    }

    public void clear() {
        nodes.clear();
        outputs.values().forEach(SpeakerOutput::close);
        outputs.clear();
        decoders.values().forEach(OpusDecoder::close);
        decoders.clear();
        engine.clear();
    }

    // ------------------------------------------------------------------ voice chat (voice thread)

    public void onMicrophonePacket(MicrophonePacketEvent event) {
        try {
            routeMicrophone(event);
        } catch (Exception e) {
            VenueSound.LOGGER.error("Failed to route microphone packet", e);
        }
    }

    private void routeMicrophone(MicrophonePacketEvent event) {
        VoicechatServerApi api = VenueSoundVoicechatPlugin.serverApi();
        VoicechatConnection connection = event.getSenderConnection();
        if (api == null || connection == null) {
            return;
        }
        if (!(connection.getPlayer().getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        UUID talker = player.getUUID();
        routeIntercom(api, player, event.getPacket());
        byte[] opus = event.getPacket().getOpusEncodedData();
        OpusDecoder decoder = decoders.computeIfAbsent(talker, k -> api.createDecoder());
        if (opus == null || opus.length == 0) {
            decoder.resetState();
            return;
        }
        int micChannel = WirelessMicItem.activeChannel(player);
        List<RouterState.Node> sources = new ArrayList<>();
        double wirelessSqr = WIRELESS_RANGE * WIRELESS_RANGE;
        double standSqr = STAND_MIC_RANGE * STAND_MIC_RANGE;
        for (RouterState.Node node : nodes.values()) {
            if (!node.pos().dimension().equals(player.level().dimension())) {
                continue;
            }
            double distSqr = node.pos().distanceSqrTo(player.getX(), player.getY(), player.getZ());
            if (node.kind() == NodeKind.RECEIVER && micChannel > 0 && node.channel() == micChannel && distSqr <= wirelessSqr) {
                sources.add(node);
            } else if (node.kind() == NodeKind.STAND_MIC && distSqr <= (node.range() > 0 ? node.range() * (double) node.range() : standSqr)) {
                sources.add(node);
            }
        }
        List<WiredMic> mine = wired.getOrDefault(player.level().dimension(), List.of());
        for (WiredMic mic : mine) {
            if (mic.player().equals(talker) && mic.phantom()) {
                // a condenser on a cable: silent unless the console input it reaches has +48V on
                sources.add(new RouterState.Node(new DimPos(player.level().dimension(), micPos(talker)), NodeKind.STAND_MIC,
                        List.of(new RouterState.Out(mic.target(), 0, mic.toPort(), mic.gain())), 1, null, 0F, 0, 0.5D));
            }
        }
        if (sources.isEmpty()) {
            return;
        }
        short[] pcm = decoder.decode(opus);
        Map<DimPos, List<float[]>> perSpeaker = new HashMap<>();
        for (RouterState.Node source : sources) {
            engine.route(graph, source, talker, pcm, collect(perSpeaker));
        }
        deliver(talker, perSpeaker);
    }

    // ------------------------------------------------------------------ intercom (voice thread)

    /**
     * A crew member with TALK on: their voice goes straight to everyone else carrying a beltpack on
     * the same channel (A or B), as long as both are within the coverage of a powered intercom base
     * station in the same dimension. It never reaches the console or the speakers.
     */
    private void routeIntercom(VoicechatServerApi api, ServerPlayer player, de.maxhenkel.voicechat.api.packets.MicrophonePacket packet) {
        net.minecraft.world.item.ItemStack pack = dev.tonyd365.venuesound.item.IntercomBeltpackItem.carried(player);
        if (pack == null || !dev.tonyd365.venuesound.item.IntercomBeltpackItem.isTalking(pack)) {
            return;
        }
        int channel = dev.tonyd365.venuesound.item.IntercomBeltpackItem.getChannel(pack);
        List<RouterState.Node> stations = new ArrayList<>();
        for (RouterState.Node node : nodes.values()) {
            if (node.kind() == NodeKind.SPEAKER && node.heightOff() <= SpeakerOutput.INTERCOM && node.range() > 0
                    && node.pos().dimension().equals(player.level().dimension())) {
                stations.add(node);
            }
        }
        if (stations.isEmpty() || !covered(stations, player)) {
            return;
        }
        de.maxhenkel.voicechat.api.packets.StaticSoundPacket out = packet.toStaticSoundPacket();
        for (ServerPlayer listener : player.server.getPlayerList().getPlayers()) {
            if (listener == player || listener.level() != player.level() || !covered(stations, listener)) {
                continue;
            }
            net.minecraft.world.item.ItemStack theirs = dev.tonyd365.venuesound.item.IntercomBeltpackItem.carried(listener);
            if (theirs == null || dev.tonyd365.venuesound.item.IntercomBeltpackItem.getChannel(theirs) != channel) {
                continue;
            }
            VoicechatConnection to = api.getConnectionOf(listener.getUUID());
            if (to != null) {
                api.sendStaticSoundPacketTo(to, out);
            }
        }
    }

    private static boolean covered(List<RouterState.Node> stations, ServerPlayer p) {
        for (RouterState.Node s : stations) {
            if (s.pos().distanceSqrTo(p.getX(), p.getY(), p.getZ()) <= (double) s.range() * s.range()) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ media (media thread)

    public void routeMedia(DimPos deck, UUID stream, short[] pcm) {
        RouterState.Node node = nodes.get(deck);
        if (node == null) {
            return;
        }
        Map<DimPos, List<float[]>> perSpeaker = new HashMap<>();
        engine.route(graph, node, stream, pcm, collect(perSpeaker));
        deliver(stream, perSpeaker);
    }

    public void routeIntoConsole(DimPos console, int slot, UUID stream, short[] pcm) {
        RouterState.Node node = nodes.get(console);
        if (node == null || node.kind() != NodeKind.MIXER) {
            return;
        }
        Map<DimPos, List<float[]>> perSpeaker = new HashMap<>();
        engine.routeIntoConsole(graph, node, slot, stream, pcm, collect(perSpeaker));
        deliver(stream, perSpeaker);
    }

    private static SignalEngine.Sink<RouterState.Node> collect(Map<DimPos, List<float[]>> perSpeaker) {
        return (speaker, frame) -> perSpeaker.computeIfAbsent(speaker.pos(), k -> new ArrayList<>()).add(frame);
    }

    private void deliver(UUID stream, Map<DimPos, List<float[]>> perSpeaker) {
        for (Map.Entry<DimPos, List<float[]>> e : perSpeaker.entrySet()) {
            SpeakerOutput output = outputs.get(e.getKey());
            if (output == null) {
                continue;
            }
            List<float[]> frames = e.getValue();
            float[] sum = new float[frames.get(0).length];
            for (float[] f : frames) {
                for (int i = 0; i < sum.length && i < f.length; i++) {
                    sum[i] += f[i];
                }
            }
            output.push(stream, ConsoleDsp.toPcm(sum));
        }
    }

    /** Speakers a device currently reaches, for display. */
    public int countSpeakers(DimPos from) {
        RouterState.Node node = nodes.get(from);
        if (node == null) {
            return 0;
        }
        Set<DimPos> found = new HashSet<>();
        countSpeakers(node, found, new HashSet<>(), 0);
        return found.size();
    }

    private void countSpeakers(RouterState.Node from, Set<DimPos> found, Set<DimPos> visited, int depth) {
        if (depth > 32 || !visited.add(from.pos())) {
            return;
        }
        for (RouterState.Out o : from.outputs()) {
            RouterState.Node next = nodes.get(o.target());
            if (next == null) {
                continue;
            }
            if (next.kind() == NodeKind.SPEAKER) {
                found.add(next.pos());
            } else {
                countSpeakers(next, found, visited, depth + 1);
            }
        }
    }
}
