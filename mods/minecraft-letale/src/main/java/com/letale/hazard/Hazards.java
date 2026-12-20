package com.letale.hazard;

import com.letale.mob.Mobs;
import com.letale.run.Runs;
import com.letale.server.ModRules;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** What all the dangers of the world share. */
public final class Hazards {
    private Hazards() {
    }

    /** A player the dangers can hit now (alive, playing, not lying in the cinematic, rule on). */
    public static boolean exposed(ServerPlayer p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator() && !Runs.safe(p) && ModRules.on(p.level().getServer(), ModRules.HAZARDS);
    }

    /** The first minutes of an attempt are the worst. */
    public static boolean early(ServerLevel level) {
        return Mobs.early(level);
    }

    /** A fire, lava or a lit campfire within {@code r} blocks (warm, and it burns leeches off). */
    public static boolean nearFire(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos at, int r) {
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(at.offset(-r, -1, -r), at.offset(r, 1, r))) {
            net.minecraft.world.level.block.state.BlockState s = level.getBlockState(pos);
            if (s.is(net.minecraft.tags.BlockTags.FIRE) || s.is(net.minecraft.world.level.block.Blocks.LAVA)
                    || (s.is(net.minecraft.tags.BlockTags.CAMPFIRES) && s.getValue(net.minecraft.world.level.block.CampfireBlock.LIT))) {
                return true;
            }
        }
        return false;
    }

    /** Good news, in green. */
    public static void relief(ServerPlayer p, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable(key, args).withStyle(ChatFormatting.GREEN));
    }

    /** Something funny or odd that happens to you, in yellow. */
    public static void note(ServerPlayer p, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable(key, args).withStyle(ChatFormatting.YELLOW));
    }

    public static void warn(ServerPlayer p, String key, Object... args) {
        p.sendOverlayMessage(Component.translatable(key, args).withStyle(ChatFormatting.RED));
    }
}
