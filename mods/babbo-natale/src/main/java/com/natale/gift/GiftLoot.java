package com.natale.gift;

import com.natale.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * What is inside Santa's gifts: always something useful for the next step of the game (the furthest any
 * player has got), sometimes a second thing, sometimes a joke. Naughty elves get coal (see Gift).
 */
public final class GiftLoot {
    private GiftLoot() {
    }

    /** One possible content: weight, item (or a ready stack), how many. */
    record Entry(int weight, ItemStack stack, int min, int max) {
        static Entry of(int weight, Item item, int min, int max) {
            return new Entry(weight, new ItemStack(item), min, max);
        }

        ItemStack make(RandomSource r) {
            ItemStack s = this.stack.copy();
            s.setCount(this.min + (this.max > this.min ? r.nextInt(this.max - this.min + 1) : 0));
            return s;
        }
    }

    /** The steps of the game, from the advancements: 0 start, 1 iron, 2 Nether, 3 blaze rods, 4 stronghold, 5 the End. */
    private static final String[] STEPS = {null, "story/smelt_iron", "story/enter_the_nether", "nether/obtain_blaze_rod", "story/follow_ender_eye", "end/root"};

    public static int stage(MinecraftServer server) {
        int best = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            for (int i = STEPS.length - 1; i > best; i--) {
                AdvancementHolder adv = server.getAdvancements().get(Identifier.withDefaultNamespace(STEPS[i]));
                if (adv != null && p.getAdvancements().getOrStartProgress(adv).isDone()) {
                    best = i;
                    break;
                }
            }
        }
        return best;
    }

    private static ItemStack potion(net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> potion) {
        ItemStack s = new ItemStack(Items.POTION);
        s.set(DataComponents.POTION_CONTENTS, new PotionContents(potion));
        return s;
    }

    private static ItemStack named(Item item, String key) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.CUSTOM_NAME, Component.translatable(key));
        return s;
    }

    private static final List<List<Entry>> POOLS = List.of(
            // 0: the start
            List.of(Entry.of(3, Items.IRON_INGOT, 3, 5), Entry.of(3, Items.COOKED_BEEF, 3, 5), Entry.of(2, Items.TORCH, 8, 16),
                    Entry.of(2, Items.OAK_LOG, 6, 10), Entry.of(2, ModItems.CANDY, 4, 8), Entry.of(1, Items.SHIELD, 1, 1),
                    Entry.of(1, ModItems.CANDY_CANE, 1, 1), Entry.of(2, ModItems.GINGERBREAD, 3, 5), Entry.of(1, Items.IRON_PICKAXE, 1, 1),
                    Entry.of(1, Items.BUCKET, 1, 1)),
            // 1: iron
            List.of(Entry.of(3, Items.IRON_INGOT, 4, 7), Entry.of(3, Items.OBSIDIAN, 3, 5), Entry.of(2, Items.FLINT_AND_STEEL, 1, 1),
                    Entry.of(2, Items.BUCKET, 1, 1), Entry.of(1, Items.BOW, 1, 1), Entry.of(2, Items.ARROW, 12, 20), Entry.of(2, Items.COOKED_PORKCHOP, 4, 6),
                    Entry.of(1, ModItems.CANDY_CANE, 1, 1), Entry.of(2, ModItems.BAUBLE_BOMB, 2, 4), Entry.of(1, Items.SHIELD, 1, 1),
                    Entry.of(1, Items.LAPIS_LAZULI, 4, 8), Entry.of(1, Items.COPPER_INGOT, 4, 8)),
            // 2: the Nether
            List.of(Entry.of(3, Items.GOLD_INGOT, 5, 9), new Entry(3, potion(Potions.FIRE_RESISTANCE), 1, 1), Entry.of(2, Items.OBSIDIAN, 2, 3),
                    Entry.of(1, Items.GOLDEN_APPLE, 1, 1), Entry.of(2, Items.ARROW, 16, 24), Entry.of(2, ModItems.BAUBLE_BOMB, 3, 4),
                    Entry.of(2, ModItems.PANETTONE, 1, 2), Entry.of(1, Items.GOLDEN_CARROT, 3, 5)),
            // 3: blaze rods
            List.of(Entry.of(3, Items.ENDER_PEARL, 2, 4), Entry.of(2, Items.BLAZE_ROD, 1, 2), Entry.of(1, Items.ENDER_EYE, 1, 1),
                    Entry.of(1, Items.GOLDEN_APPLE, 1, 1), Entry.of(2, ModItems.HOT_CHOCOLATE, 1, 2), Entry.of(2, Items.ARROW, 24, 32),
                    Entry.of(1, ModItems.STARDUST, 4, 8)),
            // 4: the stronghold
            List.of(Entry.of(2, Items.ENDER_EYE, 1, 2), Entry.of(3, Items.ARROW, 24, 40), Entry.of(2, ModItems.BAUBLE_BOMB, 4, 6),
                    Entry.of(2, ModItems.STARDUST, 6, 10), Entry.of(1, Items.GOLDEN_APPLE, 1, 2), Entry.of(2, ModItems.HOT_CHOCOLATE, 2, 3),
                    new Entry(1, potion(Potions.SLOW_FALLING), 1, 1), Entry.of(2, Items.WATER_BUCKET, 1, 1)),
            // 5: the End
            List.of(Entry.of(3, Items.ARROW, 48, 64), Entry.of(2, ModItems.BAUBLE_BOMB, 6, 8), Entry.of(2, ModItems.STARDUST, 10, 14),
                    Entry.of(2, Items.GOLDEN_APPLE, 1, 2), Entry.of(2, ModItems.HOT_CHOCOLATE, 2, 3), Entry.of(1, Items.BED.pick(net.minecraft.world.item.DyeColor.RED), 2, 3),
                    new Entry(2, potion(Potions.STRONG_HEALING), 1, 2), Entry.of(1, Items.WATER_BUCKET, 1, 1)));

    private static final List<Entry> JOKES = List.of(
            Entry.of(3, ModItems.STINKY_SOCK, 2, 3),
            new Entry(1, named(Items.POISONOUS_POTATO, "natale.joke.potato"), 1, 1),
            new Entry(1, named(Items.ROTTEN_FLESH, "natale.joke.flesh"), 1, 1),
            new Entry(1, named(Items.LEATHER_BOOTS, "natale.joke.boots"), 1, 1));

    /** What a defused gift bomb holds. */
    private static final List<Entry> BOMB = List.of(Entry.of(3, Items.ARROW, 12, 20), Entry.of(1, Items.GOLDEN_APPLE, 1, 1),
            Entry.of(2, ModItems.BAUBLE_BOMB, 2, 4), Entry.of(2, ModItems.HOT_CHOCOLATE, 1, 2), Entry.of(2, ModItems.STARDUST, 3, 6));

    private static ItemStack pick(List<Entry> pool, RandomSource r) {
        int total = 0;
        for (Entry e : pool) {
            total += e.weight;
        }
        int n = r.nextInt(total);
        for (Entry e : pool) {
            n -= e.weight;
            if (n < 0) {
                return e.make(r);
            }
        }
        return pool.get(0).make(r);
    }

    public static List<ItemStack> roll(MinecraftServer server, RandomSource r) {
        List<Entry> pool = POOLS.get(Math.min(stage(server), POOLS.size() - 1));
        List<ItemStack> out = new ArrayList<>();
        out.add(pick(pool, r));
        if (r.nextFloat() < 0.35F) {
            out.add(pick(pool, r));
        }
        if (r.nextFloat() < 0.12F) {
            out.add(pick(JOKES, r));
        }
        return out;
    }

    public static List<ItemStack> bomb(RandomSource r) {
        return List.of(pick(BOMB, r));
    }
}
