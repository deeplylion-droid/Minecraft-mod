package com.letale.mixin;

import com.letale.mob.Nuke;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The creeper carries an atomic bomb: a longer fuse (it beeps) and a nuclear explosion. */
@Mixin(Creeper.class)
public abstract class CreeperMixin extends Monster {
    @Shadow
    private int maxSwell;

    @Shadow
    public abstract boolean isPowered();

    protected CreeperMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void letale$longerFuse(EntityType<? extends Creeper> type, Level level, CallbackInfo ci) {
        this.maxSwell = 44;
    }

    /** A creeper loaded without a fuse of its own (summoned with data) gets the long fuse too (the client always has it). */
    @Inject(method = "readAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueInput;)V", at = @At("TAIL"))
    private void letale$keepLongFuse(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
        if (this.maxSwell == 30) {
            this.maxSwell = 44;
        }
    }

    @WrapOperation(method = "explodeCreeper", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)V"))
    private void letale$nuke(ServerLevel level, Entity source, double x, double y, double z, float r, Level.ExplosionInteraction interaction,
            Operation<Void> original) {
        Nuke.detonate(level, (Creeper) (Object) this, x, y, z, this.isPowered());
    }
}
