package com.ondate.ai;

import com.ondate.Ondate;
import com.ondate.data.ModData;
import com.ondate.game.Game;
import com.ondate.game.Quakes;
import com.ondate.mixin.PhantomAccessor;
import com.ondate.scenario.Scenario;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * How one creature of a wave behaves. It marches to the centre of the bunker (or to the nearest player it
 * smells) on a path of its own that goes through the weak blocks, and breaks them when it gets there; near a
 * player it can see, its own attack takes over (the dinosaur bites the way it bites), and if that does nothing
 * it hits by itself. Very big creatures and the boss go straight, smashing what they touch.
 */
public final class Raider {
    /** A creature this wide or tall marches straight instead of looking for a path (a path for it costs too much). */
    private static final double GIANT_WIDTH = 2.2;
    private static final double GIANT_HEIGHT = 4.5;
    private static final int REPATH_TICKS = 40;
    private static final int MAX_NODES = 1600;
    /** The flying ones around a closed bunker: out of this many ticks... */
    private static final int SIEGE_PERIOD = 320;
    /** ...the first ones circling above it, the rest against its walls or its roof. */
    private static final int SIEGE_CIRCLING = 140;
    /** Seconds of breaking of one dive of a phantom against a wall or a roof: a plank gives way at the first one. */
    private static final float PHANTOM_BLOW = 4.0F;
    /** How far from the middle of the bunker a phantom circles, and how far over the roof. */
    private static final double PHANTOM_RING = 9.0;
    private static final double PHANTOM_OVER = 6.0;
    /** How far from its prey a flying creature looks for a weak place when the walls are too strong. */
    private static final int SPOT_REACH = 14;

    public final Mob mob;
    public final ModData.Raid info;
    /** The creature has an attack of its own (a goal with "Melee", "Attack", "Ranged", "Shoot"... in its name). */
    public final boolean nativeAttack;
    /** Driven by its brain, not by goals (piglins, wardens...): only memories can be set. */
    public final boolean brainMob;
    public final boolean giant;
    private final BreachEvaluator evaluator = new BreachEvaluator();
    private final PathFinder pathFinder = new PathFinder(this.evaluator, MAX_NODES);

    private @Nullable Path path;
    private long pathAt = -1000;
    private @Nullable BlockPos pathGoal;
    private @Nullable BlockPos breaking;
    private long breakingSince;
    /**
     * The hole a flying creature is making: where the middle of its body goes through (feet at y), the axis it goes along
     * and which way. Null when it is not making one.
     */
    private @Nullable Vec3 hole;
    private Direction holeWay = Direction.DOWN;
    private long holeSince;
    /** The blocks of the hole are gone: it goes through until this tick. */
    private long throughUntil;
    /** The walls are too strong: the weak place of the bunker (a door, a window) it flies to, and the side it is open to. */
    private @Nullable BlockPos spot;
    private Direction spotSide = Direction.UP;
    private long spotUntil;
    private long spotAgain;
    /** For telling if it moves. */
    private double lastX;
    private double lastY;
    private double lastZ;
    private long movedAt;
    private double bestDist = Double.MAX_VALUE;
    private long progressAt;
    private boolean engaged;
    private long engagedSince;
    private long lostSightAt;
    public long lastHit;
    private long nativeFailUntil;
    private long sidestepUntil;
    /** A phantom over a closed bunker: diving on it or circling above, until this tick, at this angle. */
    private boolean diving;
    private long phaseUntil;
    private double ring;
    /** The door or the window a phantom went for is open: the way in, on {@link #spotSide}, until this tick. */
    private @Nullable BlockPos gap;
    private long gapUntil;
    private double sideX;
    private double sideZ;
    /** Distance walked since the last heavy step. */
    private double stride;
    private double stepX;
    private double stepZ;
    private boolean foot;

    public Raider(Mob mob, ModData.Raid info) {
        this.mob = mob;
        this.info = info;
        boolean attack = false;
        boolean any = false;
        for (WrappedGoal g : mob.getGoalSelector().getAvailableGoals()) {
            any = true;
            attack |= attacks(g.getGoal());
        }
        this.nativeAttack = attack;
        this.brainMob = !any;
        // the size once the scale applies: a creature just made, or just loaded with its chunk, still has the box without it
        EntityDimensions real = mob.getDimensions(mob.getPose());
        this.giant = info.boss() || real.width() > GIANT_WIDTH || real.height() > GIANT_HEIGHT;
        this.lastX = mob.getX();
        this.lastY = mob.getY();
        this.lastZ = mob.getZ();
        this.stepX = mob.getX();
        this.stepZ = mob.getZ();
        this.movedAt = mob.level().getGameTime();
        this.progressAt = this.movedAt;
    }

    /** True if one of the classes of this goal has the name of an attack (an anonymous subclass has no name of its own). */
    private static boolean attacks(Goal goal) {
        for (Class<?> c = goal.getClass(); c != null && c != Goal.class; c = c.getSuperclass()) {
            String name = c.getSimpleName();
            if (name.contains("Melee") || name.contains("Attack") || name.contains("Ranged") || name.contains("Swell") || name.contains("Leap")
                    || name.contains("Bite") || name.contains("Charge") || name.contains("Shoot")) {
                return true;
            }
        }
        return false;
    }

    public boolean engaged() {
        return this.engaged;
    }

    public @Nullable BlockPos breaking() {
        return this.breaking;
    }

    /** Where it is going: its target, or the centre of the bunker. */
    private Vec3 destination(Game.View game) {
        LivingEntity t = this.mob.getTarget();
        if (t != null && t.isAlive()) {
            return t.position();
        }
        BlockPos c = game.centre();
        return new Vec3(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
    }

    // ------------------------------------------------------------------ every tick, from the horde

    public void tick(ServerLevel level, Game.View game) {
        long now = level.getGameTime();
        if ((now + this.mob.getId()) % 10 == 0) {
            this.chooseTarget(level, game);
        }
        LivingEntity t = this.mob.getTarget();
        if (game.paused()) {
            this.engaged = false;
            return;
        }
        // moving or not
        double moved = Math.abs(this.mob.getX() - this.lastX) + Math.abs(this.mob.getZ() - this.lastZ)
                + (this.info.flying() ? 0.0 : Math.abs(this.mob.getY() - this.lastY) * 0.5);
        if (moved > 0.12) {
            this.lastX = this.mob.getX();
            this.lastY = this.mob.getY();
            this.lastZ = this.mob.getZ();
            this.movedAt = now;
        }
        // progress towards where it goes
        Vec3 dest = this.destination(game);
        double dist = this.mob.position().distanceTo(dest);
        if (dist < this.bestDist - 0.75) {
            this.bestDist = dist;
            this.progressAt = now;
        }
        // its own attack when the target is close and in sight
        boolean sees = t != null && this.mob.getSensing().hasLineOfSight(t);
        if (this.info.flying()) {
            // the flying ones fly the way they fly once they see somebody (the pteranodons circle above and dive, a phantom
            // sweeps); with the prey behind a wall or under a roof the dinosaurs take turns: some seconds in the air, some
            // against it
            boolean phantom = this.mob instanceof Phantom;
            if (phantom) {
                this.watchGap(level, now);
            }
            boolean want = t != null && t.isAlive() && this.nativeAttack && !this.brainMob && this.mob.distanceTo(t) <= 48.0
                    && (sees && this.gap == null || !phantom && this.spot == null && Math.floorMod(now + this.mob.getId() * 37L, SIEGE_PERIOD) < SIEGE_CIRCLING);
            if (want != this.engaged) {
                this.engaged = want;
                this.engagedSince = now;
            }
            if (this.giant && game.scenario().breakBlocks() && this.info.breakSpeed() > 0.0F && (now + this.mob.getId()) % 3 == 0) {
                // the enormous ones smash what they touch, however they are flying
                this.smashAround(level, game, dest);
            } else if (want && !phantom && !this.giant && this.hole == null && (this.mob.horizontalCollision || this.mob.verticalCollision)
                    && (!sees || now - this.movedAt > 30) && this.mob.distanceTo(t) < 16.0 && !this.mob.isWithinMeleeAttackRange(t)) {
                // its dive (or its circle) ended against a wall or a roof, with the prey behind it
                if (!this.startHole(level, game, t.position().add(0.0, t.getBbHeight() * 0.6, 0.0), now) && !sees) {
                    this.findSpot(level, game, dest, now);
                }
            }
        } else {
            double reach = this.mob instanceof RangedAttackMob ? 14.0 : 2.5 + this.mob.getBbWidth();
            // the giants too, once nothing stands between them and the target: their own bite has its animation
            boolean want = t != null && sees && this.nativeAttack && !this.brainMob && now >= this.nativeFailUntil
                    && this.breaking == null && this.mob.distanceTo(t) <= reach;
            if (want && !this.engaged) {
                this.engaged = true;
                this.engagedSince = now;
                this.lostSightAt = now;
            } else if (this.engaged) {
                if (sees) {
                    this.lostSightAt = now;
                }
                boolean close = t != null && this.mob.isWithinMeleeAttackRange(t);
                if (t == null || !t.isAlive() || this.mob.distanceTo(t) > reach + 3.0 || now - this.lostSightAt > 30) {
                    this.engaged = false;
                } else if (!close && !(this.mob instanceof RangedAttackMob) && now - this.movedAt > 30 && now - this.engagedSince > 30) {
                    // it sees the target but its own walking cannot get there (a wall, a fence): back to breaking its way
                    this.engaged = false;
                    this.nativeFailUntil = now + 200;
                } else if (now - this.engagedSince > 80 && now - this.lastHit > 80) {
                    // its own attack does nothing: from now on it does it by itself for a while
                    this.engaged = false;
                    this.nativeFailUntil = now + 600;
                    if (Ondate.DEBUG) {
                        Ondate.LOG.info("[ai] {} does not attack by itself: hitting for it", this.mob.getType().toShortString());
                    }
                }
            }
        }
        // a blow when it is close enough and nothing else hit for a while
        if (t != null && sees && !this.engaged && now - this.lastHit >= (this.giant ? 30 : 20) && this.mob.isWithinMeleeAttackRange(t)) {
            this.hit(level, t);
        }
        // the brain creatures only take memories
        if (this.brainMob) {
            this.tickBrain(level, game, t, dest, now);
        }
        // heavy steps
        if (this.info.heavy()) {
            this.steps(level);
        }
        // lost: very far, under the world, or stuck for a long time far from the bunker
        if ((now + this.mob.getId()) % 40 == 0) {
            this.lost(level, game, dist, now);
        }
    }

    private void chooseTarget(ServerLevel level, Game.View game) {
        if (game.paused()) {
            if (this.mob.getTarget() != null) {
                this.mob.setTarget(null);
            }
            return;
        }
        LivingEntity current = this.mob.getTarget();
        double aggro = game.scenario().aggro();
        BlockPos c = game.centre();
        double toCentre = Math.sqrt(this.mob.distanceToSqr(c.getX() + 0.5, this.mob.getY(), c.getZ() + 0.5));
        boolean atBunker = toCentre <= game.scenario().bunkerRadius() + 4.0;
        ServerPlayer best = null;
        double bestD = Double.MAX_VALUE;
        for (ServerPlayer p : game.fighters(level)) {
            double d = this.mob.distanceTo(p);
            double limit = this.info.boss() ? 96.0 : atBunker ? Math.max(aggro, game.scenario().bunkerRadius() * 1.5) : aggro;
            // whoever hit it is remembered further
            if (this.mob.getLastHurtByMob() == p && this.mob.getLastHurtByMobTimestamp() + 200 > this.mob.tickCount) {
                limit = Math.max(limit, 40.0);
            }
            if (p == current) {
                // keep the same one a little longer, so it does not change its mind at every step
                d -= 3.0;
            }
            if (d <= limit && d < bestD) {
                bestD = d;
                best = p;
            }
        }
        if (best != current) {
            this.mob.setTarget(best);
            this.path = null;
        } else if (best != null && (level.getGameTime() / 10 + this.mob.getId()) % 2 == 0) {
            // once a second again: some creatures (a dinosaur, a spider in the sun) let go of a target by themselves
            this.mob.setTarget(best);
        }
    }

    // ------------------------------------------------------------------ the holes of the flying ones

    /**
     * A flying creature pressed against a weak wall (or standing on a weak roof) starts a hole as big as its body: down
     * if its prey is under it, else straight ahead. The hole is lined up with the blocks, so it takes as few as possible.
     */
    private boolean startHole(ServerLevel level, Game.View game, Vec3 to, long now) {
        double w = this.mob.getBbWidth();
        double h = this.mob.getBbHeight();
        Vec3 at = this.mob.position();
        Vec3 d = to.subtract(at.add(0.0, h * 0.5, 0.0));
        Direction ahead = Math.abs(d.x) >= Math.abs(d.z) ? (d.x >= 0.0 ? Direction.EAST : Direction.WEST) : (d.z >= 0.0 ? Direction.SOUTH : Direction.NORTH);
        Direction aside = ahead.getAxis() == Direction.Axis.X ? (d.z >= 0.0 ? Direction.SOUTH : Direction.NORTH) : (d.x >= 0.0 ? Direction.EAST : Direction.WEST);
        Direction[] ways = d.y < -1.5 ? new Direction[] {Direction.DOWN, ahead, aside} : new Direction[] {ahead, aside};
        for (Direction way : ways) {
            Vec3 lined = switch (way.getAxis()) {
                case X -> new Vec3(at.x, Math.floor(at.y + 0.3), lineUp(at.z, w));
                case Z -> new Vec3(lineUp(at.x, w), Math.floor(at.y + 0.3), at.z);
                case Y -> this.overRoom(level, at, d, w);
            };
            if (this.weakIn(level, game, this.holeBox(lined, way)) != null) {
                this.hole = lined;
                this.holeWay = way;
                this.holeSince = now;
                this.throughUntil = 0L;
                this.breaking = null;
                return true;
            }
        }
        return false;
    }

    /** On the roof: where to go down, a little towards the prey if there is a wall right under its feet. */
    private Vec3 overRoom(ServerLevel level, Vec3 at, Vec3 d, double w) {
        Vec3 flat = new Vec3(d.x, 0.0, d.z);
        Vec3 step = flat.length() < 1.0 ? flat : flat.normalize();
        double r = w * 0.5 - 0.02;
        for (int k = 0; k <= 3; k++) {
            Vec3 c = new Vec3(lineUp(at.x + step.x * k, w), at.y, lineUp(at.z + step.z * k, w));
            if (level.noCollision(this.mob, new AABB(c.x - r, c.y - 2.4, c.z - r, c.x + r, c.y - 1.1, c.z + r))) {
                return c;
            }
        }
        return new Vec3(lineUp(at.x, w), at.y, lineUp(at.z, w));
    }

    /** The middle of a body this wide when it covers as few columns of blocks as it can. */
    private static double lineUp(double c, double width) {
        return Mth.ceil(width - 1.0E-3) % 2 == 0 ? Math.round(c) : Math.floor(c) + 0.5;
    }

    /** Where its body is in the hole now (it only moves along the hole). */
    private Vec3 inHole(Vec3 lined, Direction way) {
        return switch (way.getAxis()) {
            case X -> new Vec3(this.mob.getX(), lined.y, lined.z);
            case Z -> new Vec3(lined.x, lined.y, this.mob.getZ());
            case Y -> new Vec3(lined.x, this.mob.getY(), lined.z);
        };
    }

    /** What its body will meet in the next block of the hole. */
    private AABB holeBox(Vec3 lined, Direction way) {
        Vec3 at = this.inHole(lined, way);
        double r = this.mob.getBbWidth() * 0.5 - 0.02;
        return new AABB(at.x - r, at.y + 0.02, at.z - r, at.x + r, at.y + this.mob.getBbHeight() - 0.02, at.z + r)
                .expandTowards(way.getStepX() * 0.9, way.getStepY() * 0.9, way.getStepZ() * 0.9);
    }

    /** One tick of the hole: the blocks one by one, then through it. */
    private void dig(ServerLevel level, Game.View game, Vec3 lined, long now) {
        Vec3 at = this.inHole(lined, this.holeWay);
        // how far it went from where it started, and how far it has to go to be on the other side
        double gone = Math.abs(this.holeWay.getStepX() * (at.x - lined.x) + this.holeWay.getStepY() * (at.y - lined.y) + this.holeWay.getStepZ() * (at.z - lined.z));
        double through = 1.0 + (this.holeWay == Direction.DOWN ? this.mob.getBbHeight() : this.mob.getBbWidth());
        if (now - this.holeSince > 20L * 60 || at.distanceToSqr(this.mob.position()) > 16.0) {
            this.endHole();
            return;
        }
        if (this.breaking == null) {
            this.breaking = this.weakIn(level, game, this.holeBox(lined, this.holeWay));
            this.breakingSince = now;
            if (this.breaking != null) {
                this.throughUntil = 0L;
            } else if (this.throughUntil == 0L) {
                this.throughUntil = now + 40;
            } else if (now >= this.throughUntil || gone >= through) {
                this.endHole();
                return;
            }
        }
        this.mob.getNavigation().stop();
        if (this.holeWay == Direction.DOWN) {
            // over its hole it holds still and sinks (steering towards a point under its feet it would spin like a top)
            this.mob.getMoveControl().setWait();
            this.mob.setDeltaMovement(Mth.clamp((at.x - this.mob.getX()) * 0.3, -0.2, 0.2), this.breaking != null ? -0.08 : -0.3,
                    Mth.clamp((at.z - this.mob.getZ()) * 0.3, -0.2, 0.2));
        } else {
            // it keeps flying against it, a little over the lower edge of the hole
            double push = this.breaking != null ? 0.8 : 3.0;
            double spare = Mth.ceil(this.mob.getBbHeight() - 1.0E-3) - this.mob.getBbHeight();
            this.mob.getMoveControl().setWantedPosition(at.x + this.holeWay.getStepX() * push, at.y + spare * 0.5, at.z + this.holeWay.getStepZ() * push, 1.0);
        }
        if (this.breaking != null) {
            this.work(level, game);
        }
    }

    private void endHole() {
        this.hole = null;
        this.breaking = null;
        this.throughUntil = 0L;
    }

    /**
     * The wall or the roof it came to is too strong: the weak place of the bunker (a door, a window, a skylight...) open to
     * the outside that is nearest to the prey. Not the ground and the trees around.
     */
    private void findSpot(ServerLevel level, Game.View game, Vec3 prey, long now) {
        Scenario sc = game.scenario();
        if (now < this.spotAgain || !sc.breakBlocks() || this.info.breakSpeed() <= 0.0F) {
            return;
        }
        this.spotAgain = now + 60;
        BlockPos c = BlockPos.containing(prey);
        double best = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-SPOT_REACH, 0, -SPOT_REACH), c.offset(SPOT_REACH, 10, SPOT_REACH))) {
            double score = p.distToCenterSqr(prey) + p.distToCenterSqr(this.mob.position()) * 0.2;
            if (score >= best) {
                continue;
            }
            BlockState state = level.getBlockState(p);
            if (state.isAir() || !sc.isWeak(state) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.LEAVES)
                    || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.GRAVEL) || state.getCollisionShape(level, p).isEmpty()) {
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos out = p.relative(side);
                if (side != Direction.DOWN && level.getBlockState(out).getCollisionShape(level, out).isEmpty()
                        && level.getHeight(Heightmap.Types.MOTION_BLOCKING, out.getX(), out.getZ()) <= out.getY()) {
                    best = score;
                    this.spot = p.immutable();
                    this.spotSide = side;
                    this.spotUntil = now + 20L * 20;
                    break;
                }
            }
        }
        if (Ondate.DEBUG && this.spot != null) {
            Ondate.LOG.info("[ai] {} finds the wall too strong: it goes to {} at {}", this.mob.getType().toShortString(),
                    level.getBlockState(this.spot).getBlock().getName().getString(), this.spot.toShortString());
        }
    }

    /** To the weak place: over the roof if something is in between, down in front of it, then through it. */
    private void flyToSpot(ServerLevel level, Game.View game, BlockPos place, double speed, long now) {
        Vec3 centre = Vec3.atCenterOf(place);
        double w = this.mob.getBbWidth();
        double h = this.mob.getBbHeight();
        double off = 0.7 + (this.spotSide == Direction.UP ? 0.0 : w * 0.5);
        Vec3 front = centre.add(this.spotSide.getStepX() * off, this.spotSide == Direction.UP ? off : -h * 0.5, this.spotSide.getStepZ() * off);
        Vec3 at = this.mob.position();
        double flat = Math.max(Math.abs(front.x - at.x), Math.abs(front.z - at.z));
        if (flat < 0.8 && Math.abs(front.y - at.y) < 0.8 && this.startHole(level, game, centre, now)) {
            return;
        }
        double y = front.y;
        if (flat > 1.2 && level.clip(new ClipContext(this.mob.getEyePosition(), front.add(0.0, h * 0.5, 0.0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this.mob)).getType() != HitResult.Type.MISS) {
            y = Math.max(y, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x), Mth.floor(at.z)) + 1.5);
            if (this.mob.horizontalCollision) {
                y = at.y + 2.0;
            }
        }
        this.mob.getMoveControl().setWantedPosition(front.x, y, front.z, speed);
    }

    /** Still a weak place worth going to? */
    private boolean keepSpot(ServerLevel level, Game.View game, boolean sees, long now) {
        if (this.spot != null && (sees || now >= this.spotUntil || !game.scenario().isWeak(level.getBlockState(this.spot)))) {
            this.spot = null;
        }
        return this.spot != null;
    }

    /**
     * A phantom that sees nobody: its own attack needs to see the prey, and without it a phantom circles for ever where it
     * appeared. Here it circles over the bunker and dives on it again and again; each dive breaks a piece of the roof. If
     * the bunker is too strong it goes in front of a door or a window and dives straight into that.
     */
    private void besiege(ServerLevel level, Game.View game, Phantom phantom, Vec3 dest, @Nullable LivingEntity t, long now) {
        if (this.gap != null) {
            this.throughGap(phantom, this.gap, t != null ? new Vec3(t.getX(), t.getY(0.5), t.getZ()) : dest, now);
            return;
        }
        int roof = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(dest.x), Mth.floor(dest.z));
        BlockPos place = this.keepSpot(level, game, false, now) ? this.spot : null;
        Vec3 aim = place != null ? Vec3.atCenterOf(place) : new Vec3(dest.x, t != null ? t.getY(0.5) : dest.y + 1.0, dest.z);
        Vec3 to;
        if (this.diving) {
            to = aim;
            boolean struck = phantom.horizontalCollision || phantom.verticalCollision;
            if (struck && !this.giant) {
                BlockPos ob = place != null && place.distToCenterSqr(phantom.position()) < 5.0 ? place : this.obstacle(level, game, aim);
                if (ob != null) {
                    Breaker.work(level, phantom, ob, game.scenario(), this.info.breakSpeed() * PHANTOM_BLOW * 20.0F);
                } else {
                    this.findSpot(level, game, dest, now);
                }
            }
            if (struck || now >= this.phaseUntil) {
                this.diving = false;
                this.phaseUntil = now + 40 + level.getRandom().nextInt(50);
            }
        } else {
            boolean ready;
            if (place != null) {
                double off = this.spotSide == Direction.UP ? 6.0 : 7.0;
                to = aim.add(this.spotSide.getStepX() * off, this.spotSide == Direction.UP ? off : 1.5, this.spotSide.getStepZ() * off);
                ready = to.distanceToSqr(phantom.position()) < 9.0;
            } else {
                double r = PHANTOM_RING + this.mob.getId() % 4;
                double y = Math.max(roof, dest.y) + PHANTOM_OVER + this.mob.getId() % 3;
                to = new Vec3(dest.x + Math.cos(this.ring) * r, y, dest.z + Math.sin(this.ring) * r);
                if (to.distanceToSqr(phantom.position()) < 9.0 || phantom.horizontalCollision) {
                    this.ring += this.mob.getId() % 2 == 0 ? 0.5 : -0.5;
                }
                ready = now >= this.phaseUntil && Math.abs(phantom.getX() - dest.x) + Math.abs(phantom.getZ() - dest.z) < PHANTOM_RING * 2.5;
            }
            if (ready) {
                this.diving = true;
                this.phaseUntil = now + 100;
                phantom.playSound(SoundEvents.PHANTOM_SWOOP, 10.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
            }
        }
        ((PhantomAccessor) phantom).ondate$flyTo(to);
    }

    /** The place the phantom went for is open now, broken by it or by another one: that is the way in, for a while. */
    private void watchGap(ServerLevel level, long now) {
        if (this.spot != null && level.getBlockState(this.spot).getCollisionShape(level, this.spot).isEmpty()) {
            if (this.mob.getBbWidth() <= 1.0F && this.mob.getBbHeight() <= 1.0F) {
                this.gap = this.spot;
                this.gapUntil = now + 20L * 30;
                this.diving = false;
            }
            this.spot = null;
        }
        // through and it bit somebody (from now on it attacks the way phantoms do), or somebody closed it again
        if (this.gap != null && (now >= this.gapUntil || now - this.lastHit < 10
                || !level.getBlockState(this.gap).getCollisionShape(level, this.gap).isEmpty())) {
            this.gap = null;
        }
    }

    /**
     * Through the open window: first in front of it, then straight in, squeezed to the middle of the hole (a phantom steers
     * too badly for a hole of one block), then onto the prey.
     */
    private void throughGap(Phantom phantom, BlockPos gap, Vec3 prey, long now) {
        Vec3 way = Vec3.atLowerCornerOf(this.spotSide.getUnitVec3i());
        Vec3 middle = Vec3.atCenterOf(gap).subtract(0.0, phantom.getBbHeight() * 0.5, 0.0);
        Vec3 from = phantom.position().subtract(middle);
        double out = from.dot(way);
        Vec3 aside = from.subtract(way.scale(out));
        Vec3 to;
        if (!this.diving) {
            to = middle.add(way.scale(this.spotSide == Direction.UP ? 5.0 : 7.0));
            if (to.distanceToSqr(phantom.position()) < 9.0) {
                this.diving = true;
                this.phaseUntil = now + 100;
                phantom.playSound(SoundEvents.PHANTOM_SWOOP, 10.0F, 0.95F + phantom.getRandom().nextFloat() * 0.1F);
            }
        } else if (out < -1.1) {
            to = prey;
            if (now >= this.phaseUntil) {
                this.gap = null;
            }
        } else if (out < 3.0 && aside.lengthSqr() < 6.25) {
            double ahead = aside.lengthSqr() < 0.004 ? 0.45 : out > 1.3 ? 0.12 : 0.0;
            phantom.setDeltaMovement(way.scale(-ahead).subtract(aside.scale(0.4)));
            if (this.spotSide != Direction.UP) {
                phantom.setYRot(Mth.approachDegrees(phantom.getYRot(), this.spotSide.getOpposite().toYRot(), 20.0F));
                phantom.yBodyRot = phantom.getYRot();
            }
            // nothing to steer to: the push above is all it moves
            to = phantom.position();
            if (now >= this.phaseUntil) {
                this.diving = false;
            }
        } else {
            to = middle.subtract(way.scale(2.0));
            if (now >= this.phaseUntil || phantom.horizontalCollision) {
                this.diving = false;
            }
        }
        ((PhantomAccessor) phantom).ondate$flyTo(to);
    }

    /** One blow, for the creatures whose own attack does not start. */
    private void hit(ServerLevel level, LivingEntity t) {
        this.lastHit = level.getGameTime();
        this.mob.swingForAttack(InteractionHand.MAIN_HAND);
        this.mob.getLookControl().setLookAt(t, 30.0F, 30.0F);
        AttributeInstance damage = this.mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null && damage.getValue() > 0.0) {
            this.mob.doHurtTarget(level, t);
        } else {
            t.hurtServer(level, this.mob.damageSources().mobAttack(this.mob), Math.max(0.5F, this.info.attack()));
        }
    }

    private void tickBrain(ServerLevel level, Game.View game, @Nullable LivingEntity t, Vec3 dest, long now) {
        if ((now + this.mob.getId()) % 10 != 0) {
            return;
        }
        if (t != null) {
            this.mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, t);
        }
        this.mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(dest, 1.0F, 1));
        // stuck against a wall: break what is in front
        if (now - this.movedAt > 30 && this.breaking == null) {
            BlockPos ob = this.obstacle(level, game, dest);
            if (ob != null) {
                this.breaking = ob;
                this.breakingSince = now;
            }
        }
        if (this.breaking != null) {
            this.work(level, game);
        }
    }

    // ------------------------------------------------------------------ the march (from the goal)

    /** True if the goal should drive the creature now. */
    public boolean wantsControl(Game.View game) {
        return game.paused() || !this.engaged || this.breaking != null || this.hole != null;
    }

    public void march(ServerLevel level, Game.View game) {
        long now = level.getGameTime();
        if (game.paused()) {
            this.mob.getNavigation().stop();
            this.mob.getMoveControl().setWait();
            if (this.mob instanceof Phantom phantom) {
                ((PhantomAccessor) phantom).ondate$flyTo(phantom.position());
            }
            return;
        }
        // keep its head above water
        if (this.mob.isInWater() && this.mob.getFluidHeight(FluidTags.WATER) > this.mob.getFluidJumpThreshold() || this.mob.isInLava()) {
            this.mob.getJumpControl().jump();
        }
        if (this.hole != null) {
            this.dig(level, game, this.hole, now);
            return;
        }
        if (this.breaking != null) {
            this.mob.getNavigation().stop();
            this.mob.getMoveControl().setWait();
            this.work(level, game);
            return;
        }
        LivingEntity t = this.mob.getTarget();
        Vec3 dest = this.destination(game);
        double speed = t != null ? 1.2 : 1.0;
        if (this.mob instanceof Phantom phantom) {
            this.besiege(level, game, phantom, dest, t, now);
            return;
        }
        if (this.info.flying()) {
            this.fly(level, game, dest, t, speed, now);
            return;
        }
        if (this.giant) {
            this.stride(level, game, dest, t, speed, now);
            return;
        }
        if (this.needPath(level, dest, now)) {
            this.findPath(level, game, dest, now);
        }
        Vec3 next = this.next(dest);
        // something in the way?
        boolean blocked = now - this.movedAt > 12 && (this.mob.horizontalCollision || now - this.movedAt > 40);
        boolean breach = this.breachAhead();
        if (blocked || breach) {
            BlockPos ob = breach ? this.atNode(level, game) : null;
            if (ob == null && blocked) {
                ob = this.obstacle(level, game, next);
            }
            if (ob != null) {
                this.breaking = ob;
                this.breakingSince = now;
                this.mob.getNavigation().stop();
                this.mob.getMoveControl().setWait();
                return;
            }
            if (blocked && now - this.pathAt > 20) {
                // nothing to break in front: look for another way
                this.path = null;
            }
        }
        if (now < this.sidestepUntil) {
            next = this.mob.position().add(this.sideX * 3.0, 0.0, this.sideZ * 3.0);
        }
        this.mob.getMoveControl().setWantedPosition(next.x, next.y, next.z, speed);
        if (t != null && this.mob.distanceTo(t) < 12.0) {
            this.mob.getLookControl().setLookAt(t, 30.0F, 30.0F);
        } else {
            this.mob.getLookControl().setLookAt(next.x, next.y + this.mob.getEyeHeight(), next.z);
        }
    }

    private boolean needPath(ServerLevel level, Vec3 dest, long now) {
        if (now - this.pathAt < 10) {
            return false;
        }
        if (this.path == null || this.path.isDone()) {
            return now - this.pathAt >= 20;
        }
        if (now - this.pathAt >= REPATH_TICKS * 3) {
            return true;
        }
        return now - this.pathAt >= REPATH_TICKS && (this.pathGoal == null || this.pathGoal.distToCenterSqr(dest) > 4.0);
    }

    private void findPath(ServerLevel level, Game.View game, Vec3 dest, long now) {
        this.pathAt = now;
        Scenario sc = game.scenario();
        this.evaluator.setup(sc, game.centre(), sc.bunkerRadius(), this.info.breakSpeed());
        BlockPos from = this.mob.blockPosition();
        BlockPos goal = BlockPos.containing(dest);
        double dist = Math.sqrt(from.distSqr(goal));
        float maxLength = (float) Mth.clamp(dist + 24.0, 32.0, 128.0);
        int r = (int) maxLength + 8;
        try {
            PathNavigationRegion region = new PathNavigationRegion(level, from.offset(-r, -r, -r), from.offset(r, r, r));
            this.path = this.pathFinder.findPath(region, this.mob, Set.of(goal), maxLength, 1, 1.0F);
        } catch (RuntimeException e) {
            Ondate.LOG.warn("Ondate: no path for {}: {}", this.mob.getType().toShortString(), e.toString());
            this.path = null;
        }
        this.pathGoal = goal;
        if (Ondate.DEBUG && this.path != null) {
            Ondate.LOG.info("[ai] {} path {} nodes to {} (reaches: {}, end {})", this.mob.getType().toShortString(), this.path.getNodeCount(),
                    goal.toShortString(), this.path.canReach(), this.path.getEndNode() == null ? "-" : this.path.getEndNode().asBlockPos().toShortString());
        }
    }

    /** The next point to walk to on the path, or the destination itself. */
    private Vec3 next(Vec3 dest) {
        if (this.path == null) {
            return dest;
        }
        float width = this.mob.getBbWidth();
        double close = width > 0.75F ? width / 2.0 : 0.75 - width / 2.0;
        while (!this.path.isDone()) {
            Vec3 p = this.path.getEntityPosAtNode(this.mob, this.path.getNextNodeIndex());
            if (Math.abs(this.mob.getX() - p.x) < close && Math.abs(this.mob.getZ() - p.z) < close && Math.abs(this.mob.getY() - p.y) < 1.0) {
                this.path.advance();
            } else {
                break;
            }
        }
        if (this.path.isDone()) {
            return dest;
        }
        return this.path.getEntityPosAtNode(this.mob, this.path.getNextNodeIndex());
    }

    /** The next node needs breaking (the path goes through a weak block there). */
    private boolean breachAhead() {
        if (this.path == null || this.path.isDone()) {
            return false;
        }
        Node n = this.path.getNextNode();
        if (n.type != PathType.BREACH && n.type != PathType.BIG_MOBS_CLOSE_TO_DANGER) {
            return false;
        }
        Vec3 p = this.path.getEntityPosAtNode(this.mob, this.path.getNextNodeIndex());
        double dx = p.x - this.mob.getX();
        double dz = p.z - this.mob.getZ();
        double near = this.mob.getBbWidth() * 0.5 + 1.25;
        return dx * dx + dz * dz <= near * near;
    }

    /**
     * The weak block that must go for its body to stand at the next point of its path (a door: the lower half first),
     * so a creature that comes a little from the side opens the door and not the wall beside it.
     */
    private @Nullable BlockPos atNode(ServerLevel level, Game.View game) {
        if (this.path == null || this.path.isDone()) {
            return null;
        }
        Vec3 p = this.path.getEntityPosAtNode(this.mob, this.path.getNextNodeIndex());
        return this.weakIn(level, game, this.mob.getBoundingBox().move(p.subtract(this.mob.position())));
    }

    /** The weak block in front of the creature on its way to {@code to}: the ones its body would hit going there. */
    private @Nullable BlockPos obstacle(ServerLevel level, Game.View game, Vec3 to) {
        Vec3 d = new Vec3(to.x - this.mob.getX(), 0.0, to.z - this.mob.getZ());
        if (d.lengthSqr() < 1.0E-4) {
            d = Vec3.directionFromRotation(0.0F, this.mob.getYRot());
        }
        d = d.normalize();
        double up = to.y - this.mob.getY() > 0.5 ? 1.0 : 0.0;
        // the flying ones also come from above, onto the roof
        double down = this.info.flying() && this.mob.getY() - to.y > 0.5 ? 0.6 : 0.0;
        return this.weakIn(level, game, this.mob.getBoundingBox().expandTowards(d.x * 0.9, up, d.z * 0.9).expandTowards(0.0, -down, 0.0));
    }

    /**
     * The first weak block in a box: the nearest to the creature, the lowest first. Only blocks the scenario calls
     * weak, inside the bunker.
     */
    private @Nullable BlockPos weakIn(ServerLevel level, Game.View game, AABB swept) {
        Scenario sc = game.scenario();
        if (!sc.breakBlocks() || this.info.breakSpeed() <= 0.0F) {
            return null;
        }
        AABB bb = this.mob.getBoundingBox();
        BlockPos centre = game.centre();
        double radius = sc.bunkerRadius();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        int x0 = Mth.floor(swept.minX);
        int x1 = Mth.floor(swept.maxX - 1.0E-4);
        int y0 = Mth.floor(swept.minY + 0.01);
        int y1 = Mth.floor(swept.maxY - 1.0E-4);
        int z0 = Mth.floor(swept.minZ);
        int z1 = Mth.floor(swept.maxZ - 1.0E-4);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double cx = x + 0.5 - (centre.getX() + 0.5);
                double cz = z + 0.5 - (centre.getZ() + 0.5);
                if (cx * cx + cz * cz > radius * radius) {
                    continue;
                }
                for (int y = y0; y <= y1; y++) {
                    p.set(x, y, z);
                    BlockState state = level.getBlockState(p);
                    if (state.isAir() || !sc.isWeak(state)) {
                        continue;
                    }
                    VoxelShape shape = state.getCollisionShape(level, p);
                    if (shape.isEmpty() || !shape.bounds().move(p).intersects(swept)) {
                        continue;
                    }
                    double score = Math.abs(x + 0.5 - this.mob.getX()) + Math.abs(z + 0.5 - this.mob.getZ()) + (y - bb.minY) * 0.3;
                    if (score < bestScore) {
                        bestScore = score;
                        best = p.immutable();
                    }
                }
            }
        }
        return best;
    }

    /** Working on the block in front; when it gives way the march goes on. */
    private void work(ServerLevel level, Game.View game) {
        BlockPos pos = this.breaking;
        if (pos == null) {
            return;
        }
        Scenario sc = game.scenario();
        BlockState state = level.getBlockState(pos);
        double far = this.mob.getBbWidth() * 0.5 + 2.5;
        if (state.isAir() || !sc.isWeak(state) || Vec3.atCenterOf(pos).distanceToSqr(this.mob.position().add(0, this.mob.getBbHeight() * 0.5, 0)) > far * far + 4.0
                || level.getGameTime() - this.breakingSince > 20L * 120) {
            this.breaking = null;
            return;
        }
        this.mob.getLookControl().setLookAt(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        if (Breaker.work(level, this.mob, pos, sc, this.info.breakSpeed())) {
            this.breaking = null;
            this.movedAt = level.getGameTime();
        }
    }

    /**
     * Flying creatures go straight to a prey they see. When it is indoors they come from the sky: over the roof, then down
     * onto it; every other turn they try the walls, in case the roof is too strong.
     */
    private void fly(ServerLevel level, Game.View game, Vec3 dest, @Nullable LivingEntity t, double speed, long now) {
        boolean sees = t != null && this.mob.getSensing().hasLineOfSight(t);
        if (this.keepSpot(level, game, sees, now) && this.spot != null) {
            this.flyToSpot(level, game, this.spot, speed, now);
            return;
        }
        double y = t != null ? t.getY() + t.getBbHeight() * 0.6 : dest.y + 3.0;
        boolean overRoof = (now + this.mob.getId() * 37L) / SIEGE_PERIOD % 2 == 0;
        if (overRoof && !this.giant && !sees && Math.abs(dest.x - this.mob.getX()) + Math.abs(dest.z - this.mob.getZ()) > 3.0) {
            y = Math.max(y, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(dest.x), Mth.floor(dest.z)) + 1.5);
        }
        this.mob.getMoveControl().setWantedPosition(dest.x, y, dest.z, speed);
        if (t != null) {
            this.mob.getLookControl().setLookAt(t, 30.0F, 30.0F);
        }
        boolean pressed = (this.mob.horizontalCollision || this.mob.verticalCollision) && now - this.movedAt > 6;
        if (!this.giant && (pressed || now - this.movedAt > 40) && !this.startHole(level, game, new Vec3(dest.x, y, dest.z), now) && !sees) {
            this.findSpot(level, game, dest, now);
        }
    }

    /**
     * The giants (and the boss) go straight: up the terrain with their long legs, through the weak blocks they
     * touch, and when a strong wall stops them they try sideways for a while.
     */
    private void stride(ServerLevel level, Game.View game, Vec3 dest, @Nullable LivingEntity t, double speed, long now) {
        Vec3 to = dest;
        if (now < this.sidestepUntil) {
            to = this.mob.position().add(this.sideX * 4.0, 0.0, this.sideZ * 4.0);
        }
        Scenario sc = game.scenario();
        // smash what it touches, a few blocks at a time
        if (sc.breakBlocks() && this.info.breakSpeed() > 0.0F && (now + this.mob.getId()) % 3 == 0) {
            this.smashAround(level, game, to);
        }
        if (now - this.movedAt > 40 && now >= this.sidestepUntil && this.mob.distanceToSqr(dest) > 9.0) {
            // a strong wall: try a side for two seconds
            Vec3 d = new Vec3(to.x - this.mob.getX(), 0.0, to.z - this.mob.getZ());
            if (d.lengthSqr() > 1.0E-4) {
                d = d.normalize();
                double s = level.getRandom().nextBoolean() ? 1.0 : -1.0;
                this.sideX = -d.z * s;
                this.sideZ = d.x * s;
                this.sidestepUntil = now + 40;
                this.movedAt = now;
            }
        }
        this.mob.getMoveControl().setWantedPosition(to.x, to.y, to.z, speed);
        if (t != null) {
            this.mob.getLookControl().setLookAt(t, 30.0F, 30.0F);
        } else {
            this.mob.getLookControl().setLookAt(to.x, to.y + this.mob.getEyeHeight(), to.z);
        }
    }

    /** The boss's body goes through the weak blocks it touches (no cracks: it smashes them). */
    private void smashAround(ServerLevel level, Game.View game, Vec3 to) {
        Scenario sc = game.scenario();
        AABB bb = this.mob.getBoundingBox();
        Vec3 d = new Vec3(to.x - this.mob.getX(), 0.0, to.z - this.mob.getZ());
        if (d.lengthSqr() > 1.0E-4) {
            d = d.normalize();
        }
        AABB around = bb.expandTowards(d.x * 1.0, 0.0, d.z * 1.0).inflate(0.15, 0.0, 0.15);
        double floor = bb.minY + 0.1;
        LivingEntity target = this.mob.getTarget();
        if (target != null && target.getY() < bb.minY - 1.0 && Math.abs(target.getX() - this.mob.getX()) < bb.getXsize() * 0.5 + 2.0
                && Math.abs(target.getZ() - this.mob.getZ()) < bb.getZsize() * 0.5 + 2.0) {
            // standing on the roof of the bunker with its prey under its feet: the roof gives way (if it is weak)
            floor = bb.minY - 0.9;
            around = around.expandTowards(0.0, -1.0, 0.0);
        }
        BlockPos centre = game.centre();
        double radius = sc.bunkerRadius();
        int budget = this.info.boss() ? 10 : 5;
        int x0 = Mth.floor(around.minX);
        int x1 = Mth.floor(around.maxX);
        int y0 = Mth.floor(floor);
        int y1 = Mth.floor(around.maxY);
        int z0 = Mth.floor(around.minZ);
        int z1 = Mth.floor(around.maxZ);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean crushed = false;
        for (int y = y0; y <= y1 && budget > 0; y++) {
            for (int x = x0; x <= x1 && budget > 0; x++) {
                for (int z = z0; z <= z1 && budget > 0; z++) {
                    double cx = x + 0.5 - (centre.getX() + 0.5);
                    double cz = z + 0.5 - (centre.getZ() + 0.5);
                    if (cx * cx + cz * cz > radius * radius) {
                        continue;
                    }
                    p.set(x, y, z);
                    BlockState state = level.getBlockState(p);
                    if (state.isAir() || !sc.isWeak(state)) {
                        continue;
                    }
                    VoxelShape shape = state.getCollisionShape(level, p);
                    if (shape.isEmpty() || !shape.bounds().move(p).intersects(around)) {
                        continue;
                    }
                    float seconds = sc.breakSeconds(state);
                    if (this.info.boss() || seconds <= 1.0F) {
                        Breaker.crush(level, this.mob, p.immutable(), sc.dropBlocks());
                        crushed = true;
                    } else {
                        // the giants of the waves still need a moment for the tough blocks
                        Breaker.work(level, this.mob, p.immutable(), sc, this.info.breakSpeed() * 3.0F);
                    }
                    budget--;
                }
            }
        }
        if (crushed) {
            this.movedAt = level.getGameTime();
            this.mob.swingForAttack(InteractionHand.MAIN_HAND);
        }
    }

    /** The ground shakes under the giants' steps. */
    private void steps(ServerLevel level) {
        double dx = this.mob.getX() - this.stepX;
        double dz = this.mob.getZ() - this.stepZ;
        this.stepX = this.mob.getX();
        this.stepZ = this.mob.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > 3.0 || !this.mob.onGround()) {
            return;
        }
        this.stride += d;
        double length = Math.max(1.4, this.mob.getBbWidth() * 0.9);
        if (this.stride >= length) {
            this.stride = 0.0;
            this.foot = !this.foot;
            Quakes.step(level, this.mob, this.info.boss());
        }
    }

    /** Brought back closer when it wandered off, fell under the world, or is stuck far from the bunker. */
    private void lost(ServerLevel level, Game.View game, double dist, long now) {
        BlockPos c = game.centre();
        double toCentre = Math.sqrt(this.mob.distanceToSqr(c.getX() + 0.5, c.getY(), c.getZ() + 0.5));
        double ring = game.scenario().distance();
        boolean far = toCentre > Math.max(ring * 2.2, ring + 48.0);
        boolean under = this.mob.getY() < level.getMinY() + 2;
        boolean stuck = now - this.progressAt > 20L * 25 && toCentre > game.scenario().bunkerRadius() + 6.0 && this.breaking == null;
        if (far || under || stuck) {
            if (Game.bringCloser(level, this.mob, game, Math.max(game.scenario().bunkerRadius() + 4.0, Math.min(toCentre - 10.0, ring)))) {
                this.path = null;
                this.bestDist = Double.MAX_VALUE;
                this.progressAt = now;
                this.movedAt = now;
            }
        }
    }

    /** Forget the path (it was moved by somebody). */
    public void reset() {
        this.path = null;
        this.hole = null;
        this.spot = null;
        this.gap = null;
        this.diving = false;
        this.breaking = null;
        this.engaged = false;
        this.bestDist = Double.MAX_VALUE;
        this.progressAt = this.mob.level().getGameTime();
    }
}
