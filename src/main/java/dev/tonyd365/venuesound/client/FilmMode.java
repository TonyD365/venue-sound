package dev.tonyd365.venuesound.client;

import dev.tonyd365.venuesound.Registration;
import dev.tonyd365.venuesound.VenueSound;
import dev.tonyd365.venuesound.block.AudioNodeBlockEntity;
import dev.tonyd365.venuesound.block.CableType;
import dev.tonyd365.venuesound.block.DeviceBlock;
import dev.tonyd365.venuesound.block.MixerBlockEntity;
import dev.tonyd365.venuesound.block.MixerLayout;
import dev.tonyd365.venuesound.block.PortLayout;
import dev.tonyd365.venuesound.cable.Cable;
import dev.tonyd365.venuesound.cable.CableManager;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;

import java.io.File;
import java.util.List;

/**
 * Development film mode (only with -Dvenuesound.film=true, `./gradlew runClient -Pfilm=true`):
 * builds a small venue (stage, PA, front-of-house desk, rack), then plays a scripted camera
 * path while cables get plugged in and faders move, saving one frame per tick (20 fps) to
 * run/screenshots/film/f00000.png... tools/make_video.py adds titles, subtitles and music.
 */
public final class FilmMode {

    /** One camera move: from a to b over the given ticks, looking at a point that also moves. */
    private record Move(int ticks, Vec3 from, Vec3 to, Vec3 lookFrom, Vec3 lookTo) {
    }

    private static int tick;
    private static int stage;
    private static int frame;
    private static volatile boolean built;
    private static int y;
    private static BlockPos console, amp, receiver, standMic, paLeft, paRight, iem, intercom, wedge;

    private FilmMode() {
    }

    public static void register() {
        if (!Boolean.getBoolean("venuesound.film")) {
            return;
        }
        ClientTickEvents.END_CLIENT_TICK.register(FilmMode::tick);
    }

    // ------------------------------------------------------------------ script

    /** The shots, in ticks (20 per second); tools/make_video.py's subtitles follow the same times. */
    private static List<Move> moves() {
        Vec3 stageC = v(0, 2, -8), desk = v(0, 1, 6);
        return List.of(
                // 0-100: arrive over the venue
                new Move(100, v(10, 18, 30), v(4, 11, 20), stageC, v(0, 1, -2)),
                // 100-220: a WATERFrAMES screen on stage playing a clip
                new Move(120, v(-3.5, 3.6, -2.5), v(3.0, 3.2, -3.5), v(0, 3.0, -11), v(0.3, 2.8, -11)),
                // 220-320: the Video Capture zone round it, cabled to the console: its sound goes to the PA
                new Move(100, v(8.5, 3.0, -4.5), v(7.0, 2.6, -3.5), v(5.2, 1.3, -9), v(2.0, 2.2, -10.5)),
                // (all times below are + O) 100-200: the wireless receiver; its cable is plugged in at 140
                new Move(100, v(10.5, 2.6, 10.2), v(9.2, 2.2, 8.8), v(7.5, 1.2, 6.5), v(7.5, 1.1, 6.5)),
                // 200-320: along the cables from the desk to the PA
                new Move(120, v(6, 4, 11), v(-12, 5, 2), desk, v(-9, 2, -8)),
                // 320-500: the console up close, faders moving, meters live
                new Move(180, v(-1.6, 3.4, 9.2), v(2.4, 3.2, 9.0), v(0.6, 1.4, 6.6), v(1.8, 1.4, 6.6)),
                // 500-600: the rear sockets, facing the stage
                new Move(100, v(-1.5, 2.2, 3.4), v(3.5, 2.0, 3.6), v(0.5, 1.2, 5.2), v(2.0, 1.2, 5.2)),
                // 600-720: the rack
                new Move(120, v(-10, 2.6, 13.5), v(-1, 2.4, 13.5), v(-9, 1.2, 10.5), v(-1, 1.2, 10.5)),
                // 720-840: a singer on stage with the wired condenser mic (third person, see SINGER)
                new Move(120, v(0, 0, 0), v(0, 0, 0), v(0, 0, 0), v(0, 0, 0)),
                // 840-940: an XLR cable joined to an extension, and adapters, on the floor
                new Move(100, v(4.0, 1.7, 2.8), v(1.4, 1.6, 2.7), v(2.9, 0.05, 1.0), v(1.8, 0.05, 0.8)),
                // 940-1040: monitors and intercom on stage
                new Move(100, v(4, 3.2, -2.5), v(-2, 2.8, -3.0), v(1, 1.6, -6.5), v(-1, 1.5, -6.5)),
                // 1040-1160: the desk again, run from outside (OSC): faders move by themselves
                new Move(120, v(3.5, 4.4, 11), v(-2.5, 4.4, 11), v(0.8, 1.2, 6.4), v(0.8, 1.2, 6.4)),
                // 1160-1260: a snake bundle: three mic cables sleeved into one, fanning out at each end
                new Move(100, v(-8.5, 3.2, 1.5), v(-7.5, 2.6, -2.5), v(-3.5, 0.3, -1.5), v(-4.5, 0.8, -6.5)),
                // 1260-1340: line labels on the mic cables
                new Move(80, v(-3.2, 2.5, -5.6), v(-6.6, 2.4, -5.8), v(-5.0, 1.2, -8.3), v(-5.2, 1.2, -8.3)),
                // 1340-1440: pull back over the whole venue
                new Move(100, v(4, 9, 18), v(14, 22, 34), v(0, 1, -2), stageC));
    }

    /** The singer shot's ticks: the player stands on stage holding the wired mic, seen from the front. */
    private static final int O = 220, SINGER = 720 + O, SINGER_END = 840 + O;
    /** The clip the screen plays: self-made (tools/make_film_clip.sh), served from the film folder. */
    private static final String CLIP = System.getProperty("venuesound.filmClip", "http://127.0.0.1:8765/clip.mp4");

    private static Vec3 v(double x, double yy, double z) {
        return new Vec3(x, y + yy, z);
    }

    // ------------------------------------------------------------------ tick

    private static void tick(Minecraft mc) {
        tick++;
        mc.options.pauseOnLostFocus = false;
        // no Minecraft music while shooting
        mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set(0.0);
        if (stage == 0 && tick % 200 == 0) {
            VenueSound.LOGGER.info("film: waiting on {}", mc.screen);
        }
        if (stage == 0 && mc.screen instanceof TitleScreen && tick > 40) {
            stage = 1;
            LevelSettings settings = new LevelSettings("venuesound-film", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    true, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("venuesound-film-" + System.currentTimeMillis(), settings,
                    new WorldOptions(1L, false, false),
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (stage == 1 && mc.level != null && mc.getSingleplayerServer() != null && mc.player != null) {
            stage = 2;
            tick = 0;
            mc.getSingleplayerServer().execute(() -> build(mc.getSingleplayerServer().overworld()));
            return;
        }
        if (stage == 2) {
            if (built && tick > 220) { // cables settle first
                stage = 3;
                tick = 0;
                new File(mc.gameDirectory, "screenshots/film").mkdirs();
                mc.options.hideGui = true;
                mc.options.bobView().set(false);
                mc.options.fov().set(55);
                mc.player.getAbilities().flying = true;
            }
            return;
        }
        if (stage != 3) {
            return;
        }
        // camera
        int t = tick, start = 0;
        Move m = null;
        for (Move mv : moves()) {
            if (t < start + mv.ticks()) {
                m = mv;
                break;
            }
            start += mv.ticks();
        }
        if (m == null) {
            stage = 4;
            VenueSound.LOGGER.info("film: {} frames saved", frame);
            mc.stop();
            return;
        }
        double k = ease((t - start) / (double) (m.ticks() - 1));
        Vec3 cam = lerp(m.from(), m.to(), k), look = lerp(m.lookFrom(), m.lookTo(), k);
        Vec3 d = look.subtract(cam);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) Math.toDegrees(Math.atan2(-d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        boolean singer = t >= SINGER && t < SINGER_END;
        mc.options.setCameraType(singer ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT : net.minecraft.client.CameraType.FIRST_PERSON);
        if (singer) {
            // stand on stage facing the audience; the front camera swings slowly round
            cam = new Vec3(2.5, y + 1 + 1.62, -7.5);
            yaw = (float) (-28 + 56 * k);
            pitch = 8;
        }
        if (t == start) {
            Vec3 c = cam;
            float fy = yaw, fp = pitch;
            mc.getSingleplayerServer().execute(() -> {
                var sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                sp.getAbilities().flying = true;
                sp.noPhysics = true;
                sp.onUpdateAbilities();
                sp.teleportTo(sp.serverLevel(), c.x, c.y - 1.62, c.z, fy, fp);
            });
        }
        mc.player.getAbilities().flying = true;
        mc.player.noPhysics = true;
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.moveTo(cam.x, cam.y - 1.62, cam.z, yaw, pitch);
        mc.player.setOldPosAndRot();
        mc.player.yHeadRot = yaw;
        mc.player.yHeadRotO = yaw;

        events(mc, t);
        if (t >= 2) { // the first frames of a run can still be loading
            Screenshot.grab(mc.gameDirectory, String.format("film/f%05d.png", frame++), mc.getMainRenderTarget(), msg -> { });
        }
    }

    private static double ease(double x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        return a.add(b.subtract(a).scale(k));
    }

    /** What happens in the venue at each tick: cables plugged in, faders moving, meters. */
    private static void events(Minecraft mc, int t) {
        var server = mc.getSingleplayerServer();
        if (t == SINGER) {
            server.execute(() -> {
                var sp = server.getPlayerList().getPlayers().get(0);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Registration.WIRED_MIC));
                Cable c = CableManager.get(server.overworld()).cable(micCable);
                if (c != null) {
                    CableManager.get(server.overworld()).testMic(sp, c, 0);
                }
            });
        }
        if (t == SINGER_END - 2) {
            // put the mic down before the camera flies off: the cable would pull the player along
            server.execute(() -> server.getPlayerList().getPlayers().get(0)
                    .setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        }
        // faders: a slow ride on the console close-up, then "OSC" moving several at once
        if ((t >= 320 + O && t < 500 + O) || (t >= 1040 + O && t < 1160 + O)) {
            double ph = (t - 320 - O) / 20.0;
            server.execute(() -> {
                if (server.overworld().getBlockEntity(console) instanceof MixerBlockEntity mx) {
                    // channel 1 rides round the gold 0 dB mark, three quarters up; channel 2 sits on it
                    mx.set("fader.0", (float) MixerLayout.faderGain(0.75 + 0.14 * Math.sin(ph * 0.9)));
                    mx.set("fader.1", 1.0F);
                    mx.set("high.0", (float) Math.round(6 * Math.sin(ph * 0.5)) * 2F);
                    mx.set("aux1.0", (float) (0.5 + 0.5 * Math.sin(ph * 0.6)));
                    if (t >= 1040 + O) {
                        for (int s = 2; s < 8; s++) {
                            mx.set("fader." + s, (float) MixerLayout.faderGain(0.7 + 0.2 * Math.sin(ph * 0.8 + s)));
                        }
                        mx.set("main.l", (float) MixerLayout.faderGain(0.75 + 0.06 * Math.sin(ph * 0.5)));
                        mx.set("main.r", (float) MixerLayout.faderGain(0.75 + 0.06 * Math.sin(ph * 0.5)));
                    }
                }
            });
        }
        // meters: captured sound plays on each player's own computer, so the server's meters never see it;
        // the film animates them to the music instead
        if (t >= 100) {
            double v = Math.abs(Math.sin(t * 0.37)) * 0.6 + Math.abs(Math.sin(t * 0.11)) * 0.35;
            float main = (float) Math.min(1, 0.2 + v * 0.55);
            float[] levels = new float[22];
            levels[0] = main;
            levels[1] = (float) Math.min(1, main * (0.9 + 0.1 * Math.sin(t * 0.5)));
            levels[2] = (float) Math.min(1, 0.3 + v * 0.6);
            levels[3] = t % 47 < 3 ? 0.95F : (float) (0.2 + v * 0.4); // an occasional PEAK
            ConsoleMeters.update(console, levels);
        }
    }

    // ------------------------------------------------------------------ the venue

    private static void build(ServerLevel level) {
        level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
        y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
        // stage: a raised floor with a dark back wall
        for (int x = -7; x <= 7; x++) {
            for (int z = -11; z <= -5; z++) {
                level.setBlock(new BlockPos(x, y, z), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
            }
            for (int h = 1; h <= 5; h++) {
                level.setBlock(new BlockPos(x, y + h - 1, -12), Blocks.BLACK_CONCRETE.defaultBlockState(), 3);
            }
        }
        // front-of-house platform
        for (int x = -11; x <= 9; x++) {
            for (int z = 4; z <= 12; z++) {
                level.setBlock(new BlockPos(x, y - 1, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            }
        }
        console = new BlockPos(0, y, 6);
        place(level, Registration.MIXER, console, Direction.SOUTH);
        amp = new BlockPos(5, y, 6);
        place(level, Registration.AMPLIFIER, amp, Direction.SOUTH);
        receiver = new BlockPos(7, y, 6);
        place(level, Registration.RECEIVER, receiver, Direction.SOUTH);
        intercom = new BlockPos(-4, y, 6);
        place(level, Registration.INTERCOM_STATION, intercom, Direction.SOUTH);
        Block[] rack = {Registration.GRAPHIC_EQ, Registration.COMPRESSOR, Registration.FX_PROCESSOR, Registration.CROSSOVER,
                Registration.POWER_SEQUENCER, Registration.RACK_CABINET, Registration.DI_BOX};
        for (int i = 0; i < rack.length; i++) {
            place(level, rack[i], new BlockPos(-9 + i * 1, y, 10), Direction.SOUTH);
        }
        // PA left and right of the stage, facing the audience
        paLeft = new BlockPos(-9, y, -7);
        place(level, Registration.PA_SPEAKER, paLeft, Direction.SOUTH);
        paRight = new BlockPos(9, y, -7);
        place(level, Registration.PA_SPEAKER, paRight, Direction.SOUTH);
        place(level, Registration.SUBWOOFER, new BlockPos(-9, y, -5), Direction.SOUTH);
        place(level, Registration.SUBWOOFER, new BlockPos(9, y, -5), Direction.SOUTH);
        // on stage: a mic, a wedge facing the singer, in-ear transmitter
        standMic = new BlockPos(0, y + 1, -8);
        place(level, Registration.STAND_MIC, standMic, Direction.SOUTH);
        wedge = new BlockPos(0, y + 1, -6);
        place(level, Registration.FLOOR_WEDGE, wedge, Direction.NORTH);
        iem = new BlockPos(-3, y + 1, -9);
        place(level, Registration.IEM_TRANSMITTER, iem, Direction.SOUTH);
        place(level, Registration.STAGE_BOX, new BlockPos(3, y + 1, -10), Direction.SOUTH);
        for (int i = 0; i < bandMics.length; i++) {
            bandMics[i] = new BlockPos(-6 + i, y + 1, -9);
            place(level, Registration.STAND_MIC, bandMics[i], Direction.SOUTH);
        }
        screen(level);
        capture = new BlockPos(5, y + 1, -9);
        place(level, Registration.VIDEO_CAPTURE, capture, Direction.SOUTH);
        if (level.getBlockEntity(capture) instanceof dev.tonyd365.venuesound.block.VideoCaptureBlockEntity vc) {
            vc.setZone(new BlockPos(-5, y, -12), new BlockPos(5, y + 6, -10));
        }
        cables(level);
        built = true;
    }

    private static final BlockPos[] bandMics = new BlockPos[3];
    private static BlockPos capture;

    /** A WATERFrAMES big TV on the stage's back wall, playing {@link #CLIP} (if WATERFrAMES is installed). */
    private static void screen(ServerLevel level) {
        var id = net.minecraft.resources.ResourceLocation.tryParse("waterframes:big_tv");
        if (!BuiltInRegistries.BLOCK.containsKey(id)) {
            VenueSound.LOGGER.warn("film: WATERFrAMES is not installed, no screen");
            return;
        }
        BlockState state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        for (var prop : state.getProperties()) {
            if (prop.getName().equals("facing") || prop.getName().equals("attached_face")) {
                Direction d = prop.getName().equals("facing") ? Direction.SOUTH : Direction.NORTH;
                state = setDir(state, prop, d);
            }
        }
        BlockPos pos = new BlockPos(0, y + 2, -11);
        level.setBlock(pos, state, 3);
        var be = level.getBlockEntity(pos);
        if (be == null) {
            VenueSound.LOGGER.warn("film: no screen block entity");
            return;
        }
        var tag = be.saveWithoutMetadata();
        tag.putString("url", CLIP);
        tag.putString("uri_list", CLIP);
        tag.putBoolean("active", true);
        tag.putBoolean("loop", true);
        tag.putBoolean("paused", false);
        tag.putFloat("min_x", -2F);
        tag.putFloat("max_x", 3F);
        tag.putFloat("min_y", 0F);
        tag.putFloat("max_y", 2.8F);
        tag.putInt("volume", 100);
        tag.putInt("volume_min_range", 10);
        tag.putInt("volume_max_range", 30);
        be.load(tag);
        be.setChanged();
        level.sendBlockUpdated(pos, state, state, 3);
        VenueSound.LOGGER.info("film: screen at {} playing {}", pos, CLIP);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState setDir(BlockState state, net.minecraft.world.level.block.state.properties.Property prop, Direction d) {
        return prop.getPossibleValues().contains(d) ? state.setValue(prop, (Comparable) d) : state;
    }

    private static void place(ServerLevel level, Block block, BlockPos pos, Direction facing) {
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(DeviceBlock.FACING)) {
            state = state.setValue(DeviceBlock.FACING, facing);
        }
        level.setBlock(pos, state, 3);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
    }

    /**
     * Lays the physical cables: each starts as a coil on the floor at {@code lay}, then both heads
     * are plugged in and the rope settles before filming starts.
     */
    private static void cables(ServerLevel level) {
        ServerPlayer sp = level.getServer().getPlayerList().getPlayers().get(0);
        CableManager mgr = CableManager.get(level);
        // the held heads drop where the player stands: in front of the stage, framed by the join shot
        sp.teleportTo(level, 1.5, y, 0.5, 0, 0);
        cable(level, sp, CableType.XLR, receiver, 0, console, 0, v(7.5, 0, 7.8));
        cable(level, sp, CableType.XLR, console, 0, amp, 0, v(3, 0, 7.8));
        cable(level, sp, CableType.XLR, console, 1, amp, 1, v(3.5, 0, 7.8));
        cable(level, sp, CableType.SPEAKER, amp, 0, paLeft, 0, v(-8.5, 0, -3.5));
        cable(level, sp, CableType.SPEAKER, amp, 2, paRight, 0, v(8.5, 0, -3.5));
        cable(level, sp, CableType.AUDIO, console, 3, iem, 0, v(-2.5, 1, -7.5));
        // stand mic -> XLR cable -> joined to an XLR extension -> console IN 2
        Cable a = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), CableType.XLR, standMic.below(), Direction.UP, v(0.5, 1, -7.2));
        Cable b = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), CableType.XLR_EXTENSION, new BlockPos(1, y - 1, 3), Direction.UP, v(1.5, 0, 2.2));
        boolean ok = a != null && b != null && mgr.testPlug(sp, a, 0, standMic, PortLayout.Dir.OUT, 0) && mgr.testJoin(a, 1, b, 0)
                && mgr.testPlug(sp, b, 1, console, PortLayout.Dir.IN, 1);
        // the wired condenser mic's cable: from the singer's spot to console IN 3 (+48V on that input)
        Cable m = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), CableType.XLR, new BlockPos(2, y, -8), Direction.UP, v(2.5, 1, -7.0));
        boolean mic = m != null && mgr.testPlug(sp, m, 1, console, PortLayout.Dir.IN, 2);
        micCable = m == null ? -1 : m.id;
        if (level.getBlockEntity(console) instanceof MixerBlockEntity mx) {
            mx.set("phantom", 1F);
        }
        // loose adapters lying on the floor beside the join
        for (int i = 0; i < 4; i++) {
            CableType t = new CableType[]{CableType.ADAPTER_XLR_TRS, CableType.ADAPTER_TRS_SPEAKON, CableType.ADAPTER_XLR_FF, CableType.SPEAKON_COUPLER}[i];
            mgr.create(sp, new ItemStack(Registration.AUDIO_CABLE), t, new BlockPos(2, y - 1, 0), Direction.UP, v(2.3 + i * 0.32, 0, 0.9 + (i % 2) * 0.2));
        }
        // the screen's sound: Video Capture OUT -> the console's first stereo input
        for (PortLayout.Port port : PortLayout.ports("mixer")) {
            if (port.dir() == PortLayout.Dir.IN && port.label().contains("/")) {
                cable(level, sp, CableType.AUDIO, capture, 0, console, port.index(), v(5.5, 1, -8.0));
                break;
            }
        }
        // three band mics -> console IN 5-7, their cables sleeved into one snake
        int[] ids = new int[bandMics.length];
        for (int i = 0; i < bandMics.length; i++) {
            Cable c = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), CableType.XLR, bandMics[i].below(), Direction.UP,
                    Vec3.atBottomCenterOf(bandMics[i]).add(0, 0, 0.6));
            boolean in = c != null && mgr.testPlug(sp, c, 0, bandMics[i], PortLayout.Dir.OUT, 0) && mgr.testPlug(sp, c, 1, console, PortLayout.Dir.IN, 4 + i);
            ids[i] = in ? c.id : -1;
        }
        mgr.releaseHeld(sp);
        // labels near the stage end of each mic cable, and on the lead vocal's cable
        String[] names = {"KEYS", "GTR", "BASS"};
        sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Registration.LINE_LABEL, 16));
        for (int i = 0; i < ids.length; i++) {
            Cable c = mgr.cable(ids[i]);
            if (c != null) {
                mgr.addLabel(sp, c.id, Math.min(c.last(), 2), names[i], new int[]{0xE8B84A, 0x3FA34D, 0x3B7BD8}[i]);
            }
        }
        if (a != null) {
            mgr.addLabel(sp, a.id, Math.min(a.last(), 2), "VOX 1", 0xD0312B);
        }
        sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        Cable trunk = mgr.testBundle(ids, 2, 3);
        VenueSound.LOGGER.info("film: snake bundle {}", trunk != null);
        mgr.relinkNow();
        VenueSound.LOGGER.info("film: cables laid, mic chain {}, wired mic cable {}", ok, mic);
    }

    private static int micCable = -1;

    private static void cable(ServerLevel level, ServerPlayer sp, CableType type, BlockPos from, int fromPort, BlockPos to, int toPort, Vec3 lay) {
        CableManager mgr = CableManager.get(level);
        var item = type == CableType.SPEAKER ? Registration.SPEAKER_CABLE : type == CableType.AUDIO ? Registration.AUDIO_CABLE : Registration.XLR_CABLE;
        Cable c = mgr.create(sp, new ItemStack(item), type, BlockPos.containing(lay).below(), Direction.UP, lay);
        boolean ok = c != null && mgr.testPlug(sp, c, 1, to, PortLayout.Dir.IN, toPort) && mgr.testPlug(sp, c, 0, from, PortLayout.Dir.OUT, fromPort);
        if (!ok) {
            VenueSound.LOGGER.warn("film: cable {} {}:{} -> {}:{} not plugged", type, from, fromPort, to, toPort);
        }
    }
}
