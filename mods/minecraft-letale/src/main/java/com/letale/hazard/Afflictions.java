package com.letale.hazard;

import com.letale.data.Look;
import com.letale.data.ModData;
import com.letale.effect.ModEffects;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;

/** Every second: what the others see of each player's wounds and illnesses (from the effects). */
public final class Afflictions {
    private Afflictions() {
    }

    /** The infection's last seconds: the skin is almost a zombie's. */
    public static final int TURNING_TICKS = 300;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Afflictions::tick);
    }

    public static Look of(ServerPlayer p) {
        int flags = 0;
        MobEffectInstance inf = p.getEffect(ModEffects.INFECTION);
        if (inf != null) {
            flags |= Look.INFECTED;
            if (inf.getDuration() < TURNING_TICKS) {
                flags |= Look.TURNING;
            }
        }
        if (p.hasEffect(ModEffects.BLEEDING)) {
            flags |= Look.BLEEDING;
        }
        int splinters = ModEffects.count(p, ModEffects.SPLINTERS);
        if (splinters > 0) {
            flags |= Look.SPLINTERS;
        }
        if (p.hasEffect(ModEffects.BROKEN_LEG)) {
            flags |= Look.LEG;
        }
        if (p.hasEffect(ModEffects.SPLINTED)) {
            flags |= Look.SPLINT;
        }
        if (p.hasEffect(ModEffects.RADIATION)) {
            flags |= Look.RADIATED;
        }
        if (p.hasEffect(ModEffects.FEVER)) {
            flags |= Look.FEVER;
        }
        if (p.hasEffect(ModEffects.FOOD_POISONING)) {
            flags |= Look.SICK;
        }
        if (p.hasEffect(ModEffects.ELECTRIFIED)) {
            flags |= Look.ELECTRIFIED;
        }
        // the illnesses
        if (p.hasEffect(ModEffects.COLD)) {
            flags |= Look.COLD;
        }
        if (p.hasEffect(ModEffects.DIARRHEA)) {
            flags |= Look.DIARRHEA;
            if (com.letale.illness.Sick.of(p).urgeUntil > p.level().getGameTime()) {
                flags |= Look.URGE;
            }
        }
        if (p.hasEffect(ModEffects.STINK)) {
            flags |= Look.STINK;
        }
        if (p.hasEffect(ModEffects.PILES)) {
            flags |= Look.PILES;
        }
        if (p.hasEffect(ModEffects.CALLUSES)) {
            flags |= Look.CALLUSES;
        }
        if (p.hasEffect(ModEffects.LICE)) {
            flags |= Look.LICE;
        }
        if (p.hasEffect(ModEffects.POX)) {
            flags |= Look.POX;
        }
        if (p.hasEffect(ModEffects.HICCUPS)) {
            flags |= Look.HICCUPS;
        }
        if (p.hasEffect(ModEffects.CRAMP)) {
            flags |= Look.CRAMP;
        }
        return new Look(flags, splinters, ModEffects.count(p, ModEffects.LEECHES));
    }

    public static void refresh(ServerPlayer p) {
        Look now = of(p);
        if (!now.equals(ModData.look(p))) {
            if (now.equals(Look.NONE)) {
                p.removeAttached(ModData.LOOK);
            } else {
                p.setAttached(ModData.LOOK, now);
            }
        }
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 10 != 0) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            refresh(p);
        }
    }
}
