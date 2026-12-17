package com.tsunami.entity;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.item.ModItems;
import com.tsunami.power.Storm;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The thrown storm spear: where it hits (a creature or the ground) a lightning falls from the sky and arcs jump to
 * the creatures near; then it flies back to the hand of who threw it, like a trident with loyalty.
 */
public class StormSpearEntity extends AbstractArrow {
    /** The spear itself, on the creature it hits. */
    public static final float HIT_DAMAGE = 12.0F;
    /** The lightning where it lands. */
    public static final float STRIKE_DAMAGE = 16.0F;
    public static final float STRIKE_RADIUS = 3.0F;
    /** The arcs: so many jumps, so far, this much for the first. */
    public static final int ARC_JUMPS = 3;
    public static final float ARC_RANGE = 8.0F;
    public static final float ARC_DAMAGE = 8.0F;
    /** How fast it comes back (like loyalty III). */
    private static final int LOYALTY = 3;

    private boolean struck;
    private int returning;

    public StormSpearEntity(EntityType<? extends StormSpearEntity> type, Level level) {
        super(type, level);
    }

    public StormSpearEntity(Level level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.LANCIA_TEMPESTA, owner, level, stack, null);
    }

    @Override
    public void tick() {
        if (this.inGroundTime > 2) {
            this.struck = true;
        }
        Entity owner = this.getOwner();
        if ((this.struck || this.isNoPhysics()) && owner != null) {
            if (!owner.isAlive() || owner instanceof ServerPlayer p && p.isSpectator()) {
                if (this.level() instanceof ServerLevel level && this.pickup == Pickup.ALLOWED) {
                    this.spawnAtLocation(level, this.getPickupItem(), 0.1F);
                }
                this.discard();
                return;
            }
            // back to the hand
            this.setNoPhysics(true);
            Vec3 to = owner.getEyePosition().subtract(this.position());
            this.setPosRaw(this.getX(), this.getY() + to.y * 0.015 * LOYALTY, this.getZ());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.95).add(to.normalize().scale(0.05 * LOYALTY)));
            if (this.returning == 0) {
                this.playSound(ModSounds.SPEAR_RETURN, 4.0F, 1.0F);
            }
            this.returning++;
        }
        super.tick();
        if (this.level().isClientSide() && this.tickCount % 2 == 0) {
            this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
        }
    }

    @Override
    protected @Nullable EntityHitResult findHitEntity(Vec3 from, Vec3 to) {
        return this.struck ? null : super.findHitEntity(from, to);
    }

    @Override
    protected Collection<EntityHitResult> findHitEntities(Vec3 from, Vec3 to) {
        EntityHitResult e = this.findHitEntity(from, to);
        return e != null ? List.of(e) : List.of();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && ElementBolt.canHurt(this.getOwner(), target, true, false);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        Entity entity = hit.getEntity();
        Entity owner = this.getOwner();
        DamageSource source = this.damageSources().source(ModDamage.SPEAR, this, owner == null ? this : owner);
        float k = entity instanceof LivingEntity l && Elemental.of(l) != null ? Elemental.of(l).hitBy(Element.TEMPESTA) : 1.0F;
        this.struck = true;
        boolean hurt = entity.hurtOrSimulate(source, HIT_DAMAGE * k);
        if (hurt && entity instanceof LivingEntity mob) {
            this.doKnockback(mob, source);
        }
        this.strike(entity.position(), entity instanceof LivingEntity l ? l : null);
        this.setDeltaMovement(this.getDeltaMovement().multiply(-0.02, -0.1, -0.02));
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!this.struck) {
            this.struck = true;
            this.strike(hit.getLocation(), null);
        }
    }

    /** The lightning and the arcs where it hit. */
    private void strike(Vec3 at, LivingEntity first) {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        Entity owner = this.getOwner();
        Storm.strike(level, at, owner, true, STRIKE_DAMAGE, STRIKE_RADIUS, ModDamage.SPEAR);
        LivingEntity next = null;
        double best = ARC_RANGE * ARC_RANGE;
        for (LivingEntity l : Storm.targets(level, at, ARC_RANGE, owner, true)) {
            double d = l.distanceToSqr(at);
            if (l != first && d < best) {
                best = d;
                next = l;
            }
        }
        if (next != null) {
            Storm.chain(level, owner, true, at.add(0.0, 0.5, 0.0), next, ARC_JUMPS - 1, ARC_RANGE, ARC_DAMAGE, ModDamage.SPEAR);
        }
    }

    @Override
    protected boolean tryPickup(Player player) {
        return super.tryPickup(player) || this.isNoPhysics() && this.ownedBy(player) && player.getInventory().add(this.getPickupItem());
    }

    @Override
    public void playerTouch(Player player) {
        if (this.ownedBy(player) || this.getOwner() == null) {
            super.playerTouch(player);
        }
    }

    @Override
    public ItemStack getWeaponItem() {
        return this.getPickupItemStackOrigin();
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(ModItems.LANCIA_TEMPESTA);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    @Override
    protected void tickDespawn() {
        int life = this.pickup == Pickup.ALLOWED ? 1200 : 200;
        if (this.inGroundTime > life) {
            this.discard();
        }
    }

    @Override
    protected float getWaterInertia() {
        return 0.99F;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Struck", this.struck);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.struck = input.getBooleanOr("Struck", false);
    }
}
