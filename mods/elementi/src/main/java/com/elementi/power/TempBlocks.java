package com.elementi.power;

import com.elementi.ModSounds;
import com.elementi.rule.Bodies;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The earth that rises and after a while crumbles: what was there before comes back. */
public final class TempBlocks {
    private TempBlocks() {
    }

    private static final class Temp {
        final ResourceKey<Level> dimension;
        final BlockPos pos;
        final BlockState block;
        final long at;
        final long until;
        /** What was there (null = it has not risen yet). */
        BlockState before;
        int tries;

        Temp(ResourceKey<Level> dimension, BlockPos pos, BlockState block, long at, long until) {
            this.dimension = dimension;
            this.pos = pos;
            this.block = block;
            this.at = at;
            this.until = until;
        }
    }

    private static final List<Temp> TEMPS = new ArrayList<>();

    /** The mix of the wall: lumps, roots, a stone here and there. */
    public static BlockState earth(ServerLevel level) {
        int i = level.getRandom().nextInt(12);
        return (i < 5 ? Blocks.COARSE_DIRT : i < 8 ? Blocks.ROOTED_DIRT : i < 10 ? Blocks.PACKED_MUD : Blocks.MOSSY_COBBLESTONE).defaultBlockState();
    }

    /** {@code block} comes up at {@code pos} in {@code delay} ticks and crumbles at {@code until} (game time). */
    public static void raise(ServerLevel level, BlockPos pos, BlockState block, int delay, long until) {
        TEMPS.add(new Temp(level.dimension(), pos.immutable(), block, level.getGameTime() + delay, until));
    }

    public static boolean free(ServerLevel level, BlockPos pos) {
        BlockState there = level.getBlockState(pos);
        return level.isInWorldBounds(pos) && there.canBeReplaced() && !there.hasBlockEntity();
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(TempBlocks::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(TempBlocks::clear);
    }

    private static void tick(MinecraftServer server) {
        if (TEMPS.isEmpty()) {
            return;
        }
        BlockPos crumbled = null;
        ServerLevel where = null;
        for (Iterator<Temp> it = TEMPS.iterator(); it.hasNext(); ) {
            Temp t = it.next();
            ServerLevel level = server.getLevel(t.dimension);
            if (level == null) {
                it.remove();
                continue;
            }
            long now = level.getGameTime();
            if (t.before == null) {
                if (now < t.at) {
                    continue;
                }
                if (!level.isLoaded(t.pos) || !free(level, t.pos)) {
                    it.remove();
                    continue;
                }
                // not inside somebody: he is lifted, and the block waits a moment
                List<LivingEntity> inside = level.getEntitiesOfClass(LivingEntity.class, new AABB(t.pos).deflate(0.05), LivingEntity::isAlive);
                if (!inside.isEmpty()) {
                    if (++t.tries > 12) {
                        it.remove();
                        continue;
                    }
                    if (t.tries == 1) {
                        for (LivingEntity e : inside) {
                            e.setDeltaMovement(e.getDeltaMovement().x * 0.5, 0.55, e.getDeltaMovement().z * 0.5);
                            Bodies.sync(e);
                        }
                    }
                    continue;
                }
                t.before = level.getBlockState(t.pos);
                level.setBlock(t.pos, t.block, Block.UPDATE_ALL);
                // along its edges, where there is light (inside the block they would be black)
                for (int i = 0; i < 4; i++) {
                    double side = i < 2 ? 0.56 : -0.56;
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, t.block), t.pos.getX() + 0.5 + (i % 2 == 0 ? side : 0.0), t.pos.getY() + 0.35, t.pos.getZ() + 0.5 + (i % 2 == 0 ? 0.0 : side),
                            3, i % 2 == 0 ? 0.0 : 0.3, 0.2, i % 2 == 0 ? 0.3 : 0.0, 0.08);
                }
            } else if (now >= t.until) {
                if (!level.isLoaded(t.pos)) {
                    continue; // nobody is there: it crumbles when somebody comes back
                }
                crumble(level, t, true);
                crumbled = t.pos;
                where = level;
                it.remove();
            }
        }
        if (where != null && where.getGameTime() % 4 == 0) {
            where.playSound(null, crumbled, ModSounds.CRUMBLE, SoundSource.BLOCKS, 0.8F, 0.9F + where.getRandom().nextFloat() * 0.2F);
        }
    }

    private static void crumble(ServerLevel level, Temp t, boolean seen) {
        if (level.getBlockState(t.pos) != t.block) {
            return;
        }
        level.setBlock(t.pos, t.before, Block.UPDATE_ALL);
        if (seen) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, t.block), t.pos.getX() + 0.5, t.pos.getY() + 0.5, t.pos.getZ() + 0.5, 22, 0.35, 0.35, 0.35, 0.05);
        }
    }

    /** Everything goes back as it was, now. */
    public static void clear(MinecraftServer server) {
        for (Temp t : TEMPS) {
            ServerLevel level = server.getLevel(t.dimension);
            if (level != null && t.before != null && level.isLoaded(t.pos)) {
                crumble(level, t, false);
            }
        }
        TEMPS.clear();
    }
}
