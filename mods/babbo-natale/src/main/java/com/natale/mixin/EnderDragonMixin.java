package com.natale.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.natale.ModDamage;
import com.natale.boss.ReindeerBoss;
import com.natale.boss.ReindeerShape;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Ender Dragon is the Giant Reindeer: its hit boxes have the reindeer's sizes and sit on the reindeer's
 * head, neck, body, legs and hooves (moved like the model, see {@link ReindeerShape}); its trampling and goring
 * hurt as "trampled by the Giant Reindeer".
 */
@Mixin(EnderDragon.class)
public abstract class EnderDragonMixin extends Mob implements ReindeerBoss {
    @Unique
    private float natale$perch;
    @Unique
    private float natale$perchO;

    protected EnderDragonMixin(EntityType<? extends Mob> type, Level level) {
        super(type, level);
    }

    @Override
    public float natale$perch(float partialTicks) {
        return ReindeerShape.ease(Mth.lerp(partialTicks, this.natale$perchO, this.natale$perch));
    }

    @WrapOperation(method = "<init>", at = @At(value = "NEW",
            target = "(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;Ljava/lang/String;FF)Lnet/minecraft/world/entity/boss/enderdragon/EnderDragonPart;"))
    private EnderDragonPart natale$partSize(EnderDragon parent, String name, float width, float height, Operation<EnderDragonPart> original) {
        float[] size = ReindeerShape.partSize(name, width, height);
        return original.call(parent, name, size[0], size[1]);
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void natale$perchTick(CallbackInfo ci) {
        EnderDragon self = (EnderDragon) (Object) this;
        this.natale$perchO = this.natale$perch;
        float target = self.getPhaseManager().getCurrentPhase().isSitting() && !self.isDeadOrDying() ? 1.0F : 0.0F;
        this.natale$perch = Mth.approach(this.natale$perch, target, ReindeerShape.PERCH_RATE);
    }

    @Inject(method = "tickPart", at = @At("HEAD"), cancellable = true)
    private void natale$placePart(EnderDragonPart part, double x, double y, double z, CallbackInfo ci) {
        EnderDragon self = (EnderDragon) (Object) this;
        EnderDragonPart[] parts = self.getSubEntities();
        int index = -1;
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] == part) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            return;
        }
        float tilt = ReindeerShape.tilt(self.flightHistory.get(5).y(), self.flightHistory.get(10).y());
        Vec3 at = ReindeerShape.part(index, self.getYRot(), tilt, this.natale$perch(1.0F));
        part.setPos(self.getX() + at.x, self.getY() + at.y - part.getBbHeight() / 2.0, self.getZ() + at.z);
        ci.cancel();
    }

    @WrapOperation(method = {"knockBack(Lnet/minecraft/server/level/ServerLevel;Ljava/util/List;)V",
            "hurt(Lnet/minecraft/server/level/ServerLevel;Ljava/util/List;)V"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSources;mobAttack(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/damagesource/DamageSource;"))
    private DamageSource natale$trampled(DamageSources sources, LivingEntity mob, Operation<DamageSource> original) {
        return sources.source(ModDamage.GALLOP, mob);
    }
}
