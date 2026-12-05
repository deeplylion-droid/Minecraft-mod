package com.naufraghi.rescue;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.SignalPyre;
import com.naufraghi.entity.Tobia;
import com.naufraghi.net.Net;
import com.naufraghi.quest.QuestBook;
import com.naufraghi.quest.Quests;
import com.naufraghi.server.Days;
import com.naufraghi.server.ModRules;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * The ships on the horizon. Every few days (game rules) an old steamer crosses the sea some 165
 * blocks off the camp, two and a half minutes from one end to the other: horn, Tobia shouting. It
 * sees the castaways only if a signal pyre burns while it passes (the taller the pyre, the sooner:
 * 18 seconds for the full tower; by night sooner, in the rain later) or a flare goes up. Then it
 * turns, comes to anchor off the beach and the ending begins. If nothing burns it sails on, and the
 * next one comes days later. The ship is not an entity: the clients draw it from {@link Net.Ship}.
 */
public final class Ships {
    private Ships() {
    }

    public static final int NONE = 0;
    public static final int PASSING = 1;
    public static final int NOTICED = 2;
    public static final int ARRIVED = 3;
    public static final int LEAVING = 4;
    public static final int PASS_TICKS = 20 * 150;
    public static final int APPROACH_TICKS = 20 * 45;
    public static final int WAIT_TICKS = 20 * 10;
    public static final int LEAVE_TICKS = 20 * 100;
    /** How far off the camp it passes, how long the stretch it covers. */
    public static final double DISTANCE = 165.0;
    public static final double SPAN = 440.0;
    /** It anchors between this near and this far from the fire, with this much open sea all round it. */
    public static final double ANCHOR_MIN = 56.0;
    public static final double ANCHOR_MAX = 164.0;
    public static final double HULL_ROOM = 30.0;
    /** Seconds of full pyre it takes to be seen. */
    public static final float NOTICE_SECONDS = 18.0F;
    /** Ticks the ending lasts on the clients. */
    public static final int ENDING_TICKS = 20 * 37;

    private static WeakReference<MinecraftServer> owner = new WeakReference<>(null);
    private static int phase;
    private static long start;
    private static int duration;
    private static Vec3 a = Vec3.ZERO;
    private static Vec3 b = Vec3.ZERO;
    private static float yaw0;
    private static float yaw1;
    private static Vec3 centre = Vec3.ZERO;
    private static Vec3 bearing = new Vec3(1, 0, 0);
    private static float signal;
    private static boolean half;
    private static boolean hinted;

    public static int phase() {
        return phase;
    }

    public static float signal() {
        return signal;
    }

    private static float heading(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(-(to.x - from.x), to.z - from.z) * Mth.RAD_TO_DEG);
    }

    /** Where the ship is (the same formula on the clients). */
    public static Vec3 position(long now, float partial) {
        float t = duration <= 0 ? 1.0F : Mth.clamp((now - start + partial) / duration, 0.0F, 1.0F);
        float k = switch (phase) {
            case NOTICED -> t * t * (3.0F - 2.0F * t);
            case LEAVING -> t * t;
            default -> t;
        };
        return a.lerp(b, k);
    }

    // ------------------------------------------------------------------ tick

    public static void tick(ServerLevel level) {
        MinecraftServer server = level.getServer();
        long now = level.getGameTime();
        if (owner.get() != server || start > now) {
            // another world (the integrated server of single player keeps the statics)
            owner = new WeakReference<>(server);
            phase = NONE;
        }
        QuestBook book = QuestBook.get(server);
        if (phase == NONE) {
            schedule(level, book, now);
            return;
        }
        long age = now - start;
        Vec3 pos = position(now, 0.0F);
        switch (phase) {
            case PASSING -> passing(level, book, now, age, pos);
            case NOTICED -> {
                if (age >= duration) {
                    set(level, ARRIVED, WAIT_TICKS, b, b, yaw1, yaw1);
                    horn(level, b, ModSounds.SHIP_HORN);
                }
            }
            case ARRIVED -> {
                if (age >= duration) {
                    ending(level, book);
                    Vec3 away = b.add(bearing.scale(420.0));
                    set(level, LEAVING, LEAVE_TICKS, b, away, yaw1, heading(b, away));
                }
            }
            case LEAVING -> {
                if (age >= duration) {
                    set(level, NONE, 0, b, b, yaw1, yaw1);
                }
            }
            default -> {
            }
        }
    }

    private static void schedule(ServerLevel level, QuestBook book, long now) {
        if (now % 40 != 9 || book.rescued || level.players().isEmpty()) {
            return;
        }
        int every = level.getGameRules().get(ModRules.SHIP_DAYS);
        if (every <= 0) {
            return;
        }
        RandomSource r = level.getRandom();
        long day = Days.day(level);
        long time = level.getOverworldClockTime() % 24000L;
        if (book.shipDay <= 0) {
            book.shipDay = Math.max(level.getGameRules().get(ModRules.SHIP_FIRST_DAY), day + 1 + r.nextInt(every));
            book.shipTime = 1500 + r.nextInt(9000);
            book.setDirty();
        }
        if (day > book.shipDay || day == book.shipDay && time > book.shipTime + 1500) {
            // it passed while nobody was there to see it
            book.shipDay = day + Math.max(1, every);
            book.shipTime = 1500 + r.nextInt(9000);
            book.setDirty();
            return;
        }
        if (day == book.shipDay && time >= book.shipTime) {
            if (com.naufraghi.server.Storm.raging(level)) {
                // no ship sails into that: it comes tomorrow
                book.shipDay = day + 1;
                book.setDirty();
                return;
            }
            start(level, book);
        }
    }

    /** Tobia has seen the finished pyre: a ship is due tomorrow morning. */
    public static void soon(ServerLevel level, QuestBook book) {
        if (book.rescued || level.getGameRules().get(ModRules.SHIP_DAYS) <= 0) {
            return;
        }
        long day = Days.day(level);
        if (book.shipDay <= 0 || book.shipDay > day + 1) {
            book.shipDay = day + 1;
            book.shipTime = 2500 + level.getRandom().nextInt(4000);
            book.setDirty();
        }
    }

    /** A ship appears now (also from the command). */
    public static boolean start(ServerLevel level, QuestBook book) {
        List<ServerPlayer> players = new ArrayList<>(level.players());
        players.removeIf(p -> p.isSpectator());
        if (players.isEmpty() || phase != NONE) {
            return false;
        }
        owner = new WeakReference<>(level.getServer());
        BlockPos camp = book.camp();
        Vec3 c = null;
        if (camp != null) {
            Vec3 cc = Vec3.atBottomCenterOf(camp);
            for (ServerPlayer p : players) {
                if (p.position().distanceToSqr(cc) < 220.0 * 220.0) {
                    c = cc;
                    break;
                }
            }
        }
        if (c == null) {
            double x = 0, z = 0;
            for (ServerPlayer p : players) {
                x += p.getX();
                z += p.getZ();
            }
            c = new Vec3(x / players.size(), level.getSeaLevel(), z / players.size());
        }
        RandomSource r = level.getRandom();
        // it passes on the side where the camp looks at the open sea
        double best = -1.0;
        Vec3 dir = new Vec3(1, 0, 0);
        int first = r.nextInt(16);
        for (int i = 0; i < 16; i++) {
            double ang = (first + i) * Math.PI / 8.0;
            Vec3 d = new Vec3(Math.cos(ang), 0, Math.sin(ang));
            double score = 0.0;
            for (int dist = 30; dist <= 110; dist += 20) {
                score += open(level, c.add(d.scale(dist)));
            }
            if (score > best) {
                best = score;
                dir = d;
            }
        }
        centre = c;
        bearing = dir;
        double y = level.getSeaLevel() - 0.12;
        Vec3 near = new Vec3(c.x + dir.x * DISTANCE, y, c.z + dir.z * DISTANCE);
        Vec3 along = new Vec3(-dir.z, 0, dir.x).scale(r.nextBoolean() ? 1.0 : -1.0);
        Vec3 from = near.subtract(along.scale(SPAN / 2.0));
        Vec3 to = near.add(along.scale(SPAN / 2.0));
        signal = 0.0F;
        half = false;
        hinted = false;
        set(level, PASSING, PASS_TICKS, from, to, heading(from, to), heading(from, to));
        book.shipsSeen++;
        book.shipDay = Days.day(level) + Math.max(1, level.getGameRules().get(ModRules.SHIP_DAYS));
        book.shipTime = 1500 + r.nextInt(9000);
        book.setDirty();
        horn(level, from.lerp(to, 0.15), ModSounds.SHIP_HORN);
        Component msg = Component.translatable("naufraghi.ship.sighted").withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : players) {
            p.sendOverlayMessage(msg);
        }
        Tobia tobia = Tobia.find(level);
        if (tobia != null) {
            tobia.pointAt(near, 120);
            tobia.say("naufraghi.tobia.ship.see", 110, Tobia.POINT);
        }
        return true;
    }

    /** 1 open sea, 0 land, 0.5 unknown (not loaded). */
    private static double open(ServerLevel level, Vec3 at) {
        BlockPos p = BlockPos.containing(at.x, level.getSeaLevel() - 1, at.z);
        if (!level.isLoaded(p)) {
            return 0.5;
        }
        return level.getFluidState(p).is(FluidTags.WATER) && level.getFluidState(p.below(2)).is(FluidTags.WATER) ? 1.0 : 0.0;
    }

    /** Room for the whole hull, whichever way it lies: open sea here and all round. */
    private static boolean clear(ServerLevel level, Vec3 at) {
        if (open(level, at) < 0.5) {
            return false;
        }
        for (int ring = 1; ring <= 2; ring++) {
            double r = HULL_ROOM * ring / 2.0;
            for (int i = 0; i < 8; i++) {
                double ang = i * Math.PI / 4.0 + ring * 0.39;
                if (open(level, at.add(Math.cos(ang) * r, 0.0, Math.sin(ang) * r)) < 0.5) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void passing(ServerLevel level, QuestBook book, long now, long age, Vec3 pos) {
        // who is burning a fire for it?
        float gain = 0.0F;
        for (SignalPyre p : SignalPyre.SERVER) {
            if (p.isAlive() && p.level() == level && p.burning() && p.position().distanceToSqr(pos) < 320.0 * 320.0) {
                gain = Math.max(gain, p.signal());
            }
        }
        if (gain > 0.0F) {
            if (level.isDarkOutside()) {
                gain *= 1.5F;
            }
            if (level.isRaining()) {
                gain *= 0.6F;
            }
            signal += gain / (NOTICE_SECONDS * 20.0F);
        }
        Tobia tobia = Tobia.find(level);
        if (!hinted && age > 120) {
            hinted = true;
            if (tobia != null && gain <= 0.0F) {
                tobia.say(SignalPyre.SERVER.stream().anyMatch(p -> p.isAlive() && p.level() == level)
                        ? "naufraghi.tobia.ship.light" : "naufraghi.tobia.ship.nopyre", 100, Tobia.ANGRY);
            }
        }
        if (!half && signal >= 0.5F) {
            half = true;
            Component msg = Component.translatable("naufraghi.ship.slowing").withStyle(ChatFormatting.YELLOW);
            for (ServerPlayer p : level.players()) {
                p.sendOverlayMessage(msg);
            }
        }
        if (signal >= 1.0F) {
            noticed(level, book, pos, tobia);
            return;
        }
        if (age > 0 && age % 700 == 0) {
            horn(level, pos, ModSounds.SHIP_HORN);
        }
        if (age >= duration) {
            // nobody called it: it sails on
            set(level, NONE, 0, b, b, yaw1, yaw1);
            Component msg = Component.translatable("naufraghi.ship.gone").withStyle(ChatFormatting.GRAY);
            for (ServerPlayer p : level.players()) {
                p.sendSystemMessage(msg);
            }
            if (tobia != null) {
                tobia.say("naufraghi.tobia.ship.gone", 120, Tobia.SAD);
            }
        }
    }

    private static void noticed(ServerLevel level, QuestBook book, Vec3 pos, @Nullable Tobia tobia) {
        // it comes for the fire that called it, and drops anchor where the sea is open all round the hull
        Vec3 focus = centre;
        float strongest = 0.0F;
        for (SignalPyre p : SignalPyre.SERVER) {
            if (p.isAlive() && p.level() == level && p.burning() && p.position().distanceToSqr(pos) < 320.0 * 320.0 && p.signal() > strongest) {
                strongest = p.signal();
                focus = p.position();
            }
        }
        Vec3 out = new Vec3(pos.x - focus.x, 0.0, pos.z - focus.z);
        out = out.lengthSqr() < 1.0 ? bearing : out.normalize();
        Vec3 target = null;
        search:
        for (double dist = ANCHOR_MIN; dist <= ANCHOR_MAX; dist += 12.0) {
            for (int k = 0; k < 9; k++) {
                // straight towards it first, then more and more to the sides
                float turn = ((k + 1) / 2) * (k % 2 == 0 ? 1.0F : -1.0F) * Mth.PI / 10.0F;
                Vec3 at = focus.add(out.yRot(turn).scale(dist));
                if (clear(level, at)) {
                    target = at;
                    break search;
                }
            }
        }
        if (target == null) {
            target = focus.add(out.scale(ANCHOR_MAX));
        }
        target = new Vec3(target.x, pos.y, target.z);
        set(level, NOTICED, APPROACH_TICKS, pos, target, yaw1, heading(pos, target));
        horn(level, pos, ModSounds.SHIP_HORN_TRIPLE);
        for (ServerPlayer p : level.players()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 30));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("naufraghi.ship.noticed.sub").withStyle(ChatFormatting.WHITE)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("naufraghi.ship.noticed").withStyle(ChatFormatting.GOLD)));
            level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.RESCUE_STING, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        if (tobia != null) {
            tobia.cheer(160);
            tobia.say("naufraghi.tobia.ship.noticed", 120, Tobia.TALK);
        }
    }

    private static void ending(ServerLevel level, QuestBook book) {
        book.rescued = true;
        book.rescuedDay = Days.day(level);
        book.trophies |= Quests.TROPHY_RESCUE;
        book.setDirty();
        List<String> names = new ArrayList<>();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            names.add(p.getGameProfile().name());
        }
        Net.Ending payload = new Net.Ending((int) book.rescuedDay, book.shellCount(), book.sharks, book.anacondas, book.deaths, names);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            Net.send(p, payload);
            // nothing can hurt them while the titles roll
            p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, ENDING_TICKS, 4, false, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, ENDING_TICKS, 0, false, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, ENDING_TICKS, 0, false, false, false));
        }
        Quests.sync(level.getServer());
    }

    /** A flare went up: worth half the watching (all of it by night). */
    public static void flare(ServerLevel level) {
        if (phase == PASSING && owner.get() == level.getServer()) {
            signal += level.isDarkOutside() ? 1.0F : 0.5F;
        }
    }

    public static void stop(ServerLevel level) {
        if (phase != NONE) {
            set(level, NONE, 0, b, b, yaw1, yaw1);
        }
    }

    // ------------------------------------------------------------------ to the clients

    private static void set(ServerLevel level, int newPhase, int ticks, Vec3 from, Vec3 to, float fromYaw, float toYaw) {
        phase = newPhase;
        start = level.getGameTime();
        duration = ticks;
        a = from;
        b = to;
        yaw0 = fromYaw;
        yaw1 = toYaw;
        Net.Ship payload = payload();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            Net.send(p, payload);
        }
    }

    private static Net.Ship payload() {
        return new Net.Ship(phase, start, duration, a.x, a.z, b.x, b.z, yaw0, yaw1);
    }

    public static void sync(ServerPlayer player) {
        if (owner.get() == player.level().getServer() && phase != NONE) {
            Net.send(player, payload());
        } else {
            Net.send(player, new Net.Ship(NONE, 0L, 0, 0, 0, 0, 0, 0.0F, 0.0F));
        }
    }

    /** The horn, heard from very far. */
    private static void horn(ServerLevel level, Vec3 at, SoundEvent sound) {
        for (ServerPlayer p : level.players()) {
            // from the ship's side, never so far that it is lost
            Vec3 d = at.subtract(p.position());
            double dist = d.length();
            Vec3 from = dist > 40.0 ? p.position().add(d.scale(40.0 / dist)) : at;
            // only to this player: with level.playSound everybody nearby would hear one horn per player
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.AMBIENT,
                    from.x, from.y + 4.0, from.z, 3.0F, 1.0F, level.getRandom().nextLong()));
        }
    }
}
