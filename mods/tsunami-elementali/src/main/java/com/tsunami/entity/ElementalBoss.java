package com.tsunami.entity;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.Tsunami;
import com.tsunami.element.Element;
import com.tsunami.siege.Bosses;
import com.tsunami.util.Fx;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The common body of the five bosses: it rises out of the ground ({@link #ARRIVE}), walks to the nearest
 * player, hits who is near ({@code attack1}) and uses its specials in turn; every action is synced with
 * its start so the clients play the model's animation from the same tick. Below half health it gets
 * angry: shorter pauses. A boss bar in the element's colour. When it dies it plays {@code death}, leaves a
 * heap of essence and the round is won.
 */
public abstract class ElementalBoss extends Monster implements Elemental, Animated {
    public static final int NONE = 0;
    public static final int ATTACK = 1;
    public static final int ARRIVE = 2;
    /** The first special; each boss numbers its own from here. */
    public static final int SPECIAL = 3;
    public static final int ARRIVE_TICKS = 70;
    /**
     * A boss takes this much of the damage from creatures that are not players (a village's iron golem,
     * wolves, other mobs), like {@link Turret#BOSS_SHARE} for the turrets: the players must fight it.
     */
    public static final float OTHERS_SHARE = 0.1F;
    /** A boss takes this much of the damage of the gauntlet's powers (they have no cooldown since 1.1). */
    public static final float POWER_SHARE = 0.5F;

    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(ElementalBoss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_START = SynchedEntityData.defineId(ElementalBoss.class, EntityDataSerializers.INT);

    protected final ServerBossEvent bossEvent;
    private int localActionStart;
    private int serverActionStart;
    private int lastSpecial = -1;
    private int pause = 40;
    private boolean angry;
    private int retarget;
    protected LivingEntity actionTarget;
    /** Who was hit by the current action (an action hits each one once, unless it says otherwise). */
    protected final Set<Integer> hitThisAction = new HashSet<>();

    protected ElementalBoss(EntityType<? extends ElementalBoss> type, Level level) {
        super(type, level);
        this.xpReward = 200;
        this.setPersistenceRequired();
        this.bossEvent = new ServerBossEvent(UUID.randomUUID(), this.getDisplayName(), barColour(this.element()), BossEvent.BossBarOverlay.NOTCHED_12);
        this.bossEvent.setDarkenScreen(true);
    }

    private static BossEvent.BossBarColor barColour(Element e) {
        return switch (e) {
            case ACQUA -> BossEvent.BossBarColor.BLUE;
            case LAVA -> BossEvent.BossBarColor.RED;
            case ACIDO -> BossEvent.BossBarColor.GREEN;
            case NATURA -> BossEvent.BossBarColor.YELLOW;
            case VUOTO -> BossEvent.BossBarColor.PURPLE;
            case TEMPESTA -> BossEvent.BossBarColor.WHITE;
            case SABBIA, ORO -> BossEvent.BossBarColor.YELLOW;
            case GLITCH -> BossEvent.BossBarColor.PINK;
        };
    }

    // ------------------------------------------------------------------ what each boss says about itself

    /** Its health with one player and the boss_health rule at 100. */
    public abstract float baseHealth();

    /** Length of an action in ticks (ATTACK, ARRIVE and its specials). */
    public abstract int duration(int action);

    /** Tick of the hit of the melee blow. */
    protected abstract int attackHit();

    /** Its specials (action numbers from {@link #SPECIAL}). */
    protected abstract int[] specials();

    /** One tick of a special ({@code t} ticks since it started). */
    protected abstract void special(ServerLevel level, int action, int t, LivingEntity target);

    /** Length of the death animation (then it is removed). */
    public abstract int deathTicks();

    /** The tick of the death animation when the body hits the ground (dust and a thud). */
    protected abstract int deathThud();

    /** Can this special be used now against this target (distance, line of sight)? */
    protected boolean canUse(int special, LivingEntity target, double distance) {
        return true;
    }

    protected float reach() {
        return this.getBbWidth() * 0.5F + 2.6F;
    }

    /** Essence left at its death. */
    protected int essence() {
        return 24;
    }

    // ------------------------------------------------------------------ synced state

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, NONE);
        builder.define(DATA_ACTION_START, 0);
    }

    public int action() {
        return this.entityData.get(DATA_ACTION);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACTION.equals(key) || DATA_ACTION_START.equals(key)) {
            this.localActionStart = this.tickCount;
        }
    }

    public float actionTime(float partial) {
        return this.tickCount - this.localActionStart + partial;
    }

    protected void start(int action) {
        this.entityData.set(DATA_ACTION, action);
        this.entityData.set(DATA_ACTION_START, this.tickCount);
        this.localActionStart = this.tickCount;
        this.serverActionStart = this.tickCount;
        this.hitThisAction.clear();
    }

    /** Spawned by the round: it comes up out of the ground. */
    public void arrive(ServerLevel level) {
        this.start(ARRIVE);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.BOSS_ARRIVE, SoundSource.HOSTILE, 6.0F, 1.0F);
        Fx.show(level, Fx.ARRIVAL, this, this.element(), this.getX(), this.getY(), this.getZ(), this.getBbWidth(), this.getBbHeight(), ARRIVE_TICKS, 1.0F);
    }

    /** The command: this special now. */
    public boolean force(int action) {
        if (this.isDeadOrDying() || this.action() == ARRIVE || action < SPECIAL && action != ATTACK) {
            return false;
        }
        if (this.getTarget() == null && this.level() instanceof ServerLevel level) {
            this.setTarget(this.nearestPlayer(level, 64.0));
        }
        this.actionTarget = this.getTarget();
        this.start(action);
        return true;
    }

    /** Health for this many players and the rule. */
    public void scaleHealth(int players, int percent) {
        double hp = this.baseHealth() * (1.0 + 0.5 * Math.max(0, players - 1)) * percent / 100.0;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(20.0, hp));
        this.setHealth(this.getMaxHealth());
    }

    // ------------------------------------------------------------------ brain

    @Override
    protected void registerGoals() {
    }

    protected ServerPlayer nearestPlayer(ServerLevel level, double range) {
        ServerPlayer best = null;
        double bestD = range * range;
        for (ServerPlayer p : level.players()) {
            if (!ElementalMob.isPrey(p) || !p.isAlive()) {
                continue;
            }
            double d = p.distanceToSqr(this);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        if (!this.angry && this.getHealth() < this.getMaxHealth() * 0.5F) {
            this.angry = true;
            this.playSound(ModSounds.BOSS_ROAR, 6.0F, 0.8F);
            Fx.show(level, Fx.SHOCKWAVE, this, this.element(), this.getX(), this.getY() + 0.2, this.getZ(), 10.0, 0, 20, 0.0F);
        }
        if (com.tsunami.power.Gild.isStatue(this)) {
            // a golden statue for a few seconds: everything waits
            this.getNavigation().stop();
            this.setDeltaMovement(0.0, Math.min(0.0, this.getDeltaMovement().y), 0.0);
            if (this.action() != NONE && this.action() != ARRIVE) {
                this.start(NONE);
                this.pause = 20;
            }
            return;
        }
        LivingEntity target = this.getTarget();
        if (--this.retarget <= 0 || target == null || !target.isAlive() || !ElementalMob.isPrey(target)) {
            this.retarget = 40;
            LivingEntity near = this.nearestPlayer(level, 80.0);
            if (near != null) {
                this.setTarget(near);
                target = near;
            } else if (target != null && !ElementalMob.isPrey(target)) {
                this.setTarget(null);
                target = null;
            }
        }
        int action = this.action();
        if (action != NONE) {
            int t = this.tickCount - this.serverActionStart;
            LivingEntity at = this.actionTarget != null && this.actionTarget.isAlive() ? this.actionTarget : target;
            if (at != null) {
                this.faceTowards(at, action == ATTACK ? 12.0F : 6.0F);
            }
            this.getNavigation().stop();
            if (action == ATTACK) {
                if (t == this.attackHit()) {
                    this.meleeSweep(level);
                }
            } else if (action == ARRIVE) {
                if (t == 40) {
                    this.playSound(ModSounds.BOSS_VOICE[this.element().ordinal()], 6.0F, 1.0F);
                    Fx.shakeAll(level, com.tsunami.game.TsunamiData.get(level.getServer()), 0.6F, 30);
                }
            } else {
                this.special(level, action, t, at);
            }
            if (t >= this.duration(action)) {
                this.start(NONE);
                this.pause = (int) ((this.angry ? 16 : 30) + this.random.nextInt(20));
            }
            return;
        }
        if (target == null) {
            return;
        }
        double d = this.distanceTo(target);
        this.faceTowards(target, 8.0F);
        if (d <= this.reach() && this.hasLineOfSight(target)) {
            this.actionTarget = target;
            this.start(ATTACK);
            return;
        }
        if (--this.pause <= 0) {
            int[] specials = this.specials();
            List<Integer> ok = new ArrayList<>();
            for (int s : specials) {
                if (s != this.lastSpecial && this.canUse(s, target, d)) {
                    ok.add(s);
                }
            }
            if (ok.isEmpty()) {
                for (int s : specials) {
                    if (this.canUse(s, target, d)) {
                        ok.add(s);
                    }
                }
            }
            if (!ok.isEmpty()) {
                int s = ok.get(this.random.nextInt(ok.size()));
                this.lastSpecial = s;
                this.actionTarget = target;
                this.start(s);
                return;
            }
            this.pause = 10;
        }
        // walks straight at its prey (too big for the paths of the village)
        this.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
    }

    protected void faceTowards(LivingEntity target, float maxTurn) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(this.getYRot(), want, maxTurn);
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = Mth.approachDegrees(this.yHeadRot, want, maxTurn * 2.0F);
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
    }

    /** The melee blow: everybody in front within reach. */
    protected void meleeSweep(ServerLevel level) {
        Vec3 fwd = this.forward();
        float reach = this.reach() + 0.8F;
        float dmg = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (LivingEntity l : this.preyNear(reach + 1.0)) {
            Vec3 to = l.position().subtract(this.position());
            double flat = Math.sqrt(to.x * to.x + to.z * to.z);
            if (flat > reach || flat > 0.5 && (to.x * fwd.x + to.z * fwd.z) / flat < 0.2) {
                continue;
            }
            if (l.hurtServer(level, this.damageSources().mobAttack(this), dmg)) {
                ElementBolt.effects(level, l, this.element(), ElementBolt.BOLT, this.position());
                l.push(fwd.x * 0.9, 0.45, fwd.z * 0.9);
                l.needsSync = true;
            }
        }
        this.playSound(ModSounds.BOSS_SLAM, 3.0F, 1.1F);
    }

    /** The players near (who its blows and specials hurt). */
    /**
     * Where a boss may come out of the ground or appear near (x, z): never on the bunker (the heightmap
     * there is the top of the dome, and in the elevator's shaft the bottom of the deepest floor), but just
     * past the platform, on the boss's own side.
     */
    protected Vec3 groundOutsideBunker(double x, double z) {
        com.tsunami.game.TsunamiData d = com.tsunami.game.TsunamiData.get(this.level().getServer());
        if (d != null && d.bunker) {
            double cx = d.cx + 0.5;
            double cz = d.cz + 0.5;
            double edge = com.tsunami.bunker.Layout.PLATFORM + 1.0 + this.getBbWidth() * 0.5;
            double tx = x - cx;
            double tz = z - cz;
            if (tx * tx + tz * tz < edge * edge) {
                double ox = this.getX() - cx;
                double oz = this.getZ() - cz;
                double l = Math.sqrt(ox * ox + oz * oz);
                if (l < 1.0E-3) {
                    ox = tx;
                    oz = tz;
                    l = Math.sqrt(ox * ox + oz * oz);
                }
                if (l < 1.0E-3) {
                    ox = 1.0;
                    oz = 0.0;
                    l = 1.0;
                }
                x = cx + ox / l * edge;
                z = cz + oz / l * edge;
            }
        }
        int y = this.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        return new Vec3(x, y, z);
    }

    protected List<LivingEntity> preyNear(double range) {
        List<LivingEntity> out = new ArrayList<>();
        for (Player p : this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(range))) {
            if (ElementalMob.isPrey(p) && p.isAlive()) {
                out.add(p);
            }
        }
        return out;
    }

    public Vec3 forward() {
        return Vec3.directionFromRotation(0.0F, this.getYRot());
    }

    /** The point of the head (breath, beam). */
    public Vec3 headPoint() {
        Vec3 f = this.forward();
        return this.position().add(f.x * this.getBbWidth() * 0.45, this.getBbHeight() * 0.86, f.z * this.getBbWidth() * 0.45);
    }

    /** A breath: who is in the cone in front of the head gets hurt every few ticks. */
    protected void breath(ServerLevel level, LivingEntity target, int t, float length, float halfAngle, float damage, ParticleOptions particle,
            MobEffectInstance effect, boolean fire) {
        Vec3 from = this.headPoint();
        Vec3 dir = target != null ? target.position().add(0.0, 0.8, 0.0).subtract(from).normalize() : this.forward();
        if (t % 2 == 0) {
            for (int i = 0; i < 6; i++) {
                double k = 1.0 + this.random.nextDouble() * (length - 1.0);
                double spread = k * Math.tan(halfAngle * Mth.DEG_TO_RAD) * 0.8;
                level.sendParticles(particle, from.x + dir.x * k, from.y + dir.y * k, from.z + dir.z * k, 2, spread * 0.4, spread * 0.4, spread * 0.4, 0.02);
            }
        }
        if (t % 4 != 0) {
            return;
        }
        double cos = Math.cos(halfAngle * Mth.DEG_TO_RAD);
        for (LivingEntity l : this.preyNear(length + 2.0)) {
            Vec3 to = l.position().add(0.0, l.getBbHeight() * 0.5, 0.0).subtract(from);
            double d = to.length();
            if (d < length && d > 0.1 && to.normalize().dot(dir) > cos) {
                if (l.hurtServer(level, level.damageSources().source(ModDamage.ELEMENTAL, this), damage)) {
                    if (effect != null) {
                        l.addEffect(new MobEffectInstance(effect));
                    }
                    if (fire) {
                        l.igniteForSeconds(3.0F);
                    }
                }
            }
        }
    }

    /** Monsters of its element come to help (at most so many near). */
    protected void summon(ServerLevel level, EntityType<? extends ElementalMob> type, int count, int most) {
        List<ElementalMob> near = level.getEntitiesOfClass(ElementalMob.class, this.getBoundingBox().inflate(32.0));
        int n = Math.min(count, most - near.size());
        for (int i = 0; i < n; i++) {
            ElementalMob m = type.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            if (m == null) {
                continue;
            }
            double a = this.random.nextDouble() * Math.PI * 2;
            double r = this.getBbWidth() * 0.6 + 2.0 + this.random.nextDouble() * 2.0;
            Vec3 spot = this.groundOutsideBunker(this.getX() + Math.cos(a) * r, this.getZ() + Math.sin(a) * r);
            double x = spot.x;
            double z = spot.z;
            double y = spot.y;
            m.snapTo(x, y, z, this.random.nextFloat() * 360.0F, 0.0F);
            m.addTag(ElementalMob.SIEGE_TAG);
            m.setPersistenceRequired();
            m.setTarget(this.getTarget());
            level.addFreshEntity(m);
            level.sendParticles(new DustParticleOptions(this.element().colour, 2.0F), x, y + 1.0, z, 20, 0.4, 0.8, 0.4, 0.0);
        }
    }

    // ------------------------------------------------------------------ hurt and death

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.action() == ARRIVE || source.is(ModDamage.WAVE) || source.getEntity() instanceof Elemental) {
            return false;
        }
        float k = Elemental.weaponScale(source, this.element());
        if (com.tsunami.power.Gild.isStatue(this)) {
            k *= com.tsunami.power.Gild.STATUE_DAMAGE;
        }
        if (source.is(ModDamage.POWER)) {
            // the powers have no cooldown any more: a boss feels only part of them
            k *= POWER_SHARE;
        }
        if (source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof Player)) {
            // a village's iron golem killed the Slime King on its own in half a minute
            k *= OTHERS_SHARE;
        }
        boolean hurt = super.hurtServer(level, source, amount * k);
        if (Tsunami.DEBUG && !source.is(ModDamage.TURRET)) {
            Tsunami.LOG.info("[boss] {} hurt by {} ({}) for {}: {} ({} left)", this.getType().toShortString(),
                    source.getEntity() == null ? "nothing" : source.getEntity().getType().toShortString(), source.getMsgId(), amount * k, hurt,
                    this.getHealth());
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            this.bossEvent.setProgress(0.0F);
            this.start(NONE);
            this.playSound(ModSounds.BOSS_DEATH, 6.0F, 1.0F);
        }
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.level() instanceof ServerLevel level) {
            if (this.deathTime % 4 == 0) {
                level.sendParticles(new DustParticleOptions(this.element().colour, 3.0F), this.getX(), this.getY() + this.getBbHeight() * 0.5, this.getZ(), 16,
                        this.getBbWidth() * 0.4, this.getBbHeight() * 0.35, this.getBbWidth() * 0.4, 0.0);
            }
            if (this.deathTime == this.deathThud()) {
                BlockPos below = BlockPos.containing(this.getX(), this.getY() - 0.5, this.getZ());
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(below)), this.getX(), this.getY() + 0.2, this.getZ(), 80,
                        this.getBbWidth() * 0.6, 0.2, this.getBbWidth() * 0.6, 0.15);
                this.playSound(ModSounds.BOSS_SLAM, 5.0F, 0.6F);
            }
            if (this.deathTime >= this.deathTicks() && !this.isRemoved()) {
                EssenceOrb.drop(level, this.position().add(0.0, this.getBbHeight() * 0.4, 0.0), this.element(), this.essence());
                this.dropReward(level);
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + this.getBbHeight() * 0.4, this.getZ(), 1, 0, 0, 0, 0);
                this.bossEvent.removeAllPlayers();
                Bosses.defeated(level, this);
                this.remove(RemovalReason.KILLED);
            }
        }
    }

    /** Something besides the essence (the void god leaves its crown). */
    protected void dropReward(ServerLevel level) {
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        this.bossEvent.removeAllPlayers();
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowVehicles) {
        return false;
    }

    @Override
    protected boolean canRide(net.minecraft.world.entity.Entity vehicle) {
        return false;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        // only the gold: gilding and statue (a boss is a statue for a short time)
        return effect.is(com.tsunami.effect.ModEffects.DORATURA) || effect.is(com.tsunami.effect.ModEffects.STATUA);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.BOSS_VOICE[this.element().ordinal()];
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.BOSS_HURT[this.element().ordinal()];
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.BOSS_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 4.0F;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 220;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("angry", this.angry);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.angry = input.getBooleanOr("angry", false);
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }

    /** Players within the box (for the specials that hit a wide area). */
    protected List<LivingEntity> preyIn(AABB box) {
        List<LivingEntity> out = new ArrayList<>();
        for (Player p : this.level().getEntitiesOfClass(Player.class, box)) {
            if (ElementalMob.isPrey(p) && p.isAlive()) {
                out.add(p);
            }
        }
        return out;
    }
}
