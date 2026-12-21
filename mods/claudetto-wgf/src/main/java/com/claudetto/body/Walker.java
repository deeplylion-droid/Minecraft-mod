package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Walks the bot along a path with real "keys": turn, forward, jump, swim, open doors, sprint on long ways. */
final class Walker {
    private static final int MAX_REPATHS = 4;

    private final Pather pather = new Pather();
    private @Nullable Path path;
    private int index;
    private @Nullable BlockPos goal;
    private int accuracy;
    private int repaths;
    private int checkTicks;
    private Vec3 checkPos = Vec3.ZERO;
    private int jumpCooldown;
    private int lastSearch;
    /** Ticks of sidestep left after he got stuck (a mob standing in the way, a corner): the path finder ignores mobs. */
    private int unstick;
    private float unstickSide = 1f;

    void clear() {
        path = null;
        goal = null;
        repaths = 0;
    }

    /** Distance from the feet to the middle of a block, ignoring height. */
    static double flatDistance(ServerPlayer p, BlockPos pos) {
        double dx = pos.getX() + 0.5 - p.getX(), dz = pos.getZ() + 0.5 - p.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * One tick of walking towards {@code target}: DONE when he is within {@code near} blocks of it,
     * FAILED when there is no way there.
     */
    Task.Status walk(Body b, ServerPlayer p, BlockPos target, int near) {
        if (p.blockPosition().closerThan(target, near + 0.5) || p.getEyePosition().distanceTo(Vec3.atCenterOf(target)) <= near + 0.3) {
            path = null;
            return Task.Status.DONE;
        }
        // A moving goal (a player he follows) only asks for a new path when it moved a couple of blocks
        boolean newGoal = goal == null || goal.distSqr(target) > 6.25;
        if (newGoal || path == null) {
            if (newGoal) repaths = 0;
            goal = target;
            accuracy = Math.max(0, near);
            // A search failed a moment ago: wait for the next one instead of failing again at once (a task that counts
            // failures would give up in a few ticks after a single miss)
            if (path == null && lastSearch > 0 && p.tickCount - lastSearch < 10) return Task.Status.RUNNING;
            if (!repath(p)) return fail(p, target, "no path");
        }
        Path pth = path;
        if (pth == null) return fail(p, target, "no path");
        if (index >= pth.getNodeCount()) {
            // End of the path: close enough or try once more from here
            if (!repath(p)) return fail(p, target, "end of the path, no new one");
            pth = path;
            if (pth == null || index >= pth.getNodeCount()) return fail(p, target, "end of the path");
        }
        Node node = pth.getNode(index);
        BlockPos nodePos = new BlockPos(node.x, node.y, node.z);
        double flat = flatDistance(p, nodePos);
        double dy = node.y - p.getY();
        if (flat < 0.45 && Math.abs(dy) < 1.1) {
            index++;
            if (index >= pth.getNodeCount()) return Task.Status.RUNNING;
            node = pth.getNode(index);
            nodePos = new BlockPos(node.x, node.y, node.z);
            flat = flatDistance(p, nodePos);
            dy = node.y - p.getY();
        }
        openDoors((ServerLevel) p.level(), p, nodePos);

        Vec3 aim = new Vec3(node.x + 0.5, Math.max(node.y, p.getY()) + p.getEyeHeight() * 0.85, node.z + 0.5);
        b.look(p, aim, 35f);
        float off = Body.angleTo(p, aim);
        b.forward = off > 70 ? 0.15f : off > 35 ? 0.6f : 1f;
        if (unstick > 0) {
            // A step to the side (and a hop) to get round what holds him
            unstick--;
            b.strafe = unstickSide;
            b.forward = 0.3f;
            if (p.onGround() && unstick % 6 == 0) b.jump = true;
        }
        b.sprint = pth.getNodeCount() - index > 6 && p.onGround() && !p.isInWater() && off < 20;
        if (jumpCooldown > 0) jumpCooldown--;
        boolean needJump = dy > 0.55 && flat < 1.6;
        if (p.isInWater()) {
            b.jump = dy > -0.5 || p.getAirSupply() < p.getMaxAirSupply();
        } else if ((needJump || (p.horizontalCollision && b.forward > 0.5f)) && p.onGround() && jumpCooldown == 0) {
            b.jump = true;
            jumpCooldown = 6;
        }

        if (++checkTicks >= 30) {
            checkTicks = 0;
            if (p.position().distanceTo(checkPos) < 0.35) {
                unstick = 12;
                unstickSide = -unstickSide;
                if (!repath(p)) return fail(p, target, "stuck, no new path");
            }
            checkPos = p.position();
        }
        return Task.Status.RUNNING;
    }

    private static Task.Status fail(ServerPlayer p, BlockPos target, String why) {
        if (com.claudetto.Claudetto.DEBUG) {
            com.claudetto.Claudetto.LOG.info("[walk] {} from {} to {}", why, p.blockPosition().toShortString(), target.toShortString());
        }
        return Task.Status.FAILED;
    }

    private boolean repath(ServerPlayer p) {
        if (goal == null || ++repaths > MAX_REPATHS * 3) return false;
        // Do not search again and again every tick when there is no way: at most once per 10 ticks
        if (lastSearch > 0 && p.tickCount - lastSearch < 10 && path == null) return false;
        lastSearch = p.tickCount;
        Path found = pather.find(p, goal, accuracy, 96);
        if (found == null || found.getNodeCount() == 0) {
            path = null;
            return false;
        }
        path = found;
        index = 0;
        // Skip the nodes he is already standing on
        while (index < found.getNodeCount() - 1 && flatDistance(p, found.getNode(index).asBlockPos()) < 0.6
                && Math.abs(found.getNode(index).y - p.getY()) < 1.1) {
            index++;
        }
        checkPos = p.position();
        checkTicks = 0;
        return true;
    }

    /** True if the last path found leads to the goal (not only as close as possible). */
    boolean canReach() {
        return path != null && path.canReach();
    }

    private static void openDoors(ServerLevel level, ServerPlayer p, BlockPos at) {
        for (BlockPos pos : new BlockPos[]{at, at.above()}) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock door && !state.getValue(DoorBlock.OPEN) && door.type().canOpenByHand()) {
                door.setOpen(p, level, state, pos, true);
                Body.swing(p);
            } else if (state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN)) {
                state.useWithoutItem(level, p, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), p.getDirection().getOpposite(), pos, false));
                Body.swing(p);
            }
        }
    }
}
