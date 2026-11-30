package com.naufraghi.item;

import com.naufraghi.Naufraghi;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.survival.ThirstEffect;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class ModItems {
    private ModItems() {
    }

    public static final List<Item> ALL = new ArrayList<>();

    // ------------------------------------------------------------------ materials
    public static final Item PALM_FROND = register("palm_frond", Item::new, new Item.Properties());
    public static final Item FIBER = register("fiber", Item::new, new Item.Properties());
    public static final Item ROPE = register("rope", Item::new, new Item.Properties());
    public static final Item SHARP_STONE = register("sharp_stone", Item::new, new Item.Properties());
    public static final Item RAGS = register("rags", Item::new, new Item.Properties());
    public static final Item SALT = register("salt", Item::new, new Item.Properties());
    public static final Item SHARK_TOOTH = register("shark_tooth", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));

    // ------------------------------------------------------------------ coconuts and water
    /** The empty half shell: a cup for fresh water. */
    public static final Item COCONUT_SHELL = register("coconut_shell", Item::new, new Item.Properties());
    /** Half a coconut with its flesh: eat it, the shell stays. */
    public static final Item COCONUT_FLESH = register("coconut_flesh", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.5F).build(), Consumables.DEFAULT_FOOD)
            .usingConvertsTo(COCONUT_SHELL));
    /** Half a coconut still full of its water: drink it, the flesh stays. */
    public static final Item COCONUT_HALF = register("coconut_half", Item::new, new Item.Properties().stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, Consumables.defaultDrink().onConsume(new ThirstEffect(4)).build())
            .usingConvertsTo(COCONUT_FLESH));
    /** A coconut shell full of fresh water. */
    public static final Item SHELL_OF_WATER = register("shell_of_water", Item::new, new Item.Properties().stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, Consumables.defaultDrink().onConsume(new ThirstEffect(6)).build())
            .usingConvertsTo(COCONUT_SHELL));
    /** Sea water: makes thirst worse and the stomach sick. Pour it in a filter instead. */
    public static final Item SALT_WATER_BOTTLE = register("salt_water_bottle", Item::new, new Item.Properties().stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, Consumables.defaultDrink().onConsume(new ThirstEffect(-3)).build())
            .usingConvertsTo(Items.GLASS_BOTTLE));

    // ------------------------------------------------------------------ food
    public static final Item RAW_CRAB = register("raw_crab", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.2F).build(), Consumables.defaultFood()
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.HUNGER, 300, 0), 0.4F)).build()));
    public static final Item COOKED_CRAB = register("cooked_crab", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build()));
    public static final Item RAW_SHARK = register("raw_shark", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).build(), Consumables.defaultFood()
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.HUNGER, 400, 0), 0.6F)).build()));
    public static final Item COOKED_SHARK = register("cooked_shark", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(9).saturationModifier(0.9F).build()));
    public static final Item SALTED_FISH = register("salted_fish", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(7).saturationModifier(0.8F).build(), Consumables.defaultFood()
                    .onConsume(new ThirstEffect(-1)).build()));

    // ------------------------------------------------------------------ tools (made by throwing their pieces in a pile)
    public static final Item STONE_HATCHET = register("stone_hatchet", Item::new, new Item.Properties().axe(ToolMaterial.STONE, 6.0F, -3.2F));
    public static final Item STONE_KNIFE = register("stone_knife", Item::new, new Item.Properties().sword(ToolMaterial.STONE, 1.5F, -1.8F));
    /** A stone-tipped spear: it stabs at 4.5 blocks like the vanilla spears, and hits hard enough to scare off the shark. */
    public static final Item SPEAR = register("spear", Item::new, new Item.Properties()
            .spear(ToolMaterial.STONE, 0.75F, 0.82F, 0.7F, 4.5F, 13.0F, 9.0F, 5.1F, 13.75F, 4.6F)
            .attributes(net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                    .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            Item.BASE_ATTACK_DAMAGE_ID, 5.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                    .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            Item.BASE_ATTACK_SPEED_ID, 1.0 / 0.75 - 4.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                    .build()));
    public static final Item HAMMER = register("hammer", RaftItems.Hammer::new, new Item.Properties().stacksTo(1).durability(250));
    public static final Item PADDLE = register("paddle", RaftItems.Paddle::new, new Item.Properties().stacksTo(1).durability(400));
    public static final Item HOOK = register("hook", HookItem::new, new Item.Properties().stacksTo(1).durability(300));

    // ------------------------------------------------------------------ raft
    public static final Item BOUND_LOGS = register("bound_logs", RaftItems.BoundLogs::new, new Item.Properties().stacksTo(16));
    public static final Item DECK_PLANKS = register("deck_planks", RaftItems.DeckPlanks::new, new Item.Properties().stacksTo(16));

    // ------------------------------------------------------------------ structures (set down where you want them; crouch and hit twice to take them back)
    public static final Item WATER_FILTER = register("water_filter", p -> new StructureItem("water_filter", p), new Item.Properties().stacksTo(1));
    public static final Item RAIN_CATCHER = register("rain_catcher", p -> new StructureItem("rain_catcher", p), new Item.Properties().stacksTo(1));
    public static final Item SAIL = register("sail", p -> new StructureItem("sail", p), new Item.Properties().stacksTo(1));
    public static final Item ANCHOR = register("anchor", p -> new StructureItem("anchor", p), new Item.Properties().stacksTo(1));
    public static final Item CRATE = register("crate", p -> new StructureItem("crate", p), new Item.Properties().stacksTo(1));
    public static final Item GRILL = register("grill", p -> new StructureItem("grill", p), new Item.Properties().stacksTo(1));
    public static final Item FISH_TRAP = register("fish_trap", p -> new StructureItem("fish_trap", p), new Item.Properties().stacksTo(1));

    // ------------------------------------------------------------------ clothes
    /**
     * The castaway's clothes: worn like armour, drawn by the mod in 3D (the equipment asset has
     * transparent layers). Light protection; the hat keeps the sun off (less thirst), the sandals
     * are quicker on sand, shirt and trousers keep you a little cooler.
     */
    public static final ResourceKey<net.minecraft.world.item.equipment.EquipmentAsset> CASTAWAY_ASSET = ResourceKey.create(
            net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID, Naufraghi.id("castaway"));
    public static final net.minecraft.world.item.equipment.ArmorMaterial CASTAWAY = new net.minecraft.world.item.equipment.ArmorMaterial(6,
            java.util.Map.of(net.minecraft.world.item.equipment.ArmorType.BOOTS, 1, net.minecraft.world.item.equipment.ArmorType.LEGGINGS, 1,
                    net.minecraft.world.item.equipment.ArmorType.CHESTPLATE, 2, net.minecraft.world.item.equipment.ArmorType.HELMET, 1,
                    net.minecraft.world.item.equipment.ArmorType.BODY, 2),
            12, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, com.naufraghi.world.ModTags.REPAIRS_CASTAWAY, CASTAWAY_ASSET);
    public static final Item STRAW_HAT = register("straw_hat", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.HELMET));
    public static final Item CASTAWAY_SHIRT = register("castaway_shirt", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE));
    public static final Item CASTAWAY_TROUSERS = register("castaway_trousers", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.LEGGINGS));
    public static final Item FIBER_SANDALS = register("fiber_sandals", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.BOOTS));

    // ------------------------------------------------------------------ others
    public static final Item JOURNAL = register("journal", Item::new, new Item.Properties().stacksTo(1));
    public static final Item MESSAGE_BOTTLE = register("message_bottle", MessageBottleItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final Item SHARK_SPAWN_EGG = register("shark_spawn_egg", net.minecraft.world.item.SpawnEggItem::new,
            new Item.Properties().spawnEgg(com.naufraghi.entity.ModEntities.SHARK));
    public static final Item CRAB_SPAWN_EGG = register("crab_spawn_egg", net.minecraft.world.item.SpawnEggItem::new,
            new Item.Properties().spawnEgg(com.naufraghi.entity.ModEntities.CRAB));
    public static final Item SEAGULL_SPAWN_EGG = register("seagull_spawn_egg", net.minecraft.world.item.SpawnEggItem::new,
            new Item.Properties().spawnEgg(com.naufraghi.entity.ModEntities.SEAGULL));

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Naufraghi.id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
        ALL.add(item);
        return item;
    }

    public static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Naufraghi.id("main"));

    public static void init() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB, net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.naufraghi"))
                .icon(() -> new ItemStack(ModBlocks.COCONUT))
                .displayItems((params, output) -> {
                    for (Item i : ModBlocks.BLOCK_ITEMS) {
                        output.accept(i);
                    }
                    for (Item i : ALL) {
                        output.accept(i);
                    }
                })
                .build());
    }
}
