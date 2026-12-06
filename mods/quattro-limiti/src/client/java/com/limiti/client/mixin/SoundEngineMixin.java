package com.limiti.client.mixin;

import com.limiti.client.Fx;
import com.limiti.client.Me;
import com.limiti.limit.Limit;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    /** Deaf: no sound at all (and no subtitles). Blind: sounds show where they come from. */
    @Inject(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
            at = @At("HEAD"), cancellable = true)
    private void limiti$play(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        if (Me.has(Limit.DEAF)) {
            cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
            return;
        }
        Fx.onSound(sound);
    }

    /** Silences what was already playing (music, loops) when the deafness starts. */
    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), cancellable = true)
    private void limiti$volume(float volume, SoundSource source, CallbackInfoReturnable<Float> cir) {
        if (Me.has(Limit.DEAF)) {
            cir.setReturnValue(0.0F);
        }
    }
}
