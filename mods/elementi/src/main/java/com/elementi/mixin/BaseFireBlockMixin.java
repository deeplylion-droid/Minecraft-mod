package com.elementi.mixin;

import com.elementi.rule.Exclusives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.portal.PortalShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only fire lights the portal of the Nether: for the others the flame goes out. */
@Mixin(BaseFireBlock.class)
abstract class BaseFireBlockMixin {
    @WrapOperation(method = "onPlace", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/portal/PortalShape;createPortalBlocks(Lnet/minecraft/world/level/LevelAccessor;)V"))
    private void elementi$onlyFire(PortalShape shape, LevelAccessor to, Operation<Void> original, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        if (Exclusives.portal(level, pos)) {
            original.call(shape, to);
        } else {
            level.removeBlock(pos, false);
        }
    }
}
