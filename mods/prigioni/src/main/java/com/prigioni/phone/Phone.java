package com.prigioni.phone;

import com.prigioni.ModSounds;
import com.prigioni.block.SecurityCameraBlock;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.event.Bosses;
import com.prigioni.event.Finale;
import com.prigioni.event.Fires;
import com.prigioni.event.Raids;
import com.prigioni.net.Net;
import com.prigioni.prison.Census;
import com.prigioni.prison.PrisonData;
import com.prigioni.prison.Prisons;
import com.prigioni.vehicle.Transfers;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The director's phone, server side: each app is a number (the client's buttons). Bus of prisoners (or the
 * plane at the pyramid), prank calls to the rival, the cameras, the fire brigade, the tip-off to the mafia, and
 * the answer to a boss's offer.
 */
public final class Phone {
    private Phone() {
    }

    public static final int APP_BUS = 0;
    public static final int APP_CALL = 1;
    public static final int APP_CAMERAS = 2;
    public static final int APP_FIRE = 3;
    public static final int APP_TIP = 4;
    public static final int APP_BOSS = 5;
    public static final int APP_PLANE = 6;

    /** Prank calls: one every 20 seconds at most. */
    private static final Map<UUID, Long> LAST_CALL = new HashMap<>();

    public static void handle(ServerPlayer sp, Net.PhoneAction a) {
        Side side = ModData.directorSide(sp);
        if (side == null) {
            Prisons.denied(sp, "prigioni.phone.not_director");
            return;
        }
        MinecraftServer server = sp.level().getServer();
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.PHONE_TAP, SoundSource.PLAYERS, 0.4F, 1.0F);
        switch (a.app()) {
            case APP_BUS -> Transfers.bus(server, side, Math.max(1, Math.min(Transfers.BUS_SEATS, a.number())), sp);
            case APP_PLANE -> Finale.plane(server, side, sp);
            case APP_CALL -> prank(sp, side, a.text(), a.text2());
            case APP_CAMERAS -> cameras(sp, side);
            case APP_FIRE -> Fires.callBrigade(sp, side);
            case APP_TIP -> tip(sp, side);
            case APP_BOSS -> Bosses.answer(sp, a.number() == 1);
            default -> {
            }
        }
    }

    private static void prank(ServerPlayer sp, Side side, String name, String message) {
        long now = sp.level().getGameTime();
        Long last = LAST_CALL.get(sp.getUUID());
        if (last != null && now - last < 400) {
            Prisons.denied(sp, "prigioni.phone.wait");
            return;
        }
        LAST_CALL.put(sp.getUUID(), now);
        String caller = name.isBlank() ? "???" : name.strip();
        String text = message.strip();
        int sent = 0;
        for (ServerPlayer d : Prisons.directors(sp.level().getServer(), side.other())) {
            if (ServerPlayNetworking.canSend(d, Net.Call.TYPE)) {
                ServerPlayNetworking.send(d, new Net.Call(caller, text));
                d.level().playSound(null, d.getX(), d.getY(), d.getZ(), ModSounds.PHONE_RING, SoundSource.PLAYERS, 1.0F, 1.0F);
                sent++;
            }
        }
        sp.sendOverlayMessage(Component.translatable(sent > 0 ? "prigioni.phone.call_sent" : "prigioni.phone.nobody_answers", caller)
                .withStyle(sent > 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY));
    }

    private static void cameras(ServerPlayer sp, Side side) {
        ServerLevel level = (ServerLevel) sp.level();
        List<BlockPos> pos = new ArrayList<>();
        List<Integer> facing = new ArrayList<>();
        for (BlockPos b : Census.cameraList(side)) {
            BlockState s = level.getBlockState(b);
            if (s.getBlock() instanceof SecurityCameraBlock) {
                pos.add(b);
                facing.add(s.getValue(SecurityCameraBlock.FACING).get2DDataValue());
            }
            if (pos.size() >= 64) {
                break;
            }
        }
        if (pos.isEmpty()) {
            Prisons.denied(sp, "prigioni.phone.no_cameras");
            return;
        }
        if (ServerPlayNetworking.canSend(sp, Net.Cameras.TYPE)) {
            ServerPlayNetworking.send(sp, new Net.Cameras(pos, facing));
        }
    }

    private static void tip(ServerPlayer sp, Side side) {
        MinecraftServer server = sp.level().getServer();
        Side rival = side.other();
        if (PrisonData.get(server).prison(rival).boss == null) {
            Prisons.denied(sp, "prigioni.phone.tip_no_boss");
            return;
        }
        if (!Raids.start(server, rival)) {
            Prisons.denied(sp, "prigioni.phone.tip_busy");
            return;
        }
        sp.sendOverlayMessage(Component.translatable("prigioni.phone.tip_done").withStyle(ChatFormatting.GOLD));
    }
}
