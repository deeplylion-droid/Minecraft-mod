package com.elementi.mixin;

import com.elementi.element.Element;
import com.elementi.rule.Bodies;
import com.elementi.rule.Rules;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    /** Earth in the water: no swimming up, only a jump from the bottom (one block, to walk out). */
    @Inject(method = "jumpInLiquid", at = @At("HEAD"), cancellable = true)
    private void elementi$sink(TagKey<Fluid> type, CallbackInfo ci) {
        if ((Object) this instanceof Player p && type == FluidTags.WATER && Rules.pays(p, Element.TERRA)) {
            if (p.onGround()) {
                Vec3 v = p.getDeltaMovement();
                p.setDeltaMovement(v.x, 0.46, v.z);
            }
            ci.cancel();
        }
    }

    /** The undead take gas for one of theirs. */
    @ModifyReturnValue(method = "canAttack", at = @At("RETURN"))
    private boolean elementi$oneOfThem(boolean can, @Local(argsOnly = true) LivingEntity target) {
        return can && !Bodies.oneOfThem((LivingEntity) (Object) this, target);
    }
}
