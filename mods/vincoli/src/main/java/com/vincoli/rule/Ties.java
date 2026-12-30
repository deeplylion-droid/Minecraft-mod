package com.vincoli.rule;

import com.vincoli.ModSounds;
import com.vincoli.config.Settings;
import com.vincoli.game.Match;
import com.vincoli.game.MatchData;
import com.vincoli.vincolo.Vincolo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Two players on the same rope. Every client keeps its own player within reach of the other (in Minecraft a player is moved
 * by his own client); here is decided who is tied to whom, who goes through a portal takes the other with him, and who hangs
 * from the rope takes no fall damage and is not sent away for flying.
 */
public final class Ties {
    private Ties() {
    }

    /** The rope gives a little beyond its length. */
    public static final double SLACK = 0.5;
    /** Further than this beyond the length something took one of the two away: they are brought together. */
    private static final double APART = 4.0;

    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
    /** Game time of the last jump (teleport, pearl, portal): who jumped leads. */
    private static final Map<UUID, Long> LAST_JUMP = new HashMap<>();
    private static final Map<UUID, Long> HELD = new HashMap<>();
    /** Ticks a pair has been too far apart, and when it was last tight. */
    private static final Map<UUID, Integer> FAR = new HashMap<>();
    private static final Map<UUID, Long> TIGHT = new HashMap<>();

    public static void init() {
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> LAST_JUMP.put(player.getUUID(), now(player.level().getServer())));
    }

    public static void reset() {
        LAST_POS.clear();
        LAST_JUMP.clear();
        HELD.clear();
        FAR.clear();
        TIGHT.clear();
    }

    public static void forget(ServerPlayer p) {
        LAST_POS.remove(p.getUUID());
        HELD.remove(p.getUUID());
        LAST_JUMP.remove(p.getUUID());
    }

    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    public static boolean held(ServerPlayer p) {
        Long t = HELD.get(p.getUUID());
        return t != null && t >= now(p.level().getServer()) - 10;
    }

    // ------------------------------------------------------------------ who is tied to whom

    /** Every second: pairs of those who have the constraint; one left over is tied to the end of a pair. */
    public static void pair(MinecraftServer server, MatchData d) {
        List<UUID> tied = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (Rules.has(p, Vincolo.LEGATI)) {
                tied.add(p.getUUID());
            }
        }
        List<UUID> pairs = new ArrayList<>();
        Map<UUID, Integer> ends = new HashMap<>();
        for (int i = 0; i + 1 < d.ties.size(); i += 2) {
            UUID a = d.ties.get(i);
            UUID b = d.ties.get(i + 1);
            if (tied.contains(a) && tied.contains(b)) {
                pairs.add(a);
                pairs.add(b);
                ends.merge(a, 1, Integer::sum);
                ends.merge(b, 1, Integer::sum);
            }
        }
        List<UUID> alone = new ArrayList<>();
        for (UUID id : tied) {
            if (!ends.containsKey(id)) {
                alone.add(id);
            }
        }
        while (alone.size() >= 2) {
            pairs.add(alone.remove(0));
            pairs.add(alone.remove(0));
        }
        if (alone.size() == 1 && !pairs.isEmpty()) {
            // the end of a pair, not the middle of three
            for (UUID id : List.copyOf(pairs)) {
                if (pairs.stream().filter(id::equals).count() == 1) {
                    pairs.add(id);
                    pairs.add(alone.remove(0));
                    break;
                }
            }
        }
        if (!pairs.equals(d.ties)) {
            d.ties.clear();
            d.ties.addAll(pairs);
            d.changed();
            Match.syncSoon();
        }
    }

    // ------------------------------------------------------------------ the rope

    public static void tick(MinecraftServer server, MatchData d) {
        long now = now(server);
        if (d.ties.isEmpty()) {
            if (!LAST_POS.isEmpty()) {
                reset();
            }
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Vec3 last = LAST_POS.put(p.getUUID(), p.position());
            if (last != null && last.distanceToSqr(p.position()) > 64.0) {
                LAST_JUMP.put(p.getUUID(), now);
            }
        }
        double length = Settings.get().n("corda_blocchi");
        for (int i = 0; i + 1 < d.ties.size(); i += 2) {
            ServerPlayer a = server.getPlayerList().getPlayer(d.ties.get(i));
            ServerPlayer b = server.getPlayerList().getPlayer(d.ties.get(i + 1));
            if (a == null || b == null || !Rules.has(a, Vincolo.LEGATI) || !Rules.has(b, Vincolo.LEGATI) || !a.isAlive() || !b.isAlive()) {
                continue;
            }
            boolean jump = now - Math.max(LAST_JUMP.getOrDefault(a.getUUID(), -1000L), LAST_JUMP.getOrDefault(b.getUUID(), -1000L)) < 60;
            boolean apart = a.level() != b.level() || a.distanceTo(b) > length + SLACK + APART;
            if (apart) {
                if (FAR.merge(a.getUUID(), 1, Integer::sum) > (jump ? 5 : 25)) {
                    FAR.remove(a.getUUID());
                    boolean first = LAST_JUMP.getOrDefault(a.getUUID(), -1000L) >= LAST_JUMP.getOrDefault(b.getUUID(), -1000L);
                    bring(first ? b : a, first ? a : b);
                }
                continue;
            }
            FAR.remove(a.getUUID());
            holdUp(a, b, now);
            holdUp(b, a, now);
            if (a.distanceTo(b) > length - 0.3) {
                Long t = TIGHT.put(a.getUUID(), now);
                if (t == null || t < now - 18) {
                    a.level().playSound(null, (a.getX() + b.getX()) / 2.0, a.getY() + 1.0, (a.getZ() + b.getZ()) / 2.0, ModSounds.ROPE, net.minecraft.sounds.SoundSource.PLAYERS, 0.7F,
                            0.9F + a.getRandom().nextFloat() * 0.25F);
                }
            }
        }
    }

    private static void holdUp(ServerPlayer p, ServerPlayer other, long now) {
        boolean below = other.getY() - p.getY() > 0.6;
        boolean steady = other.onGround() || other.isInWater() || other.isPassenger();
        if (below && steady && !p.onGround() && !p.isInWater() && !p.onClimbable()) {
            p.resetFallDistance();
            HELD.put(p.getUUID(), now);
        }
    }

    /** {@code p} is taken next to {@code to}, in a free place. */
    private static void bring(ServerPlayer p, ServerPlayer to) {
        if (p.isPassenger()) {
            p.stopRiding();
        }
        ServerLevel level = to.level();
        Vec3 at = beside(level, p, to);
        p.teleportTo(level, at.x, at.y, at.z, java.util.Set.<Relative>of(), p.getYRot(), p.getXRot(), true);
        p.resetFallDistance();
        LAST_POS.put(p.getUUID(), at);
    }

    private static Vec3 beside(ServerLevel level, ServerPlayer p, ServerPlayer to) {
        float yaw = to.getYRot() * Mth.DEG_TO_RAD;
        double w = p.getBbWidth() / 2.0 - 0.02;
        double h = p.getBbHeight() - 0.02;
        for (double r : new double[]{1.4, 2.2, 1.0}) {
            for (int k = 0; k < 8; k++) {
                double a = yaw + Math.PI / 2.0 + k * Math.PI / 4.0;
                double x = to.getX() + Math.cos(a) * r;
                double z = to.getZ() + Math.sin(a) * r;
                for (int dy : new int[]{0, 1, -1, -2}) {
                    double y = to.getY() + dy;
                    boolean free = level.noBlockCollision(p, new AABB(x - w, y + 0.02, z - w, x + w, y + h, z + w));
                    BlockPos floor = BlockPos.containing(x, y - 0.2, z);
                    if (free && !level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) {
                        return new Vec3(x, y, z);
                    }
                }
            }
        }
        return to.position();
    }
}
