package com.natale.item;

import com.natale.Natale;
import com.natale.block.ModBlocks;
import com.natale.effect.ModEffects;
import com.natale.entity.ModEntities;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

/** Every item of the mod (the ores' items are in ModBlocks). */
public final class ModItems {
    private ModItems() {
    }

    public static final TagKey<Item> CANDY_REPAIR = TagKey.create(Registries.ITEM, Natale.id("candy_repair"));
    /** Candy tools: iron-like, a bit sharper. */
    public static final ToolMaterial CANDY_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 420, 6.5F, 2.0F, 14, CANDY_REPAIR);

    // ------------------------------------------------------------------ materials
    /** From the candy ore (where copper used to be). Edible: a quick sugar rush. */
    public static final Item CANDY = register("candy", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.2F).alwaysEdible().build(),
                    Consumables.defaultFood().consumeSeconds(0.6F).onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.SPEED, 100, 0))).build()));
    /** From the stardust ore (a new ore, deep down like lapis): the sleigh flies with it, the star wand shoots it. */
    public static final Item STARDUST = register("stardust", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));

    // ------------------------------------------------------------------ Santa's things
    public static final Item GIFT_SACK = register("gift_sack", GiftSackItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
            .component(ModComponents.CHARGES, GiftSackItem.START));
    public static final Item NAUGHTY_LIST = register("naughty_list", NaughtyListItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    // ------------------------------------------------------------------ weapons
    /** Made like an iron sword with candy instead of iron: 7 damage; right click hooks a creature and pulls it. */
    public static final Item CANDY_CANE = register("candy_cane", CandyCaneItem::new, new Item.Properties().sword(CANDY_MATERIAL, 4.0F, -2.4F));
    /** Slow and heavy: 9 damage; a critical hit (falling) cracks the nuts: stunned and sick. */
    public static final Item NUTCRACKER = register("nutcracker", NutcrackerItem::new, new Item.Properties().sword(CANDY_MATERIAL, 6.0F, -3.0F));
    /** Hold right click: a snowball every 3 ticks, until it overheats. */
    public static final Item SNOWBALL_GUN = register("snowball_gun", SnowballGunItem::new, new Item.Properties().stacksTo(1).durability(900)
            .repairable(CANDY_REPAIR).component(ModComponents.HEAT, 0));
    /** A Christmas bauble full of gunpowder. */
    public static final Item BAUBLE_BOMB = register("bauble_bomb", p -> new ThrowableItem(p, ThrowableItem.Kind.BAUBLE), new Item.Properties().stacksTo(16));
    /** The star on top of the tree on a stick: shoots homing stars (one stardust each). */
    public static final Item STAR_WAND = register("star_wand", StarWandItem::new, new Item.Properties().stacksTo(1).durability(300).rarity(Rarity.RARE)
            .repairable(STARDUST));
    /** A joke gift: thrown, it bursts into a cloud of stink. */
    public static final Item STINKY_SOCK = register("stinky_sock", p -> new ThrowableItem(p, ThrowableItem.Kind.SOCK), new Item.Properties().stacksTo(16));

    // ------------------------------------------------------------------ reindeer and sleigh
    public static final Item SLEIGH = register("sleigh", SleighItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final Item REINDEER_SPAWN_EGG = register("reindeer_spawn_egg", SpawnEggItem::new, new Item.Properties().spawnEgg(ModEntities.REINDEER));

    /** Reindeer poop: a magic fertilizer (like bone meal). The Giant Reindeer drops it by the ton. */
    public static final Item REINDEER_POOP = register("reindeer_poop", net.minecraft.world.item.BoneMealItem::new, new Item.Properties());

    // ------------------------------------------------------------------ food
    /** Santa loves them: when he eats one, Regeneration II. */
    public static final Item GINGERBREAD = register("gingerbread", p -> new TreatItem(p, TreatItem.Kind.GINGERBREAD), new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.5F).build(), Consumables.defaultFood().consumeSeconds(0.8F).build()));
    public static final Item PANETTONE = register("panettone", Item::new, new Item.Properties().stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(10).saturationModifier(1.0F).build(), Consumables.defaultFood().consumeSeconds(2.2F).build()));
    /** Warms up: no more frost (the Giant Reindeer's blizzard) for a minute. */
    public static final Item HOT_CHOCOLATE = register("hot_chocolate", p -> new TreatItem(p, TreatItem.Kind.HOT_CHOCOLATE), new Item.Properties().stacksTo(16)
            .food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.6F).alwaysEdible().build(), Consumables.defaultDrink().consumeSeconds(1.4F).build())
            .usingConvertsTo(Items.BOWL));

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Natale.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    public static void init() {
        ModEffects.init();
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(out -> {
            out.accept(CANDY_CANE);
            out.accept(NUTCRACKER);
            out.accept(SNOWBALL_GUN);
            out.accept(BAUBLE_BOMB);
            out.accept(STAR_WAND);
            out.accept(STINKY_SOCK);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(out -> {
            out.accept(GIFT_SACK);
            out.accept(NAUGHTY_LIST);
            out.accept(SLEIGH);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(out -> {
            out.accept(CANDY);
            out.accept(GINGERBREAD);
            out.accept(PANETTONE);
            out.accept(HOT_CHOCOLATE);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out -> {
            out.accept(CANDY);
            out.accept(STARDUST);
            out.accept(REINDEER_POOP);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(out -> {
            out.accept(ModBlocks.CANDY_ORE);
            out.accept(ModBlocks.DEEPSLATE_CANDY_ORE);
            out.accept(ModBlocks.STARDUST_ORE);
            out.accept(ModBlocks.DEEPSLATE_STARDUST_ORE);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(out -> {
            out.accept(ModBlocks.CANDY_BLOCK);
            out.accept(ModBlocks.STARDUST_BLOCK);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(out -> out.accept(REINDEER_SPAWN_EGG));
    }
}
