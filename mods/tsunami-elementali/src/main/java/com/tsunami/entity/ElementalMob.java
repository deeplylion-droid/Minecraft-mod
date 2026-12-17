package com.tsunami.entity;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.game.TsunamiData;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The common body of the five elemental monsters: a melee blow ({@code attack1} of the model) and a cast
 * ({@code cast}), both as synced actions so that the clients play the animation from the same tick; the
 * damage lands on the frame of the hit. When it dies it plays its {@code death} animation and leaves its
 * essence. The monsters of a siege walk to the bunker when nobody is near.
 */
public abstract class ElementalMob extends Monster implements Elemental, Animated {
    public static final int NONE = 0;
    public static final int ATTACK = 1;
    public static final int CAST = 2;
    /** Tag of the monsters of the siege (the siege counts them). */
    public static final String SIEGE_TAG = "tsunami.siege";
    /** The big ones are so much larger (scale attribute). */
    public static final float BIG_SCALE = 1.6F;
    private static final Identifier BIG_ID = com.tsunami.Tsunami.id("big");

    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(ElementalMob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_START = SynchedEntityData.defineId(ElementalMob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BIG = SynchedEntityData.defineId(ElementalMob.class, EntityDataSerializers.BOOLEAN);

    private int localActionStart;
    private int serverActionStart;
    protected int castCooldown = 40;
    private LivingEntity actionTarget;

    protected ElementalMob(EntityType<? extends ElementalMob> type, Level level) {
        super(type, level);
        this.xpReward = 6;
    }

    // ------------------------------------------------------------------ what each monster says about itself

    /** Ticks of the melee blow and the tick of its hit. */
    protected abstract int attackTicks();

    protected abstract int attackHit();

    /** Ticks of the cast and the tick of its release. */
    protected abstract int castTicks();

    protected abstract int castRelease();

    /** Ticks of the death animation (then it is removed). */
    public abstract int deathTicks();

    /** Ticks between two casts. */
    protected int castEvery() {
        return 80 + this.random.nextInt(60);
    }

    /** The cast is used between these distances. */
    protected float castMin() {
        return 4.0F;
    }

    protected float castMax() {
        return 18.0F;
    }

    protected float reach() {
        return 1.6F + this.getBbWidth() * 0.9F;
    }

    /** The blow landed on {@code target}: the damage is done, the element's effect is up to the monster. */
    protected void onMelee(ServerLevel level, LivingEntity target) {
        ElementBolt.effects(level, target, this.element(), ElementBolt.BOLT, this.position());
    }

    protected abstract void cast(ServerLevel level, LivingEntity target);

    /** Essence left when it dies. */
    protected int essence() {
        return (this.isBig() ? 4 : 1) + this.random.nextInt(2);
    }

    // ------------------------------------------------------------------ synced state

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, NONE);
        builder.define(DATA_ACTION_START, 0);
        builder.define(DATA_BIG, false);
    }

    public int action() {
        return this.entityData.get(DATA_ACTION);
    }

    public boolean isBig() {
        return this.entityData.get(DATA_BIG);
    }

    /** A big one: larger, tougher, it hits harder and leaves more essence. */
    public void setBig(boolean big) {
        this.entityData.set(DATA_BIG, big);
        var scale = this.getAttribute(Attributes.SCALE);
        var health = this.getAttribute(Attributes.MAX_HEALTH);
        var damage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        scale.removeModifier(BIG_ID);
        health.removeModifier(BIG_ID);
        damage.removeModifier(BIG_ID);
        if (big) {
            scale.addPermanentModifier(new AttributeModifier(BIG_ID, BIG_SCALE - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            health.addPermanentModifier(new AttributeModifier(BIG_ID, 1.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            damage.addPermanentModifier(new AttributeModifier(BIG_ID, 0.6, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        this.setHealth(this.getMaxHealth());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACTION.equals(key) || DATA_ACTION_START.equals(key)) {
            this.localActionStart = this.tickCount;
        }
    }

    /** Ticks since the current action started, as this side saw it start. */
    public float actionTime(float partial) {
        return this.tickCount - this.localActionStart + partial;
    }

    protected void startAction(int action, LivingEntity target) {
        this.entityData.set(DATA_ACTION, action);
        this.entityData.set(DATA_ACTION_START, this.tickCount);
        this.localActionStart = this.tickCount;
        this.serverActionStart = this.tickCount;
        this.actionTarget = target;
        if (action != NONE && this.level() instanceof ServerLevel) {
            this.playSound(action == ATTACK ? ModSounds.MOB_ATTACK[this.element().ordinal()] : ModSounds.MOB_CAST[this.element().ordinal()], 1.0F,
                    this.voicePitch());
        }
    }

    // ------------------------------------------------------------------ brain

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new CombatGoal(this));
        this.goalSelector.addGoal(4, new GoToBunkerGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (com.tsunami.power.Gild.isStatue(this)) {
            // a golden statue does nothing at all
            this.getNavigation().stop();
            if (this.action() != NONE) {
                this.startAction(NONE, null);
            }
            return;
        }
        if (this.castCooldown > 0) {
            this.castCooldown--;
        }
        int action = this.action();
        if (action == NONE) {
            return;
        }
        int t = this.tickCount - this.serverActionStart;
        LivingEntity target = this.actionTarget != null && this.actionTarget.isAlive() ? this.actionTarget : this.getTarget();
        if (target != null) {
            this.getLookControl().setLookAt(target, 40.0F, 40.0F);
        }
        if (action == ATTACK) {
            if (t == this.attackHit() && target != null && this.distanceTo(target) <= this.reach() * 1.25F && this.hasLineOfSight(target)) {
                if (target.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE))) {
                    this.onMelee(level, target);
                }
            }
            if (t >= this.attackTicks()) {
                this.startAction(NONE, null);
            }
        } else if (action == CAST) {
            if (t == this.castRelease() && target != null) {
                this.cast(level, target);
            }
            if (t >= this.castTicks()) {
                this.castCooldown = this.castEvery();
                this.startAction(NONE, null);
            }
        }
    }

    /**
     * Where the shot is in the model when the {@code cast} animation lets it go, in model pixels at scale 1:
     * to the right, up, forward (from the model's manifest).
     */
    protected Vec3 castModelPoint() {
        return new Vec3(0.0, 18.0, 14.0);
    }

    /** The point a shot leaves from: the hands (or the mouth) of the model at the release. */
    protected Vec3 castPoint() {
        return modelPoint(this, this.castModelPoint(), this.getScale());
    }

    /** A point of the model (pixels: right, up, forward) in the world, turned with the body. */
    public static Vec3 modelPoint(net.minecraft.world.entity.LivingEntity e, Vec3 px, double scale) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, e.yBodyRot);
        double k = scale / 16.0;
        return e.position().add(-fwd.z * px.x * k + fwd.x * px.z * k, px.y * k, fwd.x * px.x * k + fwd.z * px.z * k);
    }

    protected Vec3 aimAt(LivingEntity target) {
        return target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
    }

    // ------------------------------------------------------------------ hurt and death

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(ModDamage.WAVE)) {
            return false;
        }
        float k = Elemental.weaponScale(source, this.element());
        if (com.tsunami.power.Gild.isStatue(this)) {
            k *= com.tsunami.power.Gild.STATUE_DAMAGE;
        }
        return super.hurtServer(level, source, amount * k);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            this.startAction(NONE, null);
            TsunamiData d = TsunamiData.get(level.getServer());
            if (d.bunker) {
                EssenceOrb.drop(level, this.position().add(0.0, this.getBbHeight() * 0.5, 0.0), this.element(), this.essence());
            }
        }
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.level() instanceof ServerLevel level) {
            if (this.deathTime % 3 == 0) {
                level.sendParticles(new DustParticleOptions(this.element().colour, 1.6F), this.getX(), this.getY() + this.getBbHeight() * 0.4, this.getZ(),
                        4, this.getBbWidth() * 0.4, this.getBbHeight() * 0.3, this.getBbWidth() * 0.4, 0.0);
            }
            if (this.deathTime >= this.deathTicks() && !this.isRemoved()) {
                level.broadcastEntityEvent(this, (byte) 60);
                this.remove(RemovalReason.KILLED);
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !this.entityTags().contains(SIEGE_TAG) && super.removeWhenFarAway(distance);
    }

    protected float voicePitch() {
        return (this.isBig() ? 0.75F : 1.0F) + (this.random.nextFloat() - 0.5F) * 0.15F;
    }

    @Override
    public float getVoicePitch() {
        return this.voicePitch();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.MOB_AMBIENT[this.element().ordinal()];
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.MOB_HURT[this.element().ordinal()];
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MOB_DEATH[this.element().ordinal()];
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("big", this.isBig());
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_BIG, input.getBooleanOr("big", false));
    }

    // ------------------------------------------------------------------ goals

    /** Walks to the target, hits it when near, casts from afar. */
    static class CombatGoal extends Goal {
        private final ElementalMob mob;
        private int repath;

        CombatGoal(ElementalMob mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = this.mob.getTarget();
            return t != null && t.isAlive() && !com.tsunami.power.Gild.isStatue(this.mob);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            this.mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = this.mob.getTarget();
            if (target == null) {
                return;
            }
            this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (this.mob.action() != NONE) {
                this.mob.getNavigation().stop();
                return;
            }
            double d = this.mob.distanceTo(target);
            boolean see = this.mob.getSensing().hasLineOfSight(target);
            if (d <= this.mob.reach() && see) {
                this.mob.getNavigation().stop();
                this.mob.startAction(ATTACK, target);
                return;
            }
            if (see && this.mob.castCooldown <= 0 && d >= this.mob.castMin() && d <= this.mob.castMax() && this.mob.random.nextInt(8) == 0) {
                this.mob.getNavigation().stop();
                this.mob.startAction(CAST, target);
                return;
            }
            if (--this.repath <= 0) {
                this.repath = 8 + this.mob.random.nextInt(6);
                this.mob.getNavigation().moveTo(target, 1.0);
            }
        }
    }

    /** With nobody to fight, the monsters of a siege go to the bunker. */
    static class GoToBunkerGoal extends Goal {
        private final ElementalMob mob;
        private int repath;

        GoToBunkerGoal(ElementalMob mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private BlockPos bunker() {
            if (!(this.mob.level() instanceof ServerLevel level) || !this.mob.entityTags().contains(SIEGE_TAG)) {
                return null;
            }
            TsunamiData d = TsunamiData.get(level.getServer());
            return d.bunker ? d.centre() : null;
        }

        @Override
        public boolean canUse() {
            BlockPos c = this.bunker();
            return c != null && this.mob.getTarget() == null && this.mob.distanceToSqr(Vec3.atBottomCenterOf(c)) > 14.0 * 14.0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.canUse();
        }

        @Override
        public void tick() {
            BlockPos c = this.bunker();
            if (c != null && --this.repath <= 0) {
                this.repath = 40;
                this.mob.getNavigation().moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0.9);
            }
        }
    }

    /** Is this the kind of entity a shot or a blow of a monster may hurt? */
    public static boolean isPrey(Entity e) {
        return e instanceof Player p && !p.isSpectator() && !p.isCreative();
    }
}
