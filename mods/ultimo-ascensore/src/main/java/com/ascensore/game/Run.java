package com.ascensore.game;

import com.ascensore.Ascensore;
import com.ascensore.ModEntities;
import com.ascensore.ModSounds;
import com.ascensore.config.Settings;
import com.ascensore.game.FloorPlan.Part;
import com.ascensore.lift.Layout;
import com.ascensore.lift.Lift;
import com.ascensore.lift.LiftState;
import com.ascensore.lift.Phase;
import com.ascensore.net.Fx;
import com.ascensore.net.Net;
import com.ascensore.people.Kind;
import com.ascensore.people.Persona;
import com.ascensore.world.Canvas;
import com.ascensore.world.Corridor;
import com.ascensore.world.Theme;
import com.ascensore.world.Tower;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One game: from the top floor to the ground floor, with as many attempts as it takes. Everything is decided here, on the server; the clients only draw it.
 */
public final class Run {
    private static @Nullable Run current;

    public static @Nullable Run get() {
        return current;
    }

    /** Ticks from the bell to the doors that start moving. */
    private static final int BELL = 9;
    /** How long the first black screen lasts, and the one of the attempts after the first. */
    private static final int INTRO = 128;
    private static final int AGAIN = 62;
    /** The shortest and the longest trip between two floors. */
    public static final int TRIP_MIN = 68;
    public static final int TRIP_MAX = 210;
    /** Ticks after which the wall of the shaft covers the whole opening (ClientLift: 0.3 blocks per tick after 16 ticks). */
    private static final int COVERED = 19;
    /** For this many ticks after a pull the others only repeat it: with many hands on the lever, the second one must not open the doors again. */
    private static final int SAME_PULL = 24;
    /** Ticks from the doors that shut at the ground floor to the card with the results: the number over them goes up first. */
    private static final int RESULTS = 150;
    /** How near somebody must have come to be seen from the lift. */
    private static final double SEEN = 25.0;
    /** Where who was left outside waits: a black box, his screen is black anyway. */
    private static final Vec3 DARK_ROOM = new Vec3(40.5, Layout.FLOOR, 0.5);

    public final MinecraftServer server;
    public final ServerLevel level;
    public final int floors;
    public final double minutes;
    private final RandomSource random = RandomSource.create();
    private final Set<UUID> members = new LinkedHashSet<>();
    private List<ServerPlayer> within = List.of();

    private Director director;
    private Phase phase = Phase.INTRO;
    private int age;
    private int length;
    private long since;
    private int floor;
    private Theme theme = Theme.ALBERGO;
    private long seed;
    private float doorFrom;
    private boolean doorOpen;
    private long doorAt;
    private int doorTime;
    private int dark;
    private boolean paused;
    private int attempt = 1;
    /** Ticks of this attempt, and since the very beginning. */
    private int elapsed;
    private int total;

    private @Nullable FloorPlan plan;
    private @Nullable Canvas canvas;
    private int slice;
    private final List<Actor> actors = new ArrayList<>();
    /** Ticks since the doors started opening at this floor (-1 = not yet). */
    private int opened = -1;
    private int quiet;
    private int lampsOff;
    private boolean rushSent;
    private int calm;
    private int waitedAtDoor;
    private int nextFloor;
    private boolean hallDone;
    private int hallAge;
    private int empty;
    /** The passenger who does not get out at the ground floor. */
    private @Nullable Actor stays;
    private @Nullable Actor winner;
    /** The rules of their own of this floor and of this trip, if they have any. */
    private @Nullable Special special;
    private @Nullable Special trip;
    /** Something has its fingers between the doors. */
    private @Nullable Actor jam;
    private int jamAge;
    private int jamPulls;
    private int jamHands;
    private boolean forced;
    /** Until when it is pitch dark ({@link #total}). */
    private int blindUntil;

    /** Players who are not in the lift: left outside or taken. They come back at the end of the next corridor. */
    private final Set<UUID> strays = new LinkedHashSet<>();
    /** Faces of who was left outside: some come back different. */
    private final List<String> abandoned = new ArrayList<>();

    private int pulledAt = -100;
    private final Map<UUID, Integer> lastPull = new HashMap<>();
    private String lastLever = "";

    // what the last card tells
    private int saved;
    private int left;
    private int monstersOut;
    private int taken;
    private final Map<String, Integer> pulls = new LinkedHashMap<>();
    private final Map<String, Integer> outs = new LinkedHashMap<>();
    private final Map<String, Integer> blames = new LinkedHashMap<>();
    private final List<String> gotIn = new ArrayList<>();

    /** Set by the commands: the next floor will be like this. */
    private @Nullable String wantedKind;
    private @Nullable String wantedScene;
    private @Nullable String wantedTrip;
    private @Nullable Theme wantedTheme;
    private int wantedFloor;
    private @Nullable Auto auto;

    /** Ticks in a row that went wrong. */
    private int errors;
    /** How much time they are given: by how many they are and how quick they have been. */
    private Tension tension;
    /** The monsters met so far, in all the attempts. */
    private final Set<String> met = new java.util.HashSet<>();
    /** The reaction of this floor has already been counted. */
    private boolean measured;

    private Run(MinecraftServer server, ServerLevel level, int floors, double minutes, int players) {
        this.server = server;
        this.level = level;
        this.floors = floors;
        this.minutes = minutes;
        this.doorTime = doorTicks();
        this.tension = new Tension(this.difficulty());
        this.tension.players(players);
        this.director = new Director(floors, this.random.nextLong(), this.tension, this.doorTime, this.met, true);
    }

    /**
     * A mistake of the mod must not stop the server in the middle of a video: it goes in the log, and the lift goes on without the special thing it was doing. If it cannot go on
     * at all, everybody gets his things back.
     */
    private void broken(RuntimeException e) {
        this.errors++;
        if (this.errors == 1 || this.errors == 30) {
            Ascensore.LOG.error("Something went wrong at floor {} ({}, {} ticks)", this.floor, this.phase, this.age, e);
        }
        try {
            if (this.errors < 30) {
                this.nothingSpecial();
            } else {
                this.end(true);
            }
        } catch (RuntimeException again) {
            Ascensore.LOG.error("The lift stops here", again);
            current = null;
            Lift.setServer(LiftState.OFF);
            Net.sendAll(this.server, new Net.Sync(LiftState.OFF));
        }
    }

    private static int doorTicks() {
        return Math.max(8, (int) Math.round(Settings.get().doorSeconds * 20.0));
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Run r = current;
            if (r != null && r.server == server) {
                try {
                    r.tick();
                    r.errors = 0;
                } catch (RuntimeException e) {
                    r.broken(e);
                }
            }
        });
        // a run does not survive the server: who was in it gets his things back when he joins again
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            if (current != null && current.server == server) {
                current.end(false);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            current = null;
            Lift.setServer(LiftState.OFF);
        });
    }

    // ------------------------------------------------------------------ start and stop

    /** Everybody who is not a spectator gets in the lift; an error in Italian, or null. */
    public static @Nullable String start(MinecraftServer server, int floors, double minutes) {
        if (current != null) {
            return "L'ascensore sta già scendendo: prima /ascensore ferma.";
        }
        ServerLevel level = Tower.level(server);
        if (level == null) {
            return "Manca la dimensione dell'ascensore: riavvia il mondo con la mod installata.";
        }
        if (Kind.all().isEmpty() || com.ascensore.people.Skins.ready().isEmpty()) {
            return "Nel file della mod mancano i mostri o le persone: riscarica il jar.";
        }
        List<ServerPlayer> who = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isSpectator() && p.isAlive()) {
                who.add(p);
            }
        }
        if (who.isEmpty()) {
            return "Non c'è nessuno da far salire (gli spettatori restano fuori).";
        }
        Tower.force(level, true);
        Tower.cabin(level);
        Corridor.applyAll(level, Corridor.paint(Theme.ALBERGO, 1L, 0.0));
        darkRoom(level);
        Run r = new Run(server, level, floors, minutes, who.size());
        current = r;
        for (ServerPlayer p : who) {
            r.members.add(p.getUUID());
        }
        r.intro(INTRO);
        Ascensore.LOG.info("The lift starts: {} floors in {} minutes, {} players, difficulty {}", floors, minutes, who.size(), Settings.get().difficulty);
        return null;
    }

    private static void darkRoom(ServerLevel level) {
        net.minecraft.core.BlockPos c = net.minecraft.core.BlockPos.containing(DARK_ROOM);
        level.setChunkForced(c.getX() >> 4, c.getZ() >> 4, true);
        for (int x = -2; x <= 2; x++) {
            for (int y = -1; y <= 3; y++) {
                for (int z = -2; z <= 2; z++) {
                    boolean shell = Math.abs(x) == 2 || Math.abs(z) == 2 || y == -1 || y == 3;
                    level.setBlock(c.offset(x, y, z), shell ? com.ascensore.world.Mix.state("black_concrete") : Blocks.AIR.defaultBlockState(), Canvas.QUIET);
                }
            }
        }
    }

    /** Ends everything and sends everybody back where he was. */
    public void end(boolean told) {
        this.nothingSpecial();
        this.clear(true);
        for (ServerPlayer p : this.players()) {
            Luggage.giveBack(p);
            if (told) {
                Net.send(p, Net.Event.of(Fx.STOPPED));
            }
        }
        this.phase = Phase.OFF;
        Lift.setServer(LiftState.OFF);
        Net.sendAll(this.server, new Net.Sync(LiftState.OFF));
        Tower.force(this.level, false);
        net.minecraft.core.BlockPos dark = net.minecraft.core.BlockPos.containing(DARK_ROOM);
        this.level.setChunkForced(dark.getX() >> 4, dark.getZ() >> 4, false);
        current = null;
        Ascensore.LOG.info("The lift stops after {} ticks, attempt {}", this.total, this.attempt);
    }

    /** Who comes in late, or comes back after a disconnection. */
    public void join(ServerPlayer p) {
        boolean known = this.members.contains(p.getUUID());
        if (!known && (p.isSpectator() || this.phase == Phase.HALL)) {
            Net.send(p, new Net.Sync(this.state()));
            return;
        }
        this.members.add(p.getUUID());
        Luggage.take(p);
        this.seat(p, this.indexOf(p));
        Net.send(p, new Net.Sync(this.state()));
        Ascensore.LOG.info("{} gets in the lift at floor {}", p.getGameProfile().name(), this.floor);
    }

    private int indexOf(ServerPlayer p) {
        int i = 0;
        for (UUID id : this.members) {
            if (id.equals(p.getUUID())) {
                return i;
            }
            i++;
        }
        return 0;
    }

    public boolean has(ServerPlayer p) {
        return this.members.contains(p.getUUID());
    }

    private void seat(ServerPlayer p, int i) {
        p.stopRiding();
        p.setGameMode(GameType.ADVENTURE);
        Vec3 at = Layout.start(i);
        p.teleportTo(this.level, at.x, at.y, at.z, Set.of(), 0.0F, 0.0F, true);
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.removeAllEffects();
        p.clearFire();
        p.resetFallDistance();
        this.strays.remove(p.getUUID());
    }

    // ------------------------------------------------------------------ who

    public List<ServerPlayer> players() {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : this.members) {
            ServerPlayer p = this.server.getPlayerList().getPlayer(id);
            if (p != null) {
                out.add(p);
            }
        }
        return out;
    }

    /** The players who are in the lift now. */
    private List<ServerPlayer> inside() {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : this.players()) {
            if (p.level() == this.level && Layout.inside(p.getX(), p.getY(), p.getZ())) {
                out.add(p);
            }
        }
        return out;
    }

    /** The players who were in the lift at the beginning of this tick. */
    List<ServerPlayer> within() {
        return this.within;
    }

    /** Is nothing coming out of the ceiling now? */
    boolean quietTrip() {
        return this.trip == null;
    }

    /** The nearest player in the lift. */
    @Nullable ServerPlayer nearest(double x, double z) {
        ServerPlayer best = null;
        double d = 1.0E9;
        for (ServerPlayer p : this.inside()) {
            double e = p.distanceToSqr(x, p.getY(), z);
            if (e < d) {
                d = e;
                best = p;
            }
        }
        return best;
    }

    public List<Actor> actors() {
        return this.actors;
    }

    private List<String> aboardSkins() {
        List<String> out = new ArrayList<>();
        for (Actor a : this.actors) {
            if (a.aboard()) {
                out.add(a.body.skin());
            }
        }
        return out;
    }

    private List<String> playerSkins() {
        List<String> out = new ArrayList<>();
        for (ServerPlayer p : this.players()) {
            out.add("player:" + p.getUUID());
        }
        return out;
    }

    // ------------------------------------------------------------------ the doors

    private float line() {
        return this.state().line(this.level.getGameTime(), 0.0F);
    }

    /** How wide the opening is now, in blocks. */
    public double width() {
        return this.state().gap(this.level.getGameTime(), 0.0F) * 2.0;
    }

    public boolean closing() {
        return (this.phase == Phase.FLOOR || this.phase == Phase.SHUT) && !this.doorOpen && this.opened >= 0;
    }

    /** Ticks since the doors began to open at this floor, or -1. */
    int total() {
        return this.total;
    }

    public int openFor() {
        return this.opened;
    }

    private void doors(boolean open) {
        this.doorFrom = this.line();
        this.doorOpen = open;
        this.doorAt = this.level.getGameTime();
        this.cabinSound(open ? "porte_apri" : "porte_chiudi", 0.0, 1.0F);
        Tower.lever(this.level, !open);
        this.sync();
    }

    /** Somebody clicked the lever. */
    public void lever(@Nullable ServerPlayer p) {
        int gap = p == null ? 1000 : this.total - this.lastPull.getOrDefault(p.getUUID(), -1000);
        if (p != null) {
            this.lastPull.put(p.getUUID(), this.total);
            if (!Layout.inside(p.getX(), p.getY(), p.getZ())) {
                return;
            }
        }
        if (this.jam != null) {
            if (gap >= 2) {
                this.pullAgainst(p);
            }
            return;
        }
        boolean can = this.phase == Phase.FLOOR && this.opened >= 0 && (this.doorOpen || this.line() > 0.0F);
        if (!can) {
            this.toAll(Net.Event.of(Fx.LOCKED));
            return;
        }
        if (!this.doorOpen && (this.total - this.pulledAt < SAME_PULL || gap < 14)) {
            // the same pull, seen by more hands: who hammers on the lever must not open the doors again
            return;
        }
        if (this.doorOpen && this.total - this.pulledAt < 6) {
            return;
        }
        this.pulledAt = this.total;
        String quick = this.doorOpen ? this.measure() : "";
        this.doors(!this.doorOpen);
        this.lastLever = p == null ? "" : p.getGameProfile().name();
        if (p != null && !this.doorOpen) {
            this.pulls.merge(this.lastLever, 1, Integer::sum);
        }
        this.toAll(new Net.Event(Fx.LEVER, this.doorOpen ? 0 : 1, 0, this.lastLever));
        this.cabinSound("leva", -2.5, 1.0F);
        Ascensore.LOG.info("{} the doors at floor {}, {} ticks after they began to open: {}", this.doorOpen ? "Open" : "Shut", this.floor, this.opened, (this.lastLever.isEmpty() ? "by itself" : this.lastLever) + quick);
    }

    /** How quick they have been this time, if there was a monster that showed itself: from now on the monsters know it. */
    private String measure() {
        if (this.measured || this.plan == null) {
            return "";
        }
        int shown = -1;
        boolean hidden = false;
        for (Actor a : this.actors) {
            if (a.monster() && a.outside() && a.part.way().hides()) {
                shown = Math.max(shown, a.turnedAt);
                hidden |= !a.revealed();
            }
        }
        if (shown < 0 && !hidden) {
            return "";
        }
        this.measured = true;
        if (shown >= 0) {
            this.tension.reacted((this.total - shown) / 20.0);
            return String.format(java.util.Locale.ROOT, " (%.2f s after it showed itself, of %.2f; usually %.2f)", (this.total - shown) / 20.0, this.plan.margin() / 20.0, this.tension.usual());
        }
        this.tension.guessed();
        return " (before it showed itself)";
    }

    // ------------------------------------------------------------------ every tick

    private void tick() {
        List<ServerPlayer> players = this.players();
        if (players.isEmpty()) {
            if (++this.empty > 2400) {
                this.end(false);
            }
            // the clock stands still for who is out
            this.since++;
            this.doorAt++;
            return;
        }
        if (this.empty > 0) {
            this.empty = 0;
            this.sync();
        }
        this.age++;
        this.total++;
        switch (this.phase) {
            case INTRO -> this.tickIntro(players);
            case TRAVEL -> this.tickTravel();
            case STUCK -> {
            }
            case FLOOR -> this.tickFloor();
            case SHUT -> this.tickShut();
            case LOST -> this.tickLost(players);
            case HALL -> this.tickHall(players);
            default -> {
            }
        }
        if (current != this) {
            return;
        }
        if (this.phase != Phase.INTRO && this.phase != Phase.LOST && this.phase != Phase.HALL) {
            this.elapsed++;
        }
        if (this.blindUntil > 0 && this.total >= this.blindUntil) {
            this.blindUntil = 0;
            this.dark = LiftState.LIGHTS_ON;
            this.cabinSound("sfarfallio", -3.0, 0.8F);
            this.sync();
        }
        if (this.trip != null && (this.phase == Phase.TRAVEL || this.phase == Phase.STUCK) && !this.paused) {
            this.trip.tick();
        } else if (this.special != null && (this.phase == Phase.FLOOR || this.phase == Phase.SHUT)) {
            this.special.tick();
        }
        this.within = this.inside();
        for (Actor a : List.copyOf(this.actors)) {
            try {
                a.tick(this);
            } catch (RuntimeException e) {
                Ascensore.LOG.error("{} of floor {} cannot go on: removed", a.kind == null ? "Somebody" : a.kind.id(), this.floor, e);
                this.remove(a);
            }
            if (this.phase == Phase.LOST && this.age == 0) {
                break;
            }
        }
        if (this.jam != null) {
            this.tickJam();
        }
        this.meetings();
        this.guard(players);
        if (this.auto != null) {
            this.auto.tick(this);
        }
    }

    /** Nobody wanders off: who fell, died or was sent elsewhere is put back in the lift; nobody gets hungry. */
    private void guard(List<ServerPlayer> players) {
        if (this.total % 10 != 0 || this.phase == Phase.INTRO) {
            return;
        }
        for (ServerPlayer p : players) {
            if (!p.isAlive()) {
                continue;
            }
            if (p.isSpectator() && !this.strays.contains(p.getUUID())) {
                continue;
            }
            boolean here = p.level() == this.level && p.getY() > Layout.FLOOR - 4 && p.getY() < Layout.FLOOR + 8;
            if (!here && !p.isCreative()) {
                if (!Luggage.has(p)) {
                    Luggage.take(p);
                }
                this.seat(p, this.indexOf(p));
            }
            if (this.total % 100 == 0) {
                p.getFoodData().setFoodLevel(20);
                p.setHealth(p.getMaxHealth());
            }
        }
    }

    // ------------------------------------------------------------------ the black screen

    private void intro(int ticks) {
        this.nothingSpecial();
        this.enter(Phase.INTRO, ticks);
        this.floor = this.floors;
        this.theme = Theme.ALBERGO;
        this.doorFrom = 0.0F;
        this.doorOpen = false;
        this.doorAt = this.level.getGameTime() - 1000L;
        this.dark = LiftState.LIGHTS_ON;
        this.elapsed = 0;
        this.saved = 0;
        this.left = 0;
        this.strays.clear();
        this.abandoned.clear();
        this.sync();
        this.toAll(this.attempt == 1 ? Net.Event.of(Fx.INTRO, this.attempt) : Net.Event.of(Fx.AGAIN, this.attempt));
    }

    private void tickIntro(List<ServerPlayer> players) {
        if (this.age == 12) {
            Tower.cabin(this.level);
            int i = 0;
            for (ServerPlayer p : players) {
                Luggage.take(p);
                this.seat(p, i++);
            }
            this.prepare(this.floors);
        }
        if (this.canvas != null && this.age > 12) {
            this.paint(6);
        }
        if (this.age >= this.length) {
            this.enter(Phase.TRAVEL, 74);
            this.toAll(Net.Event.of(Fx.DEPART, -1));
            this.cabinSound("partenza", -5.0, 0.8F);
            this.sync();
        }
    }

    // ------------------------------------------------------------------ between two floors

    /** Decides what waits at the next floor and starts painting its corridor. */
    private void prepare(int next) {
        this.nextFloor = next;
        this.tension.players(this.players().size());
        this.special = null;
        double p = this.director.progress(next);
        if (next <= 1) {
            this.plan = null;
            this.theme = Theme.HALL;
            this.seed = this.random.nextLong();
        } else {
            FloorPlan f;
            if (!this.strays.isEmpty()) {
                List<String> skins = new ArrayList<>();
                for (UUID id : this.strays) {
                    skins.add("player:" + id);
                }
                f = this.director.strays(next, skins);
            } else if (this.wantedScene != null || this.wantedKind != null) {
                String scene = this.wantedScene != null ? this.wantedScene : "trasformato";
                if (this.wantedScene == null && this.wantedKind != null) {
                    Kind k = Kind.byId(this.wantedKind);
                    scene = k != null && !k.disguised() ? "viene" : "trasformato";
                }
                f = this.director.plan(next, scene, this.wantedKind, this.aboardSkins(), this.playerSkins());
                this.wantedKind = null;
                this.wantedScene = null;
            } else if (!this.abandoned.isEmpty() && this.random.nextInt(3) != 0) {
                f = this.director.revenge(next, this.abandoned.removeLast());
            } else {
                f = this.director.plan(next, this.aboardSkins(), this.playerSkins());
            }
            this.plan = f;
            this.special = Special.floor(this, f);
            this.theme = this.wantedTheme != null ? this.wantedTheme : f.theme();
            this.wantedTheme = null;
            this.seed = f.seed();
        }
        this.canvas = Corridor.paint(this.theme, this.seed, p);
        this.slice = 0;
    }

    private void paint(int slices) {
        if (this.canvas != null) {
            this.canvas.apply(this.level, this.slice, this.slice + slices);
            this.slice += slices;
            if (this.slice >= Canvas.slices()) {
                this.canvas = null;
                if (this.special != null) {
                    this.special.painted();
                }
            }
        }
    }

    /** How long the trip to the floor just prepared must last, so that the whole descent takes the minutes asked for. */
    private int trip() {
        if (this.plan == null) {
            return 150;
        }
        double target = this.minutes * 1200.0 * (this.attempt > 1 ? 0.82 : 1.0) - 190.0;
        int stops = this.nextFloor - 1;
        double p = this.director.progress(this.nextFloor);
        // a little slower at the top, a little faster at the bottom
        double share = (target - this.elapsed) / stops * (1.10 - 0.20 * p) / (1.10 - 0.20 * (1.0 + p) / 2.0);
        double scene = BELL + this.plan.lasts() + this.doorTime + 30.0;
        return (int) Mth.clamp(share - scene, TRIP_MIN, TRIP_MAX);
    }

    /** @param up how many floors up; 0 = one down, as always */
    private void depart(int up) {
        for (ServerPlayer p : this.players()) {
            if (this.strays.contains(p.getUUID())) {
                p.teleportTo(this.level, DARK_ROOM.x, DARK_ROOM.y, DARK_ROOM.z, Set.of(), 180.0F, 0.0F, true);
            }
        }
        boolean asked = this.wantedFloor > 0;
        int next = asked ? this.wantedFloor : up > 0 ? Math.min(this.floors, this.floor + up) : this.floor - 1;
        this.wantedFloor = 0;
        if (this.special != null) {
            this.special.over();
        }
        this.prepare(next);
        String what = this.wantedTrip != null ? this.wantedTrip : up > 0 || next <= 1 || !this.strays.isEmpty() ? "" : this.director.trip(next);
        this.wantedTrip = null;
        this.trip = what.equals("braccio") && this.saved < 3 ? null : Special.trip(this, what);
        // who asks for a floor with the command does not want to wait
        int ticks = asked ? 74 : this.trip();
        if (this.trip != null) {
            ticks = Math.max(ticks, 120);
        }
        this.enter(Phase.TRAVEL, ticks);
        this.floor = next;
        this.calm = this.age + 50;
        this.toAll(Net.Event.of(Fx.DEPART, up > 0 ? 1 : -1));
        this.cabinSound("partenza", -5.0, 0.8F);
        this.sync();
        if (this.plan != null) {
            Ascensore.LOG.info("Floor {}: {} ({}), {} people and {}, trip of {} ticks, expected {} at the floor, {} elapsed", next, this.plan.scene(), this.theme.id, this.plan.people(),
                    this.plan.monsters() == 0 ? "no monster" : this.plan.kinds(), ticks, this.plan.lasts(), this.elapsed);
            if (this.trip != null || this.plan.hands()) {
                Ascensore.LOG.info("On the way: {}{}", this.trip == null ? "nothing" : what, this.plan.hands() ? ", hands at the doors" : "");
            }
        } else {
            Ascensore.LOG.info("The ground floor after {} ticks", this.elapsed);
        }
    }

    private void tickTravel() {
        // who is outside goes up with the corridor: gone only when the wall of the shaft covers the whole opening, and then the next corridor is painted
        if (this.age == COVERED) {
            for (Actor a : List.copyOf(this.actors)) {
                if (!a.aboard()) {
                    this.remove(a);
                }
            }
        } else if (this.age > COVERED) {
            this.paint(5);
        }
        if (this.age == 24 && this.length > 100 && this.attemptFlicker()) {
            this.toAll(Net.Event.of(Fx.FLICKER, 24 + this.random.nextInt(30)));
            this.cabinSound("sfarfallio", -5.5, 0.9F);
        } else if (this.age == 40 && this.length > 110 && this.random.nextInt(7) == 0) {
            // something walks on the roof
            this.cabinSound("tetto", -6.0, 1.3F);
            this.shake(0.3F, 8);
        }
        if (this.paused) {
            this.length = 0;
            return;
        }
        if (this.length == 0 && (this.trip == null || !this.trip.keeps())) {
            this.enter(Phase.TRAVEL, 60);
            this.sync();
        }
        if (this.age == this.length - 26) {
            this.cabinSound("frenata", -5.0, 0.8F);
        }
        if (this.age >= this.length && this.canvas == null) {
            if (this.trip != null && this.trip.keeps()) {
                // not yet: the wall of the shaft runs on
                if (this.length > 0) {
                    this.length = 0;
                    this.sync();
                }
                return;
            }
            if (this.trip != null) {
                this.trip.over();
                this.trip = null;
            }
            if (this.nextFloor <= 1) {
                this.hall();
            } else {
                this.arrive();
            }
        }
    }

    private boolean attemptFlicker() {
        return this.random.nextFloat() < 0.18F + 0.3F * (float) this.director.progress(this.floor);
    }

    // ------------------------------------------------------------------ at a floor

    private void arrive() {
        this.enter(Phase.FLOOR, 0);
        this.opened = -1;
        this.quiet = 0;
        this.lampsOff = 0;
        this.rushSent = false;
        this.waitedAtDoor = 0;
        this.forced = false;
        this.pulledAt = -100;
        this.measured = false;
        int n = 0;
        for (ServerPlayer p : this.players()) {
            if (this.strays.contains(p.getUUID())) {
                p.teleportTo(this.level, Layout.MID + (n % 2 == 0 ? -1.2 : 1.2) * (n + 1) / 2.0, Layout.FLOOR, 36.0 + n * 1.5, Set.of(), 180.0F, 0.0F, true);
                Net.send(p, Net.Event.of(Fx.RUN));
                n++;
            }
        }
        this.strays.clear();
        for (Part part : this.plan.parts()) {
            this.spawn(part);
        }
        this.toAll(Net.Event.of(Fx.DING, this.floor));
        this.cabinSound("ding", -1.5, 1.0F);
        if (this.special != null) {
            this.special.arrived();
        }
        this.sync();
    }

    private @Nullable Actor spawn(Part part) {
        Persona body = ModEntities.PERSONA.create(this.level, EntitySpawnReason.EVENT);
        if (body == null) {
            return null;
        }
        Kind k = part.monster() ? Kind.byId(part.kind()) : null;
        body.who(part.kind(), part.skin(), part.tells());
        Actor a = new Actor(body, part, k);
        this.level.addFreshEntity(body);
        this.actors.add(a);
        return a;
    }

    private void tickFloor() {
        if (this.age == BELL) {
            this.opened = 0;
            this.doors(true);
        } else if (this.opened >= 0) {
            this.opened++;
        }
        if (this.opened < 0) {
            return;
        }
        if (!this.doorOpen && this.line() <= 0.0F) {
            this.shut();
            return;
        }
        boolean somebody = false;
        for (Actor a : this.actors) {
            somebody |= a.outside();
        }
        for (ServerPlayer p : this.players()) {
            somebody |= p.level() == this.level && p.getZ() > 2.0 && !this.strays.contains(p.getUUID()) && this.opened < 260;
        }
        if (somebody || !this.doorOpen || this.opened < this.doorTime) {
            this.quiet = 0;
            return;
        }
        this.quiet++;
        int late = this.quiet - this.plan.quiet();
        if (late > 0 && late % 9 == 1 && this.lampsOff < Layout.LAMPS) {
            // from the far end towards the lift
            int i = Layout.LAMPS - 1 - this.lampsOff++;
            Corridor.lamp(this.level, i, false);
            this.sound("luce_spenta", Layout.MID, Layout.lampZ(i), 1.6F, 0.9F + 0.03F * this.lampsOff);
            this.toAll(Net.Event.of(Fx.LAMP, i));
        } else if (this.lampsOff >= Layout.LAMPS && !this.rushSent && late > Layout.LAMPS * 9 + 10) {
            this.rushSent = true;
            Actor a = this.spawn(this.director.rush(this.floor));
            if (a != null) {
                a.now();
            }
        }
    }

    /** Something has shown what it is: its sound, the lamps that flicker, everybody afraid. */
    void revealed(Actor a) {
        for (String s : a.kind.onTurn()) {
            this.sound(s, a.x(), a.z(), 2.0F, 0.95F + this.random.nextFloat() * 0.1F);
        }
        this.calm = Integer.MAX_VALUE;
        Ascensore.LOG.debug("{} shows itself at {} blocks, {} ticks after the doors", a.kind.id(), a.z(), this.opened);
    }

    void atDoor(Actor a) {
        this.sound("colpo_porta", a.x(), 0.4, 1.8F, 0.8F);
        this.shake(0.6F, 9);
        this.toAll(Net.Event.of(Fx.FLICKER, 16));
    }

    /** A person is through the doors. */
    void boarded(Actor a) {
        int place = 0;
        boolean free;
        do {
            free = true;
            for (Actor o : this.actors) {
                if (o != a && o.aboard() && o.place == place) {
                    free = false;
                    place++;
                    break;
                }
            }
        } while (!free);
        a.place = place;
        a.stage(Actor.Stage.BOARDING);
        this.saved++;
        this.toAll(Net.Event.of(Fx.SAVED, this.saved));
        if (this.random.nextInt(3) == 0) {
            this.sound("sollievo", a.x(), a.z(), 0.8F, 0.95F + this.random.nextFloat() * 0.15F);
        }
        this.sync();
    }

    /** It is in. */
    void breach(Actor a) {
        a.stage(Actor.Stage.INSIDE);
        if (this.phase != Phase.LOST) {
            this.tension.beaten(this.plan == null ? 2.0 : this.plan.margin() / 20.0);
            this.lose(a.kind, a.body.skin(), a);
        }
    }

    /** What happens when somebody meets something in the corridor. */
    private void meetings() {
        if (this.phase != Phase.FLOOR && this.phase != Phase.SHUT) {
            return;
        }
        for (Actor m : List.copyOf(this.actors)) {
            if (!m.revealed() || m.stage != Actor.Stage.RUSH) {
                continue;
            }
            for (Actor h : List.copyOf(this.actors)) {
                if (!h.monster() && h.outside() && h.stage != Actor.Stage.WAIT && Math.abs(h.z() - m.z()) < 0.9 && Math.abs(h.x() - m.x()) < 1.1) {
                    this.taken++;
                    this.sound("urlo_vittima", h.x(), h.z(), 1.8F, 0.95F + this.random.nextFloat() * 0.1F);
                    this.sound("carne", h.x(), h.z(), 1.6F, 1.0F);
                    this.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), h.x(), Layout.FLOOR + 1.1, h.z(), 60, 0.3, 0.5, 0.3, 0.15);
                    this.remove(h);
                }
            }
            for (ServerPlayer p : this.players()) {
                if (p.level() == this.level && !p.isSpectator() && p.getZ() > 0.9 && Math.abs(p.getZ() - m.z()) < 1.0 && Math.abs(p.getX() - m.x()) < 1.3 && !this.strays.contains(p.getUUID())) {
                    this.take(p, m);
                }
            }
        }
    }

    /** It took a player in the corridor: he comes back at the next floor, from the far end. */
    private void take(ServerPlayer p, Actor m) {
        this.strays.add(p.getUUID());
        this.outs.merge(p.getGameProfile().name(), 1, Integer::sum);
        this.sound("urlo_vittima", p.getX(), p.getZ(), 1.8F, 1.0F);
        this.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), p.getX(), Layout.FLOOR + 1.1, p.getZ(), 70, 0.3, 0.5, 0.3, 0.15);
        Net.send(p, new Net.Scare(m.kind.id(), m.body.skin(), false, this.floor, this.elapsed, this.attempt, ""));
        p.teleportTo(this.level, DARK_ROOM.x, DARK_ROOM.y, DARK_ROOM.z, Set.of(), 180.0F, 0.0F, true);
        Ascensore.LOG.info("{} was taken by {} at floor {}", p.getGameProfile().name(), m.kind.id(), this.floor);
    }

    // ------------------------------------------------------------------ doors shut

    private void shut() {
        this.enter(Phase.SHUT, 0);
        this.cabinSound("porte_tonfo", 0.0, 1.2F);
        this.toAll(Net.Event.of(Fx.SLAM));
        this.shake(0.22F, 5);
        for (ServerPlayer p : this.players()) {
            if (p.level() != this.level || p.isSpectator() || this.strays.contains(p.getUUID())) {
                continue;
            }
            if (p.getZ() >= -0.45 && p.getZ() < 0.55) {
                // between the doors: pulled in
                p.teleportTo(this.level, Mth.clamp(p.getX(), -0.6, 1.6), Layout.FLOOR, -1.4, Set.of(), p.getYRot(), p.getXRot(), true);
            } else if (p.getZ() >= 0.55) {
                this.strays.add(p.getUUID());
                this.outs.merge(p.getGameProfile().name(), 1, Integer::sum);
                Net.send(p, Net.Event.of(Fx.OUTSIDE));
                Ascensore.LOG.info("{} was left outside at floor {}", p.getGameProfile().name(), this.floor);
            }
        }
        this.sync();
    }

    private void tickShut() {
        if (this.jam != null || this.doorOpen) {
            return;
        }
        boolean coming = false;
        boolean at = false;
        boolean banging = false;
        for (Actor a : this.actors) {
            coming |= a.revealed() && (a.stage == Actor.Stage.TURN || a.stage == Actor.Stage.RUSH);
            at |= a.stage == Actor.Stage.AT_DOOR;
            banging |= a.stage == Actor.Stage.BANG;
        }
        if (at) {
            this.waitedAtDoor++;
            if (this.waitedAtDoor > 22 && !this.forced && this.plan != null && this.plan.hands()) {
                for (Actor a : this.actors) {
                    if (a.stage == Actor.Stage.AT_DOOR) {
                        this.jam(a);
                        return;
                    }
                }
            }
        }
        boolean go = this.waitedAtDoor > 27 || !at && !coming && this.age > (banging ? 34 : 11) || this.age > (this.plan != null && this.plan.hands() && !this.forced ? 180 : 80);
        if (!go) {
            return;
        }
        int lost = 0;
        for (Actor a : this.actors) {
            // who was still in the dark at the far end was not there for anybody
            if (!a.monster() && a.outside() && a.stage != Actor.Stage.WAIT && a.z() < SEEN) {
                lost++;
                this.abandoned.add(a.body.skin());
            } else if (a.monster() && a.outside()) {
                this.monstersOut++;
            }
        }
        if (this.inside().isEmpty()) {
            // nobody is in the lift any more
            Kind k = null;
            String skin = "";
            for (Actor a : this.actors) {
                if (a.monster()) {
                    k = a.kind;
                    skin = a.body.skin();
                }
            }
            this.lose(k != null ? k : Kind.byId(this.director.rush(this.floor).kind()), skin, null);
            return;
        }
        int up = 0;
        if (lost > 0) {
            this.left += lost;
            String rule = Settings.get().abandoned;
            if (rule.equals("perdi")) {
                this.lose(null, this.abandoned.getLast(), null);
                return;
            }
            if (rule.equals("risali")) {
                int step = Settings.get().floorsUp > 0 ? Settings.get().floorsUp : this.tension.penalty();
                up = Math.min(step, this.floors - this.floor);
            }
            for (ServerPlayer p : this.players()) {
                if (!this.strays.contains(p.getUUID())) {
                    Net.send(p, new Net.Event(Fx.LEFT, this.left, up, ""));
                }
            }
        }
        this.depart(up);
    }

    // ------------------------------------------------------------------ it got in

    private void lose(@Nullable Kind k, String skin, @Nullable Actor by) {
        this.nothingSpecial();
        String id = k == null ? "" : k.id();
        Ascensore.LOG.info("Attempt {} ends at floor {} after {} ticks: {}", this.attempt, this.floor, this.elapsed, k == null ? "a person was left outside" : id + " got in");
        if (k != null) {
            this.gotIn.add(k.name());
        }
        if (!this.lastLever.isEmpty()) {
            this.blames.merge(this.lastLever, 1, Integer::sum);
        }
        this.winner = by;
        boolean show = Settings.get().scare && k != null;
        for (ServerPlayer p : this.players()) {
            Net.send(p, new Net.Scare(show ? id : "", show ? skin : k == null ? "" : k.name(), true, this.floor, this.elapsed, this.attempt + 1, this.lastLever));
        }
        this.enter(Phase.LOST, 12 + (show ? k.attack() : 0) + 88);
        this.age = 0;
        this.dark = LiftState.BLACK;
        this.sync();
    }

    private void tickLost(List<ServerPlayer> players) {
        if (this.age == 30) {
            this.clear(true);
            this.winner = null;
            this.doorFrom = 0.0F;
            this.doorOpen = false;
            this.doorAt = this.level.getGameTime() - 1000L;
            Tower.cabin(this.level);
            int i = 0;
            for (ServerPlayer p : players) {
                this.seat(p, i++);
            }
            this.sync();
        }
        if (this.age >= this.length) {
            this.attempt++;
            if (this.tension.difficulty() != this.difficulty()) {
                this.tension = new Tension(this.difficulty());
            }
            this.tension.players(this.players().size());
            this.director = new Director(this.floors, this.random.nextLong(), this.tension, this.doorTime = doorTicks(), this.met, false);
            this.intro(AGAIN);
        }
    }

    // ------------------------------------------------------------------ the ground floor

    private void hall() {
        this.enter(Phase.HALL, 0);
        this.floor = 1;
        this.opened = 0;
        this.hallDone = false;
        this.hallAge = 0;
        this.toAll(Net.Event.of(Fx.HALL, this.saved));
        this.cabinSound("ding", -1.5, 1.0F);
        this.doors(true);
        Ascensore.LOG.info("Out! {} ticks, attempt {}, {} saved, {} left outside, {} monsters kept out", this.elapsed, this.attempt, this.saved, this.left, this.monstersOut);
    }

    private void tickHall(List<ServerPlayer> players) {
        if (this.hallDone) {
            this.hallAge++;
            if (this.hallAge > 60 && this.hallAge % 6 == 0 && this.floor < this.floors) {
                // the number goes up again, with nobody at the lever
                this.floor++;
                this.sync();
            }
            if (this.hallAge == this.doorTime + 8) {
                // and then there are only his eyes behind the glass
                Tower.blind(this.level);
                this.sound("luce_spenta", Layout.MID, 0.0, 1.5F, 0.8F);
            }
            if (this.hallAge == RESULTS) {
                this.results();
            } else if (this.hallAge > RESULTS + 260) {
                this.end(false);
            }
            return;
        }
        // the people who were saved run out, one after the other; the last one stays where he is
        List<Actor> in = new ArrayList<>();
        for (Actor a : this.actors) {
            if (a.aboard()) {
                in.add(a);
            }
        }
        in.sort((a, b) -> Double.compare(b.z(), a.z()));
        if (this.age == 1) {
            this.stays = in.size() > 1 ? in.getLast() : null;
        }
        for (Actor a : List.copyOf(this.actors)) {
            if (a.stage == Actor.Stage.GONE) {
                continue;
            }
            int i = in.indexOf(a);
            if (a == this.stays) {
                continue;
            }
            if (this.age > this.doorTime + 4 + i * 5) {
                a.leave(0.27 + 0.02 * (i % 4), i);
            }
            if (a.z() > 34.5) {
                this.remove(a);
            }
        }
        if (this.age == this.doorTime + 10 && !in.isEmpty()) {
            this.sound("esultanza", Layout.MID, 3.0, 1.6F, 1.0F);
        }
        boolean far = true;
        boolean out = true;
        for (ServerPlayer p : players) {
            boolean counts = p.level() == this.level && !p.isSpectator();
            far &= !counts || p.getZ() > 11.0;
            out &= !counts || p.getZ() > 1.5;
        }
        // when they have gone far enough; or they are out and are only standing there; or somebody never leaves the lift
        if (far && this.age > 60 || out && this.age > 260 + in.size() * 5 || this.age > 900) {
            int n = 0;
            for (ServerPlayer p : players) {
                if (p.level() == this.level && !p.isSpectator() && p.getZ() < 1.5) {
                    // whoever did not move is put out of the doors, each in a place of his own
                    p.teleportTo(this.level, Layout.MID + (n % 3 - 1) * 1.3, Layout.FLOOR, 4.0 + n / 3 * 1.3, Set.of(), 0.0F, 0.0F, true);
                    n++;
                }
            }
            this.hallDone = true;
            this.hallAge = 0;
            if (this.stays != null) {
                // the one who did not get out has come to the doors, to see you go
                this.stays.put(Layout.MID + 0.44, -0.78, 0.0F);
                this.stays.body.who("", this.stays.body.skin(), com.ascensore.people.Tell.OCCHI_BIANCHI.bit() | com.ascensore.people.Tell.TESTA_STORTA.bit() | com.ascensore.people.Tell.RIGIDO.bit());
                this.stays.body.act(Persona.STAND);
                this.stays.stage = Actor.Stage.GONE;
                this.stays = null;
                this.flicker(18);
                this.sound("sussurri", Layout.MID, -1.0, 1.6F, 0.8F);
            }
            this.doors(false);
        }
    }

    private void results() {
        List<String> keys = new ArrayList<>();
        List<String> values = new ArrayList<>();
        keys.add("time");
        values.add(clock(this.elapsed));
        keys.add("attempts");
        values.add(String.valueOf(this.attempt));
        keys.add("saved");
        values.add(String.valueOf(this.saved));
        keys.add("left");
        values.add(String.valueOf(this.left));
        keys.add("monsters");
        values.add(String.valueOf(this.monstersOut));
        this.best(keys, values, "lever", this.pulls, 1);
        this.best(keys, values, "outside", this.outs, 1);
        if (this.attempt > 1) {
            this.best(keys, values, "blame", this.blames, 1);
        }
        for (ServerPlayer p : this.players()) {
            Net.send(p, new Net.Result(keys, values));
        }
    }

    private void best(List<String> keys, List<String> values, String key, Map<String, Integer> counts, int least) {
        String who = null;
        int n = least - 1;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > n) {
                n = e.getValue();
                who = e.getKey();
            }
        }
        if (who != null) {
            keys.add(key);
            values.add(who + " ×" + n);
        }
    }

    public static String clock(int ticks) {
        int s = ticks / 20;
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    // ------------------------------------------------------------------ for the actors

    /** Is something after this person? */
    boolean danger(Actor h) {
        for (Actor a : this.actors) {
            if (a.revealed() && a.stage != Actor.Stage.LURK && a.stage != Actor.Stage.WAIT && a.stage != Actor.Stage.CREEP && a.stage != Actor.Stage.STATUE && a.z() > h.z() - 1.0 && a.z() - h.z() < 20.0) {
                return true;
            }
        }
        return false;
    }

    /** Everybody in the lift is afraid. */
    boolean fear() {
        if (this.jam != null || this.trip != null && this.trip.fear() || this.special != null && this.phase == Phase.FLOOR && this.special.fear()) {
            return true;
        }
        if (this.phase == Phase.TRAVEL) {
            return this.age < 40 && this.calm > 0 || this.dark != LiftState.LIGHTS_ON;
        }
        if (this.lampsOff > 0 && this.phase == Phase.FLOOR) {
            return true;
        }
        for (Actor a : this.actors) {
            if (a.revealed() && a.outside()) {
                return true;
            }
        }
        return false;
    }

    /** A sound in the corridor, at a height of a person. */
    void sound(String name, double x, double z, float volume, float pitch) {
        if (ModSounds.has(name)) {
            this.level.playSound(null, x, Layout.FLOOR + 1.5, z, ModSounds.of(name), SoundSource.HOSTILE, volume, pitch);
        } else {
            Ascensore.LOG.warn("No sound called {}", name);
        }
    }

    /** A sound of the lift itself. */
    void cabinSound(String name, double z, float volume) {
        this.level.playSound(null, Layout.MID, Layout.FLOOR + 2.0, z, ModSounds.of(name), SoundSource.BLOCKS, volume, 1.0F);
    }

    void shake(float amount, int ticks) {
        this.toAll(new Net.Event(Fx.SHAKE, Math.round(amount * 100.0F), ticks, ""));
    }

    private void remove(Actor a) {
        a.stage = Actor.Stage.GONE;
        a.body.discard();
        this.actors.remove(a);
    }

    private void clear(boolean everybody) {
        for (Actor a : List.copyOf(this.actors)) {
            if (everybody || !a.aboard()) {
                this.remove(a);
            }
        }
    }

    // ------------------------------------------------------------------ for the floors with rules of their own

    private void nothingSpecial() {
        if (this.trip != null) {
            this.trip.over();
        }
        if (this.special != null) {
            this.special.over();
        }
        this.trip = null;
        this.special = null;
        this.jam = null;
        this.blindUntil = 0;
        this.doorTime = doorTicks();
        Tower.lamp(this.level, true);
    }

    void tellAll(Net.Event e) {
        this.toAll(e);
    }

    /** A sound anywhere in the lift. */
    void at(String name, double x, double y, double z, float volume, float pitch) {
        if (ModSounds.has(name)) {
            this.level.playSound(null, x, y, z, ModSounds.of(name), SoundSource.HOSTILE, volume, pitch);
        }
    }

    void flicker(int ticks) {
        this.toAll(Net.Event.of(Fx.FLICKER, ticks));
    }

    /** Pitch dark for a moment. */
    void blackout(int ticks) {
        this.blindUntil = this.total + ticks;
        this.dark = LiftState.BLACK;
        this.cabinSound("luce_spenta", -5.0, 1.1F);
        this.sync();
    }

    /** Does anybody in the lift look at this point of the corridor now? Not in the dark, not through the wall, not out of the corner of the eye. */
    boolean sees(double x, double z) {
        if (this.blindUntil > 0) {
            return false;
        }
        double half = this.width() / 2.0 + 0.12;
        for (ServerPlayer p : this.players()) {
            if (p.level() != this.level || p.isSpectator() || !p.isAlive()) {
                continue;
            }
            Vec3 eye = p.getEyePosition();
            Vec3 to = new Vec3(x - eye.x, Layout.FLOOR + 1.2 - eye.y, z - eye.z);
            if (p.getLookAngle().dot(to.normalize()) < 0.62) {
                continue;
            }
            if (eye.z < 0.0 && z > 0.0 && Math.abs(eye.x + to.x * -eye.z / to.z - Layout.MID) > half) {
                continue;
            }
            return true;
        }
        return false;
    }

    /** How wide the doors must be for a monster. */
    double passage() {
        return this.jam != null ? 100.0 : 1.0;
    }

    boolean jammed() {
        return this.jam != null;
    }

    /** Its fingers are between the doors: the gap grows by itself, and every pull of the lever takes some of it back. */
    void jam(@Nullable Actor a) {
        if (a == null || this.jam != null) {
            return;
        }
        this.jam = a;
        this.forced = true;
        this.jamAge = 0;
        this.jamPulls = 0;
        this.jamHands = Math.max(1, this.inside().size());
        this.doorOpen = true;
        this.forcing(Grip.START);
        this.cabinSound("botto", 0.0, 1.2F);
        this.cabinSound("metallo", 0.0, 1.2F);
        this.shake(0.7F, 10);
        this.toAll(Net.Event.of(Fx.JAM, 1));
        this.sync();
    }

    private Difficulty difficulty() {
        return Difficulty.of(Settings.get().difficulty);
    }

    private void pullAgainst(@Nullable ServerPlayer p) {
        float l = this.line() - Grip.pull(this.jamHands);
        this.jamPulls++;
        this.forcing(Math.max(0.0F, l));
        Tower.lever(this.level, this.jamPulls % 2 == 0);
        this.level.playSound(null, Layout.LEVER.getX() + 0.5, Layout.LEVER.getY() + 0.5, Layout.LEVER.getZ() + 0.5, ModSounds.of("leva"), SoundSource.BLOCKS, 1.0F, 1.5F - this.doorFrom);
        this.toAll(Net.Event.of(Fx.JAM, 2));
        if (l <= 0.0F && this.jamAge > 12) {
            // shut, and it has left some fingers
            Ascensore.LOG.info("The fingers let go after {} ticks and {} pulls", this.jamAge, this.jamPulls);
            this.jam = null;
            this.doorOpen = false;
            this.doorFrom = 0.0F;
            this.doorAt = this.level.getGameTime() - 1000L;
            this.doorTime = doorTicks();
            Tower.lever(this.level, true);
            this.cabinSound("porte_tonfo", 0.0, 1.4F);
            this.sound("strillo", Layout.MID, 0.5, 1.8F, 0.85F);
            this.sound("ossa", Layout.MID, 0.3, 1.5F, 1.0F);
            this.toAll(Net.Event.of(Fx.JAM, 0));
            this.toAll(Net.Event.of(Fx.SLAM));
            this.shake(0.6F, 8);
            this.waitedAtDoor = 1000;
        }
        this.sync();
    }

    /** From here the gap grows as fast as it can pull now. */
    private void forcing(float line) {
        this.doorFrom = line;
        this.doorAt = this.level.getGameTime();
        this.doorTime = (int) Math.round(1.0 / Grip.push(this.difficulty(), this.jamHands, this.jamAge, line));
    }

    private void tickJam() {
        this.jamAge++;
        if (this.jamAge % 3 == 0 && (this.line() > Grip.WIDE || this.jamAge > Grip.TIRED)) {
            // its strength changes even if nobody pulls
            this.forcing(this.line());
            this.sync();
        }
        if (this.jamAge % 13 == 5) {
            this.sound(this.jamAge % 26 == 5 ? "legno" : "graffi", Layout.MID, 0.3, 1.6F, 0.9F + this.random.nextFloat() * 0.2F);
            this.shake(0.3F, 6);
        }
        if (this.line() >= Grip.LOST) {
            Actor a = this.jam;
            this.jam = null;
            Ascensore.LOG.info("The doors are forced after {} ticks and {} pulls", this.jamAge, this.jamPulls);
            this.doorFrom = this.line();
            this.doorOpen = true;
            this.doorAt = this.level.getGameTime();
            this.doorTime = 12;
            this.cabinSound("botto", 0.0, 1.5F);
            this.shake(1.0F, 12);
            this.toAll(Net.Event.of(Fx.JAM, 0));
            this.sync();
            a.now();
        }
    }

    /** The lift stops where there is no floor. */
    void stuck() {
        this.enter(Phase.STUCK, 0);
        this.dark = LiftState.OUT;
        Tower.lamp(this.level, false);
        this.cabinSound("frenata", -4.0, 1.4F);
        this.cabinSound("botto", -4.0, 1.5F);
        this.cabinSound("corrente_giu", -5.0, 1.2F);
        this.shake(1.0F, 14);
        this.flicker(8);
        this.sync();
    }

    /** And goes on. */
    void free() {
        this.dark = LiftState.LIGHTS_ON;
        Tower.lamp(this.level, true);
        this.flicker(16);
        this.cabinSound("sfarfallio", -5.0, 1.0F);
        this.cabinSound("partenza", -5.0, 0.9F);
        this.shake(0.4F, 10);
        this.enter(Phase.TRAVEL, 84);
        this.sync();
    }

    /** Something against the doors, out of nowhere. */
    @Nullable Actor appear(String kind) {
        Kind k = Kind.byId(kind);
        if (k == null) {
            return null;
        }
        Actor a = this.spawn(new Part(kind, this.anyFace(), 3.0, 0.0, 0, FloorPlan.Gait.RUN, FloorPlan.Way.COME, 0.0, 0.0, 0));
        if (a != null) {
            a.knock();
        }
        return a;
    }

    /** How many players are in the lift. */
    int hands() {
        return this.inside().size();
    }

    String anyFace() {
        List<String> in = this.aboardSkins();
        return in.isEmpty() ? "" : in.get(this.random.nextInt(in.size()));
    }

    /** One passenger less. */
    void lost(Actor a) {
        this.saved = Math.max(0, this.saved - 1);
        this.taken++;
        this.toAll(new Net.Event(Fx.WHISPER, 60, 0, "ascensore.arm.took"));
        this.sync();
    }

    void drop(Actor a) {
        this.remove(a);
    }

    public void hit(Persona body, ServerPlayer by) {
        if (this.trip != null) {
            this.trip.hit(body, by);
        }
    }

    // ------------------------------------------------------------------ state

    private void enter(Phase p, int ticks) {
        this.phase = p;
        this.age = 0;
        this.length = ticks;
        this.since = this.level.getGameTime();
    }

    public LiftState state() {
        int lie = this.special == null || this.phase == Phase.LOST ? 0 : this.special.number();
        return new LiftState(this.phase.ordinal(), this.since, this.length, lie > 0 ? lie : this.floor, this.floors, this.theme.ordinal(), this.seed, this.doorFrom, this.doorOpen, this.doorAt, this.doorTime,
                this.dark, this.saved, this.left, this.attempt, this.paused, this.jam != null);
    }

    void sync() {
        LiftState s = this.state();
        Lift.setServer(s);
        Net.sendAll(this.server, new Net.Sync(s));
    }

    private void toAll(Net.Event e) {
        for (ServerPlayer p : this.players()) {
            Net.send(p, e);
        }
    }

    public Phase phase() {
        return this.phase;
    }

    public int floor() {
        return this.floor;
    }

    public @Nullable FloorPlan plan() {
        return this.plan;
    }

    boolean doorOpen() {
        return this.doorOpen;
    }

    int lampsOff() {
        return this.lampsOff;
    }

    // ------------------------------------------------------------------ the commands

    public String pause(boolean on) {
        if (this.paused == on) {
            return on ? "È già in pausa." : "Non è in pausa.";
        }
        this.paused = on;
        this.toAll(Net.Event.of(Fx.PAUSED, on ? 1 : 0));
        this.sync();
        return null;
    }

    public boolean paused() {
        return this.paused;
    }

    /** The next stop is this floor. */
    public void want(int floor) {
        this.wantedFloor = floor;
        this.nothingSpecial();
        this.dark = LiftState.LIGHTS_ON;
        if (this.phase == Phase.TRAVEL || this.phase == Phase.STUCK || this.phase == Phase.INTRO) {
            this.clear(false);
            this.canvas = null;
            this.prepare(floor);
            this.wantedFloor = 0;
            this.floor = floor;
            this.enter(Phase.TRAVEL, 60);
            this.sync();
        } else if (this.phase == Phase.FLOOR || this.phase == Phase.SHUT) {
            this.doorFrom = 0.0F;
            this.doorOpen = false;
            this.doorAt = this.level.getGameTime() - 1000L;
            for (ServerPlayer p : this.players()) {
                if (p.level() == this.level && p.getZ() > -0.4) {
                    this.seat(p, this.indexOf(p));
                }
            }
            this.depart(0);
        }
    }

    public void want(@Nullable String kind, @Nullable String scene, @Nullable Theme theme) {
        if (kind != null) {
            this.wantedKind = kind;
        }
        if (scene != null && Director.TRIPS.contains(scene)) {
            this.wantedTrip = scene;
        } else if (scene != null) {
            this.wantedScene = scene;
        }
        if (theme != null) {
            this.wantedTheme = theme;
        }
    }

    public void auto(@Nullable Auto a) {
        this.auto = a;
    }

    public boolean isAuto() {
        return this.auto != null;
    }

    /** One line for the command and the tests. */
    public String status() {
        StringBuilder b = new StringBuilder();
        b.append("Piano ").append(this.floor).append(" di ").append(this.floors).append(", tentativo ").append(this.attempt).append(", ").append(clock(this.elapsed)).append(" (")
                .append(this.phase.name().toLowerCase(java.util.Locale.ROOT)).append(this.paused ? ", in pausa" : "").append("), salvati ").append(this.saved).append(", lasciati fuori ").append(this.left)
                .append(", mostri chiusi fuori ").append(this.monstersOut);
        if (this.plan != null) {
            b.append("; scena ").append(this.plan.scene()).append(" in ").append(this.theme.id);
        }
        for (Actor a : this.actors) {
            if (!a.aboard()) {
                b.append("; ").append(a.monster() ? a.kind.id() : "persona").append(' ').append(a.stage.name().toLowerCase(java.util.Locale.ROOT)).append(' ')
                        .append(Math.round(a.z() * 10.0) / 10.0);
            }
        }
        return b.toString();
    }

    int random(int n) {
        return this.random.nextInt(n);
    }

}
