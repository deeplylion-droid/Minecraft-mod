package com.ondate.abyss;

import com.ondate.scenario.AbyssSpec;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.Nullable;

/**
 * The house as the sea sees it: which cells of the marked box are outside (water), which are rooms, which blocks hold the
 * water back, where the holes are; and the water that rises in the rooms. Everything is worked out again from the blocks a
 * few times a second (some thousands of cells): whatever the players build, break or open counts at once. A closed door
 * is watertight, an open one is not: a room can be shut off to save the others.
 */
public final class Hull {
    private static final Direction[] SIX = Direction.values();
    /** Blocks changed without a word to their neighbours: nothing drops, no water starts to flow. */
    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    /** Where water comes in: the hole (outside) and the way it pours. */
    public record Opening(BlockPos pos, Direction into) {
    }

    /** One watertight room (rooms joined by an open door are one). */
    public static final class Room {
        final int id;
        final List<Integer> cells = new ArrayList<>();
        int holes;
        /** Eighths of a block of water in it, and how many it can hold. */
        double water;

        Room(int id) {
            this.id = id;
        }

        public double full() {
            return this.cells.isEmpty() ? 0.0 : this.water / (this.cells.size() * 8.0);
        }
    }

    private final int w;
    private final int h;
    private final int sx;
    private final int sy;
    private final BlockState[] states;
    /** 0 = something solid, 1 = outside, 2 = a room. */
    private final byte[] kind;
    private final int[] room;
    private BlockPos origin = BlockPos.ZERO;
    public final List<Room> rooms = new ArrayList<>();
    public final List<Opening> openings = new ArrayList<>();
    /** What does not fill an eighth of a block yet, by the lowest cell of its room. */
    private final Map<Integer, Double> carry = new HashMap<>();

    public Hull(int width, int height) {
        this.w = width;
        this.h = height + 1;
        this.sx = width + 2;
        this.sy = this.h + 2;
        int n = this.sx * this.sx * this.sy;
        this.states = new BlockState[n];
        this.kind = new byte[n];
        this.room = new int[n];
    }

    /** Cell of the box: x and z from 0 to the width, y from 0 (the platform) up; -1 and the width itself are the water around it. */
    private int index(int x, int y, int z) {
        return ((y + 1) * this.sx + z + 1) * this.sx + x + 1;
    }

    private BlockPos pos(int i) {
        int x = i % this.sx - 1;
        int z = i / this.sx % this.sx - 1;
        int y = i / (this.sx * this.sx) - 1;
        return this.origin.offset(x, y, z);
    }

    private int step(Direction d) {
        return d.getStepX() + d.getStepZ() * this.sx + d.getStepY() * this.sx * this.sx;
    }

    private boolean edge(int i) {
        int x = i % this.sx;
        int z = i / this.sx % this.sx;
        int y = i / (this.sx * this.sx);
        return x == 0 || z == 0 || y == 0 || x == this.sx - 1 || z == this.sx - 1 || y == this.sy - 1;
    }

    /** Would the water get through this block? */
    public static boolean open(BlockState s) {
        if (s.isAir() || s.getBlock() instanceof LiquidBlock) {
            return true;
        }
        if (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock) {
            return s.getValue(BlockStateProperties.OPEN);
        }
        if (s.is(BlockTags.FENCES) || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.BARS) || s.is(BlockTags.CHAINS) || s.is(Blocks.SCAFFOLDING)
                || s.is(BlockTags.LEAVES)) {
            return true;
        }
        // torches, carpets, flowers, ladders, signs, buttons...: nothing that stops anybody
        return s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }

    /** Looks at the box again. {@code inside}: the rooms known so far (see {@link AbyssData#inside}); returns them updated. */
    public long[] scan(ServerLevel level, BlockPos origin, long[] inside) {
        this.origin = origin;
        BitSet known = BitSet.valueOf(inside);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int n = this.states.length;
        int layer = this.sx * this.sx;
        for (int i = 0; i < n; i++) {
            if (this.edge(i)) {
                this.states[i] = Blocks.WATER.defaultBlockState();
                this.kind[i] = 0;
                continue;
            }
            p.set(origin.getX() + i % this.sx - 1, origin.getY() + i / layer - 1, origin.getZ() + i / this.sx % this.sx - 1);
            BlockState s = level.getBlockState(p);
            this.states[i] = s;
            this.kind[i] = 0;
        }
        boolean[] open = new boolean[n];
        for (int i = 0; i < n; i++) {
            open[i] = open(this.states[i]);
        }
        // the sea: from the edge through everything open that is not a room
        int[] queue = new int[n];
        int head = 0;
        int tail = 0;
        for (int i = 0; i < n; i++) {
            if (this.edge(i)) {
                this.kind[i] = 1;
                queue[tail++] = i;
            }
        }
        while (head < tail) {
            int i = queue[head++];
            for (Direction d : SIX) {
                int j = this.neighbour(i, d);
                if (j >= 0 && this.kind[j] == 0 && open[j] && !known.get(j)) {
                    this.kind[j] = 1;
                    queue[tail++] = j;
                }
            }
        }
        // the rest that is open is inside
        this.rooms.clear();
        this.openings.clear();
        BitSet now = new BitSet(n);
        for (int i = 0; i < n; i++) {
            this.room[i] = -1;
            if (this.kind[i] == 0 && open[i]) {
                this.kind[i] = 2;
                now.set(i);
            }
        }
        for (int i = 0; i < n; i++) {
            if (this.kind[i] != 2 || this.room[i] >= 0) {
                continue;
            }
            Room r = new Room(this.rooms.size());
            this.rooms.add(r);
            head = 0;
            tail = 0;
            queue[tail++] = i;
            this.room[i] = r.id;
            while (head < tail) {
                int c = queue[head++];
                r.cells.add(c);
                r.water += amount(this.states[c]);
                for (Direction d : SIX) {
                    int j = this.neighbour(c, d);
                    if (j < 0) {
                        continue;
                    }
                    if (this.kind[j] == 1) {
                        r.holes++;
                        this.openings.add(new Opening(this.pos(j), d.getOpposite()));
                    } else if (this.kind[j] == 2 && this.room[j] < 0) {
                        this.room[j] = r.id;
                        queue[tail++] = j;
                    }
                }
            }
            r.cells.sort(null);
            r.water += this.carry.getOrDefault(r.cells.getFirst(), 0.0);
        }
        return now.toLongArray();
    }

    private int neighbour(int i, Direction d) {
        int x = i % this.sx + d.getStepX();
        int z = i / this.sx % this.sx + d.getStepZ();
        int y = i / (this.sx * this.sx) + d.getStepY();
        if (x < 0 || z < 0 || y < 0 || x >= this.sx || z >= this.sx || y >= this.sy) {
            return -1;
        }
        return i + this.step(d);
    }

    /** Eighths of a block of water in this cell. */
    private static int amount(BlockState s) {
        if (!(s.getBlock() instanceof LiquidBlock) || !s.getFluidState().is(FluidTags.WATER)) {
            return 0;
        }
        int l = s.getValue(LiquidBlock.LEVEL);
        return l == 0 || l >= 8 ? 8 : 8 - l;
    }

    /** Cells with air inside the house. */
    public int volume() {
        int n = 0;
        for (Room r : this.rooms) {
            n += r.cells.size();
        }
        return n;
    }

    /** Is the house closed, with a room big enough to stand in? */
    public boolean closed() {
        return this.openings.isEmpty() && this.volume() >= 2;
    }

    public boolean leaking() {
        return !this.openings.isEmpty() || this.volume() < 2;
    }

    /** Some water inside? */
    public boolean wet() {
        for (Room r : this.rooms) {
            if (r.water >= 1.0) {
                return true;
            }
        }
        return false;
    }

    /**
     * The water in the rooms after {@code ticks} more: it comes in from the holes (faster when deeper), or the pumps take it
     * out of a room that is closed again. Each room fills from its lowest floor up, an eighth of a block at a time.
     */
    public void flow(ServerLevel level, AbyssSpec spec, double depth, int ticks) {
        this.carry.clear();
        double deeper = 1.0 + depth / 6000.0;
        for (Room r : this.rooms) {
            double full = r.cells.size() * 8.0;
            // the floor's area decides how fast the level goes up; a cupboard must not fill in a second
            int floor = 0;
            int layer = this.sx * this.sx;
            int lowest = r.cells.getFirst() / layer;
            for (int c : r.cells) {
                if (c / layer == lowest) {
                    floor++;
                }
            }
            double before = r.water;
            if (r.holes > 0) {
                double perTick = Math.min(0.8 * r.holes * deeper, Math.max(floor, 4) * 8.0 / 160.0 * Math.min(4, r.holes)) * spec.flood();
                r.water = Math.min(full, r.water + perTick * ticks);
            } else if (r.water > 0.0) {
                r.water = Math.max(0.0, r.water - 0.8 * spec.pumps() * ticks * Math.max(1.0, floor / 40.0));
            }
            if (r.water == before) {
                continue;
            }
            double left = r.water;
            int i = 0;
            while (i < r.cells.size()) {
                int y = r.cells.get(i) / layer;
                int j = i;
                while (j < r.cells.size() && r.cells.get(j) / layer == y) {
                    j++;
                }
                int cells = j - i;
                int a = (int) Math.min(8, Math.floor(left / cells + 1.0E-6));
                for (int k = i; k < j; k++) {
                    this.put(level, r.cells.get(k), a);
                }
                left -= a * cells;
                if (a < 8) {
                    // nothing above it
                    for (int k = j; k < r.cells.size(); k++) {
                        this.put(level, r.cells.get(k), 0);
                    }
                    break;
                }
                i = j;
            }
            if (left > 0.0) {
                this.carry.put(r.cells.getFirst(), left);
            }
        }
    }

    private void put(ServerLevel level, int cell, int a) {
        BlockState s = this.states[cell];
        if (amount(s) == a && (a > 0 || s.isAir() || !(s.getBlock() instanceof LiquidBlock))) {
            return;
        }
        BlockPos pos = this.pos(cell);
        if (!s.isAir() && !(s.getBlock() instanceof LiquidBlock)) {
            if (a < 3) {
                // a carpet, a torch: a puddle does not carry it away
                return;
            }
            level.destroyBlock(pos, true);
        }
        BlockState next = a <= 0 ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8 - a);
        level.setBlock(pos, next, QUIET);
        this.states[cell] = next;
    }

    /** Outside there is water, everywhere (after the house has been put down, or a wall has gone). */
    public void sea(ServerLevel level) {
        for (int i = 0; i < this.kind.length; i++) {
            if (this.kind[i] == 1 && !this.edge(i)) {
                BlockState s = this.states[i];
                if (s.isAir() || s.getBlock() instanceof LiquidBlock && amount(s) != 8) {
                    level.setBlock(this.pos(i), Blocks.WATER.defaultBlockState(), QUIET);
                    this.states[i] = Blocks.WATER.defaultBlockState();
                }
            }
        }
    }

    /** What this cell is: null outside the box; see {@link #kind}. */
    private int kindAt(BlockPos pos) {
        int x = pos.getX() - this.origin.getX();
        int y = pos.getY() - this.origin.getY();
        int z = pos.getZ() - this.origin.getZ();
        if (x < 0 || y < 0 || z < 0 || x >= this.w || z >= this.w || y >= this.h) {
            return 1;
        }
        return this.kind[this.index(x, y, z)];
    }

    public boolean isRoom(BlockPos pos) {
        return this.kindAt(pos) == 2;
    }

    /** The blocks the sea presses on (never the platform): with a room behind them first. */
    public List<BlockPos> shell(boolean roomBehind) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = this.index(0, 1, 0); i < this.kind.length; i++) {
            if (this.edge(i) || this.kind[i] != 0) {
                continue;
            }
            boolean sea = false;
            boolean air = false;
            for (Direction d : SIX) {
                int j = this.neighbour(i, d);
                if (j >= 0) {
                    sea |= this.kind[j] == 1;
                    air |= this.kind[j] == 2;
                }
            }
            if (sea && (air || !roomBehind)) {
                out.add(this.pos(i));
            }
        }
        return out;
    }

    /** The side of this block that looks at the sea, or null. */
    public @Nullable Direction seaSide(BlockPos pos) {
        Direction best = null;
        for (Direction d : SIX) {
            if (this.kindAt(pos.relative(d)) == 1) {
                if (d.getAxis().isHorizontal()) {
                    return d;
                }
                best = d;
            }
        }
        return best;
    }

    /** A place to stand in the house, the nearest to {@code near}. Null if there is none. */
    public @Nullable BlockPos stand(BlockPos near) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (Room r : this.rooms) {
            for (int c : r.cells) {
                int up = this.neighbour(c, Direction.UP);
                int down = this.neighbour(c, Direction.DOWN);
                if (up < 0 || down < 0 || this.kind[up] != 2 || this.kind[down] != 0) {
                    continue;
                }
                BlockPos p = this.pos(c);
                double d = p.distSqr(near);
                if (d < bestD) {
                    bestD = d;
                    best = p;
                }
            }
        }
        return best;
    }

    /** Height of the water over the floor of the wettest room, in blocks (for the screens). */
    public float level() {
        float max = 0.0F;
        int layer = this.sx * this.sx;
        for (Room r : this.rooms) {
            int low = r.cells.getFirst() / layer;
            float top = 0.0F;
            for (int c : r.cells) {
                int a = amount(this.states[c]);
                if (a > 0) {
                    top = Math.max(top, c / layer - low + a / 8.0F);
                }
            }
            max = Math.max(max, top);
        }
        return Mth.clamp(max, 0.0F, 32.0F);
    }
}
