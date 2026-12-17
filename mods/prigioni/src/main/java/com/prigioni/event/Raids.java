package com.prigioni.event;

import com.prigioni.data.Side;
import com.prigioni.entity.ModEntities;
import com.prigioni.net.Sync;
import com.prigioni.npc.Bandit;
import com.prigioni.prison.Complex;
import com.prigioni.prison.Places;
import com.prigioni.prison.Prison;
import com.prigioni.prison.PrisonData;
import com.prigioni.util.Fx;
import com.prigioni.vehicle.Transfers;
import com.prigioni.vehicle.Vehicle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The mafia's raids on the prison that holds a boss: waves of bandits arrive in a black van and try to reach the
 * boss's cell (TNT on the walls if needed). Armed guards and turrets are made for this.
 */
public final class Raids {
    private Raids() {
    }

    public static final int RAID_TICKS = 20 * 300;
    public static final int WAVE_GAP = 20 * 15;
    private static final long[] NEXT_WAVE = new long[2];

    public static boolean active(MinecraftServer server, Side side) {
        return PrisonData.get(server).prison(side).raidUntil > server.overworld().getGameTime();
    }

    /** A raid starts on {@code side} (the boss's friends, or a tip-off of the rival). */
    public static boolean start(MinecraftServer server, Side side) {
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        long now = server.overworld().getGameTime();
        if (p.raidUntil > now || p.boss == null || p.tier == 0) {
            return false;
        }
        p.raidUntil = now + RAID_TICKS;
        p.raidWaves = 2 + Math.min(2, p.tier / 3);
        NEXT_WAVE[side.ordinal()] = now + 60;
        data.changed();
        Sync.dirty();
        Fx.banner(server, "prigioni.banner.raid", 0xFF2020, 90, Fx.SOUND_RAID, side.prisonKey());
        return true;
    }

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        if (now % 20 != 3) {
            return;
        }
        PrisonData data = PrisonData.get(server);
        Complex c = Places.complex(server);
        if (c == null) {
            return;
        }
        for (Side side : Side.ALL) {
            Prison p = data.prison(side);
            if (p.raidUntil <= 0) {
                continue;
            }
            int bandits = level.getEntitiesOfClass(Bandit.class, c.plot(side).inflate(120.0, 30.0, 120.0), e -> e.side() == side && e.isAlive()).size();
            boolean vanComing = Transfers.coming(server, side, Vehicle.Kind.VAN) != null;
            if (now > p.raidUntil || p.boss == null && bandits == 0 && !vanComing) {
                end(server, side, p.boss != null);
                continue;
            }
            if (p.raidWaves > 0 && bandits == 0 && !vanComing && now >= NEXT_WAVE[side.ordinal()]) {
                wave(server, side);
                p.raidWaves--;
                NEXT_WAVE[side.ordinal()] = now + WAVE_GAP;
                data.changed();
            } else if (p.raidWaves == 0 && bandits == 0 && !vanComing) {
                // held, unless the boss is out and running
                boolean bossOut = p.boss != null && level.getEntity(p.boss) instanceof com.prigioni.npc.Prisoner b && b.isEscaping();
                end(server, side, !bossOut);
            }
        }
    }

    private static void wave(MinecraftServer server, Side side) {
        ServerLevel level = server.overworld();
        Prison p = PrisonData.get(server).prison(side);
        int n = 3 + Math.min(3, p.tier / 2);
        List<Bandit> gang = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Bandit b = ModEntities.BANDIT.create(level, EntitySpawnReason.EVENT);
            if (b == null) {
                continue;
            }
            b.setSide(side);
            b.setSkin("bandit_" + (1 + level.getRandom().nextInt(3)), false);
            b.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_HOE));
            gang.add(b);
        }
        com.prigioni.Prigioni.LOG.info("Raid on the {} prison: a van with {} bandits", side, gang.size());
        Transfers.van(server, side, gang);
        Fx.banner(server, "prigioni.banner.raid_wave", 0xFF4040, 50, Fx.SOUND_RAID, String.valueOf(gang.size()));
    }

    public static void bossFreed(MinecraftServer server, Side side) {
        Prison p = PrisonData.get(server).prison(side);
        p.raidWaves = 0;
        com.prigioni.Prigioni.LOG.info("The bandits free the boss of the {} prison", side);
        Fx.banner(server, "prigioni.banner.boss_freed", 0xFF2020, 80, Fx.SOUND_ERROR, side.prisonKey());
        PrisonData.get(server).changed();
    }

    private static void end(MinecraftServer server, Side side, boolean won) {
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        p.raidUntil = 0;
        p.raidWaves = 0;
        com.prigioni.Prigioni.LOG.info("The raid on the {} prison is over (held: {})", side, won);
        data.changed();
        Sync.dirty();
        Complex c = Places.complex(server);
        if (c != null) {
            for (Bandit b : server.overworld().getEntitiesOfClass(Bandit.class, c.plot(side).inflate(120.0, 30.0, 120.0), e -> e.side() == side)) {
                b.discard();
            }
        }
        if (won) {
            Fx.banner(server, "prigioni.banner.raid_over", 0x55FF55, 70, Fx.SOUND_CHEER, side.prisonKey());
        }
    }
}
