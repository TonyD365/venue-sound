package dev.tonyd365.venuesound.item;

import dev.tonyd365.venuesound.block.AudioNodeBlockEntity;
import dev.tonyd365.venuesound.block.CableClipBlock;
import dev.tonyd365.venuesound.block.CableRoute;
import dev.tonyd365.venuesound.block.DeviceBlock;
import dev.tonyd365.venuesound.block.MixerBlock;
import dev.tonyd365.venuesound.block.MixerBlockEntity;
import dev.tonyd365.venuesound.block.PaSpeakerBlock;
import dev.tonyd365.venuesound.block.PanelMath;
import dev.tonyd365.venuesound.block.PortLayout;
import dev.tonyd365.venuesound.compat.Nbt;
import dev.tonyd365.venuesound.compat.StackData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A cable, extension or adapter. Right-click a socket or any block face to lay one: that end goes
 * in (or lies there) and you drag the other end by its head (see {@code CableManager}). Outside
 * creative mode the item becomes the cable and comes back when the cable is coiled up.
 */
public class AudioCableItem extends dev.tonyd365.venuesound.compat.ModItem {

    /** Longest single cable run, in blocks. Use outlets to go further. */
    public static final int MAX_LENGTH = dev.tonyd365.venuesound.block.CableType.AUDIO.maxLength;

    public AudioCableItem(Properties properties) {
        super(properties);
    }

    /** Which kind of cable this item is (audio, XLR, speaker, snake, reel). */
    public dev.tonyd365.venuesound.block.CableType cableType() {
        return dev.tonyd365.venuesound.block.CableType.byId(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this).getPath());
    }

    public static dev.tonyd365.venuesound.block.CableType typeOf(ItemStack stack) {
        return stack.getItem() instanceof AudioCableItem c ? c.cableType() : dev.tonyd365.venuesound.block.CableType.AUDIO;
    }

    /** Resolves multi-block devices (PA cabinet top, console right half) to the block holding the device. */
    public static BlockPos devicePos(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof PaSpeakerBlock) {
            return PaSpeakerBlock.basePos(state, pos);
        }
        if (state.getBlock() instanceof MixerBlock) {
            return MixerBlock.mainPos(state, pos);
        }
        if (state.getBlock() instanceof dev.tonyd365.venuesound.block.ConcertSpeakerBlock) {
            return dev.tonyd365.venuesound.block.ConcertSpeakerBlock.mainPos(state, pos);
        }
        return pos;
    }

    /** The socket clicked on a device, or null if the click missed every socket. */
    @Nullable
    public static PortLayout.Port portAt(Level level, BlockPos device, String key, Direction clickedFace, net.minecraft.world.phys.Vec3 hit) {
        BlockState state = level.getBlockState(device);
        if (!state.hasProperty(DeviceBlock.FACING)) {
            return null;
        }
        Direction facing = state.getValue(DeviceBlock.FACING);
        PanelMath.Point p = PanelMath.local(device, facing, hit);
        PortLayout.Face face = clickedFace == facing ? PortLayout.Face.FRONT
                : clickedFace == facing.getOpposite() ? PortLayout.Face.BACK : null;
        if (face == null) {
            // the stand mic accepts a click anywhere
            return PortLayout.at(key, PortLayout.Face.ANY, p.u(), p.height());
        }
        return PortLayout.at(key, face, p.u(), p.height());
    }

    /** World position of a socket on the device at {@code device}. */
    public static net.minecraft.world.phys.Vec3 socketWorld(Level level, BlockPos device, String key, PortLayout.Dir dir, int index) {
        BlockState state = level.getBlockState(device);
        if (!state.hasProperty(DeviceBlock.FACING)) {
            return net.minecraft.world.phys.Vec3.atCenterOf(device);
        }
        return PanelMath.socket(state.getValue(DeviceBlock.FACING), PortLayout.byIndex(key, dir, index)).add(device.getX(), device.getY(), device.getZ());
    }

    /** Where the held cable currently ends: the last clip it runs through, or the socket it is plugged into. */
    @Nullable
    private static net.minecraft.world.phys.Vec3 heldEnd(Level level, CompoundTag tag) {
        long[] via = Nbt.getLongArray(tag, "Via");
        if (via.length > 0) {
            BlockPos clip = BlockPos.of(via[via.length - 1]);
            BlockState cs = level.getBlockState(clip);
            return cs.getBlock() instanceof CableClipBlock ? CableClipBlock.anchor(cs, clip) : null;
        }
        BlockPos from = BlockPos.of(Nbt.getLong(tag, "From"));
        if (!(level.getBlockEntity(from) instanceof AudioNodeBlockEntity src)) {
            return null;
        }
        return socketWorld(level, from, src.deviceKey(), PortLayout.Dir.OUT, Nbt.getInt(tag, "FromPort"));
    }

    /** Runs the held cable through a clip. */
    private static InteractionResult useClip(Level level, Player player, ItemStack stack, BlockPos clip) {
        CompoundTag tag = StackData.read(stack);
        if (!tag.contains("From")) {
            say(player, Component.translatable("message.venuesound.clip_need_cable").withStyle(ChatFormatting.YELLOW));
            return InteractionResult.SUCCESS;
        }
        net.minecraft.world.phys.Vec3 end = heldEnd(level, tag);
        net.minecraft.world.phys.Vec3 here = CableClipBlock.anchor(level.getBlockState(clip), clip);
        if (end == null) {
            clearHeld(stack);
            say(player, Component.translatable("message.venuesound.cable_source_gone").withStyle(ChatFormatting.RED));
            return InteractionResult.SUCCESS;
        }
        int maxLength = typeOf(stack).maxLength;
        if (end.distanceTo(here) > maxLength) {
            say(player, Component.translatable("message.venuesound.cable_too_far", maxLength).withStyle(ChatFormatting.RED));
            return InteractionResult.SUCCESS;
        }
        if (!CableRoute.clear(level, end, here)) {
            say(player, Component.translatable("message.venuesound.cable_blocked").withStyle(ChatFormatting.RED));
            return InteractionResult.SUCCESS;
        }
        long[] via = Nbt.getLongArray(tag, "Via");
        long[] more = java.util.Arrays.copyOf(via, via.length + 1);
        more[via.length] = clip.asLong();
        StackData.edit(stack, t -> t.putLongArray("Via", more));
        click(level, clip);
        say(player, Component.translatable("message.venuesound.clip_added", more.length));
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (level.isClientSide || player == null) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = context.getItemInHand();
        BlockPos clicked = devicePos(level, context.getClickedPos());
        PortLayout.Port port = level.getBlockEntity(clicked) instanceof AudioNodeBlockEntity t
                ? portAt(level, clicked, t.deviceKey(), context.getClickedFace(), context.getClickLocation()) : null;
        if (player.isShiftKeyDown() && port != null && level.getBlockEntity(clicked) instanceof AudioNodeBlockEntity target) {
            // older clip-routed cables (worlds from before physical cables): sneak-click a socket to unplug
            if (port.givesOut()) {
                target.unplugPort(port.index());
            }
            if (target instanceof MixerBlockEntity mixer && port.dir() == PortLayout.Dir.IN) {
                BlockPos upstream = mixer.getInput(port.index());
                if (upstream != null && level.getBlockEntity(upstream) instanceof AudioNodeBlockEntity src) {
                    for (AudioNodeBlockEntity.Link l : src.getLinks()) {
                        if (l.target().equals(clicked)) {
                            src.unplugPort(l.fromPort());
                        }
                    }
                }
                mixer.releaseInputSlot(port.index());
            } else if (port.acceptsIn()) {
                // an input on any other device: find the cable's other end (the device sending into
                // this socket) among the loaded devices within cable reach, and unplug it there
                unplugInto(level, clicked, port.index());
            }
            clearHeld(stack);
            say(player, Component.translatable("message.venuesound.cable_unplugged_port", port.label()));
            return InteractionResult.SUCCESS;
        }

        if (level instanceof net.minecraft.server.level.ServerLevel sl && player instanceof net.minecraft.server.level.ServerPlayer sp) {
            dev.tonyd365.venuesound.cable.CableManager.get(sl).create(sp, stack, cableType(), context.getClickedPos(), context.getClickedFace(),
                    context.getClickLocation());
        }
        return InteractionResult.SUCCESS;
    }

    /** Unplugs every cable that ends in input socket {@code toPort} of the device at {@code target}. */
    private static void unplugInto(Level level, BlockPos target, int toPort) {
        int reach = (dev.tonyd365.venuesound.block.CableType.SNAKE.maxLength >> 4) + 1;
        int cx = target.getX() >> 4, cz = target.getZ() >> 4;
        java.util.List<AudioNodeBlockEntity> sources = new java.util.ArrayList<>();
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    for (var be : chunk.getBlockEntities().values()) {
                        if (be instanceof AudioNodeBlockEntity src) {
                            sources.add(src);
                        }
                    }
                }
            }
        }
        for (AudioNodeBlockEntity src : sources) {
            for (AudioNodeBlockEntity.Link l : java.util.List.copyOf(src.getLinks())) {
                if (l.target().equals(target) && l.toPort() == toPort) {
                    src.unplugPort(l.fromPort());
                }
            }
        }
    }

    /** "IN 3 is an XLR/TRS socket: this cable has TRS plugs." plus which cable would fit. */
    private static Component wrongPlug(PortLayout.Port port, PortLayout.Connector socket, dev.tonyd365.venuesound.block.CableType cable) {
        String fits = switch (socket) {
            case XLR -> "item.venuesound.xlr_cable";
            case TRS -> "item.venuesound.audio_cable";
            case COMBO -> "item.venuesound.xlr_cable";
            case SPEAKON -> "item.venuesound.speaker_cable";
            case MULTIPIN -> "item.venuesound.snake_cable";
            case ANY -> "item.venuesound.audio_cable";
        };
        return Component.translatable("message.venuesound.cable_wrong_plug", port.label(), socket.label, cable.plug.label,
                Component.translatable(fits)).withStyle(ChatFormatting.RED);
    }

    private static void click(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.TRIPWIRE_ATTACH, SoundSource.BLOCKS, 0.5F, 1.4F);
    }

    private static void clearHeld(ItemStack stack) {
        if (StackData.has(stack)) {
            StackData.edit(stack, tag -> {
                tag.remove("From");
                tag.remove("FromDim");
                tag.remove("FromPort");
                tag.remove("FromLabel");
                tag.remove("Via");
            });
        }
    }

    private static void say(Player player, Component message) {
        player.displayClientMessage(message, true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && StackData.read(stack).contains("From")) {
            if (!level.isClientSide) {
                clearHeld(stack);
                say(player, Component.translatable("message.venuesound.cable_cleared"));
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (typeOf(stack) == dev.tonyd365.venuesound.block.CableType.SNAKE && StackData.read(stack).contains("Bundle")) {
            // the multicore snake in the air: tail length at the breakout of the bundle it builds
            if (level instanceof net.minecraft.server.level.ServerLevel sl && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                dev.tonyd365.venuesound.cable.CableManager.get(sl).cycleTail(sp, stack, player.isShiftKeyDown());
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return StackData.read(stack).contains("From");
    }

    @Override
    protected void addTooltip(ItemStack stack, List<Component> tooltip) {
        dev.tonyd365.venuesound.block.CableType type = cableType();
        tooltip.add(Component.translatable("tooltip.venuesound.cable." + type.id, (int) type.length).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable(type.adapter() ? "tooltip.venuesound.adapter_help" : "tooltip.venuesound.cable_help").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.venuesound.cable_help2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
