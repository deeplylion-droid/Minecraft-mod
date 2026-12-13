package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * An iron ball from the pirates' guns: a long arc, then a blast that hurts whoever is near (it does not
 * break blocks: the island stays as it is), smashes raft logs, or a tall column of water if it falls in
 * the sea.
 */
public class Cannonball extends ThrowableItemProjectile {
    /** Damage at the centre, its radius, and what it does to a raft's logs. */
    public static final float DAMAGE = 7.0F, RADIUS = 2.8F;
    public static final int RAFT_DAMAGE = 12;
    public static final double GRAVITY = 0.045;

    public Cannonball(EntityType<? extends Cannonball> type, Level level) {
        super(type, level);
    }

    public Cannonball(Level level, LivingEntity owner) {
        super(ModEntities.CANNONBALL, owner, level, new ItemStack(ModItems.CANNONBALL));
    }

    public Cannonball(Level level, double x, double y, double z) {
        super(ModEntities.CANNONBALL, x, y, z, level, new ItemStack(ModItems.CANNONBALL));
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.CANNONBALL;
    }

    @Override
    protected double getDefaultGravity() {
        return GRAVITY;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (this.tickCount > 1) {
                this.level().addParticle(ParticleTypes.LARGE_SMOKE, this.xOld, this.yOld, this.zOld, 0.0, 0.01, 0.0);
            }
            return;
        }
        if (this.isRemoved()) {
            return;
        }
        // into the sea: a column of water, and whatever floats there gets it
        if (this.level().getFluidState(this.blockPosition()).is(FluidTags.WATER)) {
            this.burst(true);
            return;
        }
        if (this.tickCount > 200) {
            this.discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof Pirate) && !(entity instanceof PirateCannon);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!this.level().isClientSide() && !this.isRemoved()) {
            this.burst(false);
        }
    }

    private void burst(boolean water) {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 at = this.position();
        Entity owner = this.getOwner();
        DamageSource source = this.damageSources().source(ModDamage.CANNON, this, owner == null ? this : owner);
        if (water) {
            double top = this.blockPosition().getY() + 1.0;
            level.sendParticles(ParticleTypes.SPLASH, at.x, top, at.z, 120, 0.6, 0.2, 0.6, 0.5);
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, at.x, top - 0.5, at.z, 40, 0.5, 0.5, 0.5, 0.4);
            level.sendParticles(ParticleTypes.CLOUD, at.x, top + 0.6, at.z, 20, 0.4, 1.2, 0.4, 0.05);
            level.playSound(null, at.x, top, at.z, ModSounds.CANNON_SPLASH, SoundSource.HOSTILE, 3.0F, 0.8F + this.random.nextFloat() * 0.2F);
        } else {
            level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.4, 0.3, 0.4, 0.0);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 20, 0.6, 0.4, 0.6, 0.04);
            level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.2F,
                    1.1F + this.random.nextFloat() * 0.2F);
        }
        AABB box = new AABB(at, at).inflate(RADIUS);
        int hurt = 0, logs = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !(e instanceof Pirate))) {
            double d = e.position().add(0, e.getBbHeight() * 0.5, 0).distanceTo(at);
            if (d > RADIUS + 0.5) {
                continue;
            }
            float dmg = (float) (DAMAGE * (1.0 - 0.6 * Math.min(1.0, d / (RADIUS + 0.5))));
            if (water) {
                // the sea takes most of it
                dmg *= 0.55F;
            }
            if (e.hurtServer(level, source, dmg)) {
                hurt++;
                // a splash shoves less than a blast (with the blast's shove anyone near the edge of a raft went into the sea)
                Vec3 push = e.position().subtract(at).multiply(1, 0, 1).normalize().scale(water ? 0.3 : 0.6).add(0, water ? 0.2 : 0.35, 0);
                e.push(push.x, push.y, push.z);
                if (e instanceof ServerPlayer p) {
                    com.naufraghi.net.Net.shake(p, 10, 0.8F);
                }
            }
        }
        // the logs of a raft take it badly
        for (Raft raft : level.getEntitiesOfClass(Raft.class, box.inflate(9.0))) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    double wx = at.x + dx * 1.2;
                    double wz = at.z + dz * 1.2;
                    if (raft.tileAt(wx, wz) != null && Math.abs(raft.deckY() - at.y) < 2.5) {
                        int[] g = raft.gridAt(wx, wz);
                        raft.damageTile(g[0], g[1], dx == 0 && dz == 0 ? RAFT_DAMAGE : RAFT_DAMAGE / 3);
                        logs++;
                    }
                }
            }
        }
        if (Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[cannon] a ball lands at {} {} {} ({}): {} hurt, {} raft logs hit",
                    String.format("%.1f", at.x), String.format("%.1f", at.y), String.format("%.1f", at.z), water ? "water" : "dry", hurt, logs);
        }
        this.discard();
    }
}
