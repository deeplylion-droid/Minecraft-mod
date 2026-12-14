package com.tsunami.siege;

import com.tsunami.Tsunami;
import com.tsunami.element.Element;
import com.tsunami.entity.ElementalBoss;
import com.tsunami.entity.ModEntities;
import com.tsunami.game.Game;
import com.tsunami.game.TsunamiData;
import com.tsunami.server.ModRules;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;

/** The element's boss: it comes out of the ground near the bunker; the round is won when it falls. */
public final class Bosses {
    private Bosses() {
    }

    /** It comes so far from the bunker, on the side the titan came from. */
    public static final double DISTANCE = 26.0;

    public static void spawn(ServerLevel level, TsunamiData d, long now) {
        Element e = d.element();
        if (e == null) {
            return;
        }
        ElementalBoss boss = ModEntities.boss(e).create(level, EntitySpawnReason.EVENT);
        if (boss == null) {
            return;
        }
        double a = d.dx == 0.0 && d.dz == 0.0 ? level.getRandom().nextDouble() * Math.PI * 2 : Math.atan2(-d.dz, -d.dx);
        double x = d.cx + 0.5 + Math.cos(a) * DISTANCE;
        double z = d.cz + 0.5 + Math.sin(a) * DISTANCE;
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        double y = d.base;
        if (level.getChunkSource().getChunkNow(bx >> 4, bz >> 4) != null) {
            y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
        }
        float yaw = (float) (Mth.atan2(d.cz + 0.5 - z, d.cx + 0.5 - x) * Mth.RAD_TO_DEG) - 90.0F;
        boss.snapTo(x, y, z, yaw, 0.0F);
        boss.setYHeadRot(yaw);
        boss.setYBodyRot(yaw);
        int players = Math.max(1, Siege.players(level));
        boss.scaleHealth(players, ModRules.get(level.getServer(), ModRules.BOSS_HEALTH));
        level.addFreshEntity(boss);
        boss.arrive(level);
        d.boss = boss.getUUID();
        d.changed();
        Tsunami.LOG.info("Boss {} at {} {} {} with {} health", e.id, Math.round(x), Math.round(y), Math.round(z), boss.getMaxHealth());
        for (ServerPlayer p : level.players()) {
            Game.title(p, boss.getDisplayName().copy().withStyle(bossStyle(e)), Component.translatable("tsunami.subtitle.boss"));
        }
    }

    private static net.minecraft.network.chat.Style bossStyle(Element e) {
        return net.minecraft.network.chat.Style.EMPTY.withColor(e.colour).withBold(true);
    }

    /** True when the boss of the round has fallen. */
    public static boolean tick(ServerLevel level, TsunamiData d, long now) {
        return d.boss == null;
    }

    public static ElementalBoss find(ServerLevel level, TsunamiData d) {
        if (d.boss == null) {
            return null;
        }
        Entity e = level.getEntity(d.boss);
        return e instanceof ElementalBoss b ? b : null;
    }

    /** Called by the boss at the end of its death. */
    public static void defeated(ServerLevel level, ElementalBoss boss) {
        TsunamiData d = TsunamiData.get(level.getServer());
        if (boss.getUUID().equals(d.boss)) {
            d.boss = null;
            d.changed();
        }
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.translatable("tsunami.boss.defeated", boss.getDisplayName()).withStyle(ChatFormatting.GOLD));
        }
    }

    /** The command: the boss dies now (its death plays). */
    public static void kill(ServerLevel level, TsunamiData d) {
        ElementalBoss b = find(level, d);
        if (b != null && b.isAlive()) {
            b.kill(level);
        } else if (b == null) {
            d.boss = null;
            d.changed();
        }
    }

    public static void clear(ServerLevel level, TsunamiData d) {
        ElementalBoss b = find(level, d);
        if (b != null) {
            b.discard();
        }
        d.boss = null;
        d.changed();
    }
}
