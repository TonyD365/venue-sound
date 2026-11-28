package dev.tonyd365.venuesound.item;

import dev.tonyd365.venuesound.Registration;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * A handheld condenser microphone on a cable. Drag the female end of an XLR cable, hold the mic in
 * your main hand and right-click: the cable plugs into the mic. While you carry it, your voice goes
 * down the cable into whatever input the other end reaches, like a stand mic would; being a
 * condenser it needs +48V phantom power on that console input, carried over XLR only.
 */
public class WiredMicItem extends dev.tonyd365.venuesound.compat.ModItem {

    public WiredMicItem(Properties properties) {
        super(properties);
    }

    public static boolean inMainHand(Player player) {
        return player.getItemInHand(InteractionHand.MAIN_HAND).getItem() instanceof WiredMicItem;
    }

    /** Whether the player has a wired mic anywhere in their inventory (hands included). */
    public static boolean carried(Player player) {
        if (player.getOffhandItem().is(Registration.WIRED_MIC)) {
            return true;
        }
        for (ItemStack s : player.getInventory().items) {
            if (s.is(Registration.WIRED_MIC)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void addTooltip(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.translatable("tooltip.venuesound.wired_mic").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.venuesound.wired_mic2").withStyle(ChatFormatting.GRAY));
    }
}
