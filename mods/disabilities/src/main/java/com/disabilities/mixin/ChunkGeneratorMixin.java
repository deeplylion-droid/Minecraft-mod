package com.disabilities.mixin;

import com.disabilities.world.FastWorld;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
    /** Fast world: the planned fortress and stronghold are put in their chunk before the normal ones. */
    @Inject(method = "createStructures", at = @At("HEAD"))
    private void disabilities$force(RegistryAccess registryAccess, ChunkGeneratorStructureState state, StructureManager structureManager,
            ChunkAccess centerChunk, StructureTemplateManager templates, ResourceKey<Level> level, CallbackInfo ci) {
        FastWorld.forceStructures((ChunkGenerator) (Object) this, registryAccess, state, structureManager, centerChunk, templates, level);
    }

    /** Fast world: no other fortress or bastion around the planned one. */
    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void disabilities$suppress(StructureSet.StructureSelectionEntry selected, StructureManager structureManager, RegistryAccess registryAccess,
            RandomState randomState, StructureTemplateManager templates, long seed, ChunkAccess centerChunk, ChunkPos sourceChunkPos,
            ResourceKey<Level> level, Climate.Sampler sampler, CallbackInfoReturnable<Boolean> cir) {
        if (FastWorld.suppress(selected.structure(), sourceChunkPos, level)) {
            cir.setReturnValue(false);
        }
    }
}
