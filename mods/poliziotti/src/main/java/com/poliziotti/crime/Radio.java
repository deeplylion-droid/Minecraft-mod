package com.poliziotti.crime;

import com.poliziotti.ModSounds;
import com.poliziotti.data.ModData;
import com.poliziotti.entity.Crook;
import com.poliziotti.item.ModItems;
import com.poliziotti.net.Net;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

/**
 * The radios. When a crime starts, the cops with the golden radio hear it at once with the exact place (and an
 * arrow); the ones with the tin cans hear it 5-10 seconds later, crackling, and only roughly which way.
 */
public final class Radio {
    private Radio() {
    }

    /** "Backup needed" (the cop used the radio). */
    public static final int BACKUP = 100;

    private record Pending(UUID cop, long at, Net.Alert alert) {
    }

    private static final List<Pending> PENDING = new ArrayList<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Radio::tick);
    }

    public static boolean has(ServerPlayer p, Item radio) {
        return p.getInventory().contains(s -> s.is(radio));
    }

    /** A crook has just started its crime. */
    public static void alert(ServerLevel level, Crook crook) {
        send(level, crook.crime().ordinal(), crook.position(), null);
    }

    /** A cop calls for help. */
    public static void backup(ServerPlayer caller) {
        send((ServerLevel) caller.level(), BACKUP, caller.position(), caller);
    }

    private static void send(ServerLevel level, int what, Vec3 at, ServerPlayer except) {
        long now = level.getGameTime();
        for (ServerPlayer p : level.players()) {
            if (p == except || !ModData.isCop(p) || !ServerPlayNetworking.canSend(p, Net.Alert.TYPE)) {
                continue;
            }
            if (has(p, ModItems.GOLDEN_RADIO)) {
                ServerPlayNetworking.send(p, new Net.Alert(what, at.x, at.y, at.z, true));
            } else if (has(p, ModItems.TIN_CAN_PHONE)) {
                long delay = 100 + level.getRandom().nextInt(100);
                PENDING.add(new Pending(p.getUUID(), now + delay, new Net.Alert(what, at.x, at.y, at.z, false)));
            }
        }
    }

    private static void tick(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        long now = server.overworld().getGameTime();
        Iterator<Pending> it = PENDING.iterator();
        while (it.hasNext()) {
            Pending p = it.next();
            if (now < p.at()) {
                continue;
            }
            it.remove();
            ServerPlayer cop = server.getPlayerList().getPlayer(p.cop());
            if (cop != null && has(cop, ModItems.TIN_CAN_PHONE) && ServerPlayNetworking.canSend(cop, Net.Alert.TYPE)) {
                ServerPlayNetworking.send(cop, p.alert());
            }
        }
        if (PENDING.size() > 200) {
            PENDING.subList(0, PENDING.size() - 200).clear();
        }
    }
}
