package com.naufraghi.tobia;

import com.naufraghi.block.ModBlocks;
import com.naufraghi.item.ModItems;
import com.naufraghi.quest.Chapters;
import com.naufraghi.shell.ShellKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import static com.naufraghi.tobia.Glyphs.*;

/**
 * What Tobia "says", as pictograms (he does not talk any more: the castaways read his bubbles as
 * they like). Every bubble of the mod is put together here, so the meaning of each one is in one
 * place.
 */
public final class Pictos {
    private Pictos() {
    }

    private static final String NL = Signs.NEWLINE;

    private static String of(Object... parts) {
        return Signs.of(parts);
    }

    private static Item shell() {
        return ModItems.SHELLS[ShellKind.SCALLOP.ordinal()];
    }

    // ------------------------------------------------------------------ chapters

    /** What the chapter wants (on the board and in his bubble). */
    public static String ask(Chapters.@Nullable Chapter c) {
        if (c == null) {
            return of(SMILE, NL, shell(), QUESTION);
        }
        return switch (c.id()) {
            case "thirst" -> of(c.icon(), Signs.times(c.count()), QUESTION);
            case "hunger" -> of(Items.COOKED_COD, PLUS, ModItems.COOKED_CRAB, Signs.times(c.count()), QUESTION);
            case "collection" -> of(shell(), Signs.times(c.count()), ARROW_RIGHT, ModItems.BOARD);
            case "home" -> of(ModItems.HAMMOCK, Signs.times(c.count()), ARROW_RIGHT, ModItems.BOARD);
            case "water" -> of(ModItems.WATER_FILTER, PLUS, ModItems.RAIN_CATCHER, ARROW_RIGHT, ModItems.BOARD);
            case "raft" -> of(ModItems.BOUND_LOGS, "×4", PLUS, ModItems.SAIL, NL, WAVE);
            case "pearls" -> of(ModItems.DIVING_MASK, ARROW_DOWN, HAND, NL, ModItems.PEARL, Signs.times(c.count()), QUESTION);
            case "shark" -> of(FIN, SKULL, NL, ModItems.SHARK_TOOTH, QUESTION);
            case "anaconda" -> of(ModItems.ANACONDA_SKIN, QUESTION, NL, WAVE, EYE);
            case "pyre" -> of(ModItems.PYRE, ARROW_UP, ARROW_UP);
            case "rescue" -> of(EYE, SHIP, NL, ModItems.FIRE_DRILL, ARROW_RIGHT, FIRE, PLUS, ModItems.FLARE);
            default -> askMore(c);
        };
    }

    /** The chapters of the ship (2.0): see {@link com.naufraghi.wreck}. */
    private static String askMore(Chapters.Chapter c) {
        return switch (c.id()) {
            case "aboard" -> of(GROUP, ARROW_RIGHT, SHIP, NL, ROCKS);
            case "cabin" -> of(KEY, QUESTION, NL, ModItems.DIVING_MASK, ARROW_DOWN, SHIP);
            case "breach" -> of(CRACK, ARROW_RIGHT, c.icon(), Signs.times(c.count()));
            case "pump" -> of(SHIP, DROP, ARROW_DOWN, NL, GROUP, HAND);
            default -> askEscape(c);
        };
    }

    /** The way out (2.1): see {@link com.naufraghi.escape}. */
    private static String askEscape(Chapters.Chapter c) {
        return switch (c.id()) {
            // a tank to breathe under water
            case "tank" -> of(ModItems.SCUBA_TANK, QUESTION, NL, ARROW_DOWN, WAVE, BUBBLES);
            // deep in the blue hole of the atoll: the temple, three pearls, the sword
            case "relic" -> of(ISLAND, ARROW_DOWN, TEMPLE, NL, ModItems.PEARL, "×3", ARROW_RIGHT, ModItems.TIDE_BLADE);
            // the jungle: behind the waterfall
            case "hideout" -> of(WATERFALL, QUESTION, NL, ModItems.DOUBLOON, SKULL);
            // they are coming: all of you, armed
            case "pirates" -> of(FLAG, SHIP, NL, GROUP, ModItems.TIDE_BLADE, EXCLAIM);
            // the kegs on the reef under the bow
            case "reef" -> of(ModBlocks.POWDER_KEG.asItem(), "×2", ARROW_RIGHT, ROCKS, BOOM);
            // the graveyard of ships: a blade for the screw
            case "blade" -> of(PROPELLER, QUESTION, NL, ModItems.PROPELLER_BLADE, ARROW_RIGHT, SHIP);
            // the lighthouse keeper's coal
            case "coal" -> of(Items.COAL, Signs.times(c.count()), ARROW_RIGHT, FIRE, NL, LIGHTHOUSE, QUESTION);
            case "steam" -> of(Items.FLINT_AND_STEEL, ARROW_RIGHT, FIRE, NL, HOURGLASS, ARROW_UP);
            // at night, the light on, all aboard
            case "depart" -> of(MOON, PLUS, LIGHTHOUSE, NL, GROUP, ARROW_RIGHT, SHIP, ARROW_RIGHT);
            default -> of(c.icon(), Signs.times(c.count()), QUESTION);
        };
    }

    /** A chapter done: pleased, and the first reward. */
    public static String done(Chapters.Chapter c) {
        if (c.rewards().isEmpty()) {
            return of(STAR, CHECK);
        }
        List<Object> parts = new ArrayList<>();
        parts.add(SMILE);
        parts.add(ARROW_RIGHT);
        for (int i = 0; i < Math.min(3, c.rewards().size()); i++) {
            parts.add(c.rewards().get(i).item());
        }
        return of(parts.toArray());
    }

    public static String progress(int progress, int count) {
        return of(CHECK, " " + progress + "/" + count);
    }

    public static String more(@Nullable Item item, int left) {
        return item != null ? of(item, PLUS, String.valueOf(left)) : of(PLUS, String.valueOf(left));
    }

    // ------------------------------------------------------------------ the request of the day

    public static String daily(Chapters.Daily d) {
        return of(d.icon(), Signs.times(d.count()), QUESTION);
    }

    public static String dailyDone(List<ItemStack> rewards) {
        List<Object> parts = new ArrayList<>();
        parts.add(SMILE);
        parts.add(ARROW_RIGHT);
        for (ItemStack s : rewards) {
            parts.add(s);
        }
        return of(parts.toArray());
    }

    // ------------------------------------------------------------------ shells

    public static String shell(ShellKind kind) {
        Item item = kind.item();
        return switch (kind.tier) {
            case COMMON -> of(item, SMILE);
            case UNCOMMON -> of(item, EXCLAIM, SMILE);
            case RARE -> of(item, STAR, EXCLAIM);
            case LEGENDARY -> of(item, HEART, HEART, HEART);
        };
    }

    public static String shellAlready(ShellKind kind) {
        return of(kind.item(), CHECK, ARROW_RIGHT, HAND);
    }

    public static String reward(List<ItemStack> rewards) {
        List<Object> parts = new ArrayList<>();
        parts.add(STAR);
        parts.add(ARROW_RIGHT);
        for (ItemStack s : rewards) {
            parts.add(s);
        }
        return of(parts.toArray());
    }

    public static String collection() {
        return of(STAR, STAR, STAR, NL, ModItems.SHELL_CROWN, HEART);
    }

    // ------------------------------------------------------------------ meeting people

    public static String hail(RandomSource r) {
        return Signs.pick(r, of(HAND, EXCLAIM), of(HAND, EXCLAIM, EXCLAIM), of(GROUP, EXCLAIM));
    }

    public static String greet(RandomSource r, boolean night) {
        return night ? Signs.pick(r, of(HAND, MOON), of(HAND, ZZZ)) : Signs.pick(r, of(HAND, SMILE), of(HAND, SUN), of(HAND, EXCLAIM),
                of(HAND, NL, shell(), QUESTION), of(HAND, NL, WAVE, ModItems.SAIL));
    }

    public static String horn() {
        return of(HAND, EXCLAIM);
    }

    public static String woken() {
        return of(ZZZ, QUESTION);
    }

    public static String hit(int n) {
        return switch (n) {
            case 0 -> of(ANGRY);
            case 1 -> of(ANGRY, EXCLAIM);
            default -> of(CROSS, ANGRY, EXCLAIM);
        };
    }

    public static String boardHere() {
        return of(ModItems.BOARD, ARROW_DOWN);
    }

    public static String boardLost() {
        return of(ModItems.BOARD, QUESTION, SAD);
    }

    public static String board() {
        return of(EYE, ARROW_RIGHT, ModItems.BOARD);
    }

    /**
     * When somebody talks to him with nothing to give: a hint, one of these. More of them once the
     * ship is on the rocks.
     */
    public static String chat(RandomSource r, boolean wrecked) {
        List<String> pool = new ArrayList<>(List.of(
                of(SUN, WAVE, ARROW_RIGHT, shell()),
                of(FIN, EXCLAIM, ARROW_RIGHT, ISLAND),
                of(STORM, ARROW_RIGHT, SUN, NL, EYE, WAVE, shell()),
                of(MOON, ModItems.SHELLS[ShellKind.GHOST.ordinal()], QUESTION),
                of(ModItems.BANANA, ARROW_RIGHT, SMILE),
                of(WAVE, DROP, CROSS, NL, ModItems.SHELL_OF_WATER, CHECK),
                of(Items.FILLED_MAP, ARROW_RIGHT, ModItems.HAMMER, ARROW_DOWN, Items.GOLD_NUGGET),
                of(SUN, SWEAT, NL, ModItems.ALOE_LEAF, ModItems.COCONUT_OIL, ModItems.STRAW_HAT),
                of(STORM, ARROW_RIGHT, CROUCH),
                of(ModItems.FIRE_DRILL, GROUP, ARROW_RIGHT, FIRE),
                of(FIN, PLUS, DROP, EXCLAIM),
                of(ModItems.DIVING_MASK, ARROW_DOWN, ModItems.SEA_URCHIN, CROSS)));
        if (wrecked) {
            pool.add(of(VOLCANO, CLIFF, MANGROVE, NL, ARROW_RIGHT, QUESTION));
            pool.add(of(SHIP, ARROW_DOWN, DROP, NL, KEY, QUESTION));
            pool.add(of(MANGROVE, ARROW_RIGHT, ModItems.TAR, NL, ModItems.ANACONDA_SKIN, EYE));
            pool.add(of(CLIFF, ARROW_RIGHT, BIRD, BIRD, NL, Items.COAL, Items.RAW_IRON));
            pool.add(of(VOLCANO, ARROW_RIGHT, ModItems.SULFUR, NL, SKULL, BUBBLES));
            pool.add(of(MOON, ARROW_RIGHT, FULL_MOON, NL, TIDE, SHIP));
        }
        return pool.get(r.nextInt(pool.size()));
    }

    // ------------------------------------------------------------------ the island

    public static String sharkDead() {
        return of(FIN, SKULL, EXCLAIM, NL, ModItems.SHARK_TOOTH, QUESTION);
    }

    public static String anacondaDead() {
        return of(ModItems.ANACONDA_SKIN, SKULL, SMILE);
    }

    public static String death() {
        return of(SKULL, SAD);
    }

    public static String stormWarn() {
        return of(STORM, EXCLAIM, NL, ModItems.ANCHOR, PLUS, HUT);
    }

    public static String stormStart() {
        return of(STORM, ARROW_RIGHT, HUT, CROUCH);
    }

    public static String stormShout(int n) {
        return switch (n) {
            case 0 -> of(CROUCH, EXCLAIM);
            case 1 -> of(HAND, EXCLAIM, EXCLAIM);
            case 2 -> of(STORM, ANGRY);
            case 3 -> of(ModBlocks.COCONUT, ARROW_DOWN, EXCLAIM);
            default -> of(ModItems.ANCHOR, QUESTION, ANGRY);
        };
    }

    public static final int STORM_SHOUTS = 5;

    public static String stormEnd() {
        return of(SUN, NL, GROUP, QUESTION);
    }

    public static String stormMorning() {
        return of(EYE, WAVE, NL, shell(), STAR);
    }

    // ------------------------------------------------------------------ ships

    public static String shipSeen() {
        return of(SHIP, EXCLAIM, EXCLAIM, NL, FIRE, QUESTION);
    }

    public static String shipLight() {
        return of(ModItems.FIRE_DRILL, ARROW_RIGHT, FIRE, EXCLAIM);
    }

    public static String shipNoPyre() {
        return of(ModItems.PYRE, QUESTION);
    }

    public static String shipGone() {
        return of(SHIP, ARROW_RIGHT, SAD);
    }

    public static String shipNoticed() {
        return of(SHIP, ARROW_LEFT, EXCLAIM, EXCLAIM);
    }

    public static String shipWrecked() {
        return of(SHIP, ROCKS, CRACK, NL, QUESTION);
    }

    // ------------------------------------------------------------------ the whale

    public static String whaleSeen(boolean calf) {
        return calf ? of(WHALE, PLUS, WHALE, HEART) : of(WHALE, EXCLAIM);
    }

    public static String whaleBreach() {
        return of(WHALE, ARROW_UP, STAR);
    }

    public static String whaleRide() {
        return of(WHALE, HAND, EXCLAIM);
    }

    public static String whaleThrown() {
        return of(WHALE, ARROW_UP, BIRD, SMILE);
    }

    public static String whaleHurt() {
        return of(WHALE, CROSS, ANGRY);
    }

    public static String whaleGone() {
        return of(WHALE, ARROW_RIGHT, HOURGLASS);
    }

    public static String ambergris(@Nullable ItemStack pay) {
        return of(ModItems.AMBERGRIS, STAR, ARROW_RIGHT, pay != null ? pay : new ItemStack(ModItems.PEARL));
    }

    // ------------------------------------------------------------------ turtles

    public static String turtleNest() {
        return of(TURTLE, Items.TURTLE_EGG, NL, SUN, ARROW_DOWN, EXCLAIM, NL, BIRD, PLUS, ModItems.RAW_CRAB);
    }

    public static String turtleSoon() {
        return of(Items.TURTLE_EGG, EXCLAIM, NL, BIRD, PLUS, ModItems.RAW_CRAB);
    }

    public static String turtleNow() {
        return of(TURTLE, ARROW_RIGHT, WAVE, NL, GROUP, EXCLAIM);
    }

    public static String turtleGo() {
        return of(TURTLE, ARROW_RIGHT, WAVE);
    }

    public static String turtleGull() {
        return of(BIRD, ANGRY);
    }

    public static String turtleResult(int saved, int total) {
        char mood = saved == 0 ? SAD : saved * 2 >= total ? STAR : SMILE;
        return of(TURTLE, " " + saved + "/" + total, mood);
    }

    public static String turtleGone() {
        return of(Items.TURTLE_EGG, CROSS, QUESTION);
    }

    public static String turtleMissed() {
        return of(TURTLE, MOON, QUESTION);
    }

    // ------------------------------------------------------------------ drawings by the fire

    /** Evening: everybody to the fire (he is going to draw). */
    public static String fireside() {
        return of(GROUP, ARROW_RIGHT, Items.CAMPFIRE);
    }

    /** He stops drawing: nobody stayed, or the fire went out. */
    public static String drawingStopped(boolean lit) {
        return lit ? of(Items.PAPER, SAD) : of(FIRE, CROSS);
    }

    /** The sheet is done: for you. */
    public static String drawingDone() {
        return of(Items.FILLED_MAP, ARROW_RIGHT, HAND);
    }

    // ------------------------------------------------------------------ the way out (2.1)

    /** Black sails on the horizon: he goes white and runs to hide. */
    public static String pirates() {
        return of(FLAG, SHIP, EXCLAIM, EXCLAIM, NL, SKULL, SAD);
    }

    /** The captain is dead, the brig goes down. */
    public static String piratesSunk() {
        return of(FLAG, SHIP, ARROW_DOWN, WAVE, NL, SMILE);
    }

    /** Somebody wears the tank and goes under: careful down there. */
    public static String tankOn() {
        return of(ModItems.SCUBA_TANK, ARROW_DOWN, BUBBLES, NL, FIN, EYE);
    }

    /** The sword is out of the temple: something woke down there. */
    public static String relicTaken() {
        return of(ModItems.TIDE_BLADE, STAR, NL, FIN, EXCLAIM);
    }

    /** The reef under the bow is gone: the ship floats. */
    public static String reefBlown() {
        return of(ROCKS, BOOM, NL, SHIP, WAVE, SMILE);
    }

    /** The screw has all its blades. */
    public static String bladeFitted() {
        return of(PROPELLER, CHECK);
    }

    /** Steam up: a long blast of the horn. */
    public static String steamUp() {
        return of(SHIP, NOTE, NOTE, NL, MOON, LIGHTHOUSE, QUESTION);
    }

    /** They are going: he stays (his island), and waves. */
    public static String farewell() {
        return of(HAND, SHIP, ARROW_RIGHT, NL, ISLAND, HEART);
    }

    /** The lighthouse lit on the far rock. */
    public static String lighthouseLit() {
        return of(LIGHTHOUSE, STAR);
    }
}
