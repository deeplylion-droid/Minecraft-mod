package com.tsunami.bunker;

import com.tsunami.ModSounds;
import com.tsunami.data.ModData;
import com.tsunami.data.Trip;
import com.tsunami.game.TsunamiData;
import com.tsunami.net.Net;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

/**
 * The elevator: a beam of light in the shaft at the centre. Jump (or sneak) on its pad, or press the arrows
 * of a panel: the beam takes you to the floor above (or below). The server only says where and when;
 * the rider's client moves the rider and everybody sees the beam.
 */
public final class Elevator {
    private Elevator() {
    }

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Elevator.TYPE, (payload, ctx) -> ctx.server().execute(() -> {
            ServerPlayer p = ctx.player();
            if (onPad(p)) {
                ride(p, payload.dir());
            }
        }));
        ServerTickEvents.END_SERVER_TICK.register(Elevator::tick);
    }

    /** The deepest floor the elevator reaches now. */
    public static int deepest(TsunamiData d) {
        for (int f = Layout.DEEPEST; f >= 1; f--) {
            Upgrade u = Upgrade.digs(f);
            if (u != null && d.has(u)) {
                return f;
            }
        }
        return 0;
    }

    /** Standing in the shaft, on the elevator's pad of a floor. */
    public static boolean onPad(ServerPlayer p) {
        TsunamiData d = TsunamiData.get(p.level().getServer());
        if (!d.bunker || p.level() != p.level().getServer().overworld()) {
            return false;
        }
        double dx = p.getX() - (d.cx + 0.5);
        double dz = p.getZ() - (d.cz + 0.5);
        if (dx * dx + dz * dz > 1.8 * 1.8) {
            return false;
        }
        int floor = Layout.floorOf(p.getY() - d.base);
        return floor >= 0 && Math.abs(p.getY() - (d.base + Layout.feet(floor))) < 1.2;
    }

    /** A panel's arrow: +1 up, -1 down (from where the player stands). */
    public static void panel(ServerPlayer p, BlockPos pos, int dir) {
        ride(p, dir);
    }

    public static void ride(ServerPlayer p, int dir) {
        MinecraftServer server = p.level().getServer();
        TsunamiData d = TsunamiData.get(server);
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        if (!d.bunker) {
            return;
        }
        Trip old = p.getAttached(ModData.TRIP);
        if (old != null && old.active(now)) {
            return;
        }
        if (!d.has(Upgrade.ASCENSORE)) {
            p.sendOverlayMessage(Component.translatable("tsunami.elevator.none").withStyle(ChatFormatting.RED));
            level.playSound(null, p.blockPosition(), ModSounds.KEYPAD_ERROR, SoundSource.BLOCKS, 0.8F, 1.0F);
            return;
        }
        int floor = Layout.floorOf(p.getY() - d.base);
        if (floor < 0) {
            return;
        }
        int to = dir > 0 ? floor - 1 : floor + 1;
        if (to < 0 || to > deepest(d)) {
            p.sendOverlayMessage(Component.translatable(to < 0 ? "tsunami.elevator.top" : "tsunami.elevator.bottom").withStyle(ChatFormatting.YELLOW));
            level.playSound(null, p.blockPosition(), ModSounds.KEYPAD_ERROR, SoundSource.BLOCKS, 0.6F, 1.2F);
            return;
        }
        int fromY = d.base + Layout.feet(floor);
        int toY = d.base + Layout.feet(to);
        int ticks = (int) (16 + 2.5 * Math.abs(toY - fromY));
        p.setAttached(ModData.TRIP, new Trip(d.cx + 0.5, d.cz + 0.5, fromY, toY, now + 2, ticks));
        level.playSound(null, d.cx + 0.5, fromY + 1.0, d.cz + 0.5, ModSounds.ELEVATOR, SoundSource.BLOCKS, 1.0F, dir > 0 ? 1.1F : 0.9F);
        p.sendOverlayMessage(Component.translatable("tsunami.elevator.to", Component.translatable("tsunami.floor." + to)));
    }

    private static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Trip t = p.getAttached(ModData.TRIP);
            if (t == null) {
                continue;
            }
            if (t.active(now)) {
                p.fallDistance = 0.0F;
                if (now == t.start() + t.ticks()) {
                    level.playSound(null, t.x(), t.to() + 1.0, t.z(), ModSounds.ELEVATOR_ARRIVE, SoundSource.BLOCKS, 1.0F, 1.0F);
                }
            } else {
                p.removeAttached(ModData.TRIP);
            }
        }
    }

    /** Is the player riding the beam now (the pads let them through, the server does not kick them for flying)? */
    public static boolean riding(net.minecraft.world.entity.player.Player p) {
        Trip t = p.getAttached(ModData.TRIP);
        return t != null && t.active(p.level().getGameTime());
    }
}
