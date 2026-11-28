package dev.tonyd365.venuesound.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Line Label: right-click any point of a cable to clip a label with text onto it. One item makes
 * one label; sneak + right-click a label twice to take it off.
 */
public class LineLabelItem extends dev.tonyd365.venuesound.compat.ModItem {

    public LineLabelItem(Properties properties) {
        super(properties);
    }

    @Override
    protected void addTooltip(ItemStack stack, List<Component> tooltip) {
        tooltip.add(Component.translatable("tooltip.venuesound.line_label").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.venuesound.line_label2").withStyle(ChatFormatting.GRAY));
    }
}
