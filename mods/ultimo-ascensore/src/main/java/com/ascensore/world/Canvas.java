package com.ascensore.world;

import com.ascensore.lift.Layout;
import java.util.Arrays;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A corridor still on paper: x -8..8, y -2..6 from the floor (0 = where the feet are, -1 = the floor itself), z 1..50. Painted first, then put in the
 * world a few slices at a time while the lift travels, touching only what changes.
 */
public final class Canvas {
    static final int X0 = -8;
    static final int Y0 = -2;
    static final int Z0 = Layout.HALL_FROM;
    static final int W = 17;
    static final int H = 9;
    static final int L = Layout.HALL_TO - Layout.HALL_FROM + 3;
    /** No neighbour updates, no drops, nothing falls: exactly these blocks. */
    public static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    private final BlockState[] cells = new BlockState[W * H * L];
    public final RandomSource random;

    public Canvas(long seed) {
        Arrays.fill(this.cells, Blocks.AIR.defaultBlockState());
        this.random = RandomSource.create(seed);
    }

    private static int index(int x, int y, int z) {
        return x < X0 || x >= X0 + W || y < Y0 || y >= Y0 + H || z < Z0 || z >= Z0 + L ? -1 : ((z - Z0) * H + (y - Y0)) * W + (x - X0);
    }

    public void set(int x, int y, int z, BlockState s) {
        int i = index(x, y, z);
        if (i >= 0) {
            this.cells[i] = s;
        }
    }

    public void set(int x, int y, int z, Block b) {
        this.set(x, y, z, b.defaultBlockState());
    }

    public BlockState get(int x, int y, int z) {
        int i = index(x, y, z);
        return i < 0 ? Blocks.AIR.defaultBlockState() : this.cells[i];
    }

    public boolean free(int x, int y, int z) {
        return this.get(x, y, z).isAir();
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Supplier<BlockState> what) {
        for (int z = z0; z <= z1; z++) {
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    this.set(x, y, z, what.get());
                }
            }
        }
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
        BlockState s = b.defaultBlockState();
        this.fill(x0, y0, z0, x1, y1, z1, () -> s);
    }

    /** Puts some slices (z) in the world. */
    public int apply(ServerLevel level, int fromSlice, int toSlice) {
        int n = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int l = Math.max(0, fromSlice); l < Math.min(L, toSlice); l++) {
            for (int h = 0; h < H; h++) {
                for (int w = 0; w < W; w++) {
                    BlockState s = this.cells[(l * H + h) * W + w];
                    p.set(X0 + w, Layout.FLOOR + Y0 + h, Z0 + l);
                    if (level.getBlockState(p) != s) {
                        level.setBlock(p, s, QUIET);
                        n++;
                    }
                }
            }
        }
        return n;
    }

    public static int slices() {
        return L;
    }
}
