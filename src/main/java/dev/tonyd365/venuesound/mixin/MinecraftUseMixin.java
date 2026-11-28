package dev.tonyd365.venuesound.mixin;

import dev.tonyd365.venuesound.client.CableClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Right-click on a cable (or while dragging one) is about the cable, whatever is in your hand,
 * even an empty hand aimed at the air: it goes to {@link CableClient} before Minecraft uses the item.
 */
@Mixin(Minecraft.class)
public class MinecraftUseMixin {

    @Shadow
    private int rightClickDelay;

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void venuesound$useCable(CallbackInfo ci) {
        if (CableClient.onUse((Minecraft) (Object) this)) {
            rightClickDelay = 4;
            ci.cancel();
        }
    }
}
