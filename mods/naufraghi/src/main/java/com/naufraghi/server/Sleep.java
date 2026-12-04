package com.naufraghi.server;

import com.naufraghi.data.ModData;
import com.naufraghi.entity.Hammock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Sleeping in hammocks: when enough of the castaways (the vanilla sleeping percentage) lie in their
 * hammocks by night for five seconds, the night passes as with beds, the weather clears and they
 * wake a little rested. The last hammock one lay in is home: one comes back there after dying.
 */
public final class Sleep {
    private Sleep() {
    }

    private static int asleep;
    private static int lastShown = -1;

    public static void lieDown(ServerPlayer player, Hammock hammock) {
        player.setAttached(ModData.HOME, hammock.blockPosition());
        boolean night = player.level().isDarkOutside() || player.level().isThundering();
        player.sendOverlayMessage(Component.translatable(night ? "naufraghi.hammock.night" : "naufraghi.hammock.day"));
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % 10 != 4) {
            return;
        }
        List<ServerPlayer> players = new ArrayList<>(level.players());
        players.removeIf(p -> p.isSpectator());
        int sleepers = 0;
        for (ServerPlayer p : players) {
            if (p.getVehicle() instanceof Hammock || p.isSleeping()) {
                sleepers++;
            }
        }
        boolean night = level.isDarkOutside() || level.isThundering();
        if (sleepers == 0 || !night || com.naufraghi.server.Storm.raging(level)) {
            asleep = 0;
            lastShown = -1;
            return;
        }
        int percentage = level.getGameRules().get(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
        int needed = Math.max(1, (int) Math.ceil(players.size() * percentage / 100.0));
        if (sleepers != lastShown) {
            lastShown = sleepers;
            Component msg = Component.translatable("naufraghi.hammock.sleeping", sleepers, needed).withStyle(ChatFormatting.GRAY);
            for (ServerPlayer p : players) {
                p.sendOverlayMessage(msg);
            }
        }
        if (sleepers < needed) {
            asleep = 0;
            return;
        }
        asleep += 10;
        if (asleep < 100) {
            return;
        }
        asleep = 0;
        lastShown = -1;
        Optional<Holder<WorldClock>> clock = level.dimensionType().defaultClock();
        if (level.getGameRules().get(GameRules.ADVANCE_TIME) && clock.isPresent()) {
            level.getServer().clockManager().moveToTimeMarker(clock.get(), ClockTimeMarkers.WAKE_UP_FROM_SLEEP);
        }
        if (level.getGameRules().get(GameRules.ADVANCE_WEATHER) && level.isRaining()) {
            level.resetWeatherCycle();
        }
        for (ServerPlayer p : players) {
            if (p.getVehicle() instanceof Hammock) {
                p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
                p.heal(4.0F);
                p.sendOverlayMessage(Component.translatable("naufraghi.hammock.morning").withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** After dying: back to the hammock, if it is still there. */
    public static void respawn(ServerPlayer player) {
        BlockPos home = player.getAttached(ModData.HOME);
        if (home == null || !(player.level() instanceof ServerLevel level) || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return;
        }
        List<Hammock> there = level.getEntitiesOfClass(Hammock.class, new net.minecraft.world.phys.AABB(home).inflate(2.0));
        if (there.isEmpty()) {
            if (level.isLoaded(home)) {
                player.removeAttached(ModData.HOME);
                player.sendSystemMessage(Component.translatable("naufraghi.hammock.gone").withStyle(ChatFormatting.GRAY));
            } else {
                // too far to know: go there anyway
                player.teleportTo(home.getX() + 0.5, home.getY() + 0.3, home.getZ() + 0.5);
            }
            return;
        }
        Hammock h = there.get(0);
        Vec3 at = h.getDismountLocationForPassenger(player);
        player.teleportTo(at.x, at.y, at.z);
    }
}
