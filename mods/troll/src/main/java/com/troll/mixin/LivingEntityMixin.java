package com.troll.mixin;

import com.troll.creature.CreatureBody;
import com.troll.creature.CreatureFile;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A fish breathes under water. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "canBreatheUnderwater", at = @At("HEAD"), cancellable = true)
    private void troll$gills(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity e = (LivingEntity) (Object) this;
        if (CreatureBody.is(e) && CreatureFile.of(e.level()).water) {
            cir.setReturnValue(true);
        }
    }
}
