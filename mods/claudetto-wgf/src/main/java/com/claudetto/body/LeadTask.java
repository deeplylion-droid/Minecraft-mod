package com.claudetto.body;

import com.claudetto.Claudetto;
import com.claudetto.bot.Bots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * "portaci": takes the others to a place. He walks ahead in legs of about 36 blocks and waits when they stay behind;
 * when the place is under the ground he first walks to a spot on the surface and from there digs a safe staircase down
 * to it, like a careful player: one block down for every block forward, three blocks high (so one can come back up
 * jumping), a block under the feet where there is a hole, a torch every few steps if he has some, then a short tunnel
 * into the place. Never straight down; he stops at lava and does not break things that look built by someone.
 */
public final class LeadTask implements Task {
    /** Blocks walked before looking for the way again. */
    private static final int LEG = 36;
    /** He waits when the nearest of them is farther than this, and goes on when they are this close. */
    private static final double WAIT_FAR = 16, WAIT_NEAR = 9;
    /** After waiting this long he goes on alone. */
    private static final int WAIT_MAX = 20 * 90;
    /** Deepest staircase he digs (blocks below the surface). */
    private static final int MAX_DEPTH = 110;
    /** The stairs end this many blocks before the place, then a tunnel goes in (a dungeon's wall is 3-4 blocks away). */
    private static final int MARGIN = 5;
    private static final int TORCH_EVERY = 7;
    /** Arrived when this close to the place (or close and able to see it). */
    private static final double ARRIVE = 3.5, ARRIVE_SEEING = 6.0;

    private final BlockPos target;
    private final String what;
    private final boolean mayDig, waitForThem;
    private final Set<UUID> guests = new HashSet<>();
    private boolean planned, needsPlan, digging, dig;
    @Nullable private Step lastStep;
    private BlockPos goal;
    private Direction axis = Direction.NORTH;
    private @Nullable BlockPos leg;
    private int legFails, walkTicks, walkLimit, digTicks;
    private boolean waiting;
    private int waitTicks;
    private boolean toldWaiting;
    // digging
    private @Nullable Step step;
    private @Nullable BlockPos cracking;
    private float progress;
    private int onCell, moveTicks, floorTicks, plugTicks, stepsDone;
    private @Nullable String problem;
    private @Nullable String outcome;

    private enum Move { DOWN, FLAT, UP }

    /** One step of the stairs: from where he stands to the next cell, and the blocks to clear for it, top first. */
    private record Step(BlockPos from, BlockPos to, Direction dir, List<BlockPos> cells, Move move) {}

    public LeadTask(BlockPos target, String what, boolean mayDig, boolean waitForThem) {
        this.target = target.immutable();
        this.what = what;
        this.mayDig = mayDig;
        this.waitForThem = waitForThem;
        this.goal = this.target;
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (!planned) {
            planned = true;
            Status s = plan(level, p);
            if (s != Status.RUNNING) return s;
        }
        return digging ? dig(b, p, level) : walk(b, p, level);
    }

    // ---- the plan

    private Status plan(ServerLevel level, ServerPlayer p) {
        if (guests.isEmpty()) {
            for (ServerPlayer o : level.players()) {
                if (o != p && !Bots.isBot(o) && !o.isSpectator() && o.distanceTo(p) < 48) guests.add(o.getUUID());
            }
        }
        double flat = flat(p.blockPosition(), target);
        walkLimit = 20 * (90 + (int) (flat / 2.5));
        if (!loaded(level, target.getX(), target.getZ())) {
            // Far away: walk towards it first, then look again when it is near (its ground is loaded then)
            goal = target;
            needsPlan = true;
            return Status.RUNNING;
        }
        needsPlan = false;
        int surface = surfaceY(level, target.getX(), target.getZ());
        int depth = surface - target.getY();
        if (!mayDig || depth <= 4) {
            goal = depth <= 4 ? new BlockPos(target.getX(), Math.max(target.getY(), surface), target.getZ()) : target;
            dig = false;
            return Status.RUNNING;
        }
        // Under a mountain the stairs can start lower down, in the valley: only the deepest start counts
        BlockPos here = p.blockPosition();
        int fromHere = here.getY() - target.getY();
        if (Math.min(depth, fromHere) > MAX_DEPTH) {
            return fail("È troppo in fondo (" + Math.min(depth, fromHere) + " blocchi più giù): una scala così lunga non la scavo.");
        }
        if (!hasPickaxe(p)) return fail("Per scavare fino " + to(what) + " mi serve un piccone (anche di legno va bene).");
        dig = true;
        // Already down there (in a cave, a mine): he digs from where he is
        if (here.getY() < surfaceY(level, here.getX(), here.getZ()) - 4 && flat < MAX_DEPTH) {
            axis = towards(here, target);
            digging = true;
            return Status.RUNNING;
        }
        // From the surface: the top of the stairs, on the side with the least trouble
        Direction bestDir = null;
        BlockPos bestStart = null;
        int bestCost = Integer.MAX_VALUE;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int k = 4; k <= MAX_DEPTH + MARGIN + 6; k++) {
                int x = target.getX() - d.getStepX() * k, z = target.getZ() - d.getStepZ() * k;
                if (!loaded(level, x, z)) break;
                int ys = surfaceY(level, x, z);
                int n = ys - target.getY();
                int margin = k - n;
                if (n < 1 || margin < MARGIN - 1 || margin > MARGIN + 2) continue;
                BlockPos start = new BlockPos(x, ys, z);
                if (!level.getFluidState(start.below()).isEmpty() || !level.getFluidState(start).isEmpty()) continue;
                int cost = stairsCost(level, start, d, n, margin);
                if (cost < 0) continue;
                cost += Math.abs(margin - MARGIN) * 2 + (int) (flat(here, start) / 8);
                if (cost < bestCost) {
                    bestCost = cost;
                    bestDir = d;
                    bestStart = start;
                }
            }
        }
        if (bestDir == null) {
            if (problem == null && depth > MAX_DEPTH) {
                return fail("È troppo in fondo (" + depth + " blocchi sotto terra) e qui intorno non c'è un posto più basso da cui partire: una scala così lunga non la scavo.");
            }
            return fail(problem != null ? problem : "Non trovo un posto sicuro da cui scavare fino " + to(what) + ".");
        }
        axis = bestDir;
        goal = bestStart;
        if (Claudetto.DEBUG) Claudetto.LOG.info("[lead] stairs to {} from {} going {} (cost {})", target, bestStart, bestDir, bestCost);
        return Status.RUNNING;
    }

    /** How much trouble a straight staircase from {@code start} would meet; -1 if it should not be dug at all. */
    private int stairsCost(ServerLevel level, BlockPos start, Direction d, int steps, int margin) {
        int cost = 0;
        BlockPos f = start;
        for (int i = 0; i < steps; i++) {
            Step s = make(f, d, Move.DOWN);
            for (BlockPos c : s.cells()) {
                int cc = cellCost(level, c);
                if (cc < 0) return -1;
                cost += cc;
            }
            BlockPos floor = s.to().below();
            if (loaded(level, floor.getX(), floor.getZ()) && !sturdy(level, floor)) cost += 3;
            f = s.to();
        }
        for (int j = 0; j < margin - 2; j++) {
            Step s = make(f, d, Move.FLAT);
            for (BlockPos c : s.cells()) {
                int cc = cellCost(level, c);
                if (cc < 0) return -1;
                cost += cc;
            }
            f = s.to();
        }
        return cost;
    }

    private int cellCost(ServerLevel level, BlockPos c) {
        if (!loaded(level, c.getX(), c.getZ())) return 0;
        if (lavaAround(level, c)) {
            problem = "Da tutte le parti c'è della lava vicino alla strada: meglio non scavare fino " + to(what) + ".";
            return -1;
        }
        BlockState s = level.getBlockState(c);
        if (!clear(level, c, s) && !diggable(level, c, s)) {
            problem = "Sulla strada per " + what + " c'è " + s.getBlock().getName().getString() + " e non lo rompo: forse l'ha messo qualcuno.";
            return -1;
        }
        FluidState fluid = s.getFluidState();
        int cost = fluid.is(FluidTags.WATER) && fluid.isSource() ? 60 : !fluid.isEmpty() ? 10 : s.isAir() ? 1 : 0;
        for (Direction d : Direction.values()) {
            if (level.getFluidState(c.relative(d)).is(FluidTags.WATER)) cost += 8;
        }
        return cost;
    }

    // ---- walking ahead

    private Status walk(Body b, ServerPlayer p, ServerLevel level) {
        if (needsPlan && flat(p.blockPosition(), target) < 48 && loaded(level, target.getX(), target.getZ())) {
            planned = false;
            leg = null;
            return Status.RUNNING;
        }
        if (waitForThem && shouldWait(b, p, level)) return Status.RUNNING;
        if (++walkTicks > walkLimit) return fail("Ci sto mettendo troppo ad arrivare " + to(what) + ": mi fermo qui.");
        double flat = flat(p.blockPosition(), goal);
        if (!needsPlan && flat <= (dig ? 1.5 : 2.5) && Math.abs(p.getY() - goal.getY()) <= 3) {
            if (!dig) return done("Siamo arrivati " + to(what) + ".");
            digging = true;
            b.walker.clear();
            b.report("Comincio a scavare la scala verso " + what + " (" + (p.blockPosition().getY() - target.getY())
                    + " blocchi più giù): seguitemi piano, un gradino alla volta.");
            return Status.RUNNING;
        }
        if (leg == null) leg = nextLeg(level, p);
        boolean last = leg.equals(goal);
        Status s = b.walker.walk(b, p, leg, last ? 1 : 3);
        if (s == Status.DONE) {
            leg = null;
            legFails = 0;
        } else if (s == Status.FAILED) {
            leg = null;
            b.walker.clear();
            if (++legFails > 6) return fail("Non trovo la strada per arrivare a piedi " + to(what) + ".");
        }
        return Status.RUNNING;
    }

    /** The next leg of the walk: straight towards the goal or, after a failure, a bit to the side. */
    private BlockPos nextLeg(ServerLevel level, ServerPlayer p) {
        double dx = goal.getX() + 0.5 - p.getX(), dz = goal.getZ() + 0.5 - p.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d <= LEG + 8 && legFails == 0) return goal;
        double[] turns = {0, 30, -30, 60, -60, 90, -90};
        double a = Math.toRadians(turns[Math.min(legFails, turns.length - 1)]);
        double ux = dx / Math.max(d, 1e-6), uz = dz / Math.max(d, 1e-6);
        double rx = ux * Math.cos(a) - uz * Math.sin(a), rz = ux * Math.sin(a) + uz * Math.cos(a);
        double len = Math.min(LEG, d);
        int x = (int) Math.floor(p.getX() + rx * len), z = (int) Math.floor(p.getZ() + rz * len);
        int y = loaded(level, x, z) ? surfaceY(level, x, z) : p.blockPosition().getY();
        return new BlockPos(x, y, z);
    }

    /** True while he waits for the others (the nearest of them stayed behind). */
    private boolean shouldWait(Body b, ServerPlayer p, ServerLevel level) {
        if (guests.isEmpty()) return false;
        ServerPlayer nearest = null;
        double best = Double.MAX_VALUE;
        for (UUID id : guests) {
            ServerPlayer o = level.getServer().getPlayerList().getPlayer(id);
            if (o == null || o.level() != level || o.isSpectator()) continue;
            double d = o.distanceTo(p);
            if (d < best) {
                best = d;
                nearest = o;
            }
        }
        if (nearest == null || best > 128) {
            waiting = false;
            return false;
        }
        if (!waiting && best > WAIT_FAR) {
            waiting = true;
            waitTicks = 0;
            toldWaiting = false;
        }
        if (waiting && best <= WAIT_NEAR) waiting = false;
        if (!waiting) return false;
        b.lookAt(p, nearest, 12f);
        if (++waitTicks == 20 * 12 && !toldWaiting) {
            toldWaiting = true;
            b.report("Vi sto aspettando per andare " + to(what) + ": " + nearest.getPlainTextName() + " è a " + Math.round(best) + " blocchi dietro di me.");
        }
        if (waitTicks > WAIT_MAX) {
            b.report("Non mi raggiunge nessuno: vado avanti da solo verso " + what + ".");
            guests.clear();
            waiting = false;
            return false;
        }
        return true;
    }

    // ---- digging

    private Status dig(Body b, ServerPlayer p, ServerLevel level) {
        if (++digTicks > 20 * 60 * 12) return fail("Ci sto mettendo troppo a scavare fino " + to(what) + ": mi fermo qui.");
        BlockPos f = p.blockPosition();
        if (arrived(level, p)) {
            // A last torch at the bottom of the stairs, so the way back up is easy to find
            if (lastStep != null && stepsDone % TORCH_EVERY >= 3 && p.blockPosition().equals(lastStep.to())) torch(p, level, lastStep);
            return done("Siamo arrivati " + to(what) + "!");
        }
        Step s = step;
        if (s != null && !onTheWay(f, s)) s = step = null;   // he moved (a fight, a fall)
        if (s == null) {
            if (!p.onGround() && !p.isInWater()) return Status.RUNNING;
            s = step = next(level, f);
            moveTicks = 0;
            floorTicks = 0;
            plugTicks = 0;
            if (s == null) return fail(problem != null ? problem : "Non so più da che parte scavare: mi fermo qui.");
        }
        // 0. water around the step (or in it): a block in it first, like a player, so the stairs do not flood
        if (plugTicks < 80) {
            BlockPos wet = water(level, s);
            if (wet != null) {
                plugTicks++;
                if (placeBlock(b, p, level, wet)) return Status.RUNNING;
            }
        }
        // 1. the blocks in the way, one at a time (gravel that falls in is dug again)
        for (BlockPos c : s.cells()) {
            BlockState state = level.getBlockState(c);
            if (clear(level, c, state)) continue;
            if (state.getFluidState().is(FluidTags.LAVA) || lavaAround(level, c)) {
                step = null;
                return fail("Lava! Mi fermo qui: non voglio farvi cadere dentro.");
            }
            if (level.getBlockEntity(c) != null && c.distSqr(target) <= 49) return done("Siamo arrivati " + to(what) + "!");
            if (state.getFluidState().is(FluidTags.WATER)) return fail("Qui c'è troppa acqua: allagherebbe la scala, mi fermo.");
            if (!diggable(level, c, state)) {
                return fail("Sulla strada c'è " + state.getBlock().getName().getString() + " e non lo rompo: mi fermo qui.");
            }
            return mine(b, p, level, c, state);
        }
        clearCracks(level, p);
        // 2. something to stand on
        BlockPos floor = s.to().below();
        if (!sturdy(level, floor)) {
            if (level.getFluidState(floor).is(FluidTags.LAVA)) return fail("Sotto c'è la lava: mi fermo qui.");
            if (++floorTicks < 40 && placeBlock(b, p, level, floor)) return Status.RUNNING;
            if (drop(level, floor) > 2) return fail("Qui sotto c'è una grotta profonda: mi fermo, meglio non cadere.");
        }
        // 3. the step
        if (f.equals(s.to())) {
            stepsDone++;
            if (stepsDone % TORCH_EVERY == 0) torch(p, level, s);
            lastStep = s;
            step = null;
            return Status.RUNNING;
        }
        Vec3 aim = new Vec3(s.to().getX() + 0.5, s.to().getY() + p.getEyeHeight(), s.to().getZ() + 0.5);
        b.look(p, aim, 25f);
        float off = Body.angleTo(p, aim);
        b.forward = off < 25 ? 0.5f : 0.15f;
        if (s.move() == Move.UP && p.onGround() && off < 25) b.jump = true;
        if (++moveTicks > 20 * 6) step = null;   // something in the way: look again
        return Status.RUNNING;
    }

    /**
     * True while he is still doing this step: on it, or on the way from one end to the other. Going down he stands for a
     * moment in the cell ahead at the upper level (his feet still on the edge of the block behind) before he drops; going
     * up he is above the cell he jumped from. In the first tests these moments started a new step from there: the steps
     * were never counted, so no torch was put up, and every column of the stairs had a block too many dug out.
     */
    private static boolean onTheWay(BlockPos f, Step s) {
        if (f.equals(s.from()) || f.equals(s.to())) return true;
        return switch (s.move()) {
            case DOWN -> f.equals(s.to().above());
            case UP -> f.equals(s.from().above());
            default -> false;
        };
    }

    /** The next step from where he stands: down while there is room ahead, then level, sideways when too steep. */
    private @Nullable Step next(ServerLevel level, BlockPos f) {
        Direction side = axis.getClockWise();
        int ax = target.getX() - f.getX(), az = target.getZ() - f.getZ();
        int along = ax * axis.getStepX() + az * axis.getStepZ();
        int lat = ax * side.getStepX() + az * side.getStepZ();
        int depth = f.getY() - target.getY();
        Direction fwd = along >= 0 ? axis : axis.getOpposite();
        Direction toLat = lat >= 0 ? side : side.getOpposite();
        List<Step> options = new ArrayList<>();
        if (depth > 0) {
            if (Math.abs(along) - depth >= 3) options.add(make(f, fwd, Move.DOWN));
            options.add(make(f, toLat, Move.DOWN));
            options.add(make(f, toLat.getOpposite(), Move.DOWN));
            if (Math.abs(along) > 3) options.add(make(f, fwd, Move.FLAT));
        } else if (depth < 0) {
            if (Math.abs(along) >= 2) options.add(make(f, fwd, Move.UP));
            if (lat != 0) options.add(make(f, toLat, Move.UP));
            if (along != 0) options.add(make(f, fwd, Move.FLAT));
        } else {
            if (lat != 0 && Math.abs(along) <= 3) options.add(make(f, toLat, Move.FLAT));
            if (along != 0) options.add(make(f, fwd, Move.FLAT));
            if (lat != 0) options.add(make(f, toLat, Move.FLAT));
        }
        for (Step s : options) {
            String why = check(level, s);
            if (why == null) return s;
            problem = why;
        }
        return null;
    }

    private static Step make(BlockPos f, Direction dir, Move m) {
        BlockPos ahead = f.relative(dir);
        return switch (m) {
            case DOWN -> new Step(f, ahead.below(), dir, List.of(ahead.above(), ahead, ahead.below()), m);
            case FLAT -> new Step(f, ahead, dir, List.of(ahead.above(), ahead), m);
            case UP -> new Step(f, ahead.above(), dir, List.of(f.above(2), ahead.above(2), ahead.above()), m);
        };
    }

    /** Why a step should not be dug (lava near it, something built), or null if it is fine. */
    private @Nullable String check(ServerLevel level, Step s) {
        for (BlockPos c : s.cells()) {
            if (lavaAround(level, c)) return "Più avanti c'è della lava: mi fermo qui, non voglio farvi cadere dentro.";
            BlockState state = level.getBlockState(c);
            if (clear(level, c, state)) continue;
            if (state.getFluidState().is(FluidTags.WATER) && wetAround(level, c) > 6) {
                return "Più avanti c'è un lago sotto terra: mi fermo qui, si allagherebbe tutto.";
            }
            if (level.getBlockEntity(c) != null && c.distSqr(target) <= 49) continue;   // the chest of the dungeon: arrived
            if (!diggable(level, c, state)) return "Sulla strada c'è " + state.getBlock().getName().getString() + " e non lo rompo: mi fermo qui.";
        }
        if (level.getFluidState(s.to().below()).is(FluidTags.LAVA)) return "Sotto c'è la lava: mi fermo qui.";
        return null;
    }

    private Status mine(Body b, ServerPlayer p, ServerLevel level, BlockPos c, BlockState state) {
        if (!c.equals(cracking)) {
            clearCracks(level, p);
            cracking = c;
            progress = 0;
            onCell = 0;
        }
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE) && !hasPickaxe(p)) {
            return fail("Mi si è rotto il piccone: per scavare ancora me ne serve un altro.");
        }
        Body.holdBest(p, st -> st.isEmpty() ? 0 : (st.isCorrectToolForDrops(state) ? 100 : 0) + st.getDestroySpeed(state) - 1);
        Vec3 at = Vec3.atCenterOf(c);
        b.look(p, at, 30f);
        if (Body.angleTo(p, at) > 30) return Status.RUNNING;
        float speed = state.getDestroyProgress(p, level, c);
        if (speed <= 0) return fail("Non riesco a rompere " + state.getBlock().getName().getString() + ": mi fermo qui.");
        progress += speed;
        if (++onCell % 4 == 0) Body.swing(p);
        if (onCell > 20 * 40) return fail("Questo blocco non si rompe: mi fermo qui.");
        level.destroyBlockProgress(p.getId(), c, Math.min(9, (int) (progress * 10f)));
        if (progress >= 1f) {
            level.destroyBlockProgress(p.getId(), c, -1);
            p.gameMode.destroyBlock(c);
            cracking = null;
            progress = 0;
        }
        return Status.RUNNING;
    }

    /** The first water next to the blocks of a step (or in them) that a block can fill, or null. */
    private static @Nullable BlockPos water(ServerLevel level, Step s) {
        for (BlockPos c : s.cells()) {
            for (Direction d : Direction.values()) {
                BlockPos n = c.relative(d);
                // Not the stairs behind him (water running down them is only water running down them: he must not wall them up)
                int ahead = (n.getX() - s.from().getX()) * s.dir().getStepX() + (n.getZ() - s.from().getZ()) * s.dir().getStepZ();
                if (ahead < 1 || s.cells().contains(n)) continue;
                if (level.getFluidState(n).is(FluidTags.WATER) && level.getBlockState(n).canBeReplaced()) return n;
            }
        }
        for (BlockPos c : s.cells()) {
            if (level.getFluidState(c).is(FluidTags.WATER) && level.getBlockState(c).canBeReplaced()) return c;
        }
        return null;
    }

    /** Puts a block at {@code pos} (a missing floor, some water); false if he cannot (nothing to lean it on, no blocks). */
    private boolean placeBlock(Body b, ServerPlayer p, ServerLevel level, BlockPos floor) {
        if (!level.getBlockState(floor).canBeReplaced()) return false;
        BlockHitResult hit = support(level, floor);
        if (hit == null || !Body.hold(p, LeadTask::filler)) return false;
        b.look(p, hit.getLocation(), 40f);
        if (Body.angleTo(p, hit.getLocation()) > 40) return true;
        InteractionResult r = p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        if (r.consumesAction()) Body.swing(p);
        return true;
    }

    /** A wall torch at head height every few steps (if he has torches): the others see the way down. */
    private static void torch(ServerPlayer p, ServerLevel level, Step s) {
        if (Body.count(p, st -> st.is(Items.TORCH)) == 0) return;
        BlockPos head = s.to().above();
        if (!level.getBlockState(head).isAir()) return;
        for (Direction side : new Direction[]{s.dir().getClockWise(), s.dir().getCounterClockWise()}) {
            BlockPos wall = head.relative(side);
            if (!level.getBlockState(wall).isFaceSturdy(level, wall, side.getOpposite())) continue;
            if (!Body.hold(p, st -> st.is(Items.TORCH))) return;
            // A torch goes on the wall he looks at: looking ahead it would end up on the next block to dig
            p.setYRot(side.toYRot());
            p.setYHeadRot(side.toYRot());
            p.setXRot(10f);
            Vec3 face = Vec3.atCenterOf(wall).add(Vec3.atLowerCornerOf(side.getOpposite().getUnitVec3i()).scale(0.5));
            InteractionResult r = p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(face, side.getOpposite(), wall, false));
            if (r.consumesAction()) Body.swing(p);
            return;
        }
    }

    private boolean arrived(ServerLevel level, ServerPlayer p) {
        Vec3 c = Vec3.atCenterOf(target);
        double d = p.position().add(0, 0.5, 0).distanceTo(c);
        if (d <= ARRIVE) return true;
        if (d > ARRIVE_SEEING) return false;
        net.minecraft.world.phys.HitResult hit = level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), c,
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS
                || hit instanceof BlockHitResult bh && bh.getBlockPos().equals(target);
    }

    // ---- blocks

    /** Nothing to dig: air, plants, torches, flowing water (a water source and lava are not). */
    private static boolean clear(ServerLevel level, BlockPos pos, BlockState s) {
        if (!s.getCollisionShape(level, pos).isEmpty()) return false;
        FluidState fluid = s.getFluidState();
        return fluid.isEmpty() || (fluid.is(FluidTags.WATER) && !fluid.isSource());
    }

    /** What he digs through: the ground as the world made it. Near the place also its walls (a dungeon's cobblestone). */
    private boolean diggable(ServerLevel level, BlockPos pos, BlockState s) {
        float hardness = s.getDestroySpeed(level, pos);
        if (hardness < 0 || hardness >= 20) return false;   // bedrock, obsidian, reinforced deepslate
        if (!s.getFluidState().isEmpty() && s.getCollisionShape(level, pos).isEmpty()) return false;
        if (natural(s)) return true;
        return pos.distSqr(target) <= 64 && level.getBlockEntity(pos) == null;
    }

    private static final Set<Block> NATURAL = Set.of(Blocks.GRAVEL, Blocks.CLAY, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.CALCITE,
            Blocks.DRIPSTONE_BLOCK, Blocks.POINTED_DRIPSTONE, Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.SMOOTH_BASALT,
            Blocks.MAGMA_BLOCK, Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW,
            Blocks.GLOW_LICHEN, Blocks.COBWEB, Blocks.SMALL_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.LARGE_AMETHYST_BUD,
            Blocks.AMETHYST_CLUSTER);

    private static boolean natural(BlockState s) {
        // In 26.3 #dirt is only dirt, coarse and rooted dirt: grass, podzol, mycelium, mud and moss are in #substrate_overworld
        if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(BlockTags.SUBSTRATE_OVERWORLD)
                || s.is(BlockTags.LUSH_GROUND_REPLACEABLE) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND)
                || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.ICE) || s.is(BlockTags.SNOW) || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)
                || s.is(BlockTags.CAVE_VINES) || NATURAL.contains(s.getBlock())) {
            return true;
        }
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.endsWith("_ore") || path.startsWith("infested_") || path.equals("ancient_debris") || path.endsWith("_roots");
    }

    private static boolean sturdy(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return !s.getCollisionShape(level, pos).isEmpty() && s.isFaceSturdy(level, pos, Direction.UP);
    }

    /** Water blocks in the 3x3x3 around a block (a few can be plugged; a lake cannot). */
    private static int wetAround(ServerLevel level, BlockPos c) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) {
            if (level.getFluidState(q).is(FluidTags.WATER)) n++;
        }
        return n;
    }

    private static boolean lavaAround(ServerLevel level, BlockPos c) {
        if (level.getFluidState(c).is(FluidTags.LAVA)) return true;
        for (Direction d : Direction.values()) {
            if (level.getFluidState(c.relative(d)).is(FluidTags.LAVA)) return true;
        }
        return false;
    }

    /** How many empty blocks there are under {@code pos} (counting it) before something to land on, at most 6. */
    private static int drop(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos m = pos.mutable();
        for (int i = 0; i < 6; i++) {
            if (sturdy(level, m)) return i;
            m.move(0, -1, 0);
        }
        return 6;
    }

    /** Plain blocks good for a floor: stone, dirt and the like (not sand or gravel, which fall). */
    private static boolean filler(ItemStack st) {
        if (!(st.getItem() instanceof BlockItem bi)) return false;
        Block b = bi.getBlock();
        BlockState s = b.defaultBlockState();
        if (b == Blocks.COBBLESTONE || b == Blocks.COBBLED_DEEPSLATE || b == Blocks.DIRT || b == Blocks.COARSE_DIRT || b == Blocks.NETHERRACK
                || b == Blocks.MOSSY_COBBLESTONE || b == Blocks.BLACKSTONE || b == Blocks.SANDSTONE || b == Blocks.END_STONE) {
            return true;
        }
        return s.is(BlockTags.BASE_STONE_OVERWORLD) && b != Blocks.GRAVEL;
    }

    /** A face of a solid block next to {@code pos} to put a block against. */
    private static @Nullable BlockHitResult support(ServerLevel level, BlockPos pos) {
        for (Direction d : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            BlockPos n = pos.relative(d);
            BlockState s = level.getBlockState(n);
            if (s.canBeReplaced() || !s.isFaceSturdy(level, n, d.getOpposite())) continue;
            Vec3 hit = Vec3.atCenterOf(n).add(Vec3.atLowerCornerOf(d.getOpposite().getUnitVec3i()).scale(0.5));
            return new BlockHitResult(hit, d.getOpposite(), n, false);
        }
        return null;
    }

    static boolean hasPickaxe(ServerPlayer p) {
        return Body.count(p, st -> st.is(net.minecraft.tags.ItemTags.PICKAXES)) > 0;
    }

    private void clearCracks(ServerLevel level, ServerPlayer p) {
        if (cracking != null) level.destroyBlockProgress(p.getId(), cracking, -1);
        cracking = null;
        progress = 0;
    }

    // ---- small things

    /** "a" with the article: "il dungeon" -> "al dungeon", "le camere" -> "alle camere", "un villaggio" -> "a un villaggio". */
    public static String to(String what) {
        String[][] forms = {{"il ", "al "}, {"lo ", "allo "}, {"la ", "alla "}, {"l'", "all'"}, {"i ", "ai "}, {"gli ", "agli "},
                {"le ", "alle "}, {"delle ", "alle "}, {"dei ", "ai "}, {"degli ", "agli "}};
        for (String[] f : forms) if (what.startsWith(f[0])) return f[1] + what.substring(f[0].length());
        return "a " + what;
    }

    private static boolean loaded(ServerLevel level, int x, int z) {
        return level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null;
    }

    private static int surfaceY(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static double flat(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static Direction towards(BlockPos from, BlockPos to) {
        int dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        if (Math.abs(dx) >= Math.abs(dz)) return dx >= 0 ? Direction.EAST : Direction.WEST;
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private Status fail(String why) {
        outcome = why;
        return Status.FAILED;
    }

    private Status done(String text) {
        outcome = text;
        return Status.DONE;
    }

    @Override
    public void stop(Body body) {
        // the cracks go away by themselves
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        if (digging) return "sto scavando una scala verso " + what + " (scalini fatti: " + stepsDone + ")";
        return "sto portando gli altri " + to(what) + (waiting ? " (li aspetto)" : "");
    }
}
