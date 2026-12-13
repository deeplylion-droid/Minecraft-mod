package com.naufraghi.escape;

import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.wreck.WreckData;
import com.naufraghi.wreck.WreckLayout;
import com.naufraghi.wreck.WreckMask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The rocks the wreck's bow is stuck on: two powder kegs blowing up there within a few seconds of each
 * other break them, and the ship floats free. One keg alone only cracks them.
 */
public final class Reef {
    private Reef() {
    }

    /** How far from the bow (at the waterline) a keg counts, across and up or down. */
    public static final double REACH = 10.0;
    public static final double REACH_Y = 7.0;
    /** How many kegs, within how many ticks. */
    public static final int NEED = 2;
    public static final int WINDOW = 120;
    /** The radius of rock that goes (template blocks round the bow point, as the reef was built). */
    public static final double CLEAR = 11.5;

    private static final List<Long> BLASTS = new ArrayList<>();

    /** The bow point of the wreck in the world (at the waterline, in front of the stem), if there is a wreck. */
    public static @Nullable Vec3 bow(ServerLevel level) {
        WreckData wd = WreckData.get(level.getServer());
        if (!wd.placed) {
            return null;
        }
        BlockPos p = WreckMask.toWorld(wd.origin(), wd.rot(), WreckLayout.STEM_X, WreckLayout.WATERLINE, WreckLayout.CENTRE_Z);
        return Vec3.atCenterOf(p);
    }

    public static void kegExploded(ServerLevel level, Vec3 at, @Nullable Entity by) {
        Vec3 bow = bow(level);
        if (bow == null) {
            return;
        }
        double h = Math.hypot(at.x - bow.x, at.z - bow.z);
        if (h > REACH || Math.abs(at.y - bow.y) > REACH_Y) {
            return;
        }
        EscapeData data = EscapeData.get(level.getServer());
        long now = level.getGameTime();
        BLASTS.removeIf(t -> now - t > WINDOW || t > now);
        BLASTS.add(now);
        Naufraghi.LOGGER.info("A powder keg blew up {} blocks from the wreck's bow ({} in {} ticks)", String.format("%.1f", h), BLASTS.size(), WINDOW);
        if (data.reef) {
            return;
        }
        if (BLASTS.size() >= NEED) {
            blow(level, data);
            BLASTS.clear();
        } else {
            for (ServerPlayer p : level.players()) {
                if (p.position().distanceTo(bow) < 64) {
                    p.sendOverlayMessage(Component.translatable("naufraghi.reef.crack"));
                }
            }
            level.playSound(null, bow.x, bow.y, bow.z, ModSounds.WRECK_CRUNCH, SoundSource.BLOCKS, 2.0F, 0.6F);
        }
    }

    /** Breaks the rocks round the bow: the ship is free. */
    public static void blow(ServerLevel level, EscapeData data) {
        WreckData wd = WreckData.get(level.getServer());
        if (!wd.placed) {
            return;
        }
        int sea = level.getSeaLevel() - 1;
        int y0 = wd.origin().getY();
        int removed = 0;
        for (int tx = WreckLayout.STEM_X - 14; tx <= WreckLayout.STEM_X + 14; tx++) {
            for (int tz = WreckLayout.CENTRE_Z - 14; tz <= WreckLayout.CENTRE_Z + 14; tz++) {
                double bx = tx - 58.5;
                double bz = (tz - WreckLayout.CENTRE_Z) * 1.2;
                if (Math.sqrt(bx * bx + bz * bz) > CLEAR) {
                    continue;
                }
                BlockPos w = WreckMask.toWorld(wd.origin(), wd.rot(), tx, 0, tz);
                for (int y = sea - 7; y <= sea + 5; y++) {
                    int ty = y - y0;
                    if (ty >= 0 && ty < WreckLayout.SIZE_Y && WreckMask.solid(tx, ty, tz)) {
                        continue;
                    }
                    BlockPos p = new BlockPos(w.getX(), y, w.getZ());
                    BlockState s = level.getBlockState(p);
                    if (!isRock(s)) {
                        continue;
                    }
                    level.setBlock(p, y <= sea ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    removed++;
                    if (level.getRandom().nextInt(4) == 0) {
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                                10, 0.5, 0.5, 0.5, 0.4);
                    }
                }
            }
        }
        Vec3 bow = bow(level);
        if (bow != null) {
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, bow.x, bow.y + 1, bow.z, 2, 2.0, 1.0, 2.0, 0.0);
            level.sendParticles(ParticleTypes.SPLASH, bow.x, bow.y + 1, bow.z, 200, 5.0, 1.5, 5.0, 0.6);
            level.sendParticles(ParticleTypes.CLOUD, bow.x, bow.y + 2, bow.z, 40, 4.0, 2.0, 4.0, 0.1);
            level.playSound(null, bow.x, bow.y, bow.z, ModSounds.REEF_BLAST, SoundSource.BLOCKS, 6.0F, 0.7F);
            level.playSound(null, bow.x, bow.y, bow.z, ModSounds.SHIP_FREE, SoundSource.BLOCKS, 4.0F, 0.8F);
            for (ServerPlayer p : level.players()) {
                double d = p.position().distanceTo(bow);
                if (d < 96) {
                    com.naufraghi.net.Net.shake(p, 40, (float) Mth.clamp(3.0 - d / 30.0, 0.6, 3.0));
                }
            }
        }
        data.reef = true;
        data.setDirty();
        Naufraghi.LOGGER.info("The reef round the wreck's bow is blown away ({} blocks of rock)", removed);
        Escape.tobiaSays(level, com.naufraghi.tobia.Pictos.reefBlown(), com.naufraghi.entity.Tobia.WAVE);
    }

    private static boolean isRock(BlockState s) {
        // what Wreck.reef builds the reef with
        return s.is(Blocks.STONE) || s.is(Blocks.ANDESITE) || s.is(Blocks.TUFF) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE);
    }
}
