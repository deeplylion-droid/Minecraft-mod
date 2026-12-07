package com.natale.mixin;

import com.natale.boss.GiantReindeer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.AbstractDragonSittingPhase;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonSittingFlamingPhase;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The perched dragon's breath is the reindeer's blizzard: a freezing patch of snow instead of purple fire. */
@Mixin(DragonSittingFlamingPhase.class)
public abstract class DragonSittingFlamingPhaseMixin extends AbstractDragonSittingPhase {
    @Shadow
    private int flameTicks;
    @Shadow
    private @Nullable AreaEffectCloud flame;

    protected DragonSittingFlamingPhaseMixin(EnderDragon dragon) {
        super(dragon);
    }

    @Inject(method = "doServerTick", at = @At("TAIL"))
    private void natale$blizzard(ServerLevel level, CallbackInfo ci) {
        if (this.flameTicks == 10 && this.flame != null) {
            GiantReindeer.blizzard(level, this.dragon, this.flame);
        }
    }

    @ModifyArg(method = "doClientTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"), index = 0)
    private ParticleOptions natale$snow(ParticleOptions original) {
        return ParticleTypes.SNOWFLAKE;
    }
}
