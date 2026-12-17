package com.prigioni.npc;

import com.prigioni.data.Side;
import com.prigioni.util.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The people of the prisons (prisoners, guards, the market's seller, bandits, firemen): drawn with the player
 * model and a skin, they walk where the code sends them (no vanilla brain), open wooden doors, and can be
 * stunned (stars around the head). Every action they play has a number and the tick it started, so all the
 * clients animate it the same way.
 */
public abstract class Npc extends PathfinderMob {
    private static final EntityDataAccessor<String> DATA_SKIN = SynchedEntityData.defineId(Npc.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_SLIM = SynchedEntityData.defineId(Npc.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SIDE = SynchedEntityData.defineId(Npc.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(Npc.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_AT = SynchedEntityData.defineId(Npc.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STUN = SynchedEntityData.defineId(Npc.class, EntityDataSerializers.INT);

    /** Actions (what the model plays). */
    public static final int NONE = 0;
    public static final int PHOTO = 1;
    public static final int SEARCHED = 2;
    public static final int SEARCH = 3;
    public static final int BENCH = 4;
    public static final int RUN = 5;
    public static final int EAT = 6;
    public static final int SHOUT = 7;
    public static final int PUNCH = 8;
    public static final int SIT = 9;
    public static final int SLEEP = 10;
    public static final int CUFFED = 11;
    public static final int AIM = 12;
    public static final int SPRAY = 13;
    public static final int WAVE = 14;
    public static final int DIG = 15;
    public static final int PUSHUPS = 16;
    public static final int FLY = 17;
    public static final int PLANT = 18;
    public static final int CHEER = 19;
    public static final int HANDS_UP = 20;

    private @Nullable Vec3 lastPos;
    private int stuck;

    protected Npc(EntityType<? extends Npc> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        if (this.getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
        }
        // nobody walks into the flames of a fire (they go round, or wait)
        this.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.FIRE, -1.0F);
        this.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.FIRE_IN_NEIGHBOR, 16.0F);
    }

    public static AttributeSupplier.Builder npcAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.ATTACK_DAMAGE, 2.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SKIN, "prisoner/prisoner_1");
        builder.define(DATA_SLIM, false);
        builder.define(DATA_SIDE, 0);
        builder.define(DATA_ACTION, NONE);
        builder.define(DATA_ACTION_AT, 0);
        builder.define(DATA_STUN, 0);
    }

    // ------------------------------------------------------------------ look

    /** The skin, as a path under textures/entity (e.g. "prisoner/prisoner_3", "wgf/lyonwgf"). */
    public String skin() {
        return this.entityData.get(DATA_SKIN);
    }

    public boolean slim() {
        return this.entityData.get(DATA_SLIM);
    }

    public void setSkin(String skin, boolean slim) {
        this.entityData.set(DATA_SKIN, skin);
        this.entityData.set(DATA_SLIM, slim);
    }

    public Side side() {
        Side s = Side.byOrdinal(this.entityData.get(DATA_SIDE));
        return s == null ? Side.POOR : s;
    }

    public void setSide(Side side) {
        this.entityData.set(DATA_SIDE, side.ordinal());
    }

    public int action() {
        return this.entityData.get(DATA_ACTION);
    }

    /** The game time as an int (the same on the server and on every client, unlike tickCount). */
    protected int now() {
        return (int) this.level().getGameTime();
    }

    /** Ticks since the action started. */
    public int actionAge() {
        return this.now() - this.entityData.get(DATA_ACTION_AT);
    }

    public void setAction(int action) {
        if (this.action() != action) {
            this.entityData.set(DATA_ACTION, action);
            this.entityData.set(DATA_ACTION_AT, this.now());
        }
    }

    public void restartAction(int action) {
        this.entityData.set(DATA_ACTION, action);
        this.entityData.set(DATA_ACTION_AT, this.now());
    }

    // ------------------------------------------------------------------ stunned

    public boolean isStunned() {
        return this.entityData.get(DATA_STUN) > this.now();
    }

    public int stunLeft() {
        return Math.max(0, this.entityData.get(DATA_STUN) - this.now());
    }

    public void stun(int ticks) {
        this.entityData.set(DATA_STUN, this.now() + ticks);
        this.getNavigation().stop();
        if (this.level() instanceof ServerLevel sl) {
            Fx.stun(sl, this);
        }
    }

    public void unstun() {
        this.entityData.set(DATA_STUN, 0);
    }

    // ------------------------------------------------------------------ walking

    /** Walks towards a point; true when there. If stuck for a while it pops there (in a puff). */
    public boolean walkTo(Vec3 target, double speed) {
        return this.walkTo(target, speed, 120);
    }

    public boolean walkTo(Vec3 target, double speed, int popAfter) {
        double dx = target.x - this.getX();
        double dz = target.z - this.getZ();
        double d2 = dx * dx + dz * dz;
        if (d2 < 0.45 * 0.45 && Math.abs(target.y - this.getY()) < 1.3) {
            this.getNavigation().stop();
            this.stuck = 0;
            return true;
        }
        if (this.getNavigation().isDone() && d2 < 1.8 * 1.8 && Math.abs(target.y - this.getY()) < 0.7) {
            // the last steps straight to the exact spot (a path can end on the block next to it)
            this.getMoveControl().setWantedPosition(target.x, target.y, target.z, speed);
        } else if (this.getNavigation().isDone() && this.tickCount % 10 == 0 || this.tickCount % 40 == 0) {
            Path path = this.getNavigation().createPath(BlockPos.containing(target), 0);
            this.getNavigation().moveTo(path, speed);
            if (com.prigioni.Prigioni.DEBUG) {
                this.logPath(path, target);
            }
        }
        if (this.tickCount % 20 == 0) {
            if (this.lastPos != null && this.position().distanceToSqr(this.lastPos) < 0.05) {
                this.stuck += 20;
            } else {
                this.stuck = 0;
            }
            this.lastPos = this.position();
        }
        if (popAfter > 0 && this.stuck >= popAfter) {
            this.poofTo(target);
            this.stuck = 0;
            return true;
        }
        return false;
    }

    private @Nullable String lastPathLog;

    /** Debug: where the path goes (one line when it changes). */
    private void logPath(@Nullable Path path, Vec3 target) {
        String to = BlockPos.containing(target).toShortString();
        String line = path == null ? "none" : path.getNodeCount() + " nodes, end " + (path.getEndNode() == null ? "-" : path.getEndNode().asBlockPos().toShortString())
                + (path.canReach() ? " (reaches)" : " (partial)");
        String key = to + " " + line;
        if (!key.equals(this.lastPathLog)) {
            this.lastPathLog = key;
            com.prigioni.Prigioni.LOG.info("[path] {} {} at {} to {}: {}", this.getClass().getSimpleName(), this.getId(), this.blockPosition().toShortString(), to, line);
        }
    }

    /** How long it has been stuck while walking (ticks, counted every second). */
    public int stuckTicks() {
        return this.stuck;
    }

    public void resetWalk() {
        this.stuck = 0;
        this.lastPos = null;
        this.getNavigation().stop();
    }

    /** Pops to a point (in a puff); never into a wall: if there is no room there, to the nearest place with room. */
    public void poofTo(Vec3 wanted) {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 target = this.safeSpot(wanted);
        if (target == null) {
            this.getNavigation().stop();
            return;
        }
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
        this.teleportTo(target.x, target.y, target.z);
        this.getNavigation().stop();
        level.sendParticles(ParticleTypes.POOF, target.x, target.y + 1.0, target.z, 10, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, target.x, target.y, target.z, SoundEvents.CHICKEN_EGG, SoundSource.NEUTRAL, 0.4F, 0.6F);
    }

    /** True if someone of this size can stand at that point: room for the whole body and a floor under the feet. */
    public boolean canStand(Vec3 at) {
        double w = this.getBbWidth() / 2.0;
        AABB body = new AABB(at.x - w, at.y + 0.01, at.z - w, at.x + w, at.y + this.getBbHeight(), at.z + w);
        if (!this.level().noCollision(this, body) || this.level().containsAnyLiquid(body)) {
            return false;
        }
        return !this.level().noCollision(this, new AABB(at.x - w, at.y - 0.25, at.z - w, at.x + w, at.y + 0.01, at.z + w));
    }

    /**
     * The nearest place around a point where this one can stand (the point itself if it can), up to 3 blocks away and
     * a block up or down; null if there is none. A point in a wall, a table or a lamp post would suffocate it.
     */
    public @Nullable Vec3 safeSpot(Vec3 at) {
        if (this.canStand(at)) {
            return at;
        }
        BlockPos base = BlockPos.containing(at);
        Vec3 best = null;
        double bd = Double.MAX_VALUE;
        for (int r = 0; r <= 3 && best == null; r++) {
            for (int dy : new int[] {0, 1, -1}) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                            continue;
                        }
                        BlockPos p = base.offset(dx, dy, dz);
                        // stand on whatever is under that block (a slab, a carpet, a full block)
                        double floor = p.getY();
                        net.minecraft.world.phys.shapes.VoxelShape under = this.level().getBlockState(p).getCollisionShape(this.level(), p);
                        if (!under.isEmpty()) {
                            floor = p.getY() + under.max(net.minecraft.core.Direction.Axis.Y);
                        }
                        Vec3 c = new Vec3(p.getX() + 0.5, floor, p.getZ() + 0.5);
                        double d = c.distanceToSqr(at);
                        if (d < bd && this.canStand(c)) {
                            bd = d;
                            best = c;
                        }
                    }
                }
            }
        }
        return best;
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        if (!this.level().isClientSide()) {
            // the log says who died and how (vanilla writes it only for entities with a name)
            com.prigioni.Prigioni.LOG.info("{} {} of the {} prison died: {}", this.getClass().getSimpleName(), this.getId(), this.side(),
                    source.getLocalizedDeathMessage(this).getString());
        }
        super.die(source);
    }

    @Override
    public void tick() {
        super.tick();
        // a safety net: one who ends up inside a block (pushed, popped, a block placed on it) steps out instead of suffocating
        if (!this.level().isClientSide() && this.tickCount % 10 == 0 && this.isAlive() && !this.isPassenger() && this.isInWall()) {
            Vec3 out = this.safeSpot(this.position());
            if (out != null) {
                this.teleportTo(out.x, out.y, out.z);
                this.getNavigation().stop();
            }
        }
    }

    /** Turns to look at a point (body and head). */
    public void face(Vec3 at) {
        double dx = at.x - this.getX();
        double dz = at.z - this.getZ();
        float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.getLookControl().setLookAt(at.x, at.y, at.z);
    }

    public void faceYaw(float yaw) {
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    // ------------------------------------------------------------------ life

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("Skin", this.skin());
        out.putBoolean("Slim", this.slim());
        out.putInt("Side", this.side().ordinal());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        this.setSkin(in.getStringOr("Skin", this.skin()), in.getBooleanOr("Slim", false));
        Side s = Side.byOrdinal(in.getIntOr("Side", 0));
        this.setSide(s == null ? Side.POOR : s);
    }
}
