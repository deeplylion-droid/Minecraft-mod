package com.natale.boss;

import com.natale.ModDamage;
import com.natale.entity.Blast;
import com.natale.entity.ModEntities;
import com.natale.item.ModItems;
import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The Giant Reindeer's "fireball": a huge steaming poop. Where it lands: a splat (damage and a push), a
 * brown stinking cloud that hurts like the dragon's breath and makes you sick, poop on the screens of the
 * players close by, and a few lumps of magic fertilizer.
 */
public class PoopBomb extends AbstractHurtingProjectile implements ItemSupplier {
    public static final float DAMAGE = 6.0F;
    public static final float RADIUS = 4.0F;
    /** It falls (blocks per tick per tick): the reindeer lobs it high, like a mortar. */
    public static final double GRAVITY = 0.05;
    /** Flight time of a lob in ticks: never quicker than this (time to see it coming and run)... */
    private static final int MIN_FLIGHT = 55;
    /** ...and never slower than this. */
    private static final int MAX_FLIGHT = 80;
    private static final ParticleOptions TRAIL = new DustParticleOptions(0x5A3A1C, 1.6F);

    public PoopBomb(EntityType<? extends PoopBomb> type, Level level) {
        super(type, level);
        this.accelerationPower = 0.0;
    }

    public PoopBomb(Level level, LivingEntity owner, Vec3 direction) {
        super(ModEntities.POOP_BOMB, owner, direction, level);
        this.accelerationPower = 0.0;
    }

    /**
     * A poop catapulted from under the reindeer's tail in a high arc that comes down on {@code target}
     * (a little ahead of where it is running). Not yet added to the level.
     */
    public static PoopBomb lob(ServerLevel level, EnderDragon dragon, LivingEntity target) {
        float tilt = ReindeerShape.tilt(dragon.flightHistory.get(5).y(), dragon.flightHistory.get(10).y());
        float perch = dragon instanceof ReindeerBoss boss ? boss.natale$perch(1.0F) : 0.0F;
        Vec3 from = dragon.position().add(ReindeerShape.bodyPoint(ReindeerShape.RUMP_Y, ReindeerShape.RUMP_Z, dragon.getYRot(), tilt, perch));
        Vec3 to = target.position();
        double flat = Math.sqrt(Mth.square(to.x - from.x) + Mth.square(to.z - from.z));
        int n = Mth.clamp((int) Math.round(flat / 0.8), MIN_FLIGHT, MAX_FLIGHT);
        Vec3 run = target.getKnownMovement();
        to = to.add(run.x * n * 0.6, 0.0, run.z * n * 0.6);
        // each tick: speed - gravity, then the move (see tick): after n ticks dy = n v - g n (n + 1) / 2
        Vec3 velocity = new Vec3((to.x - from.x) / n, (to.y - from.y + GRAVITY * n * (n + 1) / 2.0) / n, (to.z - from.z) / n);
        PoopBomb poop = new PoopBomb(level, dragon, velocity);
        poop.snapTo(from.x, from.y, from.z, dragon.getYRot(), 0.0F);
        poop.setDeltaMovement(velocity);
        // the sound is the dragon's "shoot" (level event 1017), replaced in assets/minecraft/sounds.json
        return poop;
    }

    @Override
    public void tick() {
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, -GRAVITY, 0.0));
        super.tick();
    }

    /** It flies out from under the reindeer: it never hits the reindeer itself. */
    @Override
    protected boolean canHitEntity(Entity entity) {
        Entity owner = this.getOwner();
        if (owner != null && (entity == owner || entity instanceof EnderDragonPart part && part.parentMob == owner)) {
            return false;
        }
        return super.canHitEntity(entity);
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(ModItems.REINDEER_POOP);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (hit.getType() == HitResult.Type.ENTITY && this.ownedBy(((EntityHitResult) hit).getEntity())) {
            return;
        }
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 at = hit.getLocation();
        LivingEntity owner = this.getOwner() instanceof LivingEntity l ? l : null;
        DamageSource source = level.damageSources().source(ModDamage.POOP, this, owner);
        Blast.blast(level, at, RADIUS, DAMAGE, 0.8, 1.0F, source, owner);

        // the stinking cloud lies on the ground under the splat: a poop that hits a player in the air or the side
        // of a pillar left a thick brown "tree top" floating at that height for 20 seconds
        Vec3 ground = at;
        BlockHitResult below = level.clip(new ClipContext(at.add(0.0, 0.2, 0.0), at.add(0.0, -12.0, 0.0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (below.getType() == HitResult.Type.BLOCK) {
            ground = below.getLocation();
        }
        AreaEffectCloud cloud = new AreaEffectCloud(level, at.x, ground.y, at.z);
        if (owner != null) {
            cloud.setOwner(owner);
        }
        // smaller dust than before (2.2): it lives shorter and the cloud stays a stinking haze, not a solid blanket
        cloud.setCustomParticle(new DustParticleOptions(0x6B4A22, 1.4F));
        cloud.setRadius(3.0F);
        cloud.setDuration(400);
        cloud.setRadiusPerTick((6.0F - 3.0F) / 400.0F);
        cloud.setPotionDurationScale(0.25F);
        cloud.addEffect(new MobEffectInstance(MobEffects.INSTANT_DAMAGE, 1, 0));
        cloud.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 200, 0, false, false, true));
        level.addFreshEntity(cloud);

        // a souvenir: magic fertilizer
        int lumps = 1 + this.random.nextInt(2);
        for (int i = 0; i < lumps; i++) {
            ItemEntity item = new ItemEntity(level, at.x, at.y + 0.5, at.z, new ItemStack(ModItems.REINDEER_POOP),
                    (this.random.nextDouble() - 0.5) * 0.4, 0.4, (this.random.nextDouble() - 0.5) * 0.4);
            level.addFreshEntity(item);
        }

        level.playSound(null, at.x, at.y, at.z, ModSounds.POOP_SPLAT, SoundSource.HOSTILE, 3.0F, 0.8F + this.random.nextFloat() * 0.2F);
        level.playSound(null, at.x, at.y, at.z, ModSounds.STINK, SoundSource.HOSTILE, 1.5F, 1.0F);
        Fx.send(level, Fx.POOP, null, null, at, RADIUS, 96.0);
        for (ServerPlayer p : level.players()) {
            double d = p.position().distanceTo(at);
            if (d < 9.0 && !p.isSpectator()) {
                Fx.to(p, Fx.DIRTY, (float) (1.0 - d / 9.0));
            }
        }
        this.discard();
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return TRAIL;
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected float getInertia() {
        return 1.0F;
    }
}
