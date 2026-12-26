package com.ondate.mixin;

import com.mojang.serialization.Lifecycle;
import com.ondate.Ondate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla calls a world with an extra dimension "experimental" and warns every time it is loaded. The abyss is a flat world
 * full of water: as stable as anything, so no warning.
 */
@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsMixin {
    private static final ResourceKey<LevelStem> ABYSS = ResourceKey.create(Registries.LEVEL_STEM, Ondate.id("abisso"));

    @Inject(method = "checkStability", at = @At("HEAD"), cancellable = true)
    private static void ondate$abyssIsStable(ResourceKey<LevelStem> key, LevelStem stem, CallbackInfoReturnable<Lifecycle> cir) {
        if (ABYSS.equals(key)) {
            cir.setReturnValue(Lifecycle.stable());
        }
    }
}
