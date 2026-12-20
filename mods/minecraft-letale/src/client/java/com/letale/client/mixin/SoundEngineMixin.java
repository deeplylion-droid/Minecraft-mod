package com.letale.client.mixin;

import com.letale.data.Leper;
import com.letale.data.ModData;
import com.letale.leprosy.LeperPart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A leper without his ears hears less: one ear gone, everything a bit softer; both gone, much softer. */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    @Inject(method = "calculateVolume(FLnet/minecraft/sounds/SoundSource;)F", at = @At("RETURN"), cancellable = true)
    private void letale$ears(float volume, SoundSource source, CallbackInfoReturnable<Float> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || source == SoundSource.MASTER || source == SoundSource.UI) {
            return;
        }
        Leper leper = ModData.leper(mc.player);
        if (leper == null) {
            return;
        }
        int ears = (leper.lost(LeperPart.EAR_L.bit()) ? 1 : 0) + (leper.lost(LeperPart.EAR_R.bit()) ? 1 : 0);
        if (ears > 0) {
            cir.setReturnValue(cir.getReturnValueF() * (ears == 1 ? 0.7F : 0.45F));
        }
    }
}
