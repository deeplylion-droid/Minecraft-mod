package com.disabilities.mixin;

import com.disabilities.world.FastWorld;
import com.disabilities.world.Plan;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.EnderEyeItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnderEyeItem.class)
public abstract class EnderEyeItemMixin {
    /** Fast world: a thrown eye flies towards the stronghold next to the village. */
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;findNearestMapStructure(Lnet/minecraft/tags/TagKey;Lnet/minecraft/core/BlockPos;IZ)Lnet/minecraft/core/BlockPos;"))
    private BlockPos disabilities$nearStronghold(ServerLevel level, TagKey<Structure> tag, BlockPos pos, int radius, boolean createReference,
            Operation<BlockPos> original) {
        Plan plan = FastWorld.plan(level.getServer());
        if (plan != null && plan.portalRoom() != Plan.NONE && level.dimension() == Level.OVERWORLD) {
            return BlockPos.of(plan.portalRoom());
        }
        return original.call(level, tag, pos, radius, createReference);
    }
}
