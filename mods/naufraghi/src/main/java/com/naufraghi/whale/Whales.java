package com.naufraghi.whale;

import com.naufraghi.entity.ModEntities;
import com.naufraghi.entity.Tobia;
import com.naufraghi.entity.Whale;
import com.naufraghi.quest.QuestBook;
import com.naufraghi.quest.Quests;
import com.naufraghi.server.Days;
import com.naufraghi.server.ModRules;
import com.naufraghi.server.Storm;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The keeper of the whales. Every few days (game rule) the old humpback crosses the sea in front of
 * whoever is on the shore, some fifty blocks out: it comes up with a blow, goes by blowing, slapping
 * and diving, jumps right where it is nearest, and at the end of its way lifts its flukes and is
 * gone. Three times out of ten it has its calf beside it. Tobia points and shouts. Whoever swims out
 * to it can hold on to its back; a breach throws them into the sky (and gives the board a trophy).
 */
public final class Whales {
    private Whales() {
    }

    /** How far from whoever watches it passes (blocks). */
    public static final double NEAR_MIN = 44.0;
    public static final double NEAR_MAX = 68.0;
    /** How far each way from that point it may swim, and the least worth showing. */
    public static final double HALF_MAX = 136.0;
    public static final double HALF_MIN = 40.0;
    public static final double RUN_MIN = 120.0;
    /** A breach covers about this much sea before the body leaves the water. */
    public static final double BREACH_LEAD = 10.0;
    /** Thrown riders take no fall damage for this long (ticks). */
    public static final int NO_FALL_TICKS = 160;

    private static WeakReference<MinecraftServer> owner = new WeakReference<>(null);
    private static @Nullable Whale passing;
    private static boolean seen;
    private static boolean cheered;
    private static long retryAt;
    private static final Map<UUID, Long> NO_FALL = new HashMap<>();

    public static @Nullable Whale passing() {
        return passing != null && passing.isAlive() ? passing : null;
    }

    // ------------------------------------------------------------------ tick

    public static void tick(ServerLevel level) {
        MinecraftServer server = level.getServer();
        long now = level.getGameTime();
        if (owner.get() != server) {
            // another world (the integrated server of single player keeps the statics)
            owner = new WeakReference<>(server);
            passing = null;
            retryAt = 0L;
            NO_FALL.clear();
        }
        if (passing != null) {
            if (passing.isRemoved() || passing.level() != level) {
                passing = null;
            } else {
                // too far from everybody nothing ticks it: it goes on all the same
                passing.serverStep(level);
            }
        }
        if (now % 200L == 0L && !NO_FALL.isEmpty()) {
            NO_FALL.values().removeIf(until -> until < now);
        }
        if (passing == null) {
            schedule(level, QuestBook.get(server), now);
        }
    }

    private static void schedule(ServerLevel level, QuestBook book, long now) {
        if (now % 40L != 17L || level.players().isEmpty()) {
            return;
        }
        int every = level.getGameRules().get(ModRules.WHALE_DAYS);
        if (every <= 0) {
            return;
        }
        RandomSource r = level.getRandom();
        long day = Days.day(level);
        long time = level.getOverworldClockTime() % 24000L;
        if (book.whaleDay <= 0) {
            // the first one soon: tomorrow
            book.whaleDay = day + 1;
            book.whaleTime = 1500 + r.nextInt(8000);
            book.setDirty();
        }
        if (day > book.whaleDay || day == book.whaleDay && time > book.whaleTime + 2400) {
            // it passed while nobody could see it
            book.whaleDay = day + every;
            book.whaleTime = 1500 + r.nextInt(8000);
            book.setDirty();
            return;
        }
        if (day == book.whaleDay && time >= book.whaleTime && now >= retryAt) {
            if (Storm.raging(level)) {
                book.whaleDay = day + 1;
                book.setDirty();
                return;
            }
            if (!start(level, book, r.nextInt(10) < 3, null)) {
                // nobody has open sea in front right now: it tries again in a while
                retryAt = now + 400L;
            }
        }
    }

    /** A whale passes now (also from the command): in front of this player, or of whoever has the sea in front. */
    public static boolean start(ServerLevel level, QuestBook book, boolean withCalf, @Nullable ServerPlayer watcher) {
        if (passing() != null) {
            return false;
        }
        owner = new WeakReference<>(level.getServer());
        RandomSource r = level.getRandom();
        List<ServerPlayer> players = new ArrayList<>();
        if (watcher != null) {
            players.add(watcher);
        } else {
            for (ServerPlayer p : level.players()) {
                if (!p.isSpectator() && p.isAlive()) {
                    players.add(r.nextInt(players.size() + 1), p);
                }
            }
        }
        for (ServerPlayer p : players) {
            Route route = route(level, p.position(), r);
            if (route != null) {
                launch(level, book, route, withCalf);
                return true;
            }
        }
        return false;
    }

    /** A whale right here, for the command and the tests: it passes this far in front of the player, come what may. */
    public static boolean startHere(ServerLevel level, QuestBook book, ServerPlayer player, double distance, boolean withCalf) {
        if (passing() != null) {
            return false;
        }
        owner = new WeakReference<>(level.getServer());
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 look = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        Vec3 near = new Vec3(player.getX() + look.x * distance, level.getSeaLevel(), player.getZ() + look.z * distance);
        // from the player's left to the right
        Vec3 along = new Vec3(-look.z, 0.0, look.x);
        double back = 26.0;
        Vec3 from = near.subtract(along.scale(back));
        launch(level, book, new Route(from, heading(along), 190.0, back - BREACH_LEAD, near), withCalf);
        return true;
    }

    private record Route(Vec3 from, float yaw, double length, double breachAt, Vec3 near) {
    }

    private static float heading(Vec3 dir) {
        return (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
    }

    /** The longest stretch of open sea that passes in front of this point, or null. */
    private static @Nullable Route route(ServerLevel level, Vec3 c, RandomSource r) {
        Route best = null;
        double bestScore = 0.0;
        int first = r.nextInt(16);
        for (int i = 0; i < 16; i++) {
            double ang = (first + i) * Math.PI / 8.0;
            Vec3 d = new Vec3(Math.cos(ang), 0.0, Math.sin(ang));
            Vec3 along = new Vec3(-d.z, 0.0, d.x);
            for (double dist = NEAR_MIN; dist <= NEAR_MAX; dist += 8.0) {
                Vec3 near = new Vec3(c.x + d.x * dist, level.getSeaLevel(), c.z + d.z * dist);
                if (!deep(level, near, along)) {
                    continue;
                }
                double ahead = run(level, near, along, 1.0);
                double behind = run(level, near, along, -1.0);
                if (ahead < HALF_MIN || behind < HALF_MIN || ahead + behind < RUN_MIN) {
                    continue;
                }
                // long, and not farther than it needs to be
                double score = ahead + behind - (dist - NEAR_MIN) * 1.5 + r.nextDouble() * 24.0;
                if (score > bestScore) {
                    bestScore = score;
                    boolean flip = r.nextBoolean();
                    Vec3 way = flip ? along.scale(-1.0) : along;
                    double before = flip ? ahead : behind;
                    Vec3 from = near.subtract(way.scale(before));
                    best = new Route(from, heading(way), ahead + behind, Math.max(20.0, before - BREACH_LEAD), near);
                }
            }
        }
        return best;
    }

    private static double run(ServerLevel level, Vec3 from, Vec3 along, double sign) {
        double d = 0.0;
        while (d + 8.0 <= HALF_MAX && deep(level, from.add(along.scale((d + 8.0) * sign)), along)) {
            d += 8.0;
        }
        return d;
    }

    /** Loaded, and sea enough for a whale (and for its flippers on either side). */
    private static boolean deep(ServerLevel level, Vec3 at, Vec3 along) {
        for (int side = -1; side <= 1; side++) {
            BlockPos p = BlockPos.containing(at.x - along.z * side * 6.0, level.getSeaLevel() - 1, at.z + along.x * side * 6.0);
            if (!level.isLoaded(p) || !level.getFluidState(p).is(FluidTags.WATER) || !level.getFluidState(p.below(5)).is(FluidTags.WATER)) {
                return false;
            }
        }
        return true;
    }

    private static void launch(ServerLevel level, QuestBook book, Route route, boolean withCalf) {
        Whale whale = new Whale(ModEntities.WHALE, level);
        whale.route(route.from, route.yaw, route.length, route.breachAt);
        level.addFreshEntity(whale);
        if (withCalf) {
            Whale calf = new Whale(ModEntities.WHALE, level);
            calf.setPos(route.from.x, whale.getY(), route.from.z);
            level.addFreshEntity(calf);
            whale.adopt(calf);
        }
        passing = whale;
        seen = false;
        cheered = false;
        int every = Math.max(1, level.getGameRules().get(ModRules.WHALE_DAYS));
        book.whaleDay = Days.day(level) + every;
        book.whaleTime = 1500 + level.getRandom().nextInt(8000);
        book.setDirty();
    }

    // ------------------------------------------------------------------ what the whale tells

    private static @Nullable Tobia tobia(ServerLevel level, Whale whale) {
        Tobia t = Tobia.find(level);
        return t != null && t.position().distanceToSqr(whale.position()) < 260.0 * 260.0 ? t : null;
    }

    /** It has come up from the deep. */
    public static void surfaced(ServerLevel level, Whale whale) {
        if (whale != passing || seen) {
            return;
        }
        seen = true;
        QuestBook book = QuestBook.get(level.getServer());
        boolean first = book.whalesSeen == 0;
        book.whalesSeen++;
        book.setDirty();
        boolean calf = whale.calf() != null;
        Component msg = Component.translatable(calf ? "naufraghi.whale.sighted_calf" : "naufraghi.whale.sighted").withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(whale.position()) < 260.0 * 260.0) {
                p.sendOverlayMessage(msg);
            }
        }
        Tobia t = tobia(level, whale);
        if (t != null) {
            t.pointAt(whale.position(), 160);
            t.sign(com.naufraghi.tobia.Pictos.whaleSeen(calf), 100, Tobia.POINT);
        }
    }

    /** The whole body out of the sea and down again. */
    public static void breached(ServerLevel level, Whale whale) {
        if (whale != passing || cheered) {
            return;
        }
        cheered = true;
        Tobia t = tobia(level, whale);
        if (t != null) {
            t.pointAt(whale.position(), 80);
            t.sign(com.naufraghi.tobia.Pictos.whaleBreach(), 80, Tobia.WAVE);
        }
    }

    public static void grabbed(ServerLevel level, Whale whale, ServerPlayer player) {
        Tobia t = tobia(level, whale);
        if (t != null && whale.getPassengers().size() == 1) {
            t.pointAt(whale.position(), 100);
            t.sign(com.naufraghi.tobia.Pictos.whaleRide(), 80, Tobia.POINT);
        }
    }

    /** The breach has thrown them: no fall hurts them, everybody is told, the board gets its trophy. */
    public static void thrown(ServerLevel level, Whale whale, List<ServerPlayer> players) {
        if (players.isEmpty()) {
            return;
        }
        long until = level.getGameTime() + NO_FALL_TICKS;
        StringBuilder names = new StringBuilder();
        for (ServerPlayer p : players) {
            NO_FALL.put(p.getUUID(), until);
            if (!names.isEmpty()) {
                names.append(", ");
            }
            names.append(p.getGameProfile().name());
        }
        Component msg = Component.translatable(players.size() == 1 ? "naufraghi.whale.thrown" : "naufraghi.whale.thrown_many", names.toString())
                .withStyle(ChatFormatting.AQUA);
        level.getServer().getPlayerList().broadcastSystemMessage(msg, false);
        QuestBook book = QuestBook.get(level.getServer());
        if ((book.trophies & Quests.TROPHY_WHALE) == 0) {
            book.trophies |= Quests.TROPHY_WHALE;
            book.setDirty();
            Quests.sync(level.getServer());
        }
        Tobia t = tobia(level, whale);
        if (t != null) {
            t.sign(com.naufraghi.tobia.Pictos.whaleThrown(), 80, Tobia.WAVE);
            t.playSound(com.naufraghi.ModSounds.TOBIA_LAUGH, 1.2F, 1.0F);
        }
    }

    public static void struck(ServerLevel level, Whale whale, Entity by) {
        if (by instanceof ServerPlayer p) {
            p.sendOverlayMessage(Component.translatable("naufraghi.whale.struck").withStyle(ChatFormatting.RED));
        }
        Tobia t = tobia(level, whale);
        if (t != null) {
            t.sign(com.naufraghi.tobia.Pictos.whaleHurt(), 80, Tobia.ANGRY);
        }
    }

    /** It lifts its flukes for the last time. */
    public static void left(ServerLevel level, Whale whale) {
        if (whale != passing || !seen) {
            return;
        }
        Tobia t = tobia(level, whale);
        if (t != null) {
            t.sign(com.naufraghi.tobia.Pictos.whaleGone(), 80, Tobia.NOD);
        }
    }

    /** Thrown by the whale a moment ago: the fall does not hurt. */
    public static boolean noFall(Entity entity) {
        Long until = NO_FALL.get(entity.getUUID());
        return until != null && until >= entity.level().getGameTime();
    }
}
