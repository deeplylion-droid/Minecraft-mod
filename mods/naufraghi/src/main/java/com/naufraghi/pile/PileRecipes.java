package com.naufraghi.pile;

import com.naufraghi.block.ModBlocks;
import com.naufraghi.item.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Every pile recipe, in the order of the journal. Two recipes never have the same pieces, so a
 * finished pile is never ambiguous.
 */
public final class PileRecipes {
    private PileRecipes() {
    }

    public static final List<PileRecipe> ALL = new ArrayList<>();

    private static PileRecipe.Part p(int count, Item... items) {
        return new PileRecipe.Part(List.of(items), count);
    }

    private static PileRecipe item(String id, Item result, int count, PileRecipe.Part... parts) {
        PileRecipe r = new PileRecipe(id, List.of(parts), new PileRecipe.ItemResult(result, count), PileRecipe.Where.ANY);
        ALL.add(r);
        return r;
    }

    private static PileRecipe structure(String id, String kind, Item item, PileRecipe.Where where, PileRecipe.Part... parts) {
        PileRecipe r = new PileRecipe(id, List.of(parts), new PileRecipe.StructureResult(kind, item), where);
        ALL.add(r);
        return r;
    }

    private static Item pebble() {
        return ModBlocks.PEBBLES.asItem();
    }

    public static void init() {
        if (!ALL.isEmpty()) {
            return;
        }
        // first tools: knock two stones together, twist fibres into rope
        item("sharp_stone", ModItems.SHARP_STONE, 1, p(2, pebble()));
        item("rope", ModItems.ROPE, 1, p(3, ModItems.FIBER));
        item("stone_knife", ModItems.STONE_KNIFE, 1, p(1, ModItems.SHARP_STONE), p(1, Items.STICK), p(1, ModItems.FIBER));
        item("stone_hatchet", ModItems.STONE_HATCHET, 1, p(2, ModItems.SHARP_STONE), p(1, Items.STICK), p(1, ModItems.ROPE));
        item("spear", ModItems.SPEAR, 1, p(1, ModItems.SHARP_STONE), p(2, Items.STICK), p(1, ModItems.ROPE));
        item("hammer", ModItems.HAMMER, 1, p(1, pebble(), Items.COBBLESTONE), p(1, Items.STICK), p(1, ModItems.ROPE));
        item("hook", ModItems.HOOK, 1, p(3, Items.STICK), p(2, ModItems.ROPE));
        item("paddle", ModItems.PADDLE, 1, p(1, ModBlocks.PALM_PLANKS.asItem()), p(2, Items.STICK));
        item("salted_fish", ModItems.SALTED_FISH, 1, p(1, Items.COD, Items.SALMON), p(2, ModItems.SALT));
        // the raft
        item("bound_logs", ModItems.BOUND_LOGS, 1, p(2, ModBlocks.PALM_LOG.asItem(), ModBlocks.DRIFTWOOD.asItem()),
                p(1, ModItems.ROPE));
        item("deck_planks", ModItems.DECK_PLANKS, 2, p(4, ModBlocks.PALM_PLANKS.asItem()), p(1, ModItems.ROPE));
        structure("raft", "raft", ModItems.BOUND_LOGS, PileRecipe.Where.WATER, p(4, ModItems.BOUND_LOGS));
        structure("sail", "sail", ModItems.SAIL, PileRecipe.Where.ANY, p(1, ModBlocks.PALM_LOG.asItem()), p(4, ModItems.RAGS),
                p(2, ModItems.ROPE));
        structure("anchor", "anchor", ModItems.ANCHOR, PileRecipe.Where.ANY, p(3, Items.COBBLESTONE), p(2, ModItems.ROPE));
        structure("crate", "crate", ModItems.CRATE, PileRecipe.Where.ANY, p(6, ModBlocks.PALM_PLANKS.asItem()), p(1, ModItems.ROPE));
        // water and food
        structure("water_filter", "water_filter", ModItems.WATER_FILTER, PileRecipe.Where.LAND, p(4, Items.STICK), p(1, ModItems.COCONUT_SHELL),
                p(2, Items.SAND), p(2, ModItems.PALM_FROND));
        structure("rain_catcher", "rain_catcher", ModItems.RAIN_CATCHER, PileRecipe.Where.LAND, p(4, ModItems.PALM_FROND), p(2, Items.STICK),
                p(1, ModItems.ROPE));
        structure("campfire", "campfire", Items.CAMPFIRE, PileRecipe.Where.LAND, p(3, Items.STICK), p(2, pebble()), p(1, ModItems.FIBER));
        structure("grill", "grill", ModItems.GRILL, PileRecipe.Where.ANY, p(3, pebble(), Items.COBBLESTONE), p(2, ModBlocks.PALM_PLANKS.asItem()),
                p(1, ModItems.ROPE));
        structure("fish_trap", "fish_trap", ModItems.FISH_TRAP, PileRecipe.Where.ANY, p(6, Items.STICK), p(2, ModItems.ROPE));
        // clothes
        item("straw_hat", ModItems.STRAW_HAT, 1, p(6, ModItems.PALM_FROND), p(1, ModItems.FIBER));
        item("castaway_shirt", ModItems.CASTAWAY_SHIRT, 1, p(4, ModItems.RAGS), p(1, ModItems.ROPE));
        item("castaway_trousers", ModItems.CASTAWAY_TROUSERS, 1, p(3, ModItems.RAGS), p(1, ModItems.ROPE));
        item("fiber_sandals", ModItems.FIBER_SANDALS, 1, p(4, ModItems.FIBER), p(2, ModItems.PALM_FROND));
        item("journal", ModItems.JOURNAL, 1, p(4, ModItems.PALM_FROND), p(1, ModItems.ROPE));
        // weapons
        item("branch_bow", ModItems.BRANCH_BOW, 1, p(3, Items.STICK), p(1, ModItems.ROPE), p(1, ModItems.FIBER));
        item("arrows", Items.ARROW, 4, p(1, Items.STICK), p(1, ModItems.SHARP_STONE), p(1, Items.FEATHER));
        item("boomerang", ModItems.BOOMERANG, 1, p(2, ModBlocks.PALM_PLANKS.asItem()), p(1, ModItems.SHARP_STONE));
        item("shark_tooth_club", ModItems.SHARK_TOOTH_CLUB, 1, p(1, ModBlocks.PALM_LOG.asItem()), p(3, ModItems.SHARK_TOOTH), p(1, ModItems.ROPE));
        // the sun
        item("coconut_oil", ModItems.COCONUT_OIL, 1, p(2, ModItems.COCONUT_FLESH), p(1, ModItems.COCONUT_SHELL));
        item("tiki_torch", ModBlocks.TIKI_TORCH.asItem(), 2, p(2, Items.STICK), p(1, ModItems.COCONUT_SHELL), p(1, Items.COAL, Items.CHARCOAL));
        structure("parasol", "parasol", ModItems.PARASOL, PileRecipe.Where.ANY, p(3, Items.STICK), p(5, ModItems.PALM_FROND), p(1, ModItems.FIBER));
        // the camp and the rescue
        item("fire_drill", ModItems.FIRE_DRILL, 1, p(2, Items.STICK), p(1, ModItems.ROPE), p(1, ModBlocks.PALM_PLANKS.asItem()));
        structure("hammock", "hammock", ModItems.HAMMOCK, PileRecipe.Where.LAND, p(2, ModBlocks.PALM_LOG.asItem(), ModBlocks.DRIFTWOOD.asItem()),
                p(6, ModItems.FIBER));
        structure("pyre", "pyre", ModItems.PYRE, PileRecipe.Where.LAND, p(6, ModBlocks.PALM_LOG.asItem(), ModBlocks.DRIFTWOOD.asItem()),
                p(4, ModItems.PALM_FROND));
        // games
        structure("crab_track", "crab_track", ModItems.CRAB_TRACK, PileRecipe.Where.LAND, p(2, ModBlocks.PALM_LOG.asItem(), ModBlocks.DRIFTWOOD.asItem()),
                p(4, Items.STICK), p(3, ModItems.FIBER), p(1, ModItems.COCONUT_SHELL));
        structure("volley_net", "volley_net", ModItems.VOLLEY_NET, PileRecipe.Where.LAND, p(2, ModBlocks.PALM_LOG.asItem(), ModBlocks.DRIFTWOOD.asItem()),
                p(3, ModItems.ROPE), p(4, Items.STICK));
        item("volley_ball", ModItems.VOLLEY_BALL, 1, p(2, ModItems.RAGS), p(2, ModItems.FIBER), p(1, Items.COAL, Items.CHARCOAL));
        // 2.0: the wreck
        item("hull_patch", ModItems.HULL_PATCH, 1, p(2, ModBlocks.PALM_PLANKS.asItem(), Items.OAK_PLANKS, Items.SPRUCE_PLANKS, Items.JUNGLE_PLANKS,
                Items.MANGROVE_PLANKS, Items.DARK_OAK_PLANKS, Items.ACACIA_PLANKS, Items.BIRCH_PLANKS), p(1, ModItems.TAR), p(1, ModItems.RIVETS));
        // 2.1: the way out
        item("scuba_tank", ModItems.SCUBA_TANK, 1, p(3, ModItems.SCRAP), p(1, ModItems.TAR), p(1, ModItems.ROPE), p(2, ModItems.COCONUT_SHELL));
        // black powder: sulfur from the volcano, guano from the cliffs (the saltpetre), charcoal; in a barrel.
        // The pirates' powder room has two kegs, but a keg lit in the wrong place must not end the story.
        item("powder_keg", ModBlocks.POWDER_KEG.asItem(), 1, p(1, Items.BARREL), p(2, ModItems.SULFUR), p(2, ModItems.GUANO),
                p(2, Items.CHARCOAL, Items.COAL));
    }

    public static PileRecipe byId(String id) {
        for (PileRecipe r : ALL) {
            if (r.id().equals(id)) {
                return r;
            }
        }
        return null;
    }

    public static int indexOf(PileRecipe r) {
        return ALL.indexOf(r);
    }
}
