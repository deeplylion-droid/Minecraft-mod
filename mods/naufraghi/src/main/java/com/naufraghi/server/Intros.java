package com.naufraghi.server;

import com.naufraghi.data.ModData;
import com.naufraghi.net.Net;
import com.naufraghi.shell.Tide;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * The shipwreck: the first time a castaway enters the world they come round on the shore. The
 * screen is black with the storm in the ears, then the eyes open on the sky; for nine seconds they
 * lie on the sand (the others see them lying there) and cannot move; then the journal and "Day 1".
 */
public final class Intros {
    private Intros() {
    }

    /** The whole scene on the client (ticks). */
    public static final int TICKS = 250;
    /** How long they lie on the sand. */
    public static final int LYING = 180;
    private static final Map<UUID, Long> ENDS = new HashMap<>();

    public static boolean playing(ServerPlayer p) {
        return ENDS.containsKey(p.getUUID());
    }

    public static void start(ServerPlayer p) {
        ServerLevel level = p.level();
        // on the shore, by the water, if there is one near
        for (int i = 0; i < 60; i++) {
            Tide.Spot s = Tide.spot(level, p.blockPosition(), level.getRandom(), 0, 36);
            if (s != null && s.depth() == 0 && level.getEntitiesOfClass(ServerPlayer.class, new net.minecraft.world.phys.AABB(s.pos()).inflate(1.6)).isEmpty()) {
                BlockPos at = s.pos();
                p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), level.getRandom().nextFloat() * 360.0F, -60.0F, false);
                break;
            }
        }
        long now = level.getGameTime();
        p.setAttached(ModData.LYING, now + LYING);
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, LYING + 10, 255, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, LYING + 10, 128, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, TICKS, 4, false, false, false));
        ENDS.put(p.getUUID(), now + TICKS);
        Net.send(p, new Net.Intro(TICKS));
    }

    /** True when this player's scene has just ended (time for the journal and the day's title). */
    public static void tick(MinecraftServer server) {
        if (ENDS.isEmpty()) {
            return;
        }
        long now = server.overworld().getGameTime();
        for (Iterator<Map.Entry<UUID, Long>> it = ENDS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Long> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || e.getValue() > now + TICKS) {
                it.remove();
                continue;
            }
            if (now >= e.getValue() - (TICKS - LYING) && p.getAttached(ModData.LYING) != null) {
                p.removeAttached(ModData.LYING);
            }
            if (now >= e.getValue()) {
                it.remove();
                Days.welcome(p);
            }
        }
    }
}
