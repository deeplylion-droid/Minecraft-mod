package com.prigioni.net;

import com.prigioni.data.Side;
import com.prigioni.prison.Census;
import com.prigioni.prison.Prison;
import com.prigioni.prison.PrisonData;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Sends the state of the two prisons to every client: at once when something changed, and every two seconds anyway. */
public final class Sync {
    private Sync() {
    }

    public static final int ALARM = 1;
    public static final int RIOT = 2;
    public static final int RAID = 4;
    public static final int BUILDING = 8;
    public static final int FIRE = 16;
    public static final int BOSS = 32;
    public static final int BUS = 64;
    public static final int RUINED = 128;

    private static boolean dirty = true;
    private static int timer;

    public static void dirty() {
        dirty = true;
    }

    public static void tick(MinecraftServer server) {
        if (++timer < 40 && !dirty) {
            return;
        }
        if (timer < 5) {
            return;
        }
        timer = 0;
        dirty = false;
        Net.State s = build(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, Net.State.TYPE)) {
                ServerPlayNetworking.send(p, s);
            }
        }
    }

    public static void sendTo(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, Net.State.TYPE)) {
            ServerPlayNetworking.send(player, build(player.level().getServer()));
        }
    }

    public static Net.State build(MinecraftServer server) {
        PrisonData data = PrisonData.get(server);
        long now = server.overworld().getGameTime();
        List<Integer> tiers = new ArrayList<>();
        List<Long> cash = new ArrayList<>();
        List<Long> earned = new ArrayList<>();
        List<Integer> prisoners = new ArrayList<>();
        List<Integer> capacity = new ArrayList<>();
        List<Integer> supers = new ArrayList<>();
        List<Integer> anger = new ArrayList<>();
        List<Integer> flags = new ArrayList<>();
        List<Float> progress = new ArrayList<>();
        List<Integer> eta = new ArrayList<>();
        List<Integer> guards = new ArrayList<>();
        for (Side side : Side.ALL) {
            Prison p = data.prison(side);
            tiers.add(p.tier);
            cash.add(p.cash);
            earned.add(p.earned);
            prisoners.add(p.occupied() + p.occupiedSupers());
            capacity.add(p.cells.size());
            supers.add(p.supers.size());
            anger.add(Math.round(p.anger));
            int f = 0;
            if (p.alarmUntil > now) {
                f |= ALARM;
            }
            if (p.rioting) {
                f |= RIOT;
            }
            if (p.raidUntil > now) {
                f |= RAID;
            }
            if (p.building()) {
                f |= BUILDING;
            }
            if (Census.fires(side) > 0) {
                f |= FIRE;
            }
            if (p.boss != null) {
                f |= BOSS;
            }
            if (p.busCount > 0) {
                f |= BUS;
            }
            if (p.tier == 0) {
                f |= RUINED;
            }
            flags.add(f);
            progress.add(p.building() ? com.prigioni.prison.Prisons.buildProgress(side) : -1.0F);
            eta.add(com.prigioni.vehicle.Transfers.eta(server, side));
            guards.add(Census.guards(side) * 1000 + Census.armed(side));
        }
        return new Net.State(data.built, data.origin, data.facing.get2DDataValue(), tiers, cash, earned, prisoners, capacity, supers, anger, flags, progress,
                eta, guards);
    }
}
