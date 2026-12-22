package com.ondate.ai;

import com.ondate.scenario.Scenario;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.jspecify.annotations.Nullable;

/**
 * The walking evaluator of the wave mobs' own pathfinder: the same as a zombie's, but inside the bunker
 * the weak blocks count as "passable with a cost" ({@link PathType#BREACH}): the path goes through a wooden
 * door or a wall of planks if going round costs more than breaking it. The cost of a node is the time to
 * break what is in the way there, so the mobs prefer a door (3 s) to a log wall (6 s a block). Strong blocks
 * stay blocked: the mobs gather where they are.
 */
public final class BreachEvaluator extends WalkNodeEvaluator {
    /** Cost of one second of breaking, in blocks of walking. */
    private static final float COST_PER_SECOND = 2.0F;
    private @Nullable Scenario scenario;
    private BlockPos centre = BlockPos.ZERO;
    private double radiusSqr;
    private float breakSpeed = 1.0F;
    private final Int2FloatOpenHashMap costs = new Int2FloatOpenHashMap();

    public BreachEvaluator() {
        this.setCanFloat(true);
        this.setCanPassDoors(true);
        this.setCanOpenDoors(false);
    }

    /** What may be broken on the next search. */
    public void setup(@Nullable Scenario scenario, BlockPos centre, double radius, float breakSpeed) {
        this.scenario = scenario != null && scenario.breakBlocks() && breakSpeed > 0.0F ? scenario : null;
        this.centre = centre;
        this.radiusSqr = radius * radius;
        this.breakSpeed = Math.max(0.05F, breakSpeed);
    }

    @Override
    public void done() {
        this.costs.clear();
        super.done();
    }

    /** True if the block here may be broken by the mobs (weak, and inside the bunker). */
    public boolean breakable(int x, int z, BlockState state) {
        if (this.scenario == null) {
            return false;
        }
        double dx = x + 0.5 - (this.centre.getX() + 0.5);
        double dz = z + 0.5 - (this.centre.getZ() + 0.5);
        return dx * dx + dz * dz <= this.radiusSqr && this.scenario.isWeak(state);
    }

    @Override
    public PathType getPathType(PathfindingContext context, int x, int y, int z) {
        PathType type = super.getPathType(context, x, y, z);
        if (this.scenario == null) {
            return type;
        }
        switch (type) {
            case BLOCKED, DOOR_WOOD_CLOSED, DOOR_IRON_CLOSED, FENCE, LEAVES -> {
                BlockState state = context.getBlockState(new BlockPos(x, y, z));
                if (this.breakable(x, z, state)) {
                    return PathType.BREACH;
                }
            }
            default -> {
            }
        }
        return type;
    }

    /**
     * A weak block only one high is climbed, not broken: if the mob could stand on top of it (everything in its
     * body above is free), vanilla's jump is used (otherwise a bump of earth in the bunker would be dug through).
     */
    @Override
    public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob) {
        PathType type = super.getPathTypeOfMob(context, x, y, z, mob);
        if (this.scenario != null && (type == PathType.BREACH || type == PathType.BIG_MOBS_CLOSE_TO_DANGER) && this.free(context, x, y + 1, z)) {
            return PathType.BLOCKED;
        }
        return type;
    }

    /** Nothing that stops a body at this node (air, plants, open doors...). */
    private boolean free(PathfindingContext context, int x, int y, int z) {
        for (PathType t : this.getPathTypeWithinMobBB(context, x, y, z)) {
            switch (t) {
                case BLOCKED, BREACH, DOOR_WOOD_CLOSED, DOOR_IRON_CLOSED, FENCE, LEAVES, LAVA -> {
                    return false;
                }
                default -> {
                }
            }
        }
        return true;
    }

    /**
     * Doors and walls are broken from the front: with a diagonal step into them (or past their corner) the body would
     * hit the block beside, and the mob would open a hole next to the door instead of breaking the door.
     */
    @Override
    protected boolean isDiagonalValid(@Nullable Node diagonal) {
        return super.isDiagonalValid(diagonal) && !breach(diagonal);
    }

    @Override
    protected boolean isDiagonalValid(Node pos, @Nullable Node ew, @Nullable Node ns) {
        return super.isDiagonalValid(pos, ew, ns) && !breach(ew) && !breach(ns);
    }

    private static boolean breach(@Nullable Node node) {
        return node != null && (node.type == PathType.BREACH || node.type == PathType.BIG_MOBS_CLOSE_TO_DANGER);
    }

    @Override
    public int getNeighbors(Node[] neighbors, Node pos) {
        int n = super.getNeighbors(neighbors, pos);
        if (this.scenario == null) {
            return n;
        }
        for (int i = 0; i < n; i++) {
            Node node = neighbors[i];
            if (breach(node)) {
                node.costMalus = Math.max(node.costMalus, this.breakCost(node));
            }
        }
        return n;
    }

    /** The time to break what the mob's body would find at this node, as a path cost. */
    private float breakCost(Node node) {
        int hash = node.hashCode();
        if (this.costs.containsKey(hash)) {
            return this.costs.get(hash);
        }
        float seconds = 0.0F;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < this.entityWidth; dx++) {
            for (int dy = 0; dy < this.entityHeight; dy++) {
                for (int dz = 0; dz < this.entityDepth; dz++) {
                    p.set(node.x + dx, node.y + dy, node.z + dz);
                    BlockState state = this.currentContext.getBlockState(p);
                    if (this.scenario != null && !state.isAir() && this.breakable(p.getX(), p.getZ(), state)) {
                        float s = this.scenario.breakSeconds(state);
                        // the two halves of a door are one door
                        if (state.getBlock() instanceof DoorBlock) {
                            s *= 0.5F;
                        }
                        seconds += Math.max(0.25F, s);
                    }
                }
            }
        }
        float cost = Mth.clamp(1.0F + seconds / this.breakSpeed * COST_PER_SECOND, 1.0F, 120.0F);
        this.costs.put(hash, cost);
        return cost;
    }
}
