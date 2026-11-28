package dev.tonyd365.venuesound.client;

import dev.tonyd365.venuesound.VenueSound;
import dev.tonyd365.venuesound.audio.DimPos;
import dev.tonyd365.venuesound.audio.MediaDecoder;
import dev.tonyd365.venuesound.audio.NodeKind;
import dev.tonyd365.venuesound.audio.RouterState;
import dev.tonyd365.venuesound.audio.SignalEngine;
import dev.tonyd365.venuesound.block.AudioNodeBlockEntity;
import dev.tonyd365.venuesound.block.MixerBlockEntity;
import dev.tonyd365.venuesound.block.VideoCaptureBlockEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Area sound capture, all on this client: a sound that would play inside a capture zone cabled
 * into a console is muted at its source, decoded to PCM, run through the strip the zone feeds
 * ({@link SignalEngine}: gain, EQ, processors, fader, mute, amp) and played from every speaker it
 * reaches, positioned at the speaker with its own distance roll-off. Our speaker output goes
 * straight to OpenAL, never through Minecraft's sound engine, so it is never captured again.
 */
public final class AreaCapture {

    private static final int RATE = MediaDecoder.SAMPLE_RATE;
    private static final int FRAME = RATE / 50; // 20 ms

    /** Something feeding a capture block: a Minecraft sound or a live PCM feed (WATERMeDIA). */
    private abstract static class Source {
        final Object id = new Object();
        final DimPos capture;
        volatile boolean done;

        Source(DimPos capture) {
            this.capture = capture;
        }

        /** Fills one 48 kHz mono frame; false when the source has ended. */
        abstract boolean read(float[] out);
    }

    /** A decoded Minecraft sound. */
    private static final class McSource extends Source {
        final SoundInstance instance;
        final AudioStream stream;
        final float step;
        float volume;
        private float[] buf = new float[0];
        private int len;
        private double pos;
        private boolean eof;

        McSource(DimPos capture, SoundInstance instance, AudioStream stream, float volume) {
            super(capture);
            this.instance = instance;
            this.stream = stream;
            this.volume = volume;
            float pitch = Math.max(0.5F, Math.min(2F, instance.getPitch()));
            this.step = stream.getFormat().getSampleRate() * pitch / RATE;
        }

        @Override
        boolean read(float[] out) {
            int need = (int) Math.ceil(pos + FRAME * step) + 2;
            while (len < need && !eof) {
                decode();
            }
            if (len < 2 && eof) {
                return false;
            }
            for (int i = 0; i < FRAME; i++) {
                int a = (int) pos;
                if (a + 1 >= len) {
                    out[i] = 0;
                } else {
                    float t = (float) (pos - a);
                    out[i] = (buf[a] * (1 - t) + buf[a + 1] * t) * volume;
                }
                pos += step;
            }
            int drop = Math.min((int) pos, len);
            System.arraycopy(buf, drop, buf, 0, len - drop);
            len -= drop;
            pos -= drop;
            return !(eof && len < 2);
        }

        private void decode() {
            try {
                AudioFormat f = stream.getFormat();
                ByteBuffer b = stream.read(16384);
                if (b == null || !b.hasRemaining()) {
                    eof = true;
                    return;
                }
                int ch = Math.max(1, f.getChannels());
                b.order(f.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
                boolean eight = f.getSampleSizeInBits() == 8;
                int frames = b.remaining() / (ch * (eight ? 1 : 2));
                if (len + frames > buf.length) {
                    buf = java.util.Arrays.copyOf(buf, (len + frames) * 2);
                }
                for (int i = 0; i < frames; i++) {
                    float s = 0;
                    for (int c = 0; c < ch; c++) {
                        s += eight ? (b.get() - 128) * 256F : b.getShort();
                    }
                    buf[len++] = s / ch;
                }
            } catch (Exception e) {
                eof = true;
            }
        }
    }

    /** Live PCM pushed by another thread (a VLC audio callback). */
    public static final class Feed extends Source {
        private final ArrayDeque<float[]> queue = new ArrayDeque<>();
        private float[] cur;
        private int at;
        private volatile float volume = 1F;

        Feed(DimPos capture) {
            super(capture);
        }

        public void setVolume(float volume) {
            this.volume = volume;
        }

        /** Interleaved signed 16-bit little-endian samples at 48 kHz. */
        public void push(byte[] data, int channels) {
            int frames = data.length / (2 * channels);
            float[] mono = new float[frames];
            ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < frames; i++) {
                float s = 0;
                for (int c = 0; c < channels; c++) {
                    s += b.getShort();
                }
                mono[i] = s / channels;
            }
            synchronized (queue) {
                if (queue.size() < 100) {
                    queue.add(mono);
                }
            }
        }

        public void close() {
            done = true;
        }

        public boolean done() {
            return done;
        }

        @Override
        boolean read(float[] out) {
            float v = volume;
            synchronized (queue) {
                for (int i = 0; i < out.length; i++) {
                    if (cur == null || at >= cur.length) {
                        cur = queue.poll();
                        at = 0;
                        if (cur == null) {
                            java.util.Arrays.fill(out, i, out.length, 0F);
                            break;
                        }
                    }
                    out[i] = cur[at++] * v;
                }
            }
            return !done;
        }
    }

    private static final Map<Object, Source> SOURCES = new ConcurrentHashMap<>();
    private static final Map<SoundInstance, McSource> BY_INSTANCE = new ConcurrentHashMap<>();
    private static final java.util.Set<SoundInstance> PENDING = ConcurrentHashMap.newKeySet();
    /** Client copies of every device reachable from a cabled capture block, rebuilt each tick. */
    private static volatile Map<DimPos, RouterState.Node> nodes = Map.of();
    private static volatile Vec3 listener = Vec3.ZERO;
    private static final SignalEngine<RouterState.Node> ENGINE = new SignalEngine<>();
    static {
        // captured sound is mixed here on the client, so it drives this console's meters directly
        // (the server never hears it, and its meter packets only carry what it routes itself)
        ENGINE.setMeter((console, strip, input, l, r) -> {
            float[] levels = new float[2 + dev.tonyd365.venuesound.block.MixerLayout.MAX_STRIPS];
            levels[0] = Math.min(1F, l);
            levels[1] = Math.min(1F, r);
            if (strip >= 0 && strip < dev.tonyd365.venuesound.block.MixerLayout.MAX_STRIPS) {
                levels[2 + strip] = Math.min(1F, input);
            }
            ConsoleMeters.update(console.pos().pos(), levels);
            if (input > 0.0005F) {
                AreaCapture.METERED.incrementAndGet();
            }
        });
    }
    private static final Map<DimPos, SpeakerVoice> VOICES = new HashMap<>();
    private static Thread thread;

    /** For the self-test: sounds captured, frames sent to speakers. */
    public static final AtomicInteger CAPTURED = new AtomicInteger();
    public static final AtomicInteger FRAMES_OUT = new AtomicInteger();
    /** For the self-test: frames that moved a console meter. */
    public static final AtomicInteger METERED = new AtomicInteger();

    private AreaCapture() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(AreaCapture::tick);
    }

    // ------------------------------------------------------------------ zones

    /** The cabled capture block whose zone holds {@code at}, or null. */
    @Nullable
    public static VideoCaptureBlockEntity zoneAt(Level level, Vec3 at) {
        for (VideoCaptureBlockEntity cap : VideoCaptureBlockEntity.CLIENT) {
            AABB zone = cap.zone();
            if (cap.getLevel() == level && zone != null && !cap.getLinks().isEmpty() && zone.inflate(0.01).contains(at)) {
                return cap;
            }
        }
        return null;
    }

    /**
     * Called from SoundEngine.play: true when the sound was taken over (the caller cancels the
     * original). Must never throw.
     */
    public static boolean capture(SoundInstance s, SoundManager manager, SoundBufferLibrary library) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || VideoCaptureBlockEntity.CLIENT.isEmpty() || s.isRelative()
                    || VenueSound.MOD_ID.equals(s.getLocation().getNamespace())) {
                return false;
            }
            VideoCaptureBlockEntity cap = zoneAt(mc.level, new Vec3(s.getX(), s.getY(), s.getZ()));
            if (cap == null || s.resolve(manager) == null) {
                return false;
            }
            Sound sound = s.getSound();
            if (sound == null || sound == SoundManager.EMPTY_SOUND) {
                return false;
            }
            DimPos dp = cap.dimPos();
            float volume = s.getVolume() * mc.options.getSoundSourceVolume(s.getSource());
            CAPTURED.incrementAndGet();
            PENDING.add(s);
            library.getStream(sound.getPath(), s.isLooping()).thenAccept(stream -> {
                McSource src = new McSource(dp, s, stream, volume);
                if (PENDING.remove(s) && BY_INSTANCE.putIfAbsent(s, src) == null) {
                    SOURCES.put(src.id, src);
                    ensureThread();
                } else {
                    closeQuietly(stream);
                }
            }).exceptionally(e -> {
                PENDING.remove(s);
                return null;
            });
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Called from SoundEngine.stop(instance). */
    public static void stop(SoundInstance s) {
        PENDING.remove(s);
        McSource src = BY_INSTANCE.remove(s);
        if (src != null) {
            src.done = true;
        }
    }

    public static boolean isCaptured(SoundInstance s) {
        return PENDING.contains(s) || BY_INSTANCE.containsKey(s);
    }

    /** A live feed into the capture block at {@code capture} (closed by the caller). */
    public static Feed openFeed(DimPos capture) {
        Feed f = new Feed(capture);
        SOURCES.put(f.id, f);
        ensureThread();
        return f;
    }

    // ------------------------------------------------------------------ client tick

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            if (!SOURCES.isEmpty()) {
                SOURCES.values().forEach(s -> s.done = true);
            }
            nodes = Map.of();
            return;
        }
        listener = mc.player.getEyePosition();
        for (McSource s : BY_INSTANCE.values()) {
            if (s.instance instanceof TickableSoundInstance t) {
                t.tick();
                if (t.isStopped()) {
                    stop(s.instance);
                }
            }
        }
        if (SOURCES.isEmpty()) {
            return;
        }
        Map<DimPos, RouterState.Node> map = new HashMap<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        for (VideoCaptureBlockEntity cap : VideoCaptureBlockEntity.CLIENT) {
            if (cap.getLevel() == mc.level) {
                todo.add(cap.getBlockPos());
            }
        }
        while (!todo.isEmpty() && map.size() < 512) {
            if (!(mc.level.getBlockEntity(todo.poll()) instanceof AudioNodeBlockEntity be)) {
                continue;
            }
            DimPos dp = be.dimPos();
            if (map.containsKey(dp)) {
                continue;
            }
            map.put(dp, be.clientSnapshot());
            for (AudioNodeBlockEntity.Link l : be.getLinks()) {
                todo.add(l.target());
            }
        }
        nodes = map;
    }

    // ------------------------------------------------------------------ audio thread

    private static final SignalEngine.Graph<RouterState.Node> GRAPH = new SignalEngine.Graph<>() {
        @Override
        public NodeKind kind(RouterState.Node node) {
            return node.kind();
        }

        @Override
        public List<SignalEngine.Edge<RouterState.Node>> outputs(RouterState.Node node) {
            Map<DimPos, RouterState.Node> n = nodes;
            List<SignalEngine.Edge<RouterState.Node>> edges = new ArrayList<>(node.outputs().size());
            for (RouterState.Out o : node.outputs()) {
                RouterState.Node t = n.get(o.target());
                if (t != null) {
                    edges.add(new SignalEngine.Edge<>(t, o.fromPort(), o.toPort(), o.gain()));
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

    private static synchronized void ensureThread() {
        if (thread != null && thread.isAlive()) {
            return;
        }
        thread = new Thread(AreaCapture::run, "VenueSound area capture");
        thread.setDaemon(true);
        thread.start();
    }

    private static void run() {
        long next = System.nanoTime();
        int idle = 0;
        long context = 0;
        float[] in = new float[FRAME];
        while (idle < 150) {
            next += 20_000_000L;
            long wait = next - System.nanoTime();
            if (wait > 0) {
                try {
                    Thread.sleep(wait / 1_000_000L, (int) (wait % 1_000_000L));
                } catch (InterruptedException e) {
                    return;
                }
            } else if (wait < -200_000_000L) {
                next = System.nanoTime();
            }
            try {
                long ctx = ALC10.alcGetCurrentContext();
                if (ctx != context) {
                    // the sound engine was restarted: old sources belong to the old context
                    VOICES.clear();
                    context = ctx;
                }
                Map<DimPos, float[]> mix = new HashMap<>();
                Map<DimPos, RouterState.Node> n = nodes;
                for (Source s : SOURCES.values()) {
                    boolean alive = !s.done && s.read(in);
                    RouterState.Node cap = n.get(s.capture);
                    if (alive && cap != null) {
                        short[] pcm = new short[FRAME];
                        for (int i = 0; i < FRAME; i++) {
                            pcm[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(in[i])));
                        }
                        ENGINE.route(GRAPH, cap, s.id, pcm, (spk, frame) -> {
                            float[] acc = mix.computeIfAbsent(spk.pos(), k -> new float[FRAME]);
                            for (int i = 0; i < FRAME && i < frame.length; i++) {
                                acc[i] += frame[i];
                            }
                        });
                    }
                    if (!alive) {
                        SOURCES.remove(s.id);
                        if (s instanceof McSource m) {
                            BY_INSTANCE.remove(m.instance, m);
                            closeQuietly(m.stream);
                        }
                    }
                }
                idle = SOURCES.isEmpty() ? idle + 1 : 0;
                if (ctx == 0) {
                    continue;
                }
                for (Map.Entry<DimPos, float[]> e : mix.entrySet()) {
                    RouterState.Node spk = n.get(e.getKey());
                    if (spk != null) {
                        VOICES.computeIfAbsent(e.getKey(), SpeakerVoice::new).play(spk, e.getValue(), listener);
                        FRAMES_OUT.incrementAndGet();
                    }
                }
                VOICES.values().removeIf(SpeakerVoice::reap);
            } catch (Throwable t) {
                VenueSound.LOGGER.debug("area capture frame failed", t);
            }
        }
        VOICES.values().forEach(SpeakerVoice::close);
        VOICES.clear();
        synchronized (AreaCapture.class) {
            thread = null;
        }
        if (!SOURCES.isEmpty()) {
            ensureThread();
        }
    }

    private static void closeQuietly(AudioStream s) {
        try {
            s.close();
        } catch (Exception ignored) {
            // nothing to do
        }
    }

    /** One speaker's OpenAL streaming source at the speaker, with our own linear roll-off. */
    private static final class SpeakerVoice {
        private final int source;
        private int silent;

        SpeakerVoice(DimPos pos) {
            source = AL10.alGenSources();
            AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_FALSE);
            AL10.alSourcef(source, AL10.AL_ROLLOFF_FACTOR, 0F);
        }

        void play(RouterState.Node spk, float[] frame, Vec3 ear) {
            silent = 0;
            BlockPos p = spk.pos().pos();
            double x = p.getX() + 0.5, y = p.getY() + spk.heightOff(), z = p.getZ() + 0.5;
            double d = ear.distanceTo(new Vec3(x, y, z));
            AL10.alSource3f(source, AL10.AL_POSITION, (float) x, (float) y, (float) z);
            AL10.alSourcef(source, AL10.AL_GAIN, (float) Math.max(0, 1 - d / Math.max(1, spk.range())));
            int processed = AL10.alGetSourcei(source, AL10.AL_BUFFERS_PROCESSED);
            for (int i = 0; i < processed; i++) {
                AL10.alDeleteBuffers(AL10.alSourceUnqueueBuffers(source));
            }
            int queued = AL10.alGetSourcei(source, AL10.AL_BUFFERS_QUEUED);
            if (queued > 12) {
                return; // running ahead: drop a frame rather than add latency
            }
            short[] pcm = new short[frame.length];
            for (int i = 0; i < pcm.length; i++) {
                pcm[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(frame[i])));
            }
            int buffer = AL10.alGenBuffers();
            AL10.alBufferData(buffer, AL10.AL_FORMAT_MONO16, pcm, RATE);
            AL10.alSourceQueueBuffers(source, buffer);
            if (AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING && queued + 1 >= 3) {
                AL10.alSourcePlay(source);
            }
        }

        /** True (and closed) after a second without sound. */
        boolean reap() {
            if (++silent > 50) {
                close();
                return true;
            }
            return false;
        }

        void close() {
            AL10.alSourceStop(source);
            int queued = AL10.alGetSourcei(source, AL10.AL_BUFFERS_QUEUED);
            for (int i = 0; i < queued; i++) {
                AL10.alDeleteBuffers(AL10.alSourceUnqueueBuffers(source));
            }
            AL10.alDeleteSources(source);
        }
    }
}
