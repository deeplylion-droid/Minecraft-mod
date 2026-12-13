package com.naufraghi.escape;

import com.naufraghi.Naufraghi;
import com.naufraghi.block.LighthouseLampBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The old lighthouse: its great lamp burns coal from when it is lit till the next sunrise, and while it
 * burns its beam turns over the sea. It is how the wreck finds the way out between the reefs at night.
 */
public final class Lighthouse {
    private Lighthouse() {
    }

    /** Day ticks of the night (from sunset to sunrise) in the overworld clock. */
    public static final int NIGHT_FROM = 12500;
    public static final int NIGHT_TO = 23500;

    /** The time of day, 0..23999. */
    public static int timeOfDay(Level level) {
        return (int) Math.floorMod(level.getOverworldClockTime(), 24000L);
    }

    public static boolean daylight(Level level) {
        int t = timeOfDay(level);
        return t < NIGHT_FROM || t >= NIGHT_TO;
    }

    public static boolean night(Level level) {
        return !daylight(level);
    }

    /** Ticks until the next sunrise (at least a second). */
    public static int ticksToMorning(Level level) {
        int t = timeOfDay(level);
        int left = t < NIGHT_TO ? NIGHT_TO - t : 24000 - t + NIGHT_TO;
        return Math.max(20, left);
    }

    /** Lights the lamp at {@code pos}: it burns till the next sunrise. */
    public static void light(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(LighthouseLampBlock.LIT, true), Block.UPDATE_ALL);
        int left = ticksToMorning(level);
        level.scheduleTick(pos, state.getBlock(), left);
        EscapeData data = EscapeData.get(level.getServer());
        if (!data.lampEver) {
            Escape.tobiaSays(level, com.naufraghi.tobia.Pictos.lighthouseLit(), com.naufraghi.entity.Tobia.NOD);
        }
        data.lamp = pos.asLong();
        data.lampUntil = level.getGameTime() + left;
        data.lampEver = true;
        data.setDirty();
        Naufraghi.LOGGER.info("The lighthouse lamp at {} is lit for {} ticks", pos.toShortString(), left);
    }

    /** The lamp is still lit when its time was up (the night came back): it burns till the next sunrise. */
    public static void burnOn(ServerLevel level, BlockPos pos) {
        EscapeData data = EscapeData.get(level.getServer());
        data.lamp = pos.asLong();
        data.lampUntil = level.getGameTime() + ticksToMorning(level);
        data.setDirty();
    }

    /** Whether the lamp burns now (from what was saved, so it works while its chunk is not loaded). */
    public static boolean burning(ServerLevel level) {
        EscapeData data = EscapeData.get(level.getServer());
        return data.lamp != EscapeData.NONE && level.getGameTime() < data.lampUntil;
    }
}
