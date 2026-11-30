package dev.tonyd365.venuesound.client;

import dev.tonyd365.venuesound.Registration;
import dev.tonyd365.venuesound.VenueSound;
import dev.tonyd365.venuesound.block.AudioNodeBlockEntity;
import dev.tonyd365.venuesound.block.DeviceBlock;
import dev.tonyd365.venuesound.block.MixerBlockEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.List;

/**
 * Development self-test (only with -Dvenuesound.selftest=true): creates a flat world, places
 * devices, takes screenshots from a few angles into run/screenshots, then quits.
 */
public final class SelfTest {

    private static int tick;
    private static int stage;
    private static net.minecraft.client.resources.sounds.SoundInstance captureSound;
    /** Height of the ground the devices stand on; cameras are given relative to y = 4. */
    private static volatile int baseY = 4;
    /** Close-up camera for the Line Label shot: position, yaw, pitch (set when the labels are put on). */
    private static volatile double[] labelCam;

    /** Camera views: x, y, z, yaw, pitch, screenshot name. */
    private record View(double x, double y, double z, float yaw, float pitch, String name) {
    }

    private static final List<View> VIEWS = List.of(
            new View(4.5, 7.0, 3.8, 180, 55, "selftest-console.png"),
            new View(4.5, 6.0, 1.2, 180, 82, "selftest-console-close.png"),
            new View(4.5, 5.0, 3.0, 180, 18, "selftest-console-front.png"),
            new View(4.5, 5.6, -3.4, 0, 22, "selftest-console-rear.png"),
            new View(4.23, 5.9, 0.62, 180, 89, "selftest-hud-fader.png"),
            new View(4.23, 5.9, 0.11, 180, 89, "selftest-hud-knob.png"),
            new View(8.5, 5.2, 2.2, 180, 22, "selftest-amp-front.png"),
            new View(8.5, 5.2, -1.8, 0, 22, "selftest-amp-back.png"),
            new View(13.5, 5.0, 1.7, 180, 35, "selftest-receiver.png"),
            new View(8.0, 6.5, 11.0, 180, 20, "selftest-pro-left.png"),
            new View(22.0, 6.5, 11.0, 180, 20, "selftest-pro-right.png"),
            new View(21.5, 5.4, 1.6, 0, 32, "selftest-pro-back.png"),
            new View(21.5, 5.2, 6.6, 180, 28, "selftest-pro-front.png"),
            new View(5.5, 9.5, 15.5, 180, 50, "selftest-vs24.png"),
            new View(7.55, 5.55, 10.45, 180, 50, "selftest-vs24-scenes.png"),
            new View(32.5, 7.0, 28.0, 160, 38, "selftest-cables.png"),
            new View(31.2, 5.3, 22.6, 200, 40, "selftest-cable-heads.png"),
            new View(43.5, 6.6, 26.5, 180, 25, "selftest-outlets.png"),
            new View(0, 0, 0, 0, 0, "selftest-label-close.png"),
            new View(43.5, 6.4, 13.0, 0, 28, "selftest-outlets-rear.png"));

    private SelfTest() {
    }

    public static void register() {
        if (!Boolean.getBoolean("venuesound.selftest")) {
            return;
        }
        ClientTickEvents.END_CLIENT_TICK.register(SelfTest::tick);
    }

    private static void tick(Minecraft mc) {
        tick++;
        mc.options.pauseOnLostFocus = false;
        if (stage == 0 && mc.screen instanceof TitleScreen && tick > 40) {
            stage = 1;
            LevelSettings settings = new LevelSettings("venuesound-selftest", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                    true, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("venuesound-selftest-" + System.currentTimeMillis(), settings,
                    new WorldOptions(1L, false, false),
                    //? if >=1.20.5 {
                    /*reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
                    *///?} else
                    reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (stage == 1 && mc.level != null && mc.getSingleplayerServer() != null && mc.player != null) {
            stage = 2;
            tick = 0;
            mc.getSingleplayerServer().execute(() -> build(mc.getSingleplayerServer().overworld()));
            return;
        }
        if (stage == 3 && tick == 2 && mc.level != null) {
            captureSound = new net.minecraft.client.resources.sounds.SimpleSoundInstance(
                    net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HARP.value(), net.minecraft.sounds.SoundSource.RECORDS, 1F, 1F,
                    net.minecraft.util.RandomSource.create(), 17.5, baseY + 0.5, 7.5);
            mc.getSoundManager().play(captureSound);
        }
        if (stage == 4 && tick == 2 && captureSound != null) {
            VenueSound.LOGGER.info("selftest: area capture captured={} sourceSilent={} speakerFrames={} meterFrames={}",
                    AreaCapture.CAPTURED.get(), !mc.getSoundManager().isActive(captureSound) || AreaCapture.isCaptured(captureSound),
                    AreaCapture.FRAMES_OUT.get(), AreaCapture.METERED.get());
        }
        if (stage >= 2 && stage - 2 < VIEWS.size()) {
            View v = VIEWS.get(stage - 2);
            if (v.name().contains("label-close") && labelCam != null) {
                double[] c = labelCam;
                v = new View(c[0], c[1] + 1.62 + 4 - baseY, c[2], (float) c[3], (float) c[4], v.name());
            }
            View view = v;
            ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
            if (tick == 1 || tick == 30) {
                mc.getSingleplayerServer().execute(() -> {
                    sp.getAbilities().flying = true;
                    sp.onUpdateAbilities();
                    sp.teleportTo(sp.serverLevel(), view.x(), view.y() - 4 + baseY - 1.62, view.z(), view.yaw(), view.pitch());
                });
                // views named "...hud..." keep the interface, to show the control readout
                mc.options.hideGui = !v.name().contains("hud");
            }
            if (tick == 60) {
                Screenshot.grab(mc.gameDirectory, v.name(), mc.getMainRenderTarget(), msg -> VenueSound.LOGGER.info("selftest: {}", msg.getString()));
                stage++;
                tick = 0;
            }
            return;
        }
        if (stage - 2 == VIEWS.size() && tick > 20) {
            VenueSound.LOGGER.info("selftest: panels {} us per device and frame over {} (kept in video memory: {})", String.format("%.1f", CableRenderer.RENDER_NS / 1e3 / Math.max(1, CableRenderer.RENDERS)), CableRenderer.RENDERS, !Baked.direct());
            mc.stop();
        }
    }

    private static void place(ServerLevel level, Block block, BlockPos pos, Direction facing) {
        BlockState state = block.defaultBlockState().setValue(DeviceBlock.FACING, facing);
        level.setBlock(pos, state, 3);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
    }

    /** Ground is at y = 4 on a default flat world (blocks sit at y 4). */
    private static void build(ServerLevel level) {
        level.setDayTime(6000);
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0);
        baseY = y;
        // console 3x2 facing south (operator stands south of it, at +z)
        BlockPos console = new BlockPos(3, y, 0);
        place(level, Registration.MIXER, console, Direction.SOUTH);
        // OSC remote control works on this console (tools/osc_selftest.py drives it)
        dev.tonyd365.venuesound.block.OscTarget.touched(console);
        BlockPos amp = new BlockPos(8, y, 0);
        place(level, Registration.AMPLIFIER, amp, Direction.SOUTH);
        BlockPos rx = new BlockPos(13, y, 0);
        place(level, Registration.RECEIVER, rx, Direction.SOUTH);
        BlockPos spk = new BlockPos(16, y, 0);
        place(level, Registration.SPEAKER, spk, Direction.SOUTH);
        if (level.getBlockEntity(console) instanceof MixerBlockEntity m) {
            m.set("fader.0", 1.6F);
            m.set("fader.2", 0.4F);
            m.set("mute.3", 1F);
            m.set("gain.1", 1.8F);
            m.set("main.l", 1.2F);
        }
        if (level.getBlockEntity(rx) instanceof AudioNodeBlockEntity r && level.getBlockEntity(console) instanceof MixerBlockEntity m) {
            if (m.assignInput(rx, 0)) {
                r.addLink(console, 0, 0, java.util.List.of(), dev.tonyd365.venuesound.block.CableType.XLR);
            }
        }
        if (level.getBlockEntity(console) instanceof AudioNodeBlockEntity c) {
            c.addLink(amp, 0, 0, java.util.List.of(), dev.tonyd365.venuesound.block.CableType.XLR);
        }
        if (level.getBlockEntity(amp) instanceof AudioNodeBlockEntity a) {
            a.addLink(spk, 0, 0, java.util.List.of(), dev.tonyd365.venuesound.block.CableType.SPEAKER);
        }
        place(level, Registration.MIXER24, new BlockPos(3, y, 10), Direction.SOUTH);
        vs24(level, new BlockPos(3, y, 10));
        // pro devices in a row behind the console
        net.minecraft.world.level.block.Block[] pro = {Registration.GRAPHIC_EQ, Registration.COMPRESSOR, Registration.FX_PROCESSOR,
                Registration.CROSSOVER, Registration.DI_BOX, Registration.POWER_SEQUENCER, Registration.STAGE_BOX, Registration.STAGE_BOX_16,
                Registration.VIDEO_CAPTURE, Registration.IEM_TRANSMITTER, Registration.INTERCOM_STATION, Registration.FLOOR_WEDGE, Registration.SUBWOOFER,
                Registration.GOOSENECK_MIC, Registration.RACK_CABINET, Registration.TRUSS_POINT};
        for (int i = 0; i < pro.length; i++) {
            place(level, pro[i], new BlockPos(1 + i * 2, y, 4), Direction.SOUTH);
        }
        // area capture: the Video Capture block's zone around a note block, cabled into console IN 2
        BlockPos cap = new BlockPos(17, y, 4);
        level.setBlock(new BlockPos(17, y, 7), net.minecraft.world.level.block.Blocks.NOTE_BLOCK.defaultBlockState(), 3);
        if (level.getBlockEntity(cap) instanceof dev.tonyd365.venuesound.block.VideoCaptureBlockEntity v
                && level.getBlockEntity(console) instanceof MixerBlockEntity m && m.assignInput(cap, 1)) {
            v.setZone(new BlockPos(16, y, 6), new BlockPos(18, y + 1, 8));
            v.addLink(console, 0, 1, java.util.List.of(), dev.tonyd365.venuesound.block.CableType.XLR);
        }
        cables(level, y);
        outlets(level, y);
        shortCables(level, y);
        VenueSound.LOGGER.info("selftest: devices placed");
    }

    /** An adapter put on a cable is in the hand, can be laid down, taken up again and carried with its cable. */
    private static void adapters(ServerLevel level, int y) {
        ServerPlayer sp = level.getServer().getPlayerList().getPlayers().get(0);
        var mgr = dev.tonyd365.venuesound.cable.CableManager.get(level);
        var back = sp.position();
        sp.setPos(50.5, y, 10.5);
        var floor = new net.minecraft.world.phys.Vec3(50.5, y, 11.5);
        var c = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), dev.tonyd365.venuesound.block.CableType.SHORT_XLR,
                new BlockPos(50, y - 1, 11), Direction.UP, floor);
        mgr.releaseHeld(sp);
        var type = dev.tonyd365.venuesound.block.CableType.ADAPTER_XLR_TRS;
        mgr.attach(sp, new ItemStack(Registration.XLR_CABLE), type, c.id, 1);
        var a = c.ends[1].partner < 0 ? null : mgr.cable(c.ends[1].partner);
        boolean inHand = a != null && a.holder != null;
        boolean laid = false, again = false, carried = false;
        if (a != null) {
            mgr.placeOnBlock(sp, new BlockPos(50, y - 1, 11), Direction.UP, floor);
            laid = a.holder == null && a.ends[1].state == dev.tonyd365.venuesound.cable.Cable.State.ANCHORED;
            for (int node = 0; node < 2; node++) {
                mgr.grab(sp, a.id, node, false);
                again = a.holder != null && a.heldNode == 1 && c.ends[1].partner == a.id;
            }
            var from = a.nodes[0];
            sp.setPos(52.5, y, 10.5);
            for (int t = 0; t < 40; t++) {
                mgr.tick();
            }
            carried = from.distanceTo(a.nodes[0]) > 1 && a.nodes[0].distanceTo(c.nodes[c.last()]) < 0.1 && a.nodes[0].distanceTo(a.nodes[1]) < 0.4;
        }
        mgr.releaseHeld(sp);
        sp.setPos(back.x, back.y, back.z);
        VenueSound.LOGGER.info("selftest: adapter inHand={} laid={} takenUp={} carried={}", inHand, laid, again, carried);
    }

    /** Every quarter-length cable: a quarter of its long one, craftable, and the XLR one carries a mic. */
    private static void shortCables(ServerLevel level, int y) {
        for (String id : Registration.SHORT_CABLES) {
            var s = dev.tonyd365.venuesound.block.CableType.byId(id);
            var l = dev.tonyd365.venuesound.block.CableType.byId(id.substring(6));
            VenueSound.LOGGER.info("selftest: short cable {}: quarter={} sameplugs={} recipe={} snake={}", id, s.id.equals(id) && s.length * 4 == l.length,
                    s.connector(0) == l.connector(0) && s.connector(1) == l.connector(1) && s.male(0) == l.male(0) && s.male(1) == l.male(1),
                    level.getServer().getRecipeManager().byKey(VenueSound.id(id)).isPresent(), s.snake() == l.snake());
        }
        VenueSound.LOGGER.info("selftest: short cable: recipes={} mixer drops={}",
                level.getServer().getRecipeManager().getRecipeIds().filter(r -> r.getNamespace().equals("venuesound")).count(),
                net.minecraft.world.level.block.Block.getDrops(Registration.MIXER.defaultBlockState(), level, new BlockPos(44, y, 23), null));
        adapters(level, y);
        ServerPlayer sp = level.getServer().getPlayerList().getPlayers().get(0);
        var mgr = dev.tonyd365.venuesound.cable.CableManager.get(level);
        BlockPos mic = new BlockPos(44, y, 20), desk = new BlockPos(45, y, 23);
        place(level, Registration.STAND_MIC, mic, Direction.SOUTH);
        place(level, Registration.MIXER, desk, Direction.SOUTH);
        ItemStack held = new ItemStack(Registration.SHORT_CABLE_ITEMS.get(1), 4);
        var c = mgr.create(sp, held, dev.tonyd365.venuesound.block.CableType.SHORT_XLR, mic, Direction.SOUTH, net.minecraft.world.phys.Vec3.atCenterOf(mic));
        boolean plugged = c != null && mgr.testPlug(sp, c, 1, desk, dev.tonyd365.venuesound.block.PortLayout.Dir.IN, 0);
        mgr.relinkNow();
        VenueSound.LOGGER.info("selftest: short cable mic -> console IN 1: plugged={} link={} rest={}", plugged,
                level.getBlockEntity(mic) instanceof AudioNodeBlockEntity m && m.hasLink(desk, 0), c == null ? 0 : c.restLength());
    }

    /** Physical cables: a stand mic through an XLR cable and an extension into a console, a wired mic, adapters. */
    private static void cables(ServerLevel level, int y) {
        ServerPlayer sp = level.getServer().getPlayerList().getPlayers().get(0);
        var mgr = dev.tonyd365.venuesound.cable.CableManager.get(level);
        BlockPos mic = new BlockPos(30, y, 20);
        BlockPos desk = new BlockPos(34, y, 23);
        place(level, Registration.STAND_MIC, mic, Direction.SOUTH);
        place(level, Registration.MIXER, desk, Direction.SOUTH);
        var xlr = dev.tonyd365.venuesound.block.CableType.XLR;
        var a = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), xlr, mic, Direction.SOUTH, net.minecraft.world.phys.Vec3.atCenterOf(mic));
        var b = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), dev.tonyd365.venuesound.block.CableType.XLR_EXTENSION, mic.south(3).below(),
                Direction.UP, new net.minecraft.world.phys.Vec3(30.5, y, 23.5));
        boolean joined = a != null && b != null && mgr.testJoin(a, 1, b, 0);
        boolean plugged = b != null && mgr.testPlug(sp, b, 1, desk, dev.tonyd365.venuesound.block.PortLayout.Dir.IN, 0);
        mgr.relinkNow();
        boolean link = level.getBlockEntity(mic) instanceof AudioNodeBlockEntity m && m.hasLink(desk, 0);
        VenueSound.LOGGER.info("selftest: cable chain mic -> extension -> console IN 1: joined={} plugged={} link={}", joined, plugged, link);
        // wired condenser mic on the player, into IN 2
        sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Registration.WIRED_MIC));
        var c = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), xlr, desk.south(2).below(), Direction.UP, new net.minecraft.world.phys.Vec3(34.5, y, 26.5));
        if (c != null) {
            mgr.testMic(sp, c, 0);
            mgr.testPlug(sp, c, 1, desk, dev.tonyd365.venuesound.block.PortLayout.Dir.IN, 1);
        }
        mgr.relinkNow();
        var wired = dev.tonyd365.venuesound.audio.SoundRouter.get().wiredMics(level.dimension());
        VenueSound.LOGGER.info("selftest: wired mic links={} phantom={}", wired.size(), wired.isEmpty() ? "-" : wired.get(0).phantom());
        // tangle: walk circles round a plugged cable, then walk away
        var tg = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), xlr, desk.south(2).below(), Direction.UP, new net.minecraft.world.phys.Vec3(35.5, y, 26.5));
        if (tg != null && mgr.testPlug(sp, tg, 1, desk, dev.tonyd365.venuesound.block.PortLayout.Dir.IN, 2)) {
            boolean[] r = mgr.testTangle(sp, tg);
            VenueSound.LOGGER.info("selftest: cable tangle heldWhileLooped={} poppedAfterPull={} straightened={}", r[0], r[1], r[2]);
            mgr.testRemove(sp, tg);
            mgr.relinkNow();
        }
        snake(level, sp, mgr, y);
        // loose heads to look at: TRS cable, adapters
        mgr.create(sp, new ItemStack(Registration.AUDIO_CABLE), dev.tonyd365.venuesound.block.CableType.AUDIO, new BlockPos(29, y - 1, 23), Direction.UP,
                new net.minecraft.world.phys.Vec3(29.5, y, 23.2));
        mgr.create(sp, new ItemStack(Registration.AUDIO_CABLE), dev.tonyd365.venuesound.block.CableType.ADAPTER_XLR_TRS, new BlockPos(31, y - 1, 22), Direction.UP,
                new net.minecraft.world.phys.Vec3(31.3, y, 22.3));
        mgr.create(sp, new ItemStack(Registration.AUDIO_CABLE), dev.tonyd365.venuesound.block.CableType.SPEAKER, new BlockPos(32, y - 1, 21), Direction.UP,
                new net.minecraft.world.phys.Vec3(32.3, y, 21.5));
        mgr.releaseHeld(sp);
        // the mic cable would pull the camera player around: unplug it again for the screenshots
        sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** Two wall outlets linked by one cable: two mics on the stage plate reach console IN 1 and IN 2. */
    private static void outlets(ServerLevel level, int y) {
        ServerPlayer sp = level.getServer().getPlayerList().getPlayers().get(0);
        var mgr = dev.tonyd365.venuesound.cable.CableManager.get(level);
        var xlr = dev.tonyd365.venuesound.block.CableType.XLR;
        var in = dev.tonyd365.venuesound.block.PortLayout.Dir.IN;
        for (int x = 39; x <= 48; x++) {
            for (int dy = 0; dy < 3; dy++) {
                level.setBlockAndUpdate(new BlockPos(x, y + dy, 19), Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        BlockPos a = new BlockPos(40, y, 20);
        BlockPos b = new BlockPos(47, y, 20);
        BlockPos desk = new BlockPos(46, y, 23);
        BlockPos m1 = new BlockPos(40, y, 23);
        BlockPos m2 = new BlockPos(42, y, 23);
        place(level, Registration.OUTLET, a, Direction.SOUTH);
        place(level, Registration.OUTLET, b, Direction.SOUTH);
        // what placing on a wall does: a hole through the wall block behind each plate
        level.removeBlock(a.north(), false);
        level.removeBlock(b.north(), false);
        place(level, Registration.MIXER, desk, Direction.NORTH);
        place(level, Registration.STAND_MIC, m1, Direction.NORTH);
        place(level, Registration.STAND_MIC, m2, Direction.NORTH);
        boolean ok = true;
        // the link between the plates runs behind the wall, between the rear sockets (S4 rear = index 7)
        BlockPos[][] runs = {{m1, a}, {m2, a}, {a, b}, {b, desk}, {b, desk}};
        int[][] ports = {{0, 0}, {0, 1}, {7, 7}, {0, 0}, {1, 1}};
        for (int i = 0; i < runs.length; i++) {
            BlockPos from = runs[i][0];
            BlockPos floor = i == 2 ? new BlockPos(41, y, 17) : from.south();
            var c = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), xlr, floor.below(), Direction.UP,
                    net.minecraft.world.phys.Vec3.atCenterOf(floor).add(0, -0.45, 0));
            ok &= c != null && mgr.testPlug(sp, c, 0, from, i < 2 ? dev.tonyd365.venuesound.block.PortLayout.Dir.OUT : in, ports[i][0])
                    && mgr.testPlug(sp, c, 1, runs[i][1], in, ports[i][1]);
        }
        // Line Labels: two on the first mic cable, a third put on and taken off again
        mgr.relinkNow();
        sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Registration.LINE_LABEL, 3));
        sp.teleportTo(m1.getX() + 0.5, m1.getY(), m1.getZ() + 1.5);
        var lc = mgr.cableAt(m1);
        if (lc != null) {
            mgr.addLabel(sp, lc.id, Math.min(lc.last(), 3), "Display screen", 0x5AA9E6);
            mgr.addLabel(sp, lc.id, Math.min(lc.last(), 8), "STAGE L", 0xE8C547);
            mgr.addLabel(sp, lc.id, Math.min(lc.last(), 5), "TEMP", 0xD8443A);
            int put = lc.labels.size();
            mgr.removeLabel(sp, lc.id, 2);
            int k = Math.min(lc.last() - 1, 3);
            net.minecraft.world.phys.Vec3 at = lc.nodes[k];
            net.minecraft.world.phys.Vec3 d = lc.nodes[k + 1].subtract(lc.nodes[Math.max(0, k - 1)]);
            net.minecraft.world.phys.Vec3 perp = new net.minecraft.world.phys.Vec3(-d.z, 0, d.x).normalize();
            net.minecraft.world.phys.Vec3 cam = at.add(perp.scale(0.75)).add(0, 0.25, 0);
            net.minecraft.world.phys.Vec3 look = at.add(0, 0.08, 0).subtract(cam);
            float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
            float pitch = (float) Math.toDegrees(-Math.atan2(look.y, Math.hypot(look.x, look.z)));
            labelCam = new double[] {cam.x, cam.y, cam.z, yaw, pitch};
            VenueSound.LOGGER.info("selftest: line labels put={} left={}", put, lc.labels.size());
        }
        sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        mgr.relinkNow();
        mgr.releaseHeld(sp);
        VenueSound.LOGGER.info("selftest: outlets linked={}", ok);
    }

    /** VS-24: an AUX 5 send reaches the AUX 5 OUT socket (and nothing else), and a stored scene comes back on recall. */
    private static void vs24(ServerLevel level, BlockPos pos) {
        dev.tonyd365.venuesound.block.MixerLayout L = dev.tonyd365.venuesound.block.MixerLayout.VS24;
        // AUX routing through the signal engine: AUX 5 OUT feeds a wedge, MAIN L a FOH speaker
        int bus5 = dev.tonyd365.venuesound.block.MixerLayout.busAux(5);
        java.util.Map<String, Float> params = new java.util.HashMap<>(L.defaults());
        params.put("fader.0", 0F); // FOH fader down: the wedge mix is pre-fader and still gets signal
        var g = new dev.tonyd365.venuesound.audio.SignalEngine.Graph<String>() {
            public dev.tonyd365.venuesound.audio.NodeKind kind(String n) {
                return n.equals("desk") ? dev.tonyd365.venuesound.audio.NodeKind.MIXER : dev.tonyd365.venuesound.audio.NodeKind.SPEAKER;
            }
            public java.util.List<dev.tonyd365.venuesound.audio.SignalEngine.Edge<String>> outputs(String n) {
                return !n.equals("desk") ? java.util.List.of() : java.util.List.of(
                        new dev.tonyd365.venuesound.audio.SignalEngine.Edge<>("wedge5", bus5, 0),
                        new dev.tonyd365.venuesound.audio.SignalEngine.Edge<>("wedge6", dev.tonyd365.venuesound.block.MixerLayout.busAux(6), 0),
                        new dev.tonyd365.venuesound.audio.SignalEngine.Edge<>("foh", 0, 0));
            }
            public float param(String c, String k) {
                return params.getOrDefault(k, 0F);
            }
            public int inputSlot(String c, String up) {
                return 0;
            }
            public float ampLevel(String a) {
                return 1F;
            }
            public boolean speakerOn(String s) {
                return true;
            }
            public Object id(String n) {
                return n;
            }
        };
        short[] pcm = new short[960];
        for (int i = 0; i < pcm.length; i++) {
            pcm[i] = (short) (8000 * Math.sin(i * 0.06));
        }
        java.util.Map<String, Float> heard = new java.util.HashMap<>();
        dev.tonyd365.venuesound.audio.SignalEngine.Sink<String> sink = (spk, f) -> {
            float p = 0;
            for (float x : f) {
                p = Math.max(p, Math.abs(x));
            }
            heard.merge(spk, p, Math::max);
        };
        var engine = new dev.tonyd365.venuesound.audio.SignalEngine<String>();
        engine.routeIntoConsole(g, "desk", 0, "s", pcm, sink);
        boolean silentBefore = heard.getOrDefault("wedge5", 0F) == 0F;
        params.put("aux5.0", 0.8F);
        heard.clear();
        for (int k = 0; k < 3; k++) {
            engine.routeIntoConsole(g, "desk", 0, "s", pcm, sink);
        }
        boolean auxReaches = silentBefore && heard.getOrDefault("wedge5", 0F) > 1000F
                && heard.getOrDefault("wedge6", 0F) == 0F && heard.getOrDefault("foh", 0F) == 0F;
        boolean socket = dev.tonyd365.venuesound.block.PortLayout.ports("mixer24").stream()
                .anyMatch(p -> p.label().equals("AUX 5") && p.index() == bus5 && p.dir() == dev.tonyd365.venuesound.block.PortLayout.Dir.OUT);
        long auxOuts = dev.tonyd365.venuesound.block.PortLayout.ports("mixer24").stream().filter(p -> p.label().startsWith("AUX ")).count();
        VenueSound.LOGGER.info("selftest: vs24 aux send AUX5 -> AUX 5 OUT reaches={} wedge5={} socket={} auxOuts={}",
                auxReaches, heard.getOrDefault("wedge5", 0F), socket, auxOuts);

        // scenes: tap the touch screen like a player would (same geometry as the clicks)
        if (!(level.getBlockEntity(pos) instanceof MixerBlockEntity m)) {
            VenueSound.LOGGER.info("selftest: vs24 scenes no console");
            return;
        }
        var screen = L.byParam("scenes");
        double colQ = screen.w() / 4, top = screen.depth() + screen.d() / 2;
        double rowD = top - dev.tonyd365.venuesound.block.MixerLayout.SCREEN_TITLE_D - 0.5;
        double rowScene3 = rowD - 2 * dev.tonyd365.venuesound.block.MixerLayout.SCREEN_ROW_D;
        double btnD = screen.depth() - screen.d() / 2 + 0.6;
        double left = screen.u() - colQ, right = screen.u() + colQ;
        String[] keys = {"fader.0", "gain.0", "high.0", "mid.3", "low.7", "pan.0", "mute.1", "aux5.0", "aux8.12", "efx.2", "aux3.m", "main.l"};
        float[] stored = {0.4F, 1.5F, 4F, -6F, 8F, -0.6F, 1F, 0.7F, 0.3F, 0.5F, 0.6F, 0.8F};
        for (int i = 0; i < keys.length; i++) {
            m.set(keys[i], stored[i]);
        }
        m.screenTap(dev.tonyd365.venuesound.block.MixerLayout.screenAt(screen, left, rowScene3)); // pick Scene 3
        m.screenTap(dev.tonyd365.venuesound.block.MixerLayout.screenAt(screen, left, btnD)); // STORE
        boolean picked = m.selectedScene() == 2 && m.hasScene(2);
        for (String k : keys) {
            m.set(k, k.startsWith("mute") ? 0F : 0.1F);
        }
        m.screenTap(dev.tonyd365.venuesound.block.MixerLayout.screenAt(screen, right, btnD)); // RECALL
        boolean restored = true;
        for (int i = 0; i < keys.length; i++) {
            restored &= m.get(keys[i]) == stored[i];
        }
        // a couple more scenes for the screenshot; Scene 2 selected, Scene 3 active
        m.storeScene(0);
        m.set("scene.sel", 1);
        m.recallScene(2);
        VenueSound.LOGGER.info("selftest: vs24 scenes picked={} restored={} active={}", picked, restored, m.activeScene() + 1);
    }

    /** Snake: three mic cables bundled into one trunk, tails set, signals checked through it, then unbundled. */
    private static void snake(ServerLevel level, ServerPlayer sp, dev.tonyd365.venuesound.cable.CableManager mgr, int y) {
        var xlr = dev.tonyd365.venuesound.block.CableType.XLR;
        BlockPos desk = new BlockPos(56, y, 34);
        place(level, Registration.MIXER24, desk, Direction.NORTH);
        int n = 3;
        int[] ids = new int[n];
        BlockPos[] mics = new BlockPos[n];
        boolean plugged = true;
        for (int i = 0; i < n; i++) {
            mics[i] = new BlockPos(54 + i * 2, y, 12);
            place(level, Registration.STAND_MIC, mics[i], Direction.SOUTH);
            var c = mgr.create(sp, new ItemStack(Registration.XLR_CABLE), xlr, mics[i], Direction.SOUTH, net.minecraft.world.phys.Vec3.atCenterOf(mics[i]));
            plugged &= c != null && mgr.testPlug(sp, c, 1, desk, dev.tonyd365.venuesound.block.PortLayout.Dir.IN, 4 + i);
            ids[i] = c == null ? -1 : c.id;
        }
        var trunk = mgr.testBundle(ids, 2, 4);
        mgr.testTicks(200);
        boolean bundled = trunk != null && mgr.cable(trunk.id) == trunk && trunk.members.length == n;
        // the core of every member runs inside the trunk; its tails are the set length and fan out
        boolean coreFollows = bundled, tails = bundled, split = bundled;
        for (int i = 0; bundled && i < n; i++) {
            var m = mgr.cable(ids[i]);
            int a = dev.tonyd365.venuesound.cable.Cable.breakout(m, 0, 2), b = dev.tonyd365.venuesound.cable.Cable.breakout(m, 1, 4);
            coreFollows &= m.nodes[a + trunk.last() / 2].distanceTo(trunk.nodes[trunk.last() / 2]) < 1e-6 && b - a == trunk.last();
            tails &= Math.abs(a * m.segment - 2) < m.segment && Math.abs((m.last() - b) * m.segment - 4) < m.segment;
            for (int j = 0; j < i; j++) {
                var o = mgr.cable(ids[j]);
                split &= m.nodes[0].distanceTo(o.nodes[0]) > 1 && m.nodes[m.last()].distanceTo(o.nodes[o.last()]) > 0.1;
            }
        }
        mgr.relinkNow();
        boolean signal = true;
        for (int i = 0; i < n; i++) {
            signal &= level.getBlockEntity(mics[i]) instanceof AudioNodeBlockEntity m && m.hasLink(desk, 4 + i);
        }
        VenueSound.LOGGER.info("selftest: snake bundle bundled={} plugged={} coreFollows={} tails={} split={} signal={} trunkNodes={}",
                bundled, plugged, coreFollows, tails, split, signal, trunk == null ? 0 : trunk.nodes.length);
        if (trunk != null) {
            mgr.unbundle(trunk, null);
        }
        mgr.testTicks(5);
        boolean loose = trunk != null && mgr.cable(trunk.id) == null && mgr.cable(ids[0]).pins[ids.length] == null;
        mgr.relinkNow();
        boolean still = level.getBlockEntity(mics[0]) instanceof AudioNodeBlockEntity m0 && m0.hasLink(desk, 4);
        VenueSound.LOGGER.info("selftest: snake unbundled loose={} signalAfter={}", loose, still);
    }
}
