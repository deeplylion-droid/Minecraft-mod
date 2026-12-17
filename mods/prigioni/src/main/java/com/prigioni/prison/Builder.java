package com.prigioni.prison;

import com.prigioni.Prigioni;
import com.prigioni.mixin.StructureTemplateAccess;
import com.prigioni.util.Fx;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.TagValueInput;
import org.jspecify.annotations.Nullable;

/**
 * Everything that builds itself, a few hundred blocks a tick: the flat ground and the road of the complex, a
 * prison that turns into its next level (first what is not in the new level disappears from the top down,
 * then the new one rises from the bottom up), the repairs, and the ruins left by the bomb.
 */
public final class Builder {
    private Builder() {
    }

    /** A block to put: where, which state, and the data of its block entity (null = none). */
    public record Put(BlockPos pos, BlockState state, @Nullable CompoundTag nbt) {
    }

    /** Flags for building: tell the clients, no shape updates of the neighbours (two-block things are placed half by half). */
    public static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    public abstract static class Job {
        public final String id;
        final ServerLevel level;
        @Nullable Runnable done;

        Job(String id, ServerLevel level) {
            this.id = id;
            this.level = level;
        }

        /** Works a tick: true when finished. */
        abstract boolean tick();

        /** 0..1 */
        public abstract float progress();
    }

    private static final List<Job> JOBS = new ArrayList<>();

    public static void tick(MinecraftServer server) {
        if (JOBS.isEmpty()) {
            return;
        }
        List<Job> finished = new ArrayList<>();
        for (Iterator<Job> it = JOBS.iterator(); it.hasNext(); ) {
            Job job = it.next();
            boolean end;
            try {
                end = job.tick();
            } catch (RuntimeException e) {
                Prigioni.LOG.error("Building {} failed", job.id, e);
                end = true;
            }
            if (end) {
                it.remove();
                finished.add(job);
            }
        }
        for (Job job : finished) {
            Prigioni.LOG.info("Built {}", job.id);
            if (job.done != null) {
                try {
                    job.done.run();
                } catch (RuntimeException e) {
                    Prigioni.LOG.error("After building {}", job.id, e);
                }
            }
        }
    }

    public static void start(Job job, @Nullable Runnable done) {
        JOBS.removeIf(j -> j.id.equals(job.id));
        job.done = done;
        JOBS.add(job);
    }

    public static boolean busy(String id) {
        for (Job j : JOBS) {
            if (j.id.equals(id)) {
                return true;
            }
        }
        return false;
    }

    public static float progress(String id) {
        for (Job j : JOBS) {
            if (j.id.equals(id)) {
                return j.progress();
            }
        }
        return 1.0F;
    }

    public static boolean anyBusy() {
        return !JOBS.isEmpty();
    }

    // ------------------------------------------------------------------ templates

    /** The blocks of a template placed at a plot, already turned (null if the template is missing). */
    public static @Nullable Map<BlockPos, Put> blocks(ServerLevel level, String template, Complex c, int u0, int width, int groundY) {
        StructureTemplate t = level.getStructureTemplateManager().get(Prigioni.id(template)).orElse(null);
        if (t == null) {
            Prigioni.LOG.error("Missing template {}", template);
            return null;
        }
        List<StructureTemplate.Palette> palettes = ((StructureTemplateAccess) t).prigioni$palettes();
        if (palettes.isEmpty()) {
            return null;
        }
        Map<BlockPos, Put> out = new HashMap<>();
        for (StructureTemplate.StructureBlockInfo info : palettes.get(0).blocks()) {
            BlockPos w = c.toWorld(u0, width, groundY, info.pos());
            BlockState s = info.state().rotate(c.rotation());
            out.put(w, new Put(w, s, info.nbt()));
        }
        return out;
    }

    /**
     * Turns the area into the template: first away what the new level does not have (top down, quick), then the
     * new blocks (bottom up). {@code seconds}: about how long the second part lasts.
     */
    public static Job rebuild(String id, ServerLevel level, Map<BlockPos, Put> target, float seconds) {
        List<BlockPos> remove = new ArrayList<>();
        List<Put> place = new ArrayList<>();
        for (Put p : target.values()) {
            BlockState now = level.getBlockState(p.pos());
            if (p.state().isAir()) {
                if (!now.isAir()) {
                    remove.add(p.pos());
                }
            } else if (now != p.state() || p.nbt() != null) {
                place.add(p);
            }
        }
        remove.sort(Comparator.comparingInt((BlockPos b) -> -b.getY()));
        place.sort(Comparator.comparingInt((Put p) -> p.pos().getY()).thenComparingInt(p -> p.pos().getX()).thenComparingInt(p -> p.pos().getZ()));
        return new TemplateJob(id, level, remove, place, seconds);
    }

    /** Only the blocks the template has and the world lost (holes of TNT, burnt wood). */
    public static List<Put> missing(ServerLevel level, Map<BlockPos, Put> target) {
        List<Put> out = new ArrayList<>();
        for (Put p : target.values()) {
            if (p.state().isAir()) {
                continue;
            }
            BlockState now = level.getBlockState(p.pos());
            if (now.isAir() || now.is(Blocks.FIRE) || now.is(Blocks.SOUL_FIRE) || !now.getFluidState().isEmpty() && p.state().getFluidState().isEmpty()) {
                out.add(p);
            }
        }
        out.sort(Comparator.comparingInt((Put p) -> p.pos().getY()));
        return out;
    }

    public static Job repair(String id, ServerLevel level, List<Put> puts) {
        return new TemplateJob(id, level, new ArrayList<>(), new ArrayList<>(puts), Math.max(1.0F, puts.size() / 400.0F));
    }

    /** Puts one block of a template, with its block entity's data. */
    public static void put(ServerLevel level, Put p) {
        if (!level.setBlock(p.pos(), p.state(), FLAGS) && p.nbt() == null) {
            return;
        }
        if (p.nbt() != null) {
            BlockEntity be = level.getBlockEntity(p.pos());
            if (be != null) {
                CompoundTag tag = p.nbt().copy();
                tag.putInt("x", p.pos().getX());
                tag.putInt("y", p.pos().getY());
                tag.putInt("z", p.pos().getZ());
                be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
                be.setChanged();
            }
        }
    }

    private static final class TemplateJob extends Job {
        private final List<BlockPos> remove;
        private final List<Put> place;
        private final int removePerTick;
        private final int placePerTick;
        private int ri;
        private int pi;
        private int lastY = Integer.MIN_VALUE;

        TemplateJob(String id, ServerLevel level, List<BlockPos> remove, List<Put> place, float seconds) {
            super(id, level);
            this.remove = remove;
            this.place = place;
            this.removePerTick = Math.max(300, remove.size() / 30 + 1);
            this.placePerTick = Math.max(60, (int) (place.size() / Math.max(1.0F, seconds * 20.0F)) + 1);
        }

        @Override
        boolean tick() {
            RandomSource r = this.level.getRandom();
            if (this.ri < this.remove.size()) {
                int end = Math.min(this.remove.size(), this.ri + this.removePerTick);
                int puffs = 0;
                for (; this.ri < end; this.ri++) {
                    BlockPos b = this.remove.get(this.ri);
                    this.level.setBlock(b, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    if (puffs < 6 && r.nextInt(25) == 0) {
                        puffs++;
                        this.level.sendParticles(ParticleTypes.POOF, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0.02);
                    }
                }
                return false;
            }
            int end = Math.min(this.place.size(), this.pi + this.placePerTick);
            int sparks = 0;
            for (; this.pi < end; this.pi++) {
                Put p = this.place.get(this.pi);
                put(this.level, p);
                if (sparks < 8 && !p.state().isAir() && r.nextInt(12) == 0) {
                    sparks++;
                    this.level.sendParticles(ParticleTypes.END_ROD, p.pos().getX() + 0.5, p.pos().getY() + 0.5, p.pos().getZ() + 0.5, 1, 0.3, 0.3, 0.3,
                            0.03);
                }
                this.lastY = p.pos().getY();
            }
            if (this.pi < this.place.size() && this.level.getGameTime() % 5 == 0) {
                Put p = this.place.get(this.pi);
                Fx.buildTick(this.level, p.pos());
            }
            return this.pi >= this.place.size();
        }

        @Override
        public float progress() {
            float a = this.remove.isEmpty() ? 1.0F : (float) this.ri / this.remove.size();
            float b = this.place.isEmpty() ? 1.0F : (float) this.pi / this.place.size();
            return a * 0.15F + b * 0.85F;
        }
    }

    // ------------------------------------------------------------------ the ground of the complex and the road

    /**
     * Flattens the whole area of the complex (grass at the ground, dirt under it, nothing over it up to
     * {@code above}) and draws the road, a few columns a tick.
     */
    public static Job ground(String id, ServerLevel level, Complex c, int above) {
        return new GroundJob(id, level, c, above);
    }

    private static final class GroundJob extends Job {
        private final Complex c;
        private final int above;
        private final int u0 = Complex.ROAD_U0;
        private final int u1 = Complex.ROAD_U1;
        private final int v0 = Complex.ROAD_FROM - 6;
        private final int v1 = Complex.PLOT_D + 6;
        private int u;

        GroundJob(String id, ServerLevel level, Complex c, int above) {
            super(id, level);
            this.c = c;
            this.above = above;
            this.u = this.u0;
        }

        @Override
        boolean tick() {
            int rows = 6;
            for (int k = 0; k < rows && this.u <= this.u1; k++, this.u++) {
                for (int v = this.v0; v <= this.v1; v++) {
                    this.column(this.u, v);
                }
            }
            if (this.level.getGameTime() % 6 == 0) {
                Fx.buildTick(this.level, this.c.block(Math.min(this.u, this.u1), 1, 0));
            }
            return this.u > this.u1;
        }

        private void column(int u, int v) {
            BlockPos ground = this.c.block(u, 0, v);
            int top = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING, ground.getX(), ground.getZ());
            int roof = Math.min(top, ground.getY() + this.above);
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int y = ground.getY() + 1; y <= roof; y++) {
                m.set(ground.getX(), y, ground.getZ());
                if (!this.level.getBlockState(m).isAir()) {
                    this.level.setBlock(m, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            boolean road = v >= Complex.ROAD_FROM && v <= Complex.ROAD_TO;
            BlockState top0;
            if (road) {
                boolean dash = v == -4 && Math.floorMod(u, 6) < 3;
                boolean kerb = v == Complex.ROAD_FROM || v == Complex.ROAD_TO;
                top0 = dash ? Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState() : kerb ? Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.GRAY).defaultBlockState()
                        : Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.BLACK).defaultBlockState();
            } else {
                top0 = Blocks.GRASS_BLOCK.defaultBlockState();
            }
            this.level.setBlock(ground, top0, Block.UPDATE_CLIENTS);
            for (int d = 1; d <= 3; d++) {
                m.set(ground.getX(), ground.getY() - d, ground.getZ());
                BlockState s = this.level.getBlockState(m);
                if (s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced()) {
                    this.level.setBlock(m, road ? Blocks.STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }

        @Override
        public float progress() {
            return (float) (this.u - this.u0) / (this.u1 - this.u0 + 1);
        }
    }

    // ------------------------------------------------------------------ the ruins

    /**
     * What the bomb leaves: most of the prison gone, the rest blackened, a crater in the middle; from the centre
     * out in about a second.
     */
    public static Job ruins(String id, ServerLevel level, Complex c, int u0, int width, int depth, int groundY, int height) {
        return new RuinJob(id, level, c, u0, width, depth, groundY, height);
    }

    private static final class RuinJob extends Job {
        private final List<Put> puts = new ArrayList<>();
        private int i;
        private final int perTick;

        RuinJob(String id, ServerLevel level, Complex c, int u0, int width, int depth, int groundY, int height) {
            super(id, level);
            RandomSource r = RandomSource.create(level.getGameTime());
            double cu = u0 + width / 2.0;
            double cv = depth / 2.0;
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int u = u0; u < u0 + width; u++) {
                for (int v = 0; v < depth; v++) {
                    double d = Math.sqrt((u + 0.5 - cu) * (u + 0.5 - cu) + (v + 0.5 - cv) * (v + 0.5 - cv));
                    double crater = Math.max(0.0, 1.0 - d / 15.0);
                    int dig = (int) Math.round(crater * crater * 5.0);
                    for (int dy = -3; dy <= height; dy++) {
                        BlockPos p = c.block(u, dy, v);
                        m.set(p);
                        BlockState s = level.getBlockState(m);
                        BlockState to = null;
                        if (dy > 0) {
                            if (s.isAir()) {
                                continue;
                            }
                            float keep = (float) (0.06 + 0.25 * Math.min(1.0, d / 30.0)) * (dy < 4 ? 2.0F : 1.0F);
                            float x = r.nextFloat();
                            if (x < keep) {
                                to = scorch(s, r);
                            } else {
                                to = Blocks.AIR.defaultBlockState();
                            }
                        } else if (dy > -dig) {
                            to = Blocks.AIR.defaultBlockState();
                        } else if (dy == -dig) {
                            float x = r.nextFloat();
                            to = (crater > 0.3 ? (x < 0.25 ? Blocks.MAGMA_BLOCK : x < 0.6 ? Blocks.BLACKSTONE : Blocks.BASALT)
                                    : (x < 0.5 ? Blocks.COARSE_DIRT : x < 0.8 ? Blocks.GRAVEL : Blocks.BLACKSTONE)).defaultBlockState();
                        }
                        if (to != null && to != s) {
                            this.puts.add(new Put(p.immutable(), to, null));
                        }
                    }
                }
            }
            // from the centre out: a shock wave
            this.puts.sort(Comparator.comparingDouble(p -> {
                double du = c.u(net.minecraft.world.phys.Vec3.atCenterOf(p.pos())) - cu;
                double dv = c.v(net.minecraft.world.phys.Vec3.atCenterOf(p.pos())) - cv;
                return du * du + dv * dv;
            }));
            this.perTick = Math.max(500, this.puts.size() / 25 + 1);
        }

        private static BlockState scorch(BlockState s, RandomSource r) {
            float x = r.nextFloat();
            if (x < 0.35F) {
                return Blocks.BLACKSTONE.defaultBlockState();
            }
            if (x < 0.55F) {
                return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
            }
            if (x < 0.7F) {
                return Blocks.COAL_BLOCK.defaultBlockState();
            }
            if (x < 0.8F) {
                return Blocks.BASALT.defaultBlockState();
            }
            return s.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                    : Blocks.AIR.defaultBlockState();
        }

        @Override
        boolean tick() {
            int end = Math.min(this.puts.size(), this.i + this.perTick);
            for (; this.i < end; this.i++) {
                Put p = this.puts.get(this.i);
                this.level.setBlock(p.pos(), p.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            if (this.i >= this.puts.size()) {
                // a few fires on what is left
                RandomSource r = this.level.getRandom();
                for (int k = 0; k < 40 && !this.puts.isEmpty(); k++) {
                    Put p = this.puts.get(r.nextInt(this.puts.size()));
                    BlockPos up = p.pos().above();
                    if (!p.state().isAir() && this.level.getBlockState(up).isAir()) {
                        this.level.setBlock(up, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                return true;
            }
            return false;
        }

        @Override
        public float progress() {
            return this.puts.isEmpty() ? 1.0F : (float) this.i / this.puts.size();
        }
    }
}
