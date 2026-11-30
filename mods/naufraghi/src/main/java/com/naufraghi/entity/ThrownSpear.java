package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.item.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * A thrown stone spear: 8 damage, it sticks in the ground or bounces off what it hits, and it floats
 * when it falls in the sea (walk or swim over it to take it back).
 */
public class ThrownSpear extends AbstractArrow {
    public static final float DAMAGE = 8.0F;
    /** Ticks it stays on the ground before vanishing (five minutes). */
    private static final int LIFE = 6000;
    private boolean dealtDamage;
    private int lying;

    public ThrownSpear(EntityType<? extends ThrownSpear> type, Level level) {
        super(type, level);
    }

    public ThrownSpear(Level level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.THROWN_SPEAR, owner, level, stack, null);
    }

    /** Floating on the water, not stuck anywhere. */
    public boolean floating() {
        return !this.isInGround() && this.isInWater();
    }

    @Override
    public void tick() {
        if (Shark.DEBUG && !this.level().isClientSide() && this.tickCount < 12) {
            com.naufraghi.Naufraghi.LOGGER.info("[spear] t{} at {} vel {} ground {}", this.tickCount, this.position(), this.getDeltaMovement(), this.isInGround());
        }
        if (this.inGroundTime > 4) {
            this.dealtDamage = true;
        }
        super.tick();
        if (this.floating()) {
            // wood floats: up to the surface, then it lies flat and drifts slowly
            double surface = this.getBlockY() + this.level().getFluidState(this.blockPosition()).getHeight(this.level(), this.blockPosition());
            Vec3 v = this.getDeltaMovement();
            double up = this.getY() < surface - 0.12 ? 0.075 : this.getY() > surface + 0.02 ? -0.02 : -v.y * 0.5;
            this.setDeltaMovement(v.x * 0.82, v.y * 0.7 + up, v.z * 0.82);
            this.setXRot(this.getXRot() * 0.85F);
            this.dealtDamage = this.dealtDamage || this.tickCount > 40;
            if (!this.level().isClientSide() && ++this.lying > LIFE) {
                this.discard();
            }
        }
    }

    @Override
    protected @Nullable EntityHitResult findHitEntity(Vec3 from, Vec3 to) {
        return this.dealtDamage ? null : super.findHitEntity(from, to);
    }

    @Override
    protected Collection<EntityHitResult> findHitEntities(Vec3 from, Vec3 to) {
        EntityHitResult e = this.findHitEntity(from, to);
        return e != null ? List.of(e) : List.of();
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        Entity entity = hitResult.getEntity();
        if (Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[spear] hit {} at {}", entity, this.position());
        }
        Entity owner = this.getOwner();
        DamageSource source = this.damageSources().source(ModDamage.SPEAR, this, owner == null ? this : owner);
        float dmg = DAMAGE;
        if (this.level() instanceof ServerLevel serverLevel) {
            dmg = EnchantmentHelper.modifyDamage(serverLevel, this.getWeaponItem(), entity, source, dmg);
        }
        this.dealtDamage = true;
        boolean hurt = entity.hurtOrSimulate(source, dmg);
        if (hurt && entity instanceof LivingEntity mob) {
            this.doKnockback(mob, source);
            this.doPostHurtEffects(mob);
        }
        if (entity.projectileReceivesSideEffectsOnHit(hurt)) {
            this.playSound(SoundEvents.TRIDENT_HIT, 1.0F, 1.0F);
            this.deflect(ProjectileDeflection.REVERSE, entity, this.owner, false, new Vec3(0.02, 0.2, 0.02));
        }
    }

    @Override
    public ItemStack getWeaponItem() {
        return this.getPickupItemStackOrigin();
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(ModItems.SPEAR);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    @Override
    public void playerTouch(Player player) {
        // like an arrow, plus: a floating spear can be picked up by swimming over it
        if (!this.level().isClientSide() && this.floating() && this.tickCount > 20 && this.shakeTime <= 0) {
            if (this.tryPickup(player)) {
                player.take(this, 1);
                this.discard();
            }
            return;
        }
        super.playerTouch(player);
    }

    @Override
    protected void tickDespawn() {
        if (++this.lying > LIFE) {
            this.discard();
        }
    }

    @Override
    protected float getWaterInertia() {
        return 0.6F;
    }

    @Override
    public boolean shouldRender(double camX, double camY, double camZ) {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.dealtDamage = input.getBooleanOr("DealtDamage", false);
        this.lying = input.getIntOr("Lying", 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("DealtDamage", this.dealtDamage);
        output.putInt("Lying", this.lying);
    }

    /** For the renderer: how much the spear is tilted (degrees), floating spears lie flat. */
    public float renderPitch(float partial) {
        return Mth.lerp(partial, this.xRotO, this.getXRot());
    }
}
