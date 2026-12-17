package com.prigioni.npc;

import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.defense.Guns;
import com.prigioni.defense.Turret;
import com.prigioni.prison.Complex;
import com.prigioni.prison.Money;
import com.prigioni.prison.Places;
import com.prigioni.prison.Prison;
import com.prigioni.prison.PrisonData;
import com.prigioni.util.Talk;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A bandit of the mafia, come to free the boss: out of the van, straight to the boss's cell; a wall in the way
 * gets a stick of TNT; guards and directors get shot at. At the cell, the door is torn open and the boss runs away
 * with them. Killing one pays the prison a reward.
 */
public class Bandit extends Npc implements Enemy {
    public enum Mode {
        RIDING, RUSH, PLANT, FLEE
    }

    public static final float PISTOL_DAMAGE = 3.0F;
    public static final double SHOOT_RANGE = 14.0;
    public static final int SHOT_EVERY = 40;
    public static final long KILL_REWARD = 500L;

    /** Ticks pushing against a wall on the boss's floor before a stick of TNT goes off against it. */
    public static final int BLOCKED_TNT = 60;
    /** Ticks without getting any closer to the boss's door (no way found, a wall it cannot blow up) before it climbs in. */
    public static final int NO_PROGRESS_CLIMB = 200;
    /** Ticks standing still before it climbs in. */
    public static final int STUCK_CLIMB = 160;
    /** How far a bandit looks for a laser post (or a wall towards the door) to blow up. */
    public static final double TNT_REACH = 6.0;
    /** A stick of TNT already burning this close to the spot: no second one. */
    public static final double TNT_SHARED = 4.0;

    private Mode mode = Mode.RIDING;
    private int modeAge;
    private int shot;
    private @Nullable Vec3 goal;
    private @Nullable Vec3 retreat;
    private int tnt = 2;
    private double bestGoalDist = Double.MAX_VALUE;
    private int noProgress;
    private int zaps;

    public Bandit(EntityType<? extends Bandit> type, Level level) {
        super(type, level);
        // the boss's cell can be upstairs, far round the corridors: look further than the others
        this.getNavigation().setMaxVisitedNodesMultiplier(3.0F);
    }

    public static AttributeSupplier.Builder attributes() {
        return npcAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.ARMOR, 2.0);
    }

    /** Out of the van. */
    public void landed() {
        this.mode = Mode.RUSH;
        this.modeAge = 0;
        if (this.level() instanceof ServerLevel level) {
            Talk.bubble(level, this, "prigioni.talk.bandit", 60, Talk.STYLE_SHOUT);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.isPassenger()) {
            return;
        }
        if (this.mode == Mode.RIDING) {
            this.landed();
        }
        this.modeAge++;
        if (this.isStunned()) {
            this.getNavigation().stop();
            return;
        }
        MinecraftServer server = level.getServer();
        this.shoot(level, server);
        switch (this.mode) {
            case RUSH -> this.rush(level, server);
            case PLANT -> {
                if (this.retreat != null) {
                    this.walkTo(this.retreat, 1.4, 0);
                    this.setAction(RUN);
                }
                if (this.modeAge > 70) {
                    this.mode = Mode.RUSH;
                    this.modeAge = 0;
                    this.resetWalk();
                }
            }
            case FLEE -> this.flee(level, server);
            default -> {
            }
        }
    }

    private void shoot(ServerLevel level, MinecraftServer server) {
        if (--this.shot > 0) {
            return;
        }
        LivingEntity t = this.findFoe(level);
        if (t == null) {
            if (this.action() == AIM) {
                this.setAction(NONE);
            }
            return;
        }
        this.shot = SHOT_EVERY + this.random.nextInt(20);
        this.face(t.getEyePosition());
        this.setAction(AIM);
        Guns.npcShot(level, this, t, PISTOL_DAMAGE);
    }

    private @Nullable LivingEntity findFoe(ServerLevel level) {
        Side side = this.side();
        LivingEntity best = null;
        double bd = SHOOT_RANGE * SHOOT_RANGE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SHOOT_RANGE))) {
            boolean foe = e instanceof Guard g && g.side() == side || e instanceof Player p && ModData.directorSide(p) == side && !p.isCreative();
            if (!foe || !e.isAlive()) {
                continue;
            }
            double d = e.distanceToSqr(this);
            if (d < bd && Guns.clear(level, this, this.getEyePosition(), e.getEyePosition())) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    private void rush(ServerLevel level, MinecraftServer server) {
        Prison p = PrisonData.get(server).prison(this.side());
        if (p.boss == null) {
            this.mode = Mode.FLEE;
            return;
        }
        if (level.getEntity(p.boss) instanceof Prisoner out && out.isEscaping()) {
            // the boss is already out: run with him
            this.mode = Mode.FLEE;
            this.modeAge = 0;
            return;
        }
        int cell = p.cellOf(p.boss);
        BlockPos door = Places.cellDoor(server, this.side(), cell, false);
        if (door == null) {
            this.mode = Mode.FLEE;
            return;
        }
        this.goal = Vec3.atBottomCenterOf(door);
        if (this.position().distanceToSqr(this.goal) < 2.5 * 2.5) {
            // the boss is free
            Prisoner.setDoor(level, door, true);
            level.playSound(null, door, ModSounds.DOOR_BREAK, SoundSource.BLOCKS, 1.2F, 0.9F);
            Entity boss = level.getEntity(p.boss);
            if (boss instanceof Prisoner b) {
                b.breakOut(level, server, Prisoner.State.ESCAPING);
                Talk.bubble(level, b, "prigioni.talk.boss", 60, Talk.STYLE_SHOUT);
            }
            com.prigioni.event.Raids.bossFreed(server, this.side());
            this.mode = Mode.FLEE;
            return;
        }
        this.walkTo(this.goal, 1.3, 0);
        this.setAction(RUN);
        // how it is going: closer to the door, or not (a detour up the stairs still gets closer now and then)
        if (this.tickCount % 20 == 0) {
            double d = this.position().distanceTo(this.goal);
            if (d < this.bestGoalDist - 0.5) {
                this.bestGoalDist = d;
                this.noProgress = 0;
            } else {
                this.noProgress += 20;
            }
        }
        if (this.tnt > 0 && this.zaps >= 2 && this.laserNear(level) != null) {
            // a laser barrier: blow up its post
            this.plantOrWait(level, server);
        } else if (this.tnt > 0 && this.stuckTicks() >= BLOCKED_TNT && Math.abs(this.getY() - this.goal.y) < 2.0 && this.wallTowardsGoal(level) != null) {
            // a wall on the boss's floor: blow it up
            this.plantOrWait(level, server);
        } else if (this.noProgress >= NO_PROGRESS_CLIMB || this.stuckTicks() >= STUCK_CLIMB) {
            // no way through: up the walls and in through a window (a puff next to the door)
            com.prigioni.Prigioni.LOG.info("Bandit {} of the {} prison climbs in next to the boss's cell (blocked at {})", this.getId(), this.side(),
                    this.blockPosition().toShortString());
            Talk.bubble(level, this, "prigioni.talk.bandit", 40, Talk.STYLE_SHOUT);
            this.poofTo(this.goal);
            this.resetWalk();
            this.noProgress = 0;
            this.bestGoalDist = Double.MAX_VALUE;
        }
    }

    /** A laser barrier gave it a shock: the second time, the TNT goes against the post. */
    public void zapped() {
        this.zaps++;
    }

    /**
     * One stick of TNT for each thing in the way: if a friend already lit one there, get away and wait for the bang
     * (five bandits zapped together used to light five sticks against the same post).
     */
    private void plantOrWait(ServerLevel level, MinecraftServer server) {
        Vec3 at = this.tntSpot(level);
        if (level.getEntitiesOfClass(PrimedTnt.class, new net.minecraft.world.phys.AABB(at, at).inflate(TNT_SHARED)).isEmpty()) {
            this.plant(level, server, at);
            return;
        }
        this.mode = Mode.PLANT;
        this.modeAge = 0;
        this.resetWalk();
        this.retreatFrom(at);
    }

    /** A stick of TNT against what is in the way (a laser post first, else the wall towards the door), then back. */
    private void plant(ServerLevel level, MinecraftServer server, Vec3 at) {
        this.tnt--;
        PrimedTnt tnt = new PrimedTnt(level, at.x, at.y, at.z, this);
        tnt.setFuse(50);
        level.addFreshEntity(tnt);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 1.0F, 1.0F);
        this.face(at);
        this.restartAction(PLANT);
        Talk.bubble(level, this, "prigioni.talk.bandit_tnt", 40, Talk.STYLE_SHOUT);
        com.prigioni.Prigioni.LOG.info("Bandit {} of the {} prison lights a stick of TNT at {}", this.getId(), this.side(), BlockPos.containing(at).toShortString());
        this.mode = Mode.PLANT;
        this.modeAge = 0;
        this.resetWalk();
        this.retreatFrom(at);
    }

    /** Seven blocks away from the TNT; then back to the rush, with the counters from zero. */
    private void retreatFrom(Vec3 at) {
        Vec3 away = this.position().subtract(at).multiply(1.0, 0.0, 1.0);
        if (away.lengthSqr() < 1.0E-3) {
            away = this.getLookAngle().scale(-1.0).multiply(1.0, 0.0, 1.0);
        }
        this.retreat = this.position().add(away.normalize().scale(7.0));
        this.noProgress = 0;
        this.zaps = 0;
        this.bestGoalDist = Double.MAX_VALUE;
    }

    /** Where the TNT goes: next to the nearest laser post, else against the first block towards the door, else here. */
    private Vec3 tntSpot(ServerLevel level) {
        Vec3 me = this.position();
        BlockPos post = this.laserNear(level);
        if (post != null) {
            Vec3 c = Vec3.atBottomCenterOf(post);
            Vec3 toMe = me.subtract(c).multiply(1.0, 0.0, 1.0);
            return toMe.lengthSqr() < 1.0E-3 ? c.add(0.0, 1.0, 0.0) : c.add(toMe.normalize().scale(0.75));
        }
        Vec3 wall = this.wallTowardsGoal(level);
        return wall != null ? wall : me;
    }

    /** The nearest laser post within {@link #TNT_REACH} (2 blocks up or down), or null. */
    private @Nullable BlockPos laserNear(ServerLevel level) {
        Vec3 me = this.position();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockPos post = null;
        double best = TNT_REACH * TNT_REACH;
        BlockPos base = this.blockPosition();
        int r = (int) Math.ceil(TNT_REACH);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    m.set(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
                    if (level.getBlockState(m).is(com.prigioni.block.ModBlocks.LASER_EMITTER)) {
                        double d = Vec3.atCenterOf(m).distanceToSqr(me);
                        if (d < best) {
                            best = d;
                            post = m.immutable();
                        }
                    }
                }
            }
        }
        return post;
    }

    /** Where to put the TNT against the first solid block within 2 blocks towards the door (at its feet), or null. */
    private @Nullable Vec3 wallTowardsGoal(ServerLevel level) {
        if (this.goal == null) {
            return null;
        }
        Vec3 me = this.position();
        Vec3 dir = this.goal.subtract(me).multiply(1.0, 0.0, 1.0);
        if (dir.lengthSqr() < 1.0E-3) {
            return null;
        }
        dir = dir.normalize();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (double t = 0.5; t <= 2.0; t += 0.25) {
            Vec3 p = me.add(dir.scale(t)).add(0.0, 0.5, 0.0);
            m.set(p.x, p.y, p.z);
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
                Vec3 at = me.add(dir.scale(Math.max(0.0, t - 0.6)));
                return new Vec3(at.x, me.y, at.z);
            }
        }
        return null;
    }

    private void flee(ServerLevel level, MinecraftServer server) {
        Complex c = Places.complex(server);
        if (c == null || this.modeAge > 20 * 40) {
            this.vanish(level);
            return;
        }
        Vec3 away = c.point(Complex.ROAD_U0 - 30, 1.0, Complex.LANE_V);
        if (this.walkTo(away, 1.4, 0) || this.position().distanceTo(Places.centre(c, this.side())) > 90.0) {
            this.vanish(level);
        }
        this.setAction(RUN);
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity by = source.getEntity();
        if (by instanceof Bandit) {
            return false;
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel sl) {
            Entity by = source.getEntity();
            boolean ours = by instanceof Guard || by instanceof Turret || by instanceof Player p && ModData.directorSide(p) == this.side();
            if (ours) {
                Money.income(sl.getServer(), this.side(), Money.scaled(sl.getServer(), KILL_REWARD * Math.max(1, PrisonData.get(sl.getServer())
                        .prison(this.side()).tier)), this);
            }
        }
        super.die(source);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
