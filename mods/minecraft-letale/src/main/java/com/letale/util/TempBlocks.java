package com.letale.util;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Blocks that go away by themselves: the spiders' cobwebs. */
public final class TempBlocks {
    private TempBlocks() {
    }

    private record Temp(ResourceKey<Level> dimension, BlockPos pos, BlockState state, long until) {
    }

    private static final List<Temp> TEMPS = new ArrayList<>();

    /** A cobweb at {@code pos} (if there is room) for {@code ticks}. */
    public static void web(ServerLevel level, BlockPos pos, int ticks) {
        BlockState there = level.getBlockState(pos);
        if (!there.canBeReplaced() || !there.getFluidState().isEmpty()) {
            return;
        }
        level.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
        TEMPS.add(new Temp(level.dimension(), pos.immutable(), Blocks.COBWEB.defaultBlockState(), level.getGameTime() + ticks));
    }

    /** Removes every temporary block now (a new attempt). */
    public static void clearAll(net.minecraft.server.MinecraftServer server) {
        for (Temp t : TEMPS) {
            ServerLevel level = server.getLevel(t.dimension());
            if (level != null && level.isLoaded(t.pos()) && level.getBlockState(t.pos()) == t.state()) {
                level.removeBlock(t.pos(), false);
            }
        }
        TEMPS.clear();
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (TEMPS.isEmpty() || server.getTickCount() % 10 != 0) {
                return;
            }
            Iterator<Temp> it = TEMPS.iterator();
            while (it.hasNext()) {
                Temp t = it.next();
                ServerLevel level = server.getLevel(t.dimension());
                if (level == null) {
                    it.remove();
                    continue;
                }
                if (level.getGameTime() < t.until()) {
                    continue;
                }
                if (level.isLoaded(t.pos()) && level.getBlockState(t.pos()) == t.state()) {
                    level.removeBlock(t.pos(), false);
                }
                it.remove();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(TempBlocks::clearAll);
    }
}
