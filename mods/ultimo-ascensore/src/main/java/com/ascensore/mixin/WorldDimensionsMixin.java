package com.ascensore.mixin;

import com.ascensore.Ascensore;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vanilla calls a world with one more dimension "experimental" and warns every time it is loaded. The tower is an empty flat world: no warning. */
@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsMixin {
    private static final ResourceKey<LevelStem> TOWER = ResourceKey.create(Registries.LEVEL_STEM, Ascensore.id("torre"));

    @Inject(method = "checkStability", at = @At("HEAD"), cancellable = true)
    private static void ascensore$towerIsStable(ResourceKey<LevelStem> key, LevelStem stem, CallbackInfoReturnable<Lifecycle> cir) {
        if (TOWER.equals(key)) {
            cir.setReturnValue(Lifecycle.stable());
        }
    }
}
