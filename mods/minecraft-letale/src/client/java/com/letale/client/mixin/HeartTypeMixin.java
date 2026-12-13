package com.letale.client.mixin;

import com.letale.effect.ModEffects;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The hearts of who is infected turn green like poisoned ones; of who is irradiated, black like withered ones. */
@Mixin(targets = "net.minecraft.client.gui.Hud$HeartType")
public abstract class HeartTypeMixin {
    @SuppressWarnings({"unchecked", "rawtypes"})
    @Inject(method = "forPlayer", at = @At("RETURN"), cancellable = true)
    private static void letale$illness(Player player, CallbackInfoReturnable cir) {
        Enum<?> type = (Enum<?>) cir.getReturnValue();
        if (type == null || !type.name().equals("NORMAL")) {
            return;
        }
        String want = player.hasEffect(ModEffects.RADIATION) ? "WITHERED" : player.hasEffect(ModEffects.INFECTION) ? "POISIONED" : null;
        if (want != null) {
            cir.setReturnValue(Enum.valueOf((Class) type.getDeclaringClass(), want));
        }
    }
}
