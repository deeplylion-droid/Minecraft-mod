package com.naufraghi.quest;

import com.naufraghi.block.ModBlocks;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.item.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Tobia's chapters, in order (the whole group works on the same one), and the pool of the requests of
 * the day. Texts: {@code naufraghi.chapter.<id>.title/.text} on the board, {@code naufraghi.tobia.ask.<id>}
 * and {@code naufraghi.tobia.done.<id>} in his mouth; {@code naufraghi.daily.<id>} for the requests.
 */
public final class Chapters {
    private Chapters() {
    }

    public sealed interface Goal {
    }

    /** Bring him {@code count} of these (any mix). */
    public record Deliver(List<Item> items) implements Goal {
    }

    /** {@code count} shells pinned on the board. */
    public record Pin() implements Goal {
    }

    /** Things built near the board: one for every type listed ({@code count} = how many types). */
    public record Built(List<EntityType<?>> types) implements Goal {
    }

    /** A raft of at least four pieces with a sail on it. */
    public record RaftSail() implements Goal {
    }

    /** A signal pyre built to its full height near the camp. */
    public record PyreReady() implements Goal {
    }

    /** A ship has seen the signal (in 2.0 it runs aground: the wreck is there). */
    public record Rescue() implements Goal {
    }

    /** A step aboard the wreck: 0 set foot on it, 1 the captain's cabin open, 2 holes patched, 3 layers of water pumped out. */
    public record WreckStep(int step) implements Goal {
    }

    /**
     * A step of the way out (2.1): 0 the diving tank worn, 1 the tide blade taken, 2 the pirates' treasure found,
     * 3 the pirates beaten, 4 the reef blown, 5 the propeller mended, 6 coal in the boiler, 7 steam up, 8 away.
     */
    public record EscapeStep(int step) implements Goal {
    }

    public record Reward(Item item, int count) {
        public ItemStack stack() {
            return new ItemStack(this.item, this.count);
        }
    }

    public record Chapter(String id, Goal goal, int count, Item icon, List<Reward> rewards) {
        public boolean accepts(ItemStack stack) {
            return this.goal instanceof Deliver d && d.items().contains(stack.getItem());
        }
    }

    public record Daily(String id, List<Item> items, int count) {
        public boolean accepts(ItemStack stack) {
            return this.items.contains(stack.getItem());
        }

        public Item icon() {
            return this.items.get(0);
        }
    }

    public static final List<Chapter> ALL = new ArrayList<>();
    public static final List<Daily> DAILIES = new ArrayList<>();

    private static Reward r(Item item, int count) {
        return new Reward(item, count);
    }

    private static void chapter(String id, Goal goal, int count, Item icon, Reward... rewards) {
        ALL.add(new Chapter(id, goal, count, icon, List.of(rewards)));
    }

    private static void daily(String id, int count, Item... items) {
        DAILIES.add(new Daily(id, List.of(items), count));
    }

    public static List<Item> cookedFood() {
        return List.of(Items.COOKED_COD, Items.COOKED_SALMON, ModItems.COOKED_CRAB, ModItems.COOKED_SHARK, ModItems.SALTED_FISH);
    }

    public static void init() {
        if (!ALL.isEmpty()) {
            return;
        }
        Item coconut = ModBlocks.COCONUT.asItem();
        chapter("thirst", new Deliver(List.of(coconut, ModItems.COCONUT_HALF, ModItems.SHELL_OF_WATER)), 4, coconut,
                r(ModItems.FIRE_DRILL, 1), r(ModItems.ROPE, 4));
        chapter("hunger", new Deliver(cookedFood()), 3, Items.COOKED_COD,
                r(ModItems.FISH_TRAP, 1), r(ModBlocks.TIKI_TORCH.asItem(), 2));
        chapter("collection", new Pin(), 3, ModItems.SHELLS[0],
                r(ModItems.CONCH_HORN, 1));
        chapter("home", new Built(List.of(ModEntities.HAMMOCK, ModEntities.HAMMOCK)), 2, ModItems.HAMMOCK,
                r(ModItems.BANANA_SHOOT, 3), r(ModItems.COCONUT_OIL, 2));
        chapter("water", new Built(List.of(ModEntities.WATER_FILTER, ModEntities.RAIN_CATCHER)), 2, ModItems.WATER_FILTER,
                r(Items.SPYGLASS, 1));
        chapter("raft", new RaftSail(), 1, ModItems.SAIL,
                r(ModItems.ANCHOR, 1), r(ModItems.DIVING_MASK, 1));
        chapter("pearls", new Deliver(List.of(ModItems.PEARL)), 3, ModItems.PEARL,
                r(ModItems.MACHETE, 1));
        chapter("shark", new Deliver(List.of(ModItems.SHARK_TOOTH)), 1, ModItems.SHARK_TOOTH,
                r(ModItems.FLARE_GUN, 1), r(ModItems.FLARE, 2));
        chapter("anaconda", new Deliver(List.of(ModItems.ANACONDA_SKIN)), 1, ModItems.ANACONDA_SKIN,
                r(ModItems.FLARE, 2), r(Items.GOLDEN_APPLE, 2));
        chapter("pyre", new PyreReady(), 1, ModItems.PYRE,
                r(ModItems.FLARE, 1));
        chapter("rescue", new Rescue(), 1, Items.SPYGLASS);
        // 2.0: the wreck on the reef
        chapter("aboard", new WreckStep(0), 1, Items.LADDER);
        chapter("cabin", new WreckStep(1), 1, ModItems.BRASS_KEY);
        chapter("breach", new WreckStep(2), com.naufraghi.wreck.WreckLayout.BREACH.length, ModItems.HULL_PATCH);
        chapter("pump", new WreckStep(3), com.naufraghi.wreck.Wreck.LAYERS, ModItems.PUMP_HANDLE);
        // 2.1: the way out
        chapter("tank", new EscapeStep(0), 1, ModItems.SCUBA_TANK,
                r(ModItems.TINNED_FOOD, 2));
        chapter("relic", new EscapeStep(1), 1, ModItems.TIDE_BLADE);
        chapter("hideout", new EscapeStep(2), 1, ModItems.DOUBLOON);
        chapter("pirates", new EscapeStep(3), 1, ModItems.CAPTAIN_HAT,
                r(Items.GOLDEN_APPLE, 2));
        chapter("reef", new EscapeStep(4), 1, ModBlocks.POWDER_KEG.asItem());
        chapter("blade", new EscapeStep(5), 1, ModItems.PROPELLER_BLADE);
        chapter("coal", new EscapeStep(6), com.naufraghi.escape.Engine.COAL_NEEDED, Items.COAL);
        chapter("steam", new EscapeStep(7), 1, Items.FLINT_AND_STEEL);
        chapter("depart", new EscapeStep(8), 1, ModBlocks.LIGHTHOUSE_LAMP.asItem());

        daily("crab", 2, ModItems.COOKED_CRAB);
        daily("aloe", 3, ModItems.ALOE_LEAF);
        daily("lantern", 1, ModBlocks.JELLYFISH_LANTERN.asItem());
        daily("oil", 2, ModItems.COCONUT_OIL);
        daily("fronds", 8, ModItems.PALM_FROND);
        daily("fish", 3, Items.COOKED_COD, Items.COOKED_SALMON, ModItems.SALTED_FISH);
        daily("salt", 3, ModItems.SALT);
        daily("bananas", 4, ModItems.BANANA);
        daily("pearl", 1, ModItems.PEARL);
        daily("urchins", 2, ModItems.SEA_URCHIN);
        daily("feathers", 2, Items.FEATHER);
        daily("rags", 3, ModItems.RAGS);
        daily("coconuts", 5, coconut);
    }

    /** The index of a chapter by its id (-1 if there is none). */
    public static int indexOf(String id) {
        for (int i = 0; i < ALL.size(); i++) {
            if (ALL.get(i).id().equals(id)) {
                return i;
            }
        }
        return id.equals("end") ? ALL.size() : -1;
    }

    public static Chapter current(QuestBook book) {
        return book.chapter >= 0 && book.chapter < ALL.size() ? ALL.get(book.chapter) : null;
    }

    public static Daily daily(QuestBook book) {
        return book.daily >= 0 && book.daily < DAILIES.size() ? DAILIES.get(book.daily) : null;
    }
}
