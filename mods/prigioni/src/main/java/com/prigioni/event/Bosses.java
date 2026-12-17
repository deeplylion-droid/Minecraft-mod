package com.prigioni.event;

import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.entity.ModEntities;
import com.prigioni.net.Net;
import com.prigioni.npc.Prisoner;
import com.prigioni.prison.Money;
import com.prigioni.prison.Prison;
import com.prigioni.prison.PrisonData;
import com.prigioni.prison.Prisons;
import com.prigioni.server.ModRules;
import com.prigioni.vehicle.Names;
import com.prigioni.vehicle.Transfers;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;

/**
 * The dangerous criminals: now and then a call offers a mafia boss for a cell (he pays five times as much);
 * whoever accepts gets him by black van, and with him the risk of a raid of his friends (sooner if the rival
 * tips them off by phone).
 */
public final class Bosses {
    private Bosses() {
    }

    /** An offer waits this long for an answer (ticks). */
    public static final int ANSWER_TICKS = 20 * 30;
    /** While a boss is in a prison, each minute this is the chance of a raid. */
    public static final float RAID_CHANCE_PER_MINUTE = 0.18F;
    private static final long[] OFFER_UNTIL = new long[2];

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        if (now % 20 != 7) {
            return;
        }
        PrisonData data = PrisonData.get(server);
        long every = Math.max(1, level.getGameRules().get(ModRules.BOSS_MINUTES)) * 1200L;
        for (Side side : Side.ALL) {
            Prison p = data.prison(side);
            if (p.tier < 2 || p.building()) {
                continue;
            }
            if (p.boss != null) {
                if (now % 1200 == 7 && !Raids.active(server, side) && level.getRandom().nextFloat() < RAID_CHANCE_PER_MINUTE) {
                    Raids.start(server, side);
                }
                continue;
            }
            if (!level.getGameRules().get(ModRules.BOSS_OFFERS)) {
                continue;
            }
            if (p.nextBossOffer == 0 || p.nextBossOffer > now + every * 2) {
                p.nextBossOffer = now + every;
                data.changed();
            }
            if (now >= p.nextBossOffer && OFFER_UNTIL[side.ordinal()] < now && p.freeCells() > 0) {
                offer(server, side);
            }
        }
    }

    /** The phone rings: a boss for your prison. */
    public static boolean offer(MinecraftServer server, Side side) {
        List<ServerPlayer> directors = Prisons.directors(server, side);
        Prison p = PrisonData.get(server).prison(side);
        long now = server.overworld().getGameTime();
        p.nextBossOffer = now + Math.max(1, server.overworld().getGameRules().get(ModRules.BOSS_MINUTES)) * 1200L;
        PrisonData.get(server).changed();
        if (directors.isEmpty() || p.boss != null || p.freeCells() <= 0) {
            return false;
        }
        OFFER_UNTIL[side.ordinal()] = now + ANSWER_TICKS;
        long pay = Money.scaled(server, p.tierEnum().income * 5L);
        for (ServerPlayer d : directors) {
            if (ServerPlayNetworking.canSend(d, Net.Call.TYPE)) {
                ServerPlayNetworking.send(d, new Net.Call("@boss", Money.format(pay)));
            }
            d.level().playSound(null, d.getX(), d.getY(), d.getZ(), ModSounds.PHONE_RING, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return true;
    }

    /** The director's answer. */
    public static void answer(ServerPlayer sp, boolean yes) {
        Side side = ModData.directorSide(sp);
        if (side == null) {
            return;
        }
        MinecraftServer server = sp.level().getServer();
        long now = server.overworld().getGameTime();
        if (OFFER_UNTIL[side.ordinal()] < now) {
            Prisons.denied(sp, "prigioni.boss.too_late");
            return;
        }
        OFFER_UNTIL[side.ordinal()] = 0;
        if (!yes) {
            sp.sendOverlayMessage(Component.translatable("prigioni.boss.declined").withStyle(ChatFormatting.GRAY));
            return;
        }
        bring(server, side);
        sp.sendOverlayMessage(Component.translatable("prigioni.boss.accepted").withStyle(ChatFormatting.GOLD));
    }

    /** The van with the boss. */
    public static boolean bring(MinecraftServer server, Side side) {
        Prison p = PrisonData.get(server).prison(side);
        if (p.boss != null || p.freeCells() <= 0 || p.tier == 0 || p.building()) {
            return false;
        }
        ServerLevel level = server.overworld();
        Prisoner boss = ModEntities.PRISONER.create(level, EntitySpawnReason.EVENT);
        if (boss == null) {
            return false;
        }
        Names.boss(boss, side);
        boss.setState(Prisoner.State.RIDING);
        boss.setAction(Prisoner.SIT);
        return Transfers.van(server, side, List.of(boss));
    }
}
