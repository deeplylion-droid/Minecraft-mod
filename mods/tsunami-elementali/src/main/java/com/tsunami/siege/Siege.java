package com.tsunami.siege;

import com.tsunami.ModSounds;
import com.tsunami.Tsunami;
import com.tsunami.element.Element;
import com.tsunami.entity.AcidSlime;
import com.tsunami.entity.ElementalMob;
import com.tsunami.entity.ModEntities;
import com.tsunami.game.TsunamiData;
import com.tsunami.server.ModRules;
import com.tsunami.util.Fx;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * After the flood the element's monsters come out of what it left, from the side the titan came from, in
 * three waves. When they are all beaten (or after a while) the boss comes.
 */
public final class Siege {
    private Siege() {
    }

    public static final int WAVES = 3;
    /** The monsters come out between these distances from the bunker. */
    public static final double NEAR = 24.0;
    public static final double FAR = 42.0;
    /** The next wave comes when the alive ones are fewer than this share of the last wave, or after so long. */
    public static final int WAVE_EVERY = 700;

    private static long lastWave;
    private static int lastCount;
    private static int alive;

    public static void start(ServerLevel level, TsunamiData d, long now) {
        int total = total(level, d);
        d.siegeLeft = total;
        d.siegeWaves = total == 0 ? 0 : WAVES;
        d.changed();
        lastWave = 0L;
        if (total > 0) {
            wave(level, d, now);
        }
    }

    /** How many monsters this round brings: more with more players and later elements (rule {@code monsters} in percent). */
    static int total(ServerLevel level, TsunamiData d) {
        int players = Math.max(1, players(level));
        int percent = ModRules.get(level.getServer(), ModRules.MONSTERS);
        int base = 6 + 3 * players + 2 * d.element;
        return percent <= 0 ? 0 : Math.max(2, Math.round(base * percent / 100.0F));
    }

    static int players(ServerLevel level) {
        int n = 0;
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator()) {
                n++;
            }
        }
        return n;
    }

    /** True when the siege is over (every wave out and every monster beaten). */
    public static boolean tick(ServerLevel level, TsunamiData d, long now) {
        if (now % 20 != 0) {
            return false;
        }
        int before = alive;
        alive = count(level, d);
        if (before != alive) {
            com.tsunami.game.Game.syncTeam(level.getServer());
        }
        if (d.siegeWaves > 0 && (alive <= lastCount / 4 || now - lastWave > WAVE_EVERY)) {
            wave(level, d, now);
        }
        return d.siegeWaves <= 0 && alive == 0 && now - d.phaseStart > 100;
    }

    public static int alive() {
        return alive;
    }

    private static void wave(ServerLevel level, TsunamiData d, long now) {
        Element e = d.element();
        if (e == null) {
            d.siegeWaves = 0;
            return;
        }
        int waveIndex = WAVES - d.siegeWaves;
        int share = waveIndex == 0 ? 40 : waveIndex == 1 ? 35 : 25;
        int n = d.siegeWaves == 1 ? d.siegeLeft : Math.max(1, Math.round(total(level, d) * share / 100.0F));
        n = Math.min(n, d.siegeLeft);
        d.siegeWaves--;
        d.siegeLeft -= n;
        d.changed();
        lastWave = now;
        lastCount = n;
        RandomSource r = level.getRandom();
        int spawned = 0;
        for (int i = 0; i < n; i++) {
            Element kind = e;
            // from the third element a few of the earlier ones come back
            if (e.ordinal() >= 2 && r.nextInt(7) == 0) {
                kind = Element.byIndex(r.nextInt(e.ordinal()));
            }
            if (spawnOne(level, d, kind, r, waveIndex > 0 && r.nextInt(6) == 0)) {
                spawned++;
            }
        }
        Tsunami.LOG.info("Siege wave {}: {} of {} {} monsters", waveIndex + 1, spawned, n, e.id);
        if (spawned > 0) {
            for (ServerPlayer p : level.players()) {
                p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("tsunami.siege.wave", waveIndex + 1, WAVES, spawned)
                        .withStyle(net.minecraft.ChatFormatting.RED));
            }
        }
    }

    private static boolean spawnOne(ServerLevel level, TsunamiData d, Element e, RandomSource r, boolean big) {
        EntityType<? extends Mob> type = ModEntities.monster(e);
        // the monsters come from where the wave came from (opposite of its run), spread round that side
        double base = Math.atan2(-d.dz, -d.dx);
        if (d.dx == 0.0 && d.dz == 0.0) {
            base = r.nextDouble() * Math.PI * 2;
        }
        for (int attempt = 0; attempt < 16; attempt++) {
            double a = base + (r.nextDouble() - 0.5) * (attempt < 8 ? 2.6 : Math.PI * 2);
            double dist = NEAR + r.nextDouble() * (FAR - NEAR);
            double x = d.cx + 0.5 + Math.cos(a) * dist;
            double z = d.cz + 0.5 + Math.sin(a) * dist;
            int bx = Mth.floor(x);
            int bz = Mth.floor(z);
            if (level.getChunkSource().getChunkNow(bx >> 4, bz >> 4) == null) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
            BlockPos below = new BlockPos(bx, y - 1, bz);
            if (!level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP) || !level.getFluidState(below.above()).isEmpty()) {
                continue;
            }
            AABB box = type.getSpawnAABB(x, y, z);
            if (!level.noCollision(box)) {
                continue;
            }
            Mob m = type.create(level, EntitySpawnReason.EVENT);
            if (m == null) {
                return false;
            }
            m.snapTo(x, y, z, r.nextFloat() * 360.0F, 0.0F);
            m.addTag(ElementalMob.SIEGE_TAG);
            m.setPersistenceRequired();
            if (m instanceof AcidSlime s) {
                int roll = r.nextInt(10);
                s.setSize(roll < 2 ? 1 : roll < 8 ? 2 : 4, true);
            } else if (m instanceof ElementalMob em && big) {
                em.setBig(true);
            }
            ServerPlayer near = nearest(level, x, y, z, 64.0);
            if (near != null) {
                m.setTarget(near);
            }
            level.addFreshEntity(m);
            Fx.show(level, Fx.ARRIVAL, m, e, x, y, z, m.getBbWidth(), m.getBbHeight(), 30, 0.0F);
            level.playSound(null, x, y, z, ModSounds.MOB_AMBIENT[e.ordinal()], SoundSource.HOSTILE, 1.2F, 0.8F);
            return true;
        }
        return false;
    }

    private static ServerPlayer nearest(ServerLevel level, double x, double y, double z, double range) {
        ServerPlayer best = null;
        double bestD = range * range;
        for (ServerPlayer p : level.players()) {
            if (!ElementalMob.isPrey(p)) {
                continue;
            }
            double dd = p.distanceToSqr(x, y, z);
            if (dd < bestD) {
                bestD = dd;
                best = p;
            }
        }
        return best;
    }

    /** The monsters of the siege that are loaded now. */
    public static List<LivingEntity> monsters(ServerLevel level, TsunamiData d) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity ent : level.getAllEntities()) {
            if (ent instanceof LivingEntity l && l.isAlive() && ent.entityTags().contains(ElementalMob.SIEGE_TAG)) {
                out.add(l);
            }
        }
        return out;
    }

    private static int count(ServerLevel level, TsunamiData d) {
        return monsters(level, d).size();
    }

    public static void clear(ServerLevel level, TsunamiData d) {
        for (LivingEntity l : monsters(level, d)) {
            l.discard();
        }
        d.siegeLeft = 0;
        d.siegeWaves = 0;
        d.changed();
        alive = 0;
    }
}
