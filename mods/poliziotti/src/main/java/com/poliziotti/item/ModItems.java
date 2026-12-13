package com.poliziotti.item;

import com.poliziotti.Poliziotti;
import com.poliziotti.entity.ModEntities;
import com.poliziotti.role.Tier;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.component.Consumables;

/**
 * Every item of the mod. The cop's kit comes in two versions: the 1 € one (string, cardboard and an old
 * newspaper) and the 1,000,000 € one (gold, diamonds and electronics). The kit never breaks.
 */
public final class ModItems {
    private ModItems() {
    }

    /** Everything that belongs to a cop's kit: kept when the cop dies. */
    public static final TagKey<Item> KIT = TagKey.create(Registries.ITEM, Poliziotti.id("kit"));
    public static final TagKey<Item> REPAIRS_NOTHING = TagKey.create(Registries.ITEM, Poliziotti.id("repairs_nothing"));

    /** Cheap: a rolled newspaper does not hurt much. */
    public static final ToolMaterial PAPER = new ToolMaterial(BlockTags.INCORRECT_FOR_WOODEN_TOOL, 200, 2.0F, 0.0F, 5, REPAIRS_NOTHING);
    /** Expensive: gold-plated steel. */
    public static final ToolMaterial LUXURY = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 900, 6.0F, 2.0F, 22, REPAIRS_NOTHING);
    /** The crooks' bat. */
    public static final ToolMaterial WOOD = new ToolMaterial(BlockTags.INCORRECT_FOR_WOODEN_TOOL, 300, 2.0F, 0.0F, 15, REPAIRS_NOTHING);

    // ------------------------------------------------------------------ the 1 € cop
    /** Two bits of string: 2 tries out of 3, and they give way after a minute. */
    public static final Item STRING_HANDCUFFS = register("string_handcuffs", p -> new HandcuffsItem(p, Tier.POOR), kit());
    /** An old rolled newspaper: 2 damage, and the crooks barely feel it. */
    public static final Item ROLLED_NEWSPAPER = register("rolled_newspaper", p -> new CopWeaponItem(p, CopWeaponItem.Kind.NEWSPAPER),
            kit().sword(PAPER, 1.0F, -1.2F));
    /** Hold right click: a jet of water (a slow, wet crook is easier to catch). Refill at any water. */
    public static final Item WATER_PISTOL = register("water_pistol", WaterPistolItem::new, kit().component(DataComponents.MAX_DAMAGE, WaterPistolItem.TANK)
            .component(DataComponents.DAMAGE, 0));
    /** A cardboard badge drawn with a marker: the crooks laugh at it. */
    public static final Item CARDBOARD_BADGE = register("cardboard_badge", p -> new BadgeItem(p, Tier.POOR), kit());
    /** A plastic whistle: everybody turns, then they laugh. */
    public static final Item WHISTLE = register("whistle", p -> new CallItem(p, Tier.POOR), kit());
    /** Two tin cans and a string: the alerts arrive late, crackling, and only say roughly where. */
    public static final Item TIN_CAN_PHONE = register("tin_can_phone", p -> new RadioItem(p, Tier.POOR), kit());
    /** A magnifying glass: look at a villager for a while and guess if it is a crook (often right). */
    public static final Item MAGNIFYING_GLASS = register("magnifying_glass", MagnifierItem::new, kit());
    /** Calls the police chicken. */
    public static final Item CHICKEN_FEED = register("chicken_feed", p -> new PetItem(p, Tier.POOR), kit());
    /** A cardboard box for one crook: it gets out after two or three minutes. */
    public static final Item CARDBOARD_PRISON = register("cardboard_prison", p -> new PrisonItem(p, Tier.POOR), kit().stacksTo(8));
    /** Rock hard and a bit mouldy: little food, and it may cost you a tooth. */
    public static final Item STALE_DONUT = register("stale_donut", p -> new DonutItem(p, Tier.POOR), new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.1F).alwaysEdible().build(),
                    Consumables.defaultFood().consumeSeconds(3.2F).build()));

    // ------------------------------------------------------------------ the 1,000,000 € cop
    /** Gold and diamonds: never fail, never break, and they reach further. */
    public static final Item GOLDEN_HANDCUFFS = register("golden_handcuffs", p -> new HandcuffsItem(p, Tier.RICH), kit().rarity(Rarity.EPIC));
    /** An electric baton: 5 damage and a jolt, 3 hits and the crook is down. */
    public static final Item SHOCK_BATON = register("shock_baton", p -> new CopWeaponItem(p, CopWeaponItem.Kind.BATON),
            kit().rarity(Rarity.RARE).sword(LUXURY, 2.0F, -2.0F));
    /** Hold right click to aim, release to shoot: the crook is down at once (16 blocks). */
    public static final Item TASER = register("taser", TaserItem::new, kit().rarity(Rarity.RARE));
    /** A real gold badge: the crooks give up. */
    public static final Item GOLDEN_BADGE = register("golden_badge", p -> new BadgeItem(p, Tier.RICH), kit().rarity(Rarity.EPIC));
    /** A megaphone: "STOP! POLICE!" for everybody within 24 blocks; while you hold it, what you write in chat is shouted. */
    public static final Item MEGAPHONE = register("megaphone", p -> new CallItem(p, Tier.RICH), kit().rarity(Rarity.RARE));
    /** A golden radio: the alerts arrive at once, with the exact place and an arrow. */
    public static final Item GOLDEN_RADIO = register("golden_radio", p -> new RadioItem(p, Tier.RICH), kit().rarity(Rarity.RARE));
    /** A crime scanner: every crook and suspect within 48 blocks lights up red through the walls. */
    public static final Item CRIME_SCANNER = register("crime_scanner", ScannerItem::new, kit().rarity(Rarity.EPIC));
    /** Calls the K9 dog. */
    public static final Item K9_TAG = register("k9_tag", p -> new PetItem(p, Tier.RICH), kit().rarity(Rarity.RARE));
    /** A laser cell for four crooks: nobody gets out. */
    public static final Item LASER_CELL = register("laser_cell", p -> new PrisonItem(p, Tier.RICH), kit().rarity(Rarity.EPIC).stacksTo(4));
    /** Covered in gold leaf: full food, health and a little rush. */
    public static final Item GOLDEN_DONUT = register("golden_donut", p -> new DonutItem(p, Tier.RICH), new Item.Properties().rarity(Rarity.RARE)
            .food(new FoodProperties.Builder().nutrition(8).saturationModifier(1.2F).alwaysEdible().build(),
                    Consumables.defaultFood().consumeSeconds(0.8F).build()));

    // ------------------------------------------------------------------ the crooks' things (evidence)
    /** The crooks' bat: 6 damage. */
    public static final Item BASEBALL_BAT = register("baseball_bat", p -> new CopWeaponItem(p, CopWeaponItem.Kind.BAT),
            new Item.Properties().sword(WOOD, 5.0F, -3.0F));
    /** Spray paint: right click on a wall to leave a graffiti (8 per can). */
    public static final Item SPRAY_CAN = register("spray_can", SprayCanItem::new, new Item.Properties().durability(8));
    /** A smoke bomb: thrown, a thick cloud that blinds. */
    public static final Item SMOKE_BOMB = register("smoke_bomb", SmokeBombItem::new, new Item.Properties().stacksTo(16));

    /** A crook, for tests and for videos. */
    public static final Item CROOK_SPAWN_EGG = register("crook_spawn_egg", net.minecraft.world.item.SpawnEggItem::new,
            new Item.Properties().spawnEgg(ModEntities.CROOK));

    // ------------------------------------------------------------------ uniforms (drawn in 3D over the skin)
    public static final ResourceKey<EquipmentAsset> CHEAP_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, Poliziotti.id("cheap_uniform"));
    public static final ResourceKey<EquipmentAsset> LUXURY_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, Poliziotti.id("luxury_uniform"));
    public static final ArmorMaterial CHEAP = new ArmorMaterial(4, Map.of(ArmorType.BOOTS, 0, ArmorType.LEGGINGS, 1, ArmorType.CHESTPLATE, 1,
            ArmorType.HELMET, 0, ArmorType.BODY, 1), 5, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, REPAIRS_NOTHING, CHEAP_ASSET);
    public static final ArmorMaterial LUXURY_CLOTH = new ArmorMaterial(30, Map.of(ArmorType.BOOTS, 2, ArmorType.LEGGINGS, 5, ArmorType.CHESTPLATE, 6,
            ArmorType.HELMET, 2, ArmorType.BODY, 6), 25, SoundEvents.ARMOR_EQUIP_GOLD, 1.0F, 0.0F, REPAIRS_NOTHING, LUXURY_ASSET);

    public static final Item CARDBOARD_CAP = register("cardboard_cap", Item::new, kit().humanoidArmor(CHEAP, ArmorType.HELMET));
    public static final Item CHEAP_SHIRT = register("cheap_shirt", Item::new, kit().humanoidArmor(CHEAP, ArmorType.CHESTPLATE));
    public static final Item CHEAP_TROUSERS = register("cheap_trousers", Item::new, kit().humanoidArmor(CHEAP, ArmorType.LEGGINGS));
    public static final Item FLIP_FLOPS = register("flip_flops", Item::new, kit().humanoidArmor(CHEAP, ArmorType.BOOTS));
    public static final Item GOLDEN_CAP = register("golden_cap", Item::new, kit().rarity(Rarity.EPIC).humanoidArmor(LUXURY_CLOTH, ArmorType.HELMET));
    public static final Item LUXURY_JACKET = register("luxury_jacket", Item::new, kit().rarity(Rarity.EPIC).humanoidArmor(LUXURY_CLOTH, ArmorType.CHESTPLATE));
    public static final Item LUXURY_TROUSERS = register("luxury_trousers", Item::new, kit().rarity(Rarity.EPIC).humanoidArmor(LUXURY_CLOTH, ArmorType.LEGGINGS));
    public static final Item GOLDEN_BOOTS = register("golden_boots", Item::new, kit().rarity(Rarity.EPIC).humanoidArmor(LUXURY_CLOTH, ArmorType.BOOTS));

    /** The kit of each cop, in the order it goes into the hotbar (then the rest). */
    public static List<Item> kitOf(Tier tier) {
        return tier.rich()
                ? List.of(GOLDEN_HANDCUFFS, SHOCK_BATON, TASER, GOLDEN_BADGE, MEGAPHONE, CRIME_SCANNER, GOLDEN_RADIO, K9_TAG, GOLDEN_DONUT)
                : List.of(STRING_HANDCUFFS, ROLLED_NEWSPAPER, WATER_PISTOL, CARDBOARD_BADGE, WHISTLE, MAGNIFYING_GLASS, TIN_CAN_PHONE, CHICKEN_FEED,
                        STALE_DONUT);
    }

    /** Head, chest, legs, feet. */
    public static List<Item> uniformOf(Tier tier) {
        return tier.rich() ? List.of(GOLDEN_CAP, LUXURY_JACKET, LUXURY_TROUSERS, GOLDEN_BOOTS) : List.of(CARDBOARD_CAP, CHEAP_SHIRT, CHEAP_TROUSERS, FLIP_FLOPS);
    }

    public static Item prisonOf(Tier tier) {
        return tier.rich() ? LASER_CELL : CARDBOARD_PRISON;
    }

    private static Item.Properties kit() {
        return new Item.Properties().stacksTo(1).component(DataComponents.UNBREAKABLE, Unit.INSTANCE);
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Poliziotti.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    public static void init() {
        CreativeModeTab tab = FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.poliziotti"))
                .icon(() -> new ItemStack(GOLDEN_BADGE))
                .displayItems((params, out) -> {
                    for (Item i : kitOf(Tier.POOR)) {
                        out.accept(i);
                    }
                    out.accept(CARDBOARD_PRISON);
                    for (Item i : uniformOf(Tier.POOR)) {
                        out.accept(i);
                    }
                    for (Item i : kitOf(Tier.RICH)) {
                        out.accept(i);
                    }
                    out.accept(LASER_CELL);
                    for (Item i : uniformOf(Tier.RICH)) {
                        out.accept(i);
                    }
                    out.accept(BASEBALL_BAT);
                    out.accept(SPRAY_CAN);
                    out.accept(SMOKE_BOMB);
                    out.accept(CROOK_SPAWN_EGG);
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Poliziotti.id("poliziotti"), tab);
    }
}
