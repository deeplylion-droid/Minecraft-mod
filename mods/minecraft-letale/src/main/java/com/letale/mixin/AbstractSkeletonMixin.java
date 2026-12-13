package com.letale.mixin;

import com.letale.item.ModItems;
import com.letale.mob.Mobs;
import com.letale.mob.SniperGoal;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Most skeletons get a sniper rifle instead of the bow, and the sniper's goal instead of the bow's. */
@Mixin(AbstractSkeleton.class)
public abstract class AbstractSkeletonMixin extends Monster {
    protected AbstractSkeletonMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Inject(method = "populateDefaultEquipmentSlots", at = @At("TAIL"))
    private void letale$rifle(RandomSource random, DifficultyInstance difficulty, CallbackInfo ci) {
        if (random.nextFloat() < Mobs.SNIPER_SHARE) {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SNIPER_RIFLE));
            this.setDropChance(EquipmentSlot.MAINHAND, Mobs.RIFLE_DROP);
        }
    }

    @Inject(method = "reassessWeaponGoal", at = @At("TAIL"))
    private void letale$sniperGoal(CallbackInfo ci) {
        if (this.level().isClientSide()) {
            return;
        }
        this.goalSelector.getAvailableGoals().removeIf(g -> g.getGoal() instanceof SniperGoal && !g.isRunning());
        if (!Mobs.isSniper((AbstractSkeleton) (Object) this)) {
            return;
        }
        // the rifle replaces the bow and the melee goals vanilla just added
        this.goalSelector.getAvailableGoals().removeIf(g -> g.getPriority() == 4 && !g.isRunning() && !(g.getGoal() instanceof SniperGoal));
        boolean has = false;
        for (WrappedGoal g : this.goalSelector.getAvailableGoals()) {
            has |= g.getGoal() instanceof SniperGoal;
        }
        if (!has) {
            this.goalSelector.addGoal(4, new SniperGoal((AbstractSkeleton) (Object) this));
        }
        AttributeInstance range = this.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null && range.getBaseValue() < SniperGoal.RANGE) {
            range.setBaseValue(SniperGoal.RANGE);
        }
    }
}
