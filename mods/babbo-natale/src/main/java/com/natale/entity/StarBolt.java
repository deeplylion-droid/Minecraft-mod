package com.natale.entity;

import com.natale.ModDamage;
import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A golden star from the star wand: it turns toward its target (the Giant Reindeer's head too) and hits for {@link #DAMAGE}. */
public class StarBolt extends ThrowableProjectile {
    public static final float DAMAGE = 10.0F;
    public static final double SPEED = 1.15;
    /** How much the direction turns toward the target every tick (0..1). */
    public static final double TURN = 0.16;
    public static final int LIFE = 90;

    private static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(StarBolt.class, EntityDataSerializers.INT);

    public StarBolt(EntityType<? extends StarBolt> type, Level level) {
        super(type, level);
    }

    public StarBolt(Level level, LivingEntity owner, @Nullable Entity target) {
        super(ModEntities.STAR_BOLT, level);
        this.setOwner(owner);
        this.entityData.set(DATA_TARGET, target == null ? -1 : target.getId());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TARGET, -1);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    /** Where to aim: the head of the Giant Reindeer, the middle of anything else. */
    private @Nullable Vec3 aim() {
        Entity t = this.level().getEntity(this.entityData.get(DATA_TARGET));
        if (t == null || !t.isAlive()) {
            return null;
        }
        if (t instanceof EnderDragon dragon) {
            return dragon.head.getBoundingBox().getCenter();
        }
        return t.getBoundingBox().getCenter();
    }

    @Override
    public void tick() {
        Vec3 aim = this.aim();
        if (aim != null && this.tickCount > 2) {
            Vec3 v = this.getDeltaMovement();
            Vec3 want = aim.subtract(this.position()).normalize();
            Vec3 dir = v.normalize().scale(1.0 - TURN).add(want.scale(TURN)).normalize();
            this.setDeltaMovement(dir.scale(SPEED));
        }
        super.tick();
        // no air drag: keep the speed
        if (this.getDeltaMovement().lengthSqr() > 1.0E-4) {
            this.setDeltaMovement(this.getDeltaMovement().normalize().scale(SPEED));
        }
        if (this.level().isClientSide()) {
            Vec3 p = this.position();
            this.level().addParticle(new DustParticleOptions(0xFFE066, 1.2F), p.x, p.y + 0.2, p.z, 0.0, 0.0, 0.0);
            if (this.tickCount % 2 == 0) {
                this.level().addParticle(ParticleTypes.END_ROD, p.x, p.y + 0.2, p.z, 0.0, 0.0, 0.0);
            }
        } else if (this.tickCount > LIFE) {
            this.discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && !(e instanceof StarBolt);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        Entity e = hit.getEntity();
        var source = level.damageSources().source(ModDamage.STAR, this, this.getOwner());
        if (e instanceof EnderDragonPart part) {
            part.parentMob.hurt(level, part.parentMob.head, source, DAMAGE);
        } else {
            e.hurtServer(level, source, DAMAGE);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.STAR_HIT, SoundSource.PLAYERS, 1.0F, 1.0F);
            Fx.send(level, Fx.STAR_HIT, null, null, hit.getLocation(), 0.0F, 64.0);
            this.discard();
        }
    }
}
