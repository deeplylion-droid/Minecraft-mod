package com.dolci.shop;

import com.dolci.deco.CandyMachineBlock;
import com.dolci.deco.ShowcaseBlock;
import com.dolci.deco.SugarSackBlock;
import com.dolci.registry.ModBlocks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/**
 * Where the shop is. The cash register is the anchor of every scene: the customers line up in front of
 * it (on the side it faces, the customers' side), come in from outside the nearest wooden door (or from
 * the street in front, if there is no door), and the inspector checks the furniture around it.
 */
public final class Shop {
    private static final Map<ResourceKey<Level>, Set<BlockPos>> REGISTERS = new HashMap<>();

    private Shop() {
    }

    public static void add(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            REGISTERS.computeIfAbsent(level.dimension(), k -> new HashSet<>()).add(pos.immutable());
        }
    }

    public static void remove(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            Set<BlockPos> set = REGISTERS.get(level.dimension());
            if (set != null) {
                set.remove(pos);
            }
        }
    }

    public static void clear() {
        REGISTERS.clear();
    }

    /** The register closest to a point, within a distance, or null. */
    public static @Nullable BlockPos nearestRegister(Level level, Vec3 from, double max) {
        Set<BlockPos> set = REGISTERS.get(level.dimension());
        if (set == null) {
            return null;
        }
        BlockPos best = null;
        double bestD = max * max;
        for (Iterator<BlockPos> it = set.iterator(); it.hasNext(); ) {
            BlockPos p = it.next();
            double d = p.distToCenterSqr(from);
            if (d > bestD) {
                continue;
            }
            if (level.isLoaded(p) && !level.getBlockState(p).is(ModBlocks.CASH_REGISTER.get())) {
                it.remove();
                continue;
            }
            best = p;
            bestD = d;
        }
        return best;
    }

    /** The side of the register that faces the customers. */
    public static Direction facing(Level level, BlockPos register) {
        BlockState state = level.getBlockState(register);
        return state.hasProperty(HorizontalDirectionalBlock.FACING) ? state.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
    }

    /** A block where someone can stand: free for the feet and the head, something solid below. */
    public static boolean standable(Level level, BlockPos p) {
        BlockState feet = level.getBlockState(p);
        BlockState head = level.getBlockState(p.above());
        BlockState below = level.getBlockState(p.below());
        return feet.getCollisionShape(level, p).isEmpty() && head.getCollisionShape(level, p.above()).isEmpty()
                && feet.getFluidState().isEmpty() && !below.getCollisionShape(level, p.below()).isEmpty()
                && !(feet.getBlock() instanceof DoorBlock);
    }

    /** The place of the n-th customer in the line: the first in front of the counter, the others behind. */
    public static Vec3 queueSpot(Level level, BlockPos register, Direction facing, int index) {
        BlockPos first = null;
        for (int k = 1; k <= 3 && first == null; k++) {
            BlockPos base = register.relative(facing, k);
            for (int dy : new int[] {-1, 0, -2, 1}) {
                if (standable(level, base.above(dy))) {
                    first = base.above(dy);
                    break;
                }
            }
        }
        if (first == null) {
            first = register.relative(facing).below();
        }
        Direction right = facing.getClockWise();
        BlockPos p = first;
        BlockPos previous = null;
        for (int i = 1; i <= index; i++) {
            BlockPos next = step(level, p, previous, facing, right);
            previous = p;
            p = next;
        }
        return Vec3.atBottomCenterOf(p);
    }

    private static BlockPos step(Level level, BlockPos p, @Nullable BlockPos previous, Direction facing, Direction right) {
        BlockPos ahead = p.relative(facing);
        BlockPos[] tries = {ahead, ahead.relative(right), ahead.relative(right.getOpposite()), p.relative(right), p.relative(right.getOpposite())};
        for (BlockPos c : tries) {
            for (int dy : new int[] {0, -1, 1}) {
                BlockPos q = c.above(dy);
                if (!q.equals(previous) && standable(level, q)) {
                    return q;
                }
            }
        }
        return ahead;
    }

    /** The nearest wooden door around the register (its lower half), or null. */
    public static @Nullable BlockPos door(Level level, BlockPos register) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        Direction facing = facing(level, register);
        BlockPos front = register.relative(facing, 3);
        for (BlockPos p : BlockPos.betweenClosed(register.offset(-10, -3, -10), register.offset(10, 2, 10))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof DoorBlock && DoorBlock.isWoodenDoor(s) && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                double d = p.distSqr(front);
                if (d < bestD) {
                    bestD = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }

    /** Which side of a door is outside: the one under the open sky, or the one farther from the register. */
    public static Direction doorOut(Level level, BlockPos door, BlockPos register) {
        Direction f = level.getBlockState(door).hasProperty(DoorBlock.FACING) ? level.getBlockState(door).getValue(DoorBlock.FACING) : Direction.NORTH;
        BlockPos a = door.relative(f);
        BlockPos b = door.relative(f.getOpposite());
        boolean skyA = level.canSeeSky(a.above());
        boolean skyB = level.canSeeSky(b.above());
        if (skyA != skyB) {
            return skyA ? f : f.getOpposite();
        }
        return a.distSqr(register) >= b.distSqr(register) ? f : f.getOpposite();
    }

    /** Where customers come from and go back to: outside the door, or in the street in front. */
    public static Vec3 entrance(Level level, BlockPos register) {
        BlockPos door = door(level, register);
        if (door != null) {
            Direction out = doorOut(level, door, register);
            for (boolean sky : new boolean[] {true, false}) {
                for (int k = 10; k >= 3; k--) {
                    Vec3 g = ground(level, door.getX() + 0.5 + out.getStepX() * k, door.getZ() + 0.5 + out.getStepZ() * k, door.getY(), sky);
                    if (g != null) {
                        return g;
                    }
                }
            }
            return Vec3.atBottomCenterOf(door.relative(out, 2));
        }
        Direction facing = facing(level, register);
        for (boolean sky : new boolean[] {true, false}) {
            for (int k = 14; k >= 5; k--) {
                Vec3 g = ground(level, register.getX() + 0.5 + facing.getStepX() * k, register.getZ() + 0.5 + facing.getStepZ() * k,
                        register.getY(), sky);
                if (g != null) {
                    return g;
                }
            }
        }
        return queueSpot(level, register, facing, 3);
    }

    /** A standing place in a column, as close as possible to a height (optionally only under the sky). */
    public static @Nullable Vec3 ground(Level level, double x, double z, int refY, boolean sky) {
        BlockPos col = BlockPos.containing(x, refY, z);
        for (int d = 0; d <= 6; d++) {
            for (int s : d == 0 ? new int[] {0} : new int[] {-d, d}) {
                BlockPos p = col.atY(refY + s);
                if (standable(level, p) && (!sky || level.canSeeSky(p))) {
                    return Vec3.atBottomCenterOf(p);
                }
            }
        }
        return null;
    }

    /** The furniture the inspector looks at: the register first, then the closest pieces (at most four in all). */
    public static List<BlockPos> furniture(Level level, BlockPos register) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(register.offset(-8, -2, -8), register.offset(8, 3, 8))) {
            Block b = level.getBlockState(p).getBlock();
            if (b instanceof ShowcaseBlock || b instanceof CandyMachineBlock || b instanceof SugarSackBlock) {
                found.add(p.immutable());
            }
        }
        found.sort(Comparator.comparingDouble(p -> p.distSqr(register)));
        List<BlockPos> out = new ArrayList<>();
        if (level.getBlockState(register).is(ModBlocks.CASH_REGISTER.get())) {
            out.add(register);
        }
        for (BlockPos p : found) {
            if (out.size() >= 4) {
                break;
            }
            out.add(p);
        }
        return out;
    }

    /** A place to stand next to a block, the closest to where one comes from. */
    public static @Nullable Vec3 standNear(Level level, BlockPos target, Vec3 from) {
        // the lowest place first (the floor in front of a counter, never on top of the counter next to the
        // register), then the nearest
        Vec3 best = null;
        double bestScore = Double.MAX_VALUE;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int dy : new int[] {-2, -1, 0, 1}) {
                BlockPos c = target.relative(d).above(dy);
                if (standable(level, c)) {
                    Vec3 v = Vec3.atBottomCenterOf(c);
                    double score = dy * 1000.0 + v.distanceToSqr(from);
                    if (score < bestScore) {
                        bestScore = score;
                        best = v;
                    }
                    break;
                }
            }
        }
        return best;
    }

    /** Where the thief runs: away from the threat, but never more than 28 blocks from the shop. */
    public static Vec3 fleePoint(Level level, BlockPos register, Vec3 self, Vec3 threat, RandomSource random) {
        double ax = self.x - threat.x;
        double az = self.z - threat.z;
        double len = Math.sqrt(ax * ax + az * az);
        if (len < 0.01) {
            float a = random.nextFloat() * Mth.TWO_PI;
            ax = Mth.cos(a);
            az = Mth.sin(a);
        } else {
            ax /= len;
            az /= len;
        }
        Vec3 best = null;
        double bestScore = -Double.MAX_VALUE;
        Vec3 center = Vec3.atBottomCenterOf(register);
        for (int i = 0; i < 20; i++) {
            double ang = (random.nextDouble() - 0.5) * 2.6;
            double dx = ax * Math.cos(ang) - az * Math.sin(ang);
            double dz = ax * Math.sin(ang) + az * Math.cos(ang);
            double dist = 9 + random.nextDouble() * 9;
            double x = self.x + dx * dist;
            double z = self.z + dz * dist;
            double cx = x - center.x;
            double cz = z - center.z;
            double cd = Math.sqrt(cx * cx + cz * cz);
            if (cd > 28) {
                x = center.x + cx / cd * 28;
                z = center.z + cz / cd * 28;
            }
            Vec3 g = ground(level, x, z, Mth.floor(self.y), false);
            if (g == null) {
                continue;
            }
            double score = Math.sqrt((g.x - threat.x) * (g.x - threat.x) + (g.z - threat.z) * (g.z - threat.z)) - 0.5 * Math.abs(g.y - self.y);
            if (score > bestScore) {
                bestScore = score;
                best = g;
            }
        }
        return best != null ? best : self;
    }
}
