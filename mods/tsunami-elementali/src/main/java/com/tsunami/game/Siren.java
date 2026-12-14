package com.tsunami.game;

import com.tsunami.ModSounds;
import com.tsunami.block.LitBlock;
import com.tsunami.block.ModBlocks;
import com.tsunami.bunker.Layout;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The alarm: the sirens on the platform light up and wail from 20 seconds before the titan until it hits the ground. */
public final class Siren {
    private Siren() {
    }

    private static boolean on;
    /** Game time of the next wail (one wail of the siren lasts 5.4 seconds). */
    private static long next;
    public static final int WAIL = 108;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!on) {
                return;
            }
            TsunamiData d = TsunamiData.get(server);
            ServerLevel level = server.overworld();
            long now = level.getGameTime();
            if (d.phase != Phase.CALM && d.phase != Phase.TITAN) {
                stop(level, d);
                return;
            }
            if (now >= next) {
                next = now + WAIL;
                for (int[] s : Layout.SIRENS) {
                    BlockPos p = Layout.world(d.centre(), d.facing, s[0], s[1], s[2]);
                    level.playSound(null, p, ModSounds.SIREN, SoundSource.BLOCKS, 4.0F, 1.0F);
                }
            }
        });
    }

    public static void start(ServerLevel level, TsunamiData d) {
        on = true;
        next = level.getGameTime();
        light(level, d, true);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.translatable("tsunami.alarm", d.element().title()));
        }
    }

    public static void stop(ServerLevel level, TsunamiData d) {
        if (on) {
            on = false;
            light(level, d, false);
        }
    }

    private static void light(ServerLevel level, TsunamiData d, boolean lit) {
        for (int[] s : Layout.SIRENS) {
            BlockPos p = Layout.world(d.centre(), d.facing, s[0], s[1], s[2]);
            BlockState st = level.getBlockState(p);
            if (st.is(ModBlocks.SIREN)) {
                level.setBlock(p, st.setValue(LitBlock.LIT, lit), Block.UPDATE_CLIENTS);
            }
        }
    }
}
