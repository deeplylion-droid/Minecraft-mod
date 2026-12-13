package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.escape.EscapeData;
import com.naufraghi.escape.Pirates;
import com.naufraghi.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * Tobia's old crew: sailors with cutlasses, gunners with flintlocks and the captain (red coat, tricorn, a
 * parrot on the shoulder, a boss bar). They stay on their ship (water is a wall for them: a pirate who falls
 * in sinks and drowns), fight whoever comes aboard, and the gunners shoot at whoever swims or rows round.
 * The kind, the face and what each is doing are synced: the clients play the model's clips from there.
 */
public class Pirate extends PathfinderMob implements Enemy {
    public static final int CREW = 0, GUNNER = 1, CAPTAIN = 2;
    public static final int A_NONE = 0, A_SLASH = 1, A_SHOOT = 2, A_RELOAD = 3, A_TAUNT = 4, A_CHEER = 5, A_DRINK = 6, A_SHOUT = 7;
    /** How long each action lasts (ticks), as the model's clips. */
    public static final int[] ACTION_TICKS = {0, 11, 20, 32, 40, 40, 40, 30};
    /** The shot leaves the muzzle this many ticks into {@link #A_SHOOT} (the clip's recoil). */
    public static final int SHOT_AT = 6;
    /** The death clip (1.4 s: still on the sand from about 1.15 s), then a beat lying there (vanilla removes the body at 20). */
    public static final int DEATH_TICKS = 40;
    /** Pistols: how far, how hard, how often. */
    public static final double SHOOT_RANGE = 26.0, GUNNER_KEEP = 14.0;
    public static final float BALL_DAMAGE = 4.0F, CAPTAIN_BALL_DAMAGE = 6.0F, BALL_SPEED = 3.3F;
    public static final int GUNNER_RELOAD = 70, CAPTAIN_RELOAD = 90;
    /** Health: sailors, gunners, and the captain (more for every castaway after the first). */
    public static final float CREW_HEALTH = 26.0F, GUNNER_HEALTH = 20.0F, CAPTAIN_HEALTH = 110.0F, CAPTAIN_PER_PLAYER = 40.0F, CAPTAIN_MAX = 230.0F;
    /** Ticks in the water before it starts to drown, and the damage every second after. */
    public static final int SINK_TICKS = 30;
    public static final float DROWN = 3.0F;

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Pirate.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Pirate.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(Pirate.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ACTION_TIME = SynchedEntityData.defineId(Pirate.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> SWIMMING = SynchedEntityData.defineId(Pirate.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossEvent;
    private int inWater;
    private int reload = 40;
    private int tauntCooldown = 100;
    private boolean drank;
    private boolean shouted;

    public Pirate(EntityType<? extends Pirate> type, Level level) {
        super(type, level);
        this.xpReward = 8;
        this.bossEvent = new ServerBossEvent(Mth.createInsecureUUID(this.random), Component.translatable("entity.naufraghi.pirate.captain"),
                BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        this.bossEvent.setVisible(false);
        // water is a wall: they never step off the ship of their own accord
        this.setPathfindingMalus(PathType.WATER, -1.0F);
        this.setPathfindingMalus(PathType.WATER_BORDER, 8.0F);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, CREW_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.29)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.ARMOR, 2.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, CREW);
        builder.define(LOOK, 0);
        builder.define(ACTION, A_NONE);
        builder.define(ACTION_TIME, 0L);
        builder.define(SWIMMING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new ShootGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true) {
            @Override
            public boolean canUse() {
                return Pirate.this.busy() == false && (Pirate.this.kind() != GUNNER || Pirate.this.closeTo(Pirate.this.getTarget(), 3.0)) && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return Pirate.this.busy() == false && (Pirate.this.kind() != GUNNER || Pirate.this.closeTo(Pirate.this.getTarget(), 4.0))
                        && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, Pirate.class).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // ------------------------------------------------------------------ what it is

    public int kind() {
        return this.entityData.get(KIND);
    }

    public int look() {
        return this.entityData.get(LOOK);
    }

    public int action() {
        return this.entityData.get(ACTION);
    }

    public long actionTime() {
        return this.entityData.get(ACTION_TIME);
    }

    public boolean swimming() {
        return this.entityData.get(SWIMMING);
    }

    /** Ticks into the current action (partial for the client). */
    public float actionAge(float partial) {
        return this.level().getGameTime() - this.actionTime() + partial;
    }

    private boolean busy() {
        int a = this.action();
        return a == A_DRINK || a == A_SHOUT || a == A_SHOOT;
    }

    private boolean closeTo(@Nullable LivingEntity e, double r) {
        return e != null && this.distanceToSqr(e) < r * r;
    }

    public void startAction(int action) {
        this.entityData.set(ACTION, action);
        this.entityData.set(ACTION_TIME, this.level().getGameTime());
    }

    /** Placed aboard by {@link Pirates}: what it is, which face, and where its ship is. */
    public void setup(int kind, int index, BlockPos home, int radius) {
        this.entityData.set(KIND, kind);
        this.entityData.set(LOOK, kind == CAPTAIN ? 0 : Math.floorMod(index + this.random.nextInt(2), 4));
        this.setHomeTo(home, radius);
        AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
        AttributeInstance damage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeInstance armor = this.getAttribute(Attributes.ARMOR);
        AttributeInstance knock = this.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kind == CAPTAIN) {
            int players = this.level() instanceof ServerLevel sl ? Math.max(1, sl.getServer().getPlayerList().getPlayerCount()) : 1;
            if (health != null) {
                health.setBaseValue(Math.min(CAPTAIN_MAX, CAPTAIN_HEALTH + CAPTAIN_PER_PLAYER * (players - 1)));
            }
            if (damage != null) {
                damage.setBaseValue(7.0);
            }
            if (armor != null) {
                armor.setBaseValue(8.0);
            }
            if (knock != null) {
                knock.setBaseValue(0.6);
            }
            this.xpReward = 60;
            this.bossEvent.setVisible(true);
        } else if (kind == GUNNER) {
            if (health != null) {
                health.setBaseValue(GUNNER_HEALTH);
            }
            if (damage != null) {
                damage.setBaseValue(3.0);
            }
        }
        this.setHealth(this.getMaxHealth());
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("entity.naufraghi.pirate." + switch (this.kind()) {
            case GUNNER -> "gunner";
            case CAPTAIN -> "captain";
            default -> "crew";
        });
    }

    // ------------------------------------------------------------------ the tick

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (this.kind() == CAPTAIN && this.action() == A_DRINK && this.tickCount % 3 == 0) {
                this.level().addParticle(ParticleTypes.SPLASH, this.getX(), this.getEyeY() - 0.1, this.getZ(), 0, 0, 0);
            }
            return;
        }
        int a = this.action();
        if (a != A_NONE) {
            long age = this.level().getGameTime() - this.actionTime();
            if (a == A_SHOOT && age == SHOT_AT) {
                this.fire();
            }
            if (age >= ACTION_TICKS[a]) {
                if (a == A_SHOOT && this.kind() == GUNNER) {
                    this.startAction(A_RELOAD);
                } else {
                    if (a == A_DRINK) {
                        this.heal(this.getMaxHealth() * 0.25F);
                        this.addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 0));
                        this.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600, 0));
                    }
                    this.startAction(A_NONE);
                }
            }
        }
        if (this.kind() == CAPTAIN) {
            this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        // they cannot swim: in the sea they sink and drown
        if (this.isInWater()) {
            this.inWater++;
            if (this.inWater > SINK_TICKS && this.inWater % 20 == 0) {
                this.hurtServer(level, this.damageSources().drown(), DROWN);
            }
        } else {
            this.inWater = 0;
        }
        this.entityData.set(SWIMMING, this.inWater > 4);
        if (this.reload > 0) {
            this.reload--;
        }
        if (this.tauntCooldown > 0) {
            this.tauntCooldown--;
        }
        LivingEntity target = this.getTarget();
        if (target != null && this.action() == A_NONE) {
            if (this.kind() == CAPTAIN && !this.shouted) {
                // "all hands!": every pirate aboard turns on the one he saw
                this.shouted = true;
                this.startAction(A_SHOUT);
                this.playSound(ModSounds.CAPTAIN_AMBIENT, 2.5F, 0.9F);
                for (Pirate p : level.getEntitiesOfClass(Pirate.class, this.getBoundingBox().inflate(40.0))) {
                    if (p != this && p.getTarget() == null) {
                        p.setTarget(target);
                    }
                }
            } else if (this.kind() == CAPTAIN && !this.drank && this.getHealth() < this.getMaxHealth() * 0.5F) {
                // half dead: a long swig of rum, and back at you stronger
                this.drank = true;
                this.startAction(A_DRINK);
                this.getNavigation().stop();
                this.playSound(SoundEvents.GENERIC_DRINK.value(), 1.4F, 0.8F);
            } else if (this.tauntCooldown <= 0 && this.random.nextInt(60) == 0 && !this.getNavigation().isInProgress()
                    && this.distanceToSqr(target) > 16.0) {
                // the one out of reach gets laughed at
                this.tauntCooldown = 260 + this.random.nextInt(300);
                this.startAction(A_TAUNT);
                this.playSound(ModSounds.PIRATE_TAUNT, 1.6F, 0.9F + this.random.nextFloat() * 0.2F);
            }
        }
        if (this.action() == A_DRINK || this.action() == A_SHOUT) {
            this.getNavigation().stop();
        }
    }

    /** The pistol goes off: a ball towards the target's chest, less wild on harder difficulties. */
    private void fire() {
        boolean captain = this.kind() == CAPTAIN;
        this.reload = captain ? CAPTAIN_RELOAD : GUNNER_RELOAD + this.random.nextInt(20);
        LivingEntity target = this.getTarget();
        if (!(this.level() instanceof ServerLevel level) || target == null || !target.isAlive()) {
            return;
        }
        MusketBall ball = new MusketBall(level, this, captain ? CAPTAIN_BALL_DAMAGE : BALL_DAMAGE);
        Vec3 look = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 side = new Vec3(-look.z, 0.0, look.x);
        // the pistol is in the left hand
        Vec3 muzzle = this.position().add(0.0, this.getBbHeight() * 0.72, 0.0).add(look.scale(0.6)).add(side.scale(-0.3));
        ball.setPos(muzzle.x, muzzle.y, muzzle.z);
        double dx = target.getX() - muzzle.x;
        double dy = target.getY(0.6) - muzzle.y;
        double dz = target.getZ() - muzzle.z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        float spread = switch (level.getDifficulty()) {
            case HARD -> 2.0F;
            case NORMAL -> 5.0F;
            default -> 8.0F;
        };
        ball.shoot(dx, dy + dist * 0.003, dz, BALL_SPEED, spread);
        level.addFreshEntity(ball);
        level.playSound(null, muzzle.x, muzzle.y, muzzle.z, ModSounds.MUSKET_SHOT, SoundSource.HOSTILE, 2.0F, 0.9F + this.random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.POOF, muzzle.x, muzzle.y, muzzle.z, 6, 0.08, 0.08, 0.08, 0.02);
        level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 3, 0.03, 0.03, 0.03, 0.01);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (this.action() == A_NONE || this.action() == A_TAUNT || this.action() == A_SLASH) {
            this.startAction(A_SLASH);
        }
        return super.doHurtTarget(level, target);
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource source) {
        if (entity instanceof Player) {
            // they all cheer
            for (Pirate p : level.getEntitiesOfClass(Pirate.class, this.getBoundingBox().inflate(16.0))) {
                if (p.action() == A_NONE) {
                    p.startAction(A_CHEER);
                }
            }
            this.playSound(ModSounds.PIRATE_TAUNT, 2.0F, 1.0F);
        }
        return super.killedEntity(level, entity, source);
    }

    // ------------------------------------------------------------------ dying

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= DEATH_TICKS && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level && this.kind() == CAPTAIN) {
            EscapeData d = EscapeData.get(level.getServer());
            if (this.getUUID().equals(d.captain)) {
                Pirates.captainDied(level, d);
            }
            // his parrot flies off: it stays on the island, anybody's to tame
            Parrot parrot = EntityTypes.PARROT.create(level, EntitySpawnReason.TRIGGERED);
            if (parrot != null) {
                parrot.snapTo(this.getX(), this.getY() + 1.6, this.getZ(), this.getYRot(), 0.0F);
                parrot.setComponent(DataComponents.PARROT_VARIANT, Parrot.Variant.GREEN);
                parrot.setDeltaMovement(this.random.nextGaussian() * 0.2, 0.5, this.random.nextGaussian() * 0.2);
                level.addFreshEntity(parrot);
            }
            this.bossEvent.setProgress(0.0F);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        switch (this.kind()) {
            case CAPTAIN -> {
                // the key must never be lost: it opens the powder room
                ItemEntity key = this.spawnAtLocation(level, new ItemStack(ModItems.CAPTAIN_KEY));
                if (key != null) {
                    key.setUnlimitedLifetime();
                    key.setGlowingTag(true);
                }
                this.spawnAtLocation(level, new ItemStack(ModItems.CAPTAIN_HAT));
                this.spawnAtLocation(level, new ItemStack(ModItems.FLINTLOCK));
                this.spawnAtLocation(level, new ItemStack(ModItems.DOUBLOON, 10 + this.random.nextInt(9)));
                this.spawnAtLocation(level, new ItemStack(ModItems.MUSKET_BALL, 3 + this.random.nextInt(4)));
                this.spawnAtLocation(level, new ItemStack(ModItems.RUM));
            }
            case GUNNER -> {
                this.spawnAtLocation(level, new ItemStack(ModItems.MUSKET_BALL, 2 + this.random.nextInt(3)));
                this.spawnAtLocation(level, new ItemStack(ModItems.DOUBLOON, 1 + this.random.nextInt(2)));
                if (this.random.nextFloat() < 0.12F) {
                    this.spawnAtLocation(level, new ItemStack(ModItems.FLINTLOCK));
                }
            }
            default -> {
                this.spawnAtLocation(level, new ItemStack(ModItems.DOUBLOON, 1 + this.random.nextInt(3)));
                if (this.random.nextFloat() < 0.14F) {
                    this.spawnAtLocation(level, new ItemStack(ModItems.CUTLASS));
                }
                if (this.random.nextFloat() < 0.2F) {
                    this.spawnAtLocation(level, new ItemStack(ModItems.RUM));
                }
            }
        }
    }

    // ------------------------------------------------------------------ the boss bar

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (this.kind() == CAPTAIN) {
            this.bossEvent.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    // ------------------------------------------------------------------ the rest

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.kind() == CAPTAIN ? ModSounds.CAPTAIN_AMBIENT : ModSounds.PIRATE_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return this.kind() == CAPTAIN ? 320 : 480;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return this.kind() == CAPTAIN ? ModSounds.CAPTAIN_HURT : ModSounds.PIRATE_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return this.kind() == CAPTAIN ? ModSounds.CAPTAIN_DEATH : ModSounds.PIRATE_DEATH;
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Kind", this.kind());
        output.putInt("Look", this.look());
        output.putBoolean("Drank", this.drank);
        output.putBoolean("Shouted", this.shouted);
        output.store("Ship", BlockPos.CODEC, this.getHomePosition());
        output.putInt("ShipRadius", (int) this.getHomeRadius());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(KIND, input.getIntOr("Kind", CREW));
        this.entityData.set(LOOK, input.getIntOr("Look", 0));
        this.drank = input.getBooleanOr("Drank", false);
        this.shouted = input.getBooleanOr("Shouted", false);
        input.read("Ship", BlockPos.CODEC).ifPresent(p -> this.setHomeTo(p, input.getIntOr("ShipRadius", 15)));
        if (this.kind() == CAPTAIN) {
            this.bossEvent.setVisible(true);
            this.xpReward = 60;
        }
    }

    // ------------------------------------------------------------------ the pistols

    /** Gunners (and the captain from a distance): stand, aim, fire, reload. */
    static final class ShootGoal extends Goal {
        private final Pirate pirate;
        private int seen;

        ShootGoal(Pirate pirate) {
            this.pirate = pirate;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private boolean usable() {
            LivingEntity t = this.pirate.getTarget();
            if (t == null || !t.isAlive() || this.pirate.kind() == CREW || this.pirate.swimming()) {
                return false;
            }
            double d = this.pirate.distanceToSqr(t);
            double near = this.pirate.kind() == CAPTAIN ? 6.0 : 3.0;
            return d < SHOOT_RANGE * SHOOT_RANGE && d > near * near && this.pirate.action() != A_DRINK;
        }

        @Override
        public boolean canUse() {
            return this.usable() && (this.pirate.kind() == GUNNER || this.pirate.reload <= 0);
        }

        @Override
        public boolean canContinueToUse() {
            if (!this.usable()) {
                return false;
            }
            // the captain draws his cutlass again as soon as the shot is gone
            return this.pirate.kind() == GUNNER || this.pirate.action() == A_SHOOT || this.pirate.reload <= 0;
        }

        @Override
        public void start() {
            this.seen = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = this.pirate.getTarget();
            if (t == null) {
                return;
            }
            this.pirate.getLookControl().setLookAt(t, 30.0F, 30.0F);
            boolean sees = this.pirate.getSensing().hasLineOfSight(t);
            this.seen = sees ? this.seen + 1 : 0;
            double d = this.pirate.distanceToSqr(t);
            if (this.pirate.kind() == GUNNER && (d > GUNNER_KEEP * GUNNER_KEEP || !sees) && this.pirate.action() != A_SHOOT) {
                this.pirate.getNavigation().moveTo(t, 1.0);
            } else {
                this.pirate.getNavigation().stop();
            }
            int a = this.pirate.action();
            if (this.pirate.reload <= 0 && this.seen >= 10 && (a == A_NONE || a == A_TAUNT)) {
                this.pirate.startAction(A_SHOOT);
                this.pirate.reload = 999;
            }
        }
    }
}
