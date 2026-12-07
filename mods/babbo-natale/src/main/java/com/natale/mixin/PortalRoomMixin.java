package com.natale.mixin;

import com.natale.world.FastWorld;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StrongholdPieces.PortalRoom.class)
public abstract class PortalRoomMixin {
    private static final ThreadLocal<int[]> NATALE$FRAME = ThreadLocal.withInitial(() -> new int[1]);

    @Inject(method = "postProcess", at = @At("HEAD"))
    private void natale$start(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
            BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos, CallbackInfo ci) {
        NATALE$FRAME.get()[0] = 0;
    }

    /** Fast Christmas world: exactly half of the twelve frames have an eye (the same ones in every chunk). */
    @WrapOperation(method = "postProcess", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextFloat()F"))
    private float natale$eyes(RandomSource random, Operation<Float> original) {
        float value = original.call(random);
        if (!FastWorld.active) {
            return value;
        }
        int[] frame = NATALE$FRAME.get();
        int i = frame[0]++;
        if (i < FastWorld.EYES.length) {
            return FastWorld.EYES[i] ? 1.0F : 0.0F;
        }
        return value;
    }
}
