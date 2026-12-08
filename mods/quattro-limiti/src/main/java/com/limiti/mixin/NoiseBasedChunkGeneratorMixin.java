package com.limiti.mixin;

import com.limiti.world.WardenWorld;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorMixin {
    /** "Fino al Warden": the deep dark all around the planned ancient city. */
    @Inject(method = "decorateBiomeResolver", at = @At("RETURN"), cancellable = true)
    private void limiti$deepDark(Blender blender, ChunkAccess protoChunk, BiomeResolver biomeResolver, CallbackInfoReturnable<BiomeResolver> cir) {
        BiomeResolver resolver = cir.getReturnValue();
        BiomeResolver wrapped = WardenWorld.decorateBiomes((NoiseBasedChunkGenerator) (Object) this, protoChunk, resolver);
        if (wrapped != resolver) {
            cir.setReturnValue(wrapped);
        }
    }
}
