package com.prigioni.item;

import com.prigioni.Prigioni;
import com.prigioni.block.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/** Every item of the mod (models and textures: assets/prigioni). */
public final class ModItems {
    private ModItems() {
    }

    public static final List<Item> ALL = new ArrayList<>();

    public static final Item PHONE = register("phone", PhoneItem::new, new Item.Properties().stacksTo(1));
    public static final Item BATON = register("baton", BatonItem::new, new Item.Properties().sword(ToolMaterial.IRON, 1.0F, -2.2F));
    public static final Item HANDCUFFS = register("handcuffs", HandcuffsItem::new, new Item.Properties().stacksTo(16));
    public static final Item RIFLE = register("rifle", RifleItem::new, new Item.Properties().stacksTo(1));
    public static final Item EXTINGUISHER = register("extinguisher", ExtinguisherItem::new, new Item.Properties().stacksTo(1));
    public static final Item SPOON = register("spoon", SpoonItem::new, new Item.Properties().stacksTo(1));

    public static final Item BANKNOTE_100 = note("banknote_100", 100L, Rarity.COMMON);
    public static final Item BANKNOTE_1K = note("banknote_1k", 1_000L, Rarity.COMMON);
    public static final Item BANKNOTE_10K = note("banknote_10k", 10_000L, Rarity.UNCOMMON);
    public static final Item BANKNOTE_100K = note("banknote_100k", 100_000L, Rarity.RARE);
    public static final Item BANKNOTE_1M = note("banknote_1m", 1_000_000L, Rarity.EPIC);
    /** The notes from the biggest down (to pay out a sum). */
    public static final List<Item> NOTES = List.of(BANKNOTE_1M, BANKNOTE_100K, BANKNOTE_10K, BANKNOTE_1K, BANKNOTE_100);

    public static final Item GUARD_CONTRACT = register("guard_contract", p -> new PlacerItem(p, PlacerItem.Kind.GUARD), new Item.Properties().stacksTo(16));
    public static final Item ARMED_GUARD_CONTRACT = register("armed_guard_contract", p -> new PlacerItem(p, PlacerItem.Kind.ARMED_GUARD),
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final Item TURRET = register("turret", p -> new PlacerItem(p, PlacerItem.Kind.TURRET), new Item.Properties().stacksTo(8).rarity(Rarity.RARE));
    public static final Item PIZZA = register("pizza", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8F).build()));
    public static final Item FAKE_PHOTO = register("fake_photo", FakePhotoItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    public static final TagKey<Item> REPAIRS_VEST = TagKey.create(Registries.ITEM, Prigioni.id("repairs_vest"));
    public static final ResourceKey<EquipmentAsset> VEST_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, Prigioni.id("vest"));
    public static final ArmorMaterial VEST_MATERIAL = new ArmorMaterial(25, Map.of(ArmorType.BOOTS, 2, ArmorType.LEGGINGS, 5, ArmorType.CHESTPLATE, 8,
            ArmorType.HELMET, 2, ArmorType.BODY, 8), 9, SoundEvents.ARMOR_EQUIP_IRON, 1.0F, 0.1F, REPAIRS_VEST, VEST_ASSET);
    public static final Item VEST = register("bulletproof_vest", Item::new, new Item.Properties().humanoidArmor(VEST_MATERIAL, ArmorType.CHESTPLATE));

    private static Item note(String name, long value, Rarity rarity) {
        return register(name, p -> new BanknoteItem(p, value), new Item.Properties().stacksTo(64).rarity(rarity));
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Prigioni.id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
        ALL.add(item);
        return item;
    }

    public static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Prigioni.id("main"));

    public static void init() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB, net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.prigioni"))
                .icon(() -> new ItemStack(ModBlocks.CELL_DOOR))
                .displayItems((params, output) -> {
                    for (Item i : ALL) {
                        output.accept(i);
                    }
                    for (Item i : ModBlocks.BLOCK_ITEMS) {
                        output.accept(i);
                    }
                })
                .build());
    }
}
