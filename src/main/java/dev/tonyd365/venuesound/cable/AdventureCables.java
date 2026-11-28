package dev.tonyd365.venuesound.cable;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;

/**
 * Game rule {@code venuesoundAdventureCables}: whether players in adventure mode may lay, plug,
 * unplug, move, coil and label cables. Off by default, so visitors can use the desks but not rewire
 * the venue. Operating device panels is never affected.
 */
public final class AdventureCables {

    public static final GameRules.Key<GameRules.BooleanValue> RULE =
            GameRuleRegistry.register("venuesoundAdventureCables", GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(false));

    private AdventureCables() {
    }

    /** Loads the class so the rule is registered at start-up. */
    public static void register() {
    }

    public static boolean adventure(ServerPlayer player) {
        return player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE;
    }

    /** True (and tells the player) if this player may not touch cables right now. */
    public static boolean denied(ServerPlayer player) {
        if (adventure(player) && !player.serverLevel().getGameRules().getBoolean(RULE)) {
            player.displayClientMessage(Component.translatable("message.venuesound.adventure_cables").withStyle(ChatFormatting.YELLOW), true);
            return true;
        }
        return false;
    }
}
