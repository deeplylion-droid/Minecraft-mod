package com.tsunami.item;

import com.tsunami.Tsunami;
import com.tsunami.block.ModBlocks;
import com.tsunami.element.Element;
import com.tsunami.entity.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/** The mod's items. */
public final class ModItems {
    private ModItems() {
    }

    public static final List<Item> ALL = new ArrayList<>();

    /** The material of the elemental weapons (they do not wear out quickly; mended with diamonds). */
    public static final ToolMaterial ELEMENTAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 2400, 8.0F, 3.0F, 18,
            ItemTags.DIAMOND_TOOL_MATERIALS);

    public static final ResourceKey<EquipmentAsset> CROWN_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, Tsunami.id("corona"));
    public static final TagKey<Item> REPAIRS_CROWN = TagKey.create(Registries.ITEM, Tsunami.id("repairs_crown"));
    public static final ArmorMaterial CROWN = new ArmorMaterial(40,
            Map.of(ArmorType.BOOTS, 3, ArmorType.LEGGINGS, 6, ArmorType.CHESTPLATE, 8, ArmorType.HELMET, 4, ArmorType.BODY, 8),
            25, SoundEvents.ARMOR_EQUIP_GOLD, 3.0F, 0.1F, REPAIRS_CROWN, CROWN_ASSET);

    public static final Item KIT_BUNKER = register("kit_bunker", KitItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final Item GUANTO_ELEMENTALE = register("guanto_elementale", GauntletItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    public static final Item ESSENZA_ACQUA = essence(Element.ACQUA);
    public static final Item ESSENZA_LAVA = essence(Element.LAVA);
    public static final Item ESSENZA_ACIDA = essence(Element.ACIDO);
    public static final Item ESSENZA_NATURA = essence(Element.NATURA);
    public static final Item ESSENZA_VUOTO = essence(Element.VUOTO);
    public static final Item ESSENZA_TEMPESTA = essence(Element.TEMPESTA);
    public static final Item ESSENZA_SABBIA = essence(Element.SABBIA);
    public static final Item ESSENZA_ORO = essence(Element.ORO);
    public static final Item ESSENZA_GLITCH = essence(Element.GLITCH);

    public static final Item SPADA_GHIACCIO = register("spada_ghiaccio",
            p -> new ElementalSwordItem(ElementalSwordItem.Kind.ICE_SWORD, Element.ACQUA, p),
            new Item.Properties().sword(ELEMENTAL, 4.0F, -2.4F).rarity(Rarity.RARE));
    public static final Item MARTELLO_MAGMA = register("martello_magma",
            p -> new ElementalSwordItem(ElementalSwordItem.Kind.MAGMA_HAMMER, Element.LAVA, p),
            new Item.Properties().sword(ELEMENTAL, 10.0F, -3.1F).rarity(Rarity.EPIC).fireResistant());
    public static final Item TRIDENTE_MAGMA = register("tridente_magma",
            p -> new ElementalSwordItem(ElementalSwordItem.Kind.MAGMA_TRIDENT, Element.LAVA, p),
            new Item.Properties().sword(ELEMENTAL, 6.0F, -2.6F).rarity(Rarity.EPIC).fireResistant());
    public static final Item LANCIATORE_ACIDO = register("lanciatore_acido", AcidLauncherItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    // version 1.1: the armoury of floor 4
    public static final Item LANCIA_TEMPESTA = register("lancia_tempesta", StormSpearItem::new,
            new Item.Properties().sword(ELEMENTAL, 6.0F, -2.6F).rarity(Rarity.EPIC).fireResistant());
    public static final Item CANNONE_ORO = register("cannone_oro", GoldCannonItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    public static final Item CORONA_ELEMENTALE = register("corona_elementale", CrownItem::new,
            new Item.Properties().humanoidArmor(CROWN, ArmorType.HELMET).rarity(Rarity.EPIC).fireResistant());

    public static final Item ELEMENTALE_ACQUA_SPAWN_EGG = egg("elementale_acqua", ModEntities.ELEMENTALE_ACQUA);
    public static final Item ELEMENTALE_MAGMA_SPAWN_EGG = egg("elementale_magma", ModEntities.ELEMENTALE_MAGMA);
    public static final Item SLIME_ACIDO_SPAWN_EGG = egg("slime_acido", ModEntities.SLIME_ACIDO);
    public static final Item ALBERO_FURIOSO_SPAWN_EGG = egg("albero_furioso", ModEntities.ALBERO_FURIOSO);
    public static final Item OMBRA_VUOTO_SPAWN_EGG = egg("ombra_vuoto", ModEntities.OMBRA_VUOTO);
    public static final Item GOLEM_GHIACCIO_SPAWN_EGG = egg("golem_ghiaccio", ModEntities.GOLEM_GHIACCIO);
    public static final Item DEMONE_MAGMA_SPAWN_EGG = egg("demone_magma", ModEntities.DEMONE_MAGMA);
    public static final Item RE_MELMA_SPAWN_EGG = egg("re_melma", ModEntities.RE_MELMA);
    public static final Item GOLEM_ANCESTRALE_SPAWN_EGG = egg("golem_ancestrale", ModEntities.GOLEM_ANCESTRALE);
    public static final Item DIO_VUOTO_SPAWN_EGG = egg("dio_vuoto", ModEntities.DIO_VUOTO);
    public static final Item SPIRITO_TEMPESTA_SPAWN_EGG = egg("spirito_tempesta", ModEntities.SPIRITO_TEMPESTA);
    public static final Item SCORPIONE_SABBIA_SPAWN_EGG = egg("scorpione_sabbia", ModEntities.SCORPIONE_SABBIA);
    public static final Item STATUA_ORO_SPAWN_EGG = egg("statua_oro", ModEntities.STATUA_ORO);
    public static final Item FRAMMENTO_GLITCH_SPAWN_EGG = egg("frammento_glitch", ModEntities.FRAMMENTO_GLITCH);
    public static final Item SIGNORE_TEMPESTA_SPAWN_EGG = egg("signore_tempesta", ModEntities.SIGNORE_TEMPESTA);
    public static final Item VERME_SABBIE_SPAWN_EGG = egg("verme_sabbie", ModEntities.VERME_SABBIE);
    public static final Item RE_ORO_SPAWN_EGG = egg("re_oro", ModEntities.RE_ORO);
    public static final Item ERRORE_SPAWN_EGG = egg("errore", ModEntities.ERRORE);

    private static Item essence(Element e) {
        String name = switch (e) {
            case ACQUA -> "essenza_acqua";
            case LAVA -> "essenza_lava";
            case ACIDO -> "essenza_acida";
            case NATURA -> "essenza_natura";
            case VUOTO -> "essenza_vuoto";
            case TEMPESTA -> "essenza_tempesta";
            case SABBIA -> "essenza_sabbia";
            case ORO -> "essenza_oro";
            case GLITCH -> "essenza_glitch";
        };
        return register(name, p -> new EssenceItem(e, p), new Item.Properties().rarity(Rarity.UNCOMMON));
    }

    public static Item essenceOf(Element e) {
        return switch (e) {
            case ACQUA -> ESSENZA_ACQUA;
            case LAVA -> ESSENZA_LAVA;
            case ACIDO -> ESSENZA_ACIDA;
            case NATURA -> ESSENZA_NATURA;
            case VUOTO -> ESSENZA_VUOTO;
            case TEMPESTA -> ESSENZA_TEMPESTA;
            case SABBIA -> ESSENZA_SABBIA;
            case ORO -> ESSENZA_ORO;
            case GLITCH -> ESSENZA_GLITCH;
        };
    }

    private static Item egg(String mob, EntityType<?> type) {
        return register(mob + "_spawn_egg", SpawnEggItem::new, new Item.Properties().spawnEgg(type));
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Tsunami.id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
        ALL.add(item);
        return item;
    }

    public static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Tsunami.id("main"));

    public static void init() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB, FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.tsunami"))
                .icon(() -> new ItemStack(KIT_BUNKER))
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
