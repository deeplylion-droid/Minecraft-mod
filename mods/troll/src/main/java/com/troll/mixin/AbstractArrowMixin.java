package com.troll.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.troll.arena.Arena;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Arrows fly out of the one-chunk arena: from inside it, they are the only way to reach the End's crystals. */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;clipIncludingBorder(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult troll$overTheBorder(Level level, ClipContext context, Operation<BlockHitResult> original) {
        return Arena.arrowsOut(level) ? level.clip(context) : original.call(level, context);
    }
}
