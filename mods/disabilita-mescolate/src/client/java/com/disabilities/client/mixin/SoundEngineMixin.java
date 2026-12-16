package com.disabilities.client.mixin;

import net.minecraft.client.player.LocalPlayer;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.disabilities.client.Fx;
import com.disabilities.client.Me;
import com.disabilities.condition.Condition;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    /** Deaf: no sound at all (and no subtitles). Blind: sounds show where they come from. */
    @Inject(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
            at = @At("HEAD"), cancellable = true)
    private void disabilities$play(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        if (Me.has(Condition.DEAF)) {
            cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
            return;
        }
        if (Me.has(Condition.ANALGESIA) && disabilities$ownGroan(sound)) {
            cir.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
            return;
        }
        Fx.onSound(sound);
        Fx.onNoise(sound);
    }

    /** Analgesia: your own hurt sounds (you do not even groan). */
    @Unique
    private static boolean disabilities$ownGroan(SoundInstance sound) {
        LocalPlayer player = Me.player();
        if (player == null || sound.isRelative()) {
            return false;
        }
        String path = sound.getIdentifier().getPath();
        return path.startsWith("entity.player.hurt") && player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()) < 2.5;
    }

    /** Hyperacusis: sounds carry further (and so are louder at every distance). */
    @ModifyExpressionValue(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/sounds/Sound;getAttenuationDistance(F)F"))
    private float disabilities$farther(float distance) {
        return Me.has(Condition.HYPERACUSIS) ? distance * 1.6F : distance;
    }

    /** Silences what was already playing (music, loops) when deafness starts. */
    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), cancellable = true)
    private void disabilities$volume(float volume, SoundSource source, CallbackInfoReturnable<Float> cir) {
        if (Me.has(Condition.DEAF)) {
            cir.setReturnValue(0.0F);
        } else if (Fx.earPain() && source != SoundSource.UI) {
            // after the pain everything sounds muffled, except the ringing
            cir.setReturnValue(cir.getReturnValueF() * 0.25F);
        }
    }
}
