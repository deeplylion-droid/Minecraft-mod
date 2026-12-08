package com.limiti.mixin;

import com.limiti.world.Challenge;
import com.limiti.world.WardenWorld;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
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
    /** Special worlds: the planned fortress, stronghold or ancient city are put in their chunk before the normal ones. */
    @Inject(method = "createStructures", at = @At("HEAD"))
    private void limiti$force(RegistryAccess registryAccess, ChunkGeneratorStructureState state, StructureManager structureManager,
            ChunkAccess centerChunk, StructureTemplateManager templates, ResourceKey<Level> level, CallbackInfo ci) {
        Challenge.forceStructures((ChunkGenerator) (Object) this, registryAccess, state, structureManager, centerChunk, templates, level);
        WardenWorld.forceStructures((ChunkGenerator) (Object) this, registryAccess, state, structureManager, centerChunk, templates, level);
    }

    /** Special worlds: no other fortress or bastion around the planned one, nothing underground across the way to the Warden. */
    @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
    private void limiti$suppress(StructureSet.StructureSelectionEntry selected, StructureManager structureManager, RegistryAccess registryAccess,
            RandomState randomState, StructureTemplateManager templates, long seed, ChunkAccess centerChunk, ChunkPos sourceChunkPos,
            ResourceKey<Level> level, Climate.Sampler sampler, CallbackInfoReturnable<Boolean> cir) {
        if (Challenge.suppress(selected.structure(), sourceChunkPos, level) || WardenWorld.suppress(selected.structure(), sourceChunkPos, level)) {
            cir.setReturnValue(false);
        }
    }

    /** "Fino al Warden": no sculk sensors, shriekers or spawners around the stairs and the camp. */
    @Inject(method = "applyBiomeDecoration", at = @At("TAIL"))
    private void limiti$quiet(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager, CallbackInfo ci) {
        WardenWorld.afterDecoration((ChunkGenerator) (Object) this, level, chunk);
    }
}
