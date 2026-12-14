package com.tsunami.bunker;

import com.tsunami.ModSounds;
import com.tsunami.util.Fx;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Things of the bunker that build themselves: a few blocks every tick, from the bottom up, with a ring of
 * white light that climbs with them and a hum. When a job is done its {@code done} runs.
 */
public final class Construction {
    private Construction() {
    }

    public record Place(BlockPos pos, BlockState state) {
    }

    private static final class Job {
        final String id;
        final ServerLevel level;
        final List<Place> places;
        final int perTick;
        final double cx;
        final double cz;
        final float radius;
        final Runnable done;
        int index;
        int lastRingY = Integer.MIN_VALUE;

        Job(String id, ServerLevel level, List<Place> places, int perTick, double cx, double cz, float radius, Runnable done) {
            this.id = id;
            this.level = level;
            this.places = places;
            this.perTick = perTick;
            this.cx = cx;
            this.cz = cz;
            this.radius = radius;
            this.done = done;
        }
    }

    private static final List<Job> JOBS = new ArrayList<>();
    /** Flags: tell the clients, but do not wake the neighbours (two-block furniture is placed half by half). */
    public static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    /**
     * Starts building. The places are sorted from the bottom up (then from the centre out); {@code perTick}
     * blocks a tick, 0 = everything at once.
     */
    public static void start(String id, ServerLevel level, List<Place> places, int perTick, double cx, double cz, float radius, Runnable done) {
        JOBS.removeIf(j -> j.id.equals(id));
        List<Place> sorted = new ArrayList<>(places);
        sorted.sort((a, b) -> {
            int c = Integer.compare(a.pos().getY(), b.pos().getY());
            if (c != 0) {
                return c;
            }
            double da = sq(a.pos().getX() + 0.5 - cx) + sq(a.pos().getZ() + 0.5 - cz);
            double db = sq(b.pos().getX() + 0.5 - cx) + sq(b.pos().getZ() + 0.5 - cz);
            return Double.compare(da, db);
        });
        Job job = new Job(id, level, sorted, perTick <= 0 ? Integer.MAX_VALUE : perTick, cx, cz, radius, done);
        JOBS.add(job);
        level.playSound(null, cx, sorted.isEmpty() ? 0 : sorted.get(0).pos().getY(), cz, ModSounds.BUILD_START, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    public static boolean busy(String id) {
        for (Job j : JOBS) {
            if (j.id.equals(id)) {
                return true;
            }
        }
        return false;
    }

    public static boolean anyBusy() {
        return !JOBS.isEmpty();
    }

    private static double sq(double v) {
        return v * v;
    }

    public static void tick(MinecraftServer server) {
        if (JOBS.isEmpty()) {
            return;
        }
        List<Job> finished = new ArrayList<>();
        for (Iterator<Job> it = JOBS.iterator(); it.hasNext(); ) {
            Job job = it.next();
            int end = (int) Math.min(job.places.size(), (long) job.index + job.perTick);
            int sparks = 0;
            for (; job.index < end; job.index++) {
                Place p = job.places.get(job.index);
                BlockState now = job.level.getBlockState(p.pos());
                if (now != p.state()) {
                    job.level.setBlock(p.pos(), p.state(), FLAGS);
                    if (!p.state().isAir() && sparks < 5 && job.level.getRandom().nextInt(6) == 0) {
                        sparks++;
                        job.level.sendParticles(ParticleTypes.END_ROD, p.pos().getX() + 0.5, p.pos().getY() + 0.5, p.pos().getZ() + 0.5, 2, 0.3,
                                0.3, 0.3, 0.02);
                    }
                }
                int y = p.pos().getY();
                if (y != job.lastRingY) {
                    job.lastRingY = y;
                    Fx.ring(job.level, job.cx, y + 0.5, job.cz, job.radius);
                }
            }
            if (job.level.getGameTime() % 4 == 0 && job.index < job.places.size()) {
                BlockPos at = job.places.get(job.index).pos();
                job.level.playSound(null, at, ModSounds.BUILD_TICK, SoundSource.BLOCKS, 0.5F, 0.8F + job.level.getRandom().nextFloat() * 0.5F);
            }
            if (job.index >= job.places.size()) {
                it.remove();
                if (!job.places.isEmpty()) {
                    BlockPos last = job.places.get(job.places.size() - 1).pos();
                    job.level.playSound(null, job.cx, last.getY(), job.cz, ModSounds.BUILD_DONE, SoundSource.BLOCKS, 1.0F, 1.0F);
                }
                finished.add(job);
            }
        }
        // the end of a job may start the next one: run them out of the loop
        for (Job job : finished) {
            if (job.done != null) {
                job.done.run();
            }
        }
    }
}
