package dev.tonyd365.venuesound.client;

import dev.tonyd365.venuesound.VenueSound;
import dev.tonyd365.venuesound.block.VideoCaptureBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Optional WATERMeDIA capture: a WATERFrAMES screen inside a cabled capture zone has its VLC
 * player's audio redirected with libvlc audio callbacks (vlcj {@code audio().callback(...)}) into
 * {@link AreaCapture}, instead of VLC playing it. Everything is found by reflection; when the
 * API doesn't look as expected the screen falls back to volume-only control.
 */
public final class WaterMediaCapture {

    private static final int RATE = 48000;
    private static final int CHANNELS = 2;

    /** Per display: the feed it pushes into, or FAILED when callbacks can't be installed. */
    private static final Map<Object, Object> STATE = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Object FAILED = new Object();

    private WaterMediaCapture() {
    }

    /** True when the display's audio now goes through the console (the caller leaves the VLC volume raw). */
    public static boolean capture(Object display, BlockPos screen) {
        Object st = STATE.get(display);
        if (st == FAILED) {
            return false;
        }
        if (st instanceof AreaCapture.Feed f && !f.done()) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return false;
        }
        VideoCaptureBlockEntity cap = AreaCapture.zoneAt(mc.level, Vec3.atCenterOf(screen));
        if (cap == null) {
            return false;
        }
        try {
            Object vlc = findVlc(display, 0);
            if (vlc == null) {
                throw new NoSuchMethodException("no VLC media player");
            }
            Object audio = call(vlc, "audio");
            Method cb = null;
            for (Method m : audio.getClass().getMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (m.getName().equals("callback") && p.length >= 4 && p[0] == String.class && p[1] == int.class
                        && p[2] == int.class && p[3].isInterface()) {
                    cb = m;
                    break;
                }
            }
            if (cb == null) {
                throw new NoSuchMethodException("audio().callback");
            }
            AreaCapture.Feed feed = AreaCapture.openFeed(cap.dimPos());
            Object handler = Proxy.newProxyInstance(cb.getParameterTypes()[3].getClassLoader(), new Class<?>[]{cb.getParameterTypes()[3]},
                    (proxy, m, args) -> {
                        switch (m.getName()) {
                            case "play" -> {
                                // play(MediaPlayer, Pointer samples, int sampleCount, long pts)
                                int count = (Integer) args[2];
                                byte[] data = (byte[]) args[1].getClass().getMethod("getByteArray", long.class, int.class)
                                        .invoke(args[1], 0L, count * CHANNELS * 2);
                                feed.push(data, CHANNELS);
                            }
                            case "setVolume" -> feed.setVolume(Boolean.TRUE.equals(args[1]) ? 0F : (Float) args[0]);
                            case "hashCode" -> {
                                return System.identityHashCode(proxy);
                            }
                            case "equals" -> {
                                return proxy == args[0];
                            }
                            case "toString" -> {
                                return "VenueSound area capture";
                            }
                            default -> {
                            }
                        }
                        return null;
                    });
            Object[] args = cb.getParameterCount() == 5
                    ? new Object[]{"S16N", RATE, CHANNELS, handler, Boolean.FALSE}
                    : new Object[]{"S16N", RATE, CHANNELS, handler};
            cb.invoke(audio, args);
            restart(vlc);
            STATE.put(display, feed);
            VenueSound.LOGGER.info("VenueSound: WATERMeDIA screen at {} captured into the console", screen);
            return true;
        } catch (Throwable t) {
            VenueSound.LOGGER.info("VenueSound: WATERMeDIA audio capture unavailable ({}), using volume control", t.toString());
            STATE.put(display, FAILED);
            return false;
        }
    }

    /** The display was released: stop its feed. */
    public static void release(Object display) {
        if (STATE.remove(display) instanceof AreaCapture.Feed f) {
            f.close();
        }
    }

    /** libvlc only applies audio callbacks to media started after they were set. */
    private static void restart(Object vlc) {
        try {
            Object controls = call(vlc, "controls");
            long time = -1;
            try {
                time = (Long) call(call(vlc, "status"), "time");
            } catch (ReflectiveOperationException ignored) {
                // no position: restart from the start
            }
            call(controls, "stop");
            call(controls, "play");
            if (time > 0) {
                controls.getClass().getMethod("setTime", long.class).invoke(controls, time);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // player not started yet: the callbacks take effect on its first play
        }
    }

    /** Looks for an object with {@code audio()} (a vlcj MediaPlayer) in the display's fields, a few levels deep. */
    private static Object findVlc(Object o, int depth) throws IllegalAccessException {
        if (o == null || depth > 3) {
            return null;
        }
        if (has(o, "audio") && has(o, "controls")) {
            return o;
        }
        if (has(o, "raw")) {
            try {
                Object r = call(o, "raw");
                if (r != null && r != o && has(r, "audio")) {
                    return r;
                }
            } catch (ReflectiveOperationException ignored) {
                // keep looking
            }
        }
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (f.getType().isPrimitive() || java.lang.reflect.Modifier.isStatic(f.getModifiers())
                        || f.getType().getName().startsWith("java.") || f.getType().getName().startsWith("net.minecraft.")) {
                    continue;
                }
                try {
                    f.setAccessible(true);
                } catch (RuntimeException e) {
                    continue;
                }
                Object v = findVlc(f.get(o), depth + 1);
                if (v != null) {
                    return v;
                }
            }
        }
        return null;
    }

    private static boolean has(Object o, String name) {
        for (Method m : o.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == 0) {
                return true;
            }
        }
        return false;
    }

    private static Object call(Object o, String name) throws ReflectiveOperationException {
        Method m = o.getClass().getMethod(name);
        m.setAccessible(true);
        return m.invoke(o);
    }
}
