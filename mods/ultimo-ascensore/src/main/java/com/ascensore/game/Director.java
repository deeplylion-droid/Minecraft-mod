package com.ascensore.game;

import com.ascensore.config.Settings;
import com.ascensore.game.FloorPlan.Gait;
import com.ascensore.game.FloorPlan.Part;
import com.ascensore.game.FloorPlan.Way;
import com.ascensore.lift.Layout;
import com.ascensore.lift.LiftState;
import com.ascensore.people.Kind;
import com.ascensore.people.Skins;
import com.ascensore.people.Tell;
import com.ascensore.world.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.util.RandomSource;

/**
 * Who waits at each floor. The order of the scenes is drawn at the start of a run (so there are always about two monsters for every three floors, and never
 * too many quiet or bad floors in a row); who exactly comes is decided on the way there, when it is known who is already in the lift.
 *
 * The rule that keeps it fair: from the moment a monster shows itself there is always the time {@link Tension} says (long at the top of the building, short
 * at the bottom, shorter the more and the quicker they are) to pull the lever, whatever its speed. What gives a monster away before is always true: black eyes, a crooked head, a painted smile are
 * never on a person. People can limp, tremble, be stained with blood, stop and look back.
 */
public final class Director {
    /** The far end of the corridor: whoever comes from there comes out of the dark. */
    private static final double FAR = 46.5;

    private final RandomSource random;
    private final Tension tension;
    private final int floors;
    private final int doorTime;
    private final List<String> scenes = new ArrayList<>();
    private final List<String> faces;
    private int face;
    private final List<Kind> bag = new ArrayList<>();
    private final Set<String> used = new HashSet<>();
    /** The monsters of the attempts before this one: they come back only when there are no new ones left. */
    private final Set<String> seen;
    /** The first attempt begins gently, always in the same way; the others begin as they like. */
    private final boolean gentle;
    private final List<Theme> themes = new ArrayList<>();
    /** Floors with rules of their own, floors where the doors are forced, and trips (to this floor) on which something happens. */
    private final Map<Integer, String> special = new HashMap<>();
    private final Set<Integer> hands = new HashSet<>();
    private final Map<Integer, String> trips = new HashMap<>();

    public Director(int floors, long seed, Tension tension, int doorTime, Set<String> seen, boolean gentle) {
        this.seen = seen;
        this.gentle = gentle;
        this.random = RandomSource.create(seed);
        this.tension = tension;
        this.floors = floors;
        this.doorTime = doorTime;
        this.faces = Skins.bag(this.random);
        this.fillBag();
        this.specials();
        this.order();
        this.decorate();
    }

    /** 0 at the first floor they stop at, 1 at floor 2. */
    public double progress(int floor) {
        return this.floors <= 2 ? 1.0 : Math.min(1.0, Math.max(0.0, (this.floors - floor) / (double) (this.floors - 2)));
    }

    // ------------------------------------------------------------------ the order of the scenes

    /**
     * @param crowd how much more often it comes when they are many (1 = twice as often with six players, -0.5 = half as often): a monster seen from far away is nothing for
     *              ten eyes, one who walks behind two people is another matter; and people who look strange are there for who has a hand already on the lever
     */
    private record Scene(String id, double first, double last, double crowd, boolean monster) {
    }

    private static final Scene[] SCENES = {
            new Scene("solo", 10.0, 3.0, -0.4, false), new Scene("gruppo", 5.0, 3.0, 0.0, false), new Scene("ferito", 2.5, 2.0, 0.8, false), new Scene("tardi", 1.5, 2.0, 0.3, false),
            new Scene("esitante", 2.5, 2.5, 0.6, false), new Scene("spia", 2.0, 2.0, 0.6, false), new Scene("folla", 0.5, 1.5, 0.8, false),
            new Scene("trasformato", 12.0, 9.0, 0.1, true), new Scene("lontano", 6.0, 4.0, -0.5, true), new Scene("viene", 4.0, 5.0, -0.4, true), new Scene("dietro", 4.0, 8.0, 0.7, true),
            new Scene("inseguito", 3.0, 6.0, 0.5, true), new Scene("infiltrato", 2.0, 7.0, 0.9, true), new Scene("copia", 1.0, 4.0, 0.6, true), new Scene("gemelli", 1.0, 4.0, 0.7, true),
            new Scene("spia_mostro", 2.0, 4.0, 0.4, true), new Scene("porta_accanto", 0.5, 5.0, 0.2, true), new Scene("folla_mostro", 0.2, 3.0, 0.9, true)};

    public static List<String> sceneNames() {
        List<String> out = new ArrayList<>();
        for (Scene s : SCENES) {
            out.add(s.id);
        }
        out.addAll(SPECIAL);
        out.addAll(TRIPS);
        out.add("mani");
        return out;
    }

    /** The scenes with rules of their own, for the commands. */
    public static final List<String> SPECIAL = List.of("buio", "statua", "tredici", "finta_hall");
    /** What can happen with the doors shut. */
    public static final List<String> TRIPS = List.of("braccio", "fermo");

    /** Where the special floors and trips go: always the same number of them, never in the same place twice. */
    private void specials() {
        if (!Settings.get().specials || this.floors < 8) {
            return;
        }
        if (this.floors >= 18) {
            if (Kind.byId("sosia") != null) {
                this.special.put(13, "tredici");
            }
            this.at(0.17, "buio");
            this.at(0.33, "statua");
            this.at(0.61, "buio");
            this.at(0.72, "statua");
            this.at(0.89, "finta_hall");
            for (double p : new double[]{0.25, 0.47, 0.66, 0.94}) {
                this.hands.add(this.free(p));
            }
            this.trip(0.40, "braccio");
            this.trip(0.55, "fermo");
            this.trip(0.80, "braccio");
        } else {
            this.at(0.35, "buio");
            this.at(0.60, "statua");
            this.hands.add(this.free(0.75));
            this.trip(0.50, "braccio");
        }
    }

    /** A floor about there with nothing special yet. */
    private int free(double p) {
        int want = (int) Math.round(this.floors - p * (this.floors - 2)) + this.random.nextInt(3) - 1;
        for (int d = 0; d < this.floors; d++) {
            for (int f : new int[]{want + d, want - d}) {
                if (f >= 3 && f <= this.floors - 3 && !this.special.containsKey(f) && !this.hands.contains(f) && !this.trips.containsKey(f)) {
                    return f;
                }
            }
        }
        return 3;
    }

    private void at(double p, String what) {
        this.special.put(this.free(p), what);
    }

    private void trip(double p, String what) {
        if (Kind.byId(what.equals("fermo") ? "faccione" : what) != null) {
            this.trips.put(this.free(p), what);
        }
    }

    /** What happens on the way to this floor ("" = nothing). */
    public String trip(int floor) {
        return this.trips.getOrDefault(floor, "");
    }

    private void order() {
        int quiet = 0;
        int bad = 0;
        String before = "";
        for (int floor = this.floors; floor >= 2; floor--) {
            int n = this.floors - floor;
            String pick;
            if (this.gentle && n == 0) {
                pick = "solo";
            } else if (this.gentle && n == 1 && this.floors > 8) {
                pick = "gruppo";
            } else if (this.gentle && n == (this.floors > 8 ? 2 : 1)) {
                pick = "trasformato";
            } else if (floor == 2) {
                pick = "ultimo";
            } else if (this.special.containsKey(floor)) {
                pick = this.special.get(floor);
            } else {
                double p = this.progress(floor);
                double total = 0.0;
                double[] w = new double[SCENES.length];
                for (int i = 0; i < SCENES.length; i++) {
                    Scene s = SCENES[i];
                    w[i] = (s.first + (s.last - s.first) * p) * (1.0 + s.crowd * this.tension.crowd());
                    if (s.id.equals(before) || s.monster && bad >= 4 || !s.monster && (quiet >= 2 || this.hands.contains(floor))) {
                        w[i] = 0.0;
                    }
                    if (!s.monster && quiet == 1) {
                        w[i] *= 0.45;
                    }
                    total += w[i];
                }
                double r = this.random.nextDouble() * total;
                int i = 0;
                while (i < SCENES.length - 1 && (r -= w[i]) >= 0.0) {
                    i++;
                }
                pick = SCENES[i].id;
            }
            boolean monster = true;
            for (Scene s : SCENES) {
                if (s.id.equals(pick)) {
                    monster = s.monster;
                }
            }
            quiet = monster ? 0 : quiet + 1;
            bad = monster ? bad + 1 : 0;
            before = pick;
            this.scenes.add(pick);
        }
    }

    /** The corridors: every theme once before any comes back, never the same twice in a row; flesh only far down. */
    private void decorate() {
        List<Theme> deck = new ArrayList<>();
        Theme last = null;
        for (int floor = this.floors; floor >= 2; floor--) {
            double p = this.progress(floor);
            if (this.gentle && floor == this.floors) {
                this.themes.add(last = Theme.ALBERGO);
                continue;
            }
            if (floor <= 4 && this.floors > 10 || floor == 2) {
                this.themes.add(last = Theme.CARNE);
                continue;
            }
            if (deck.isEmpty()) {
                for (Theme t : Theme.values()) {
                    if (t != Theme.HALL && (t != Theme.CARNE || p > 0.72)) {
                        deck.add(t);
                    }
                }
                for (int i = deck.size() - 1; i > 0; i--) {
                    int j = this.random.nextInt(i + 1);
                    Theme x = deck.get(i);
                    deck.set(i, deck.get(j));
                    deck.set(j, x);
                }
            }
            Theme t = deck.removeLast();
            if (t == last && !deck.isEmpty()) {
                Theme other = deck.removeLast();
                deck.add(t);
                t = other;
            }
            this.themes.add(last = t);
        }
    }

    public String scene(int floor) {
        int i = this.floors - floor;
        return i >= 0 && i < this.scenes.size() ? this.scenes.get(i) : "solo";
    }

    // ------------------------------------------------------------------ bags

    private void fillBag() {
        this.bag.clear();
        for (Kind k : Kind.all()) {
            if (!k.special()) {
                this.bag.add(k);
            }
        }
        for (int i = this.bag.size() - 1; i > 0; i--) {
            int j = this.random.nextInt(i + 1);
            Kind k = this.bag.get(i);
            this.bag.set(i, this.bag.get(j));
            this.bag.set(j, k);
        }
    }

    /** A monster never seen before that can do this; if there is none left, one not seen yet in this attempt; if there is none left either, any. */
    private Kind kind(Predicate<Kind> can) {
        for (boolean fresh : new boolean[]{true, false}) {
            for (Kind k : this.bag) {
                if (!this.used.contains(k.id()) && !(fresh && this.seen.contains(k.id())) && can.test(k)) {
                    this.used.add(k.id());
                    this.seen.add(k.id());
                    return k;
                }
            }
        }
        List<Kind> again = new ArrayList<>();
        for (Kind k : this.bag) {
            if (can.test(k)) {
                again.add(k);
            }
        }
        if (again.isEmpty()) {
            again.addAll(this.bag);
        }
        return again.get(this.random.nextInt(again.size()));
    }

    private String face() {
        if (this.faces.isEmpty()) {
            return "";
        }
        return this.faces.get(this.face++ % this.faces.size());
    }

    // ------------------------------------------------------------------ distances

    private double between(double a, double b) {
        return a + (b - a) * this.random.nextDouble();
    }

    /** From how far a monster must start running so that there are {@code margin} ticks to pull the lever, {@code turning} ticks of which it spends turning. */
    private double far(double margin, double speed, int turning) {
        return Math.max(4.2, Math.min(42.0, speed * (margin + LiftState.ticksTo(1.0, this.doorTime) - turning) / 20.0));
    }

    private double speed(Kind k, double p) {
        return Math.min(9.5, k.speed() * this.between(0.92, 1.06) * (1.0 + 0.10 * p));
    }

    /** What can be noticed before it turns: a lot at the top, little or nothing at the bottom. */
    private int tells(Kind k, double p) {
        List<Tell> can = new ArrayList<>();
        for (Tell t : Tell.values()) {
            if (t.in(k.tells())) {
                can.add(t);
            }
        }
        int n = p < 0.3 ? 1 + this.random.nextInt(2) : p < 0.65 ? this.random.nextInt(2) : this.random.nextInt(3) == 0 ? 1 : 0;
        if (n > 0 && p > 0.1 && this.random.nextDouble() < 0.45 * this.tension.crowd()) {
            // many eyes: something less to see
            n--;
        }
        int out = 0;
        while (n-- > 0 && !can.isEmpty()) {
            out |= can.remove(this.random.nextInt(can.size())).bit();
        }
        return out;
    }

    /** What a real person can have: limping, blood, trembling. */
    private int pains(double chance) {
        int out = 0;
        if (this.random.nextDouble() < chance) {
            out |= Tell.SANGUE.bit();
        }
        if (this.random.nextDouble() < chance * 0.6) {
            out |= Tell.TREMA.bit();
        }
        return out;
    }

    private double lane(double w) {
        return this.between(-w, w);
    }

    /** A person that gets to the doors about {@code seconds} after they open: who has more time than corridor comes out of the dark later. */
    private Part person(String skin, Gait gait, double seconds, Way way, int tells) {
        double stop = way == Way.HESITATE ? 44.0 : 0.0;
        double speed = way == Way.CHASED ? Math.max(gait.speed, 6.4) : gait.speed;
        double walk = Math.max(1.6, seconds - stop / 20.0);
        double z = Math.max(9.0, Math.min(FAR, speed * walk - 1.1));
        int delay = (int) Math.max(0.0, (walk - (z + 1.1) / speed) * 20.0);
        return new Part("", skin, z, this.lane(1.6), delay, gait, way, 0.0, 0.0, tells);
    }

    private Gait gait() {
        int r = this.random.nextInt(10);
        return r < 4 ? Gait.WALK : r < 7 ? Gait.HURRY : Gait.RUN;
    }

    /** A monster that looks like a person for {@code seconds} after the doors open, then turns, as far as the margin allows. */
    private Part disguised(Kind k, String skin, double p, double margin, double seconds, Way way, int tells) {
        double v = this.speed(k, p);
        double turn = Math.min(FAR - 2.0, this.far(margin, v, k.turning()));
        int r = this.random.nextInt(10);
        Gait g = r < 3 ? Gait.SLOW : r < 7 ? Gait.WALK : r < 9 ? Gait.HURRY : Gait.RUN;
        double walk = Math.max(0.6, seconds - (way == Way.HESITATE ? 2.2 : 0.0));
        double z = Math.min(FAR, turn + g.speed * walk);
        int delay = (int) Math.max(0.0, (walk - (z - turn) / g.speed) * 20.0);
        return new Part(k.id(), skin, z, this.lane(1.3), delay, g, way, v, turn, tells);
    }

    /** A disguised monster that gets to the doors {@code after} ticks after {@code time}: the one who follows the people. */
    private Part follower(Kind k, String skin, double p, double margin, double time, double after, int tells) {
        double v = this.speed(k, p);
        double turn = this.far(margin, v, k.turning());
        Gait g = Gait.HURRY;
        // time + after = delay + (z - turn) / walk + turning + turn / v
        double left = time + after - k.turning() - turn / v * 20.0;
        double z = turn + g.speed * Math.max(0.0, left) / 20.0;
        int delay = 0;
        if (z > FAR) {
            z = FAR;
            delay = (int) Math.max(0.0, left - (z - turn) / g.speed * 20.0);
        } else if (left < 0.0) {
            // too near: it has to show itself later, and nearer
            turn = Math.max(4.2, v * (time + after - k.turning()) / 20.0);
            z = turn + 0.5;
        }
        return new Part(k.id(), skin, z, this.lane(1.2), delay, g, Way.PLAIN, v, turn, tells);
    }

    /** One more, when everybody thought it was over. */
    private void late(List<Part> parts, double chance) {
        if (this.random.nextDouble() < chance) {
            double last = 0.0;
            for (Part q : parts) {
                last = Math.max(last, q.arrives());
            }
            Gait g = this.random.nextInt(3) == 0 ? Gait.WALK : this.random.nextBoolean() ? Gait.HURRY : Gait.RUN;
            parts.add(this.person(this.face(), g, last / 20.0 + this.between(2.6, 4.6), Way.PLAIN, this.pains(0.25)));
        }
    }

    // ------------------------------------------------------------------ the floors

    /** What waits at a floor, knowing who is in the lift ({@code aboard}: their skins) and who plays. */
    public FloorPlan plan(int floor, List<String> aboard, List<String> players) {
        return this.plan(floor, this.scene(floor), null, aboard, players);
    }

    public FloorPlan plan(int floor, String scene, String wanted, List<String> aboard, List<String> players) {
        return this.plan(floor, scene, wanted, aboard, players, "", 1.0);
    }

    private FloorPlan plan(int floor, String scene, String wanted, List<String> aboard, List<String> players, String special, double easier) {
        if (scene.equals("buio")) {
            // one of the usual things, with one lamp
            String[] base = {"trasformato", "dietro", "infiltrato", "gruppo"};
            return this.plan(floor, base[this.random.nextInt(wanted != null ? 3 : 4)], wanted, aboard, players, "buio", 1.3);
        }
        if (scene.equals("mani")) {
            return this.plan(floor, this.random.nextBoolean() ? "trasformato" : "viene", wanted, aboard, players, "mani", 1.0);
        }
        double p = this.progress(floor);
        double margin = this.tension.margin(p) * 20.0 * easier;
        /* ticks between the last person and the monster that follows */
        double gap = 52.0 - 28.0 * Math.pow(p, 0.8) + (this.tension.difficulty() == Difficulty.FACILE ? 12.0 : this.tension.difficulty() == Difficulty.DIFFICILE ? -7.0 : 0.0);
        gap *= 1.0 - 0.14 * this.tension.crowd();
        int i = Math.max(0, Math.min(this.themes.size() - 1, this.floors - floor));
        Theme theme = this.themes.isEmpty() ? Theme.ALBERGO : this.themes.get(i);
        List<Part> parts = new ArrayList<>();
        // the lift fills up: near the bottom fewer people come at once, so that everybody has a place to stand
        boolean full = aboard.size() > Layout.PLACES / 2 + 4;
        int fewer = aboard.size() > Layout.PLACES - 12 ? 1 : 0;
        double more = Math.max(0.0, Math.min(1.0, (Layout.PLACES - 14 - aboard.size()) / 16.0));
        Kind forced = wanted == null ? null : Kind.byId(wanted);
        Predicate<Kind> hidden = forced != null ? k -> k == forced : Kind::disguised;
        Predicate<Kind> open = forced != null ? k -> k == forced : k -> !k.disguised() || this.random.nextInt(4) == 0;
        int quiet = 60;
        switch (scene) {
            case "gruppo" -> {
                int n = 2 - fewer + (!full && this.random.nextInt(3) == 0 ? 1 : 0);
                double t = this.between(7.0, 9.6);
                for (int k = 0; k < n; k++) {
                    parts.add(this.person(this.face(), this.gait(), t, Way.PLAIN, this.pains(0.12)));
                    t += this.between(1.2, 3.1);
                }
                this.late(parts, 0.45 * more);
            }
            case "ferito" -> {
                parts.add(this.person(this.face(), Gait.LIMP, this.between(9.5, 13.0), this.random.nextInt(3) == 0 ? Way.HESITATE : Way.PLAIN, Tell.SANGUE.bit() | Tell.ZOPPO.bit() | this.pains(0.4)));
                this.late(parts, 0.45 * more);
            }
            case "tardi" -> {
                // an empty corridor; when everybody would leave, somebody runs out of a side door
                parts.add(new Part("", this.face(), Layout.sideZ(1 + this.random.nextInt(3)), this.random.nextBoolean() ? 1 : -1, 150 + this.random.nextInt(90), Gait.RUN, Way.BURST, 0.0, 0.0,
                        this.pains(0.3)));
                quiet = 90;
            }
            case "esitante" -> {
                parts.add(this.person(this.face(), this.gait(), this.between(9.0, 12.5), this.random.nextInt(4) == 0 ? Way.BACKWARDS : Way.HESITATE, this.pains(0.35)));
                this.late(parts, 0.5 * more);
            }
            case "spia" -> {
                int s = 2 + this.random.nextInt(4);
                parts.add(new Part("", this.face(), Layout.sideZ(s), this.random.nextBoolean() ? 1 : -1, 50 + this.random.nextInt(80), this.random.nextBoolean() ? Gait.RUN : Gait.HURRY, Way.PEEK, 0.0, 0.0,
                        this.pains(0.25)));
                this.late(parts, 0.55 * more);
            }
            case "folla" -> {
                double t = this.between(6.6, 9.2);
                int n = 3 - fewer + (full ? 0 : this.random.nextInt(2));
                for (int k = 0; k < n; k++) {
                    parts.add(this.person(this.face(), Gait.RUN, t, Way.CHASED, this.pains(0.3)));
                    t += this.between(0.5, 1.1);
                }
            }
            case "trasformato" -> {
                boolean first = this.gentle && this.floors - floor <= 2;
                Kind k = this.kind(forced == null && first ? x -> x.id().equals("braccialunghe") : hidden);
                parts.add(this.disguised(k, this.face(), p, margin, this.between(6.0, 11.0), this.random.nextInt(4) == 0 ? Way.HESITATE : Way.PLAIN, this.tells(k, p)));
            }
            case "lontano" -> {
                // it stands there, in the light, and looks
                Kind k = this.kind(open);
                double v = this.speed(k, p);
                double z = Math.max(12.0, this.far(margin, v, k.turning()));
                parts.add(new Part(k.id(), this.face(), Math.min(40.0, z), this.lane(0.8), 120 + this.random.nextInt(150), Gait.WALK, Way.LURK, v, 0.0, 0));
            }
            case "viene" -> {
                Kind k = this.kind(open);
                double v = Math.min(this.speed(k, p), 8.0);
                double run = Math.max(8.0, this.far(margin, v, 0));
                if (this.random.nextInt(3) == 0) {
                    // out of the dark, running from the first step
                    parts.add(new Part(k.id(), this.face(), Math.min(FAR, Math.max(run, 30.0)), this.lane(0.8), 80 + this.random.nextInt(130), Gait.RUN, Way.COME, v, 0.0, 0));
                } else {
                    // slowly, then all at once
                    double creep = 2.3;
                    double z = Math.min(FAR, run + creep * this.between(4.5, 8.5));
                    parts.add(new Part(k.id(), this.face(), z, this.lane(0.8), 30 + this.random.nextInt(60), Gait.SLOW, Way.CREEP, v, run, 0));
                }
            }
            case "dietro" -> {
                double t = this.between(7.2, 10.8);
                int n = 1 + (full ? 0 : this.random.nextInt(2));
                double last = 0.0;
                for (int k = 0; k < n; k++) {
                    Part h = this.person(this.face(), this.random.nextBoolean() ? Gait.HURRY : Gait.RUN, t, Way.PLAIN, this.pains(0.15));
                    parts.add(h);
                    last = Math.max(last, h.arrives());
                    t += this.between(0.8, 1.9);
                }
                Kind k = this.kind(hidden);
                parts.add(this.follower(k, this.face(), p, Math.min(margin, 62.0), last, gap, this.tells(k, p)));
            }
            case "inseguito" -> {
                Part h = this.person(this.face(), Gait.RUN, this.between(8.0, 10.8), Way.CHASED, this.pains(0.5));
                parts.add(h);
                Kind k = this.kind(open);
                double v = Math.min(this.speed(k, p), 7.5);
                double z = v * (h.arrives() - h.delay() + gap) / 20.0;
                int delay = h.delay();
                if (z > FAR) {
                    delay += (int) ((z - FAR) / v * 20.0);
                    z = FAR;
                }
                parts.add(new Part(k.id(), this.face(), Math.max(z, Math.min(FAR, h.z() + 3.0)), this.lane(0.6), delay, Gait.RUN, Way.COME, v, 0.0, 0));
            }
            case "infiltrato" -> {
                int n = 2 - fewer + (full ? 0 : this.random.nextInt(2));
                double t = this.between(7.0, 9.8);
                double last = 0.0;
                for (int k = 0; k < n; k++) {
                    Part h = this.person(this.face(), Gait.HURRY, t, Way.PLAIN, this.pains(0.2));
                    parts.add(h);
                    last = Math.max(last, h.arrives());
                    t += this.between(0.7, 1.5);
                }
                Kind k = this.kind(hidden);
                parts.add(this.follower(k, this.face(), p, Math.min(margin, 44.0), last, gap, p < 0.5 ? this.tells(k, p) : 0));
            }
            case "copia" -> {
                Kind k = this.kind(hidden);
                String skin;
                if (Settings.get().doubles && !players.isEmpty() && (aboard.isEmpty() || this.random.nextBoolean())) {
                    skin = players.get(this.random.nextInt(players.size()));
                } else if (!aboard.isEmpty()) {
                    skin = aboard.get(this.random.nextInt(aboard.size()));
                } else {
                    skin = this.face();
                }
                parts.add(this.disguised(k, skin, p, margin, this.between(6.2, 10.8), Way.PLAIN, 0));
            }
            case "gemelli" -> {
                String skin = this.face();
                Part h = this.person(skin, Gait.HURRY, this.between(7.6, 10.6), Way.PLAIN, 0);
                parts.add(h);
                Kind k = this.kind(hidden);
                parts.add(this.follower(k, skin, p, Math.min(margin, 44.0), h.arrives(), gap, 0));
            }
            case "spia_mostro" -> {
                Kind k = this.kind(hidden);
                double v = this.speed(k, p);
                int s = this.side(this.far(margin, v, k.turning()));
                parts.add(new Part(k.id(), this.face(), Layout.sideZ(s), this.random.nextBoolean() ? 1 : -1, 80 + this.random.nextInt(110), Gait.WALK, Way.PEEK, v, 60.0, this.tells(k, p)));
            }
            case "porta_accanto" -> {
                Kind k = this.kind(forced != null ? hidden : x -> x.speed() >= 5.0F && !x.ceiling());
                double v = this.speed(k, p);
                int s = this.side(this.far(margin, v, 0));
                parts.add(new Part(k.id(), this.face(), Layout.sideZ(s), this.random.nextBoolean() ? 1 : -1, 130 + this.random.nextInt(130), Gait.RUN, Way.BURST, v, 0.0, 0));
            }
            case "folla_mostro" -> {
                double t = this.between(6.6, 9.0);
                double last = 0.0;
                int n = 3 - fewer + (full ? 0 : this.random.nextInt(2));
                for (int k = 0; k < n; k++) {
                    Part h = this.person(this.face(), Gait.RUN, t, Way.CHASED, this.pains(0.3));
                    parts.add(h);
                    last = Math.max(last, h.arrives());
                    t += this.between(0.5, 1.0);
                }
                Kind k = this.kind(hidden);
                parts.add(this.follower(k, this.face(), p, Math.min(margin, 44.0), last, gap, 0));
            }
            case "statua" -> {
                // somewhere bright enough to keep an eye on it
                if (theme == Theme.PIETRA || theme == Theme.CANTINE || theme == Theme.CARNE || theme == Theme.BIBLIOTECA || theme == Theme.PRIGIONE) {
                    Theme[] clear = {Theme.OSPEDALE, Theme.METRO, Theme.SCUOLA, Theme.ASILO, Theme.UFFICI};
                    theme = clear[this.random.nextInt(clear.length)];
                }
                Kind k = Kind.byId("manichino");
                if (k == null) {
                    k = this.kind(x -> !x.disguised());
                }
                parts.add(new Part(k.id(), this.face(), this.between(23.0, 27.0), this.lane(0.9), 30, Gait.WALK, Way.STATUE, 6.6 + 1.6 * p, 0.0, 0));
                Part h = this.person(this.face(), Gait.LIMP, this.between(14.0, 16.5), Way.PLAIN, Tell.ZOPPO.bit() | this.pains(0.5));
                // not through the statue
                parts.add(new Part("", h.skin(), h.z(), this.random.nextBoolean() ? 1.9 : -1.9, h.delay(), h.gait(), h.way(), 0.0, 0.0, h.tells()));
                special = "statua";
            }
            case "tredici" -> {
                Kind k = Kind.byId("sosia");
                if (k == null) {
                    k = this.kind(Kind::disguised);
                }
                List<String> faces = new ArrayList<>(Settings.get().doubles ? players : List.<String>of());
                for (int j = 0; j < 9 && faces.size() < 9; j++) {
                    faces.add(aboard.isEmpty() ? this.face() : aboard.get(this.random.nextInt(aboard.size())));
                }
                Part h = this.person(this.face(), this.random.nextBoolean() ? Gait.LIMP : Gait.SLOW, this.between(12.0, 13.5), Way.PLAIN, this.pains(0.5));
                parts.add(new Part("", h.skin(), h.z(), 0.0, h.delay(), h.gait(), h.way(), 0.0, 0.0, h.tells()));
                double v = 6.8;
                double first = Math.max(9.0, this.far(margin, v, k.turning()));
                for (int j = 0; j < 9; j++) {
                    double z = Math.min(FAR - 1.0, first + (j / 2) * 3.4 + this.between(-0.5, 0.5));
                    parts.add(new Part(k.id(), faces.get(j), z, (j % 2 == 0 ? 1.0 : -1.0) * this.between(1.5, 2.2), (int) h.arrives() + 16 + this.random.nextInt(6), Gait.RUN, Way.LURK, v, 0.0, 0));
                }
                special = "tredici";
            }
            case "finta_hall" -> {
                // the ground floor at last... but nobody gets out
                theme = Theme.HALL;
                int n = forced != null ? 1 : 3;
                for (int j = 0; j < n; j++) {
                    Kind k = this.kind(forced != null ? open : x -> !x.ceiling() && x.speed() >= 4.5F);
                    double v = Math.min(8.0, Math.max(6.0, this.speed(k, p)));
                    parts.add(new Part(k.id(), this.face(), Math.min(29.0, Math.max(14.0, this.far(margin + 12.0, v, 0))), (j - (n - 1) / 2.0) * 1.9, 126 + j * 9, Gait.RUN, Way.COME, v, 0.0, 0));
                }
                special = "finta_hall";
            }
            case "ultimo" -> {
                Kind k = Kind.byId("faccione");
                if (k == null || forced != null) {
                    k = this.kind(open);
                }
                double v = this.speed(k, 0.5);
                parts.add(new Part(k.id(), this.face(), Math.min(40.0, Math.max(12.0, this.far(margin + 20.0, v, k.turning()))), 0.0, 120, Gait.WALK, Way.LURK, v, 0.0, 0));
            }
            default -> {
                parts.add(this.person(this.face(), this.gait(), this.between(8.0, 12.6), Way.PLAIN, this.pains(0.12)));
                this.late(parts, this.floors == floor ? 0.0 : 0.62 * more);
            }
        }
        boolean grab = special.equals("mani") || this.hands.contains(floor) && special.isEmpty() && forced == null;
        return new FloorPlan(floor, theme, this.random.nextLong(), special.equals("buio") ? "buio (" + scene + ")" : scene, margin, List.copyOf(parts), quiet, special.equals("mani") ? "" : special, grab);
    }

    /** The side door nearest to the lift but not nearer than {@code far}. */
    private int side(double far) {
        int s = 0;
        while (s < Layout.SIDES - 1 && Layout.sideZ(s) < far) {
            s++;
        }
        return s;
    }

    /** A plan for who was left outside: the real player at the end of the corridor, and doubles of him. */
    public FloorPlan strays(int floor, List<String> skins) {
        double p = this.progress(floor);
        List<Part> parts = new ArrayList<>();
        Kind k = Kind.byId("sosia");
        for (String skin : skins) {
            int n = skins.size() == 1 ? 1 + this.random.nextInt(2) : 1;
            for (int i = 0; i < n; i++) {
                Kind one = k != null ? k : this.kind(Kind::disguised);
                // they run like a player, and show what they are only at the last moment
                parts.add(new Part(one.id(), skin, this.between(43.0, 46.5), this.lane(2.2), 22 + i * 9 + this.random.nextInt(16), Gait.RUN, Way.PLAIN, 6.4, 7.5 - 2.0 * p, 0));
            }
        }
        int i = Math.max(0, Math.min(this.themes.size() - 1, this.floors - floor));
        return new FloorPlan(floor, this.themes.isEmpty() ? Theme.ALBERGO : this.themes.get(i), this.random.nextLong(), "fuori", 40.0, List.copyOf(parts), 120, "", false);
    }

    /** Somebody who was left outside is back, and he is not himself any more. */
    public FloorPlan revenge(int floor, String skin) {
        double p = this.progress(floor);
        double margin = this.tension.margin(p) * 20.0;
        Kind k = this.kind(Kind::disguised);
        int i = Math.max(0, Math.min(this.themes.size() - 1, this.floors - floor));
        List<Part> parts = List.of(this.disguised(k, skin, p, margin, this.between(5.0, 8.0), Way.PLAIN, Tell.SANGUE.bit()));
        return new FloorPlan(floor, this.themes.isEmpty() ? Theme.ALBERGO : this.themes.get(i), this.random.nextLong(), "ritorno", margin, parts, 60, "", false);
    }

    /** Something fast that comes out of the dark when nobody shuts the doors. */
    public Part rush(int floor) {
        double p = this.progress(floor);
        Kind k = this.kind(x -> x.speed() >= 5.5F);
        double v = Math.max(6.5, this.speed(k, p));
        return new Part(k.id(), this.face(), Math.min(46.0, this.far(this.tension.margin(p) * 20.0 + 6.0, v, 0)), 0.0, 0, Gait.RUN, Way.COME, v, 0.0, 0);
    }
}
