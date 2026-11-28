package dev.tonyd365.venuesound.mixin;

import dev.tonyd365.venuesound.client.AreaCapture;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Area sound capture: a sound inside a cabled capture zone is muted here and routed through the console. */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {

    @Shadow
    @Final
    private SoundManager soundManager;

    @Shadow
    @Final
    private SoundBufferLibrary soundBuffers;

    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void venuesound$capture(SoundInstance sound, CallbackInfo ci) {
        if (AreaCapture.capture(sound, soundManager, soundBuffers)) {
            ci.cancel();
        }
    }

    @Inject(method = "stop(Lnet/minecraft/client/resources/sounds/SoundInstance;)V", at = @At("HEAD"))
    private void venuesound$stop(SoundInstance sound, CallbackInfo ci) {
        AreaCapture.stop(sound);
    }

    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
    private void venuesound$active(SoundInstance sound, CallbackInfoReturnable<Boolean> cir) {
        if (AreaCapture.isCaptured(sound)) {
            cir.setReturnValue(true);
        }
    }
}
