package dev.tonyd365.venuesound.api;

import dev.tonyd365.venuesound.VenueSound;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lets other mods hear what the PA speakers play. A listener gets the final mixed 20 ms frame of every speaker
 * (960 samples, 16-bit, 48 kHz, mono) as it is handed to Simple Voice Chat, at the speaker's own volume: the
 * listener applies its own distance falloff within {@code range}.
 * <p>
 * {@link Listener#onFrame} runs on a Simple Voice Chat audio thread, not on the server thread: do not touch the world
 * from it. Copy what you need and return quickly; an exception is logged and swallowed. Speakers that are in-ear
 * transmitters or intercom stations are never reported.
 */
public final class SpeakerAudio {
    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private SpeakerAudio() {
    }

    @FunctionalInterface
    public interface Listener {
        /**
         * @param level   the dimension of the speaker
         * @param speaker the speaker block
         * @param x       where the sound comes from (centre of the speaker plus its sound height)
         * @param range   the speaker's range in blocks
         * @param pcm     a copy of the frame, yours to keep
         */
        void onFrame(ServerLevel level, BlockPos speaker, double x, double y, double z, int range, short[] pcm);
    }

    public static void register(Listener listener) {
        LISTENERS.add(listener);
    }

    public static void unregister(Listener listener) {
        LISTENERS.remove(listener);
    }

    /** True when somebody listens: callers skip building frames for nobody. */
    public static boolean hasListeners() {
        return !LISTENERS.isEmpty();
    }

    /** Called by the speaker outputs; the frame is copied once per call. */
    public static void dispatch(ServerLevel level, BlockPos speaker, double x, double y, double z, int range, short[] frame) {
        if (LISTENERS.isEmpty()) {
            return;
        }
        short[] copy = frame.clone();
        for (Listener l : LISTENERS) {
            try {
                l.onFrame(level, speaker, x, y, z, range, copy.clone());
            } catch (Throwable t) {
                VenueSound.LOGGER.warn("A speaker audio listener failed: {}", t.toString());
            }
        }
    }
}
