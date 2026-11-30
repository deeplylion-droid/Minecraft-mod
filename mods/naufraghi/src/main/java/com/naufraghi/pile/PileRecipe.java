package com.naufraghi.pile;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/**
 * Something you build by throwing its pieces on the ground (or in the sea) in a pile: when the pile
 * holds exactly these pieces and nobody adds anything for a moment, they rise, spin and fit together.
 *
 * @param id     name (journal entry, lang key {@code naufraghi.pile.<id>})
 * @param parts  what goes in the pile
 * @param result what comes out
 * @param where  on land, floating on water, or both
 */
public record PileRecipe(String id, List<Part> parts, Result result, Where where) {

    public enum Where { LAND, WATER, ANY }

    /** {@code count} pieces of any of {@code items} (the first one is shown in hints and in the journal). */
    public record Part(List<Item> items, int count) {
        public boolean accepts(Item item) {
            return this.items.contains(item);
        }

        public ItemStack display() {
            return new ItemStack(this.items.getFirst(), this.count);
        }
    }

    /** What the pile becomes: an item, a structure, a block or the raft. */
    public interface Result {
        /** What to show in hints and in the journal. */
        ItemStack icon();
    }

    /** An item (stacks are made when needed: at start-up items have no components yet). */
    public record ItemResult(Item item, int count) implements Result {
        public ItemStack stack() {
            return new ItemStack(this.item, this.count);
        }

        @Override
        public ItemStack icon() {
            return this.stack();
        }
    }

    /** A structure entity, set down facing whoever threw the last piece. */
    public record StructureResult(String kind, Item item) implements Result {
        @Override
        public ItemStack icon() {
            return new ItemStack(this.item);
        }
    }

    public Component name() {
        return Component.translatable("naufraghi.pile." + this.id);
    }

    public int pieces() {
        int n = 0;
        for (Part p : this.parts) {
            n += p.count;
        }
        return n;
    }

    /**
     * How the pile compares to this recipe: what is missing and what is too much. A pile matches when
     * both are empty; it "leads to" this recipe when nothing is too much.
     */
    public Compare compare(Map<Item, Integer> pile) {
        int[] have = new int[this.parts.size()];
        int extra = 0;
        Item extraItem = null;
        for (Map.Entry<Item, Integer> e : pile.entrySet()) {
            int idx = -1;
            for (int i = 0; i < this.parts.size(); i++) {
                if (this.parts.get(i).accepts(e.getKey())) {
                    idx = i;
                    break;
                }
            }
            if (idx < 0) {
                extra += e.getValue();
                extraItem = e.getKey();
            } else {
                have[idx] += e.getValue();
            }
        }
        int missing = 0;
        for (int i = 0; i < have.length; i++) {
            int need = this.parts.get(i).count;
            if (have[i] < need) {
                missing += need - have[i];
            } else if (have[i] > need) {
                extra += have[i] - need;
                extraItem = this.parts.get(i).items.getFirst();
            }
        }
        return new Compare(this, have, missing, extra, extraItem);
    }

    public record Compare(PileRecipe recipe, int[] have, int missing, int extra, Item extraItem) {
        public boolean matches() {
            return this.missing == 0 && this.extra == 0;
        }
    }
}
