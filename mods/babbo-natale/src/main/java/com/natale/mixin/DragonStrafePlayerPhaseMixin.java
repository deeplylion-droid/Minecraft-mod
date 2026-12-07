package com.natale.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.natale.boss.PoopBomb;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.AbstractDragonPhaseInstance;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonStrafePlayerPhase;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The dragon's fireball becomes a huge poop, catapulted from under the reindeer's tail in a high arc. */
@Mixin(DragonStrafePlayerPhase.class)
public abstract class DragonStrafePlayerPhaseMixin extends AbstractDragonPhaseInstance {
    @Shadow
    private @Nullable LivingEntity attackTarget;

    protected DragonStrafePlayerPhaseMixin(EnderDragon dragon) {
        super(dragon);
    }

    @WrapOperation(method = "doServerTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean natale$poop(ServerLevel level, Entity entity, Operation<Boolean> original) {
        if (entity instanceof DragonFireball && this.attackTarget != null) {
            return original.call(level, PoopBomb.lob(level, this.dragon, this.attackTarget));
        }
        return original.call(level, entity);
    }
}
