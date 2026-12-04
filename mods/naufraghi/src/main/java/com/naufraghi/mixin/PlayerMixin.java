package com.naufraghi.mixin;

import com.naufraghi.data.ModData;
import com.naufraghi.survival.ThirstLogic;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Too thirsty to sprint, like when too hungry; blows hurt more on sunburnt skin. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "hasEnoughFoodToDoExhaustiveManoeuvres", at = @At("RETURN"), cancellable = true)
    private void naufraghi$thirsty(CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (cir.getReturnValueZ() && !self.getAbilities().mayfly && ModData.thirst(self).level() <= ThirstLogic.NO_SPRINT) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float naufraghi$sunburnt(float damage, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) net.minecraft.world.damagesource.DamageSource source) {
        Player self = (Player) (Object) this;
        if (source.getEntity() != null && damage > 0.0F) {
            return damage * com.naufraghi.survival.SunburnLogic.hurtFactor(self);
        }
        return damage;
    }

    /** Swallowed: there is no getting off the anaconda by pressing shift. */
    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void naufraghi$swallowed(CallbackInfoReturnable<Boolean> cir) {
        if (com.naufraghi.entity.Anaconda.holding((Player) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    /** Dead: what they carried goes into a grave where they fell instead of being scattered. */
    @Inject(method = "dropEquipment", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;dropAll()V"))
    private void naufraghi$grave(net.minecraft.server.level.ServerLevel level, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if ((Object) this instanceof net.minecraft.server.level.ServerPlayer dead) {
            com.naufraghi.server.Graves.bury(level, dead);
        }
    }
}
