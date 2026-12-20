package com.letale.item;

import com.letale.Letale;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

/** The few new items: cures for the wounds, the hearts, and what the mobs leave behind. */
public final class ModItems {
    private ModItems() {
    }

    /** Leaves pressed on a wound (4 leaves): stops the bleeding. */
    public static final Item LEAF_POULTICE = register("leaf_poultice", p -> new CureItem(p, CureItem.Kind.POULTICE),
            new Item.Properties().stacksTo(16).component(DataComponents.CONSUMABLE, wrap(1.2F)));
    /** A wool bandage: stops the bleeding and pulls out the splinters. */
    public static final Item BANDAGE = register("bandage", p -> new CureItem(p, CureItem.Kind.BANDAGE),
            new Item.Properties().stacksTo(16).component(DataComponents.CONSUMABLE, wrap(1.6F)));
    /** Two sticks and a poultice tied round a broken leg. */
    public static final Item SPLINT = register("splint", p -> new CureItem(p, CureItem.Kind.SPLINT),
            new Item.Properties().stacksTo(8).component(DataComponents.CONSUMABLE, wrap(2.0F)));
    /** Rotten flesh, bone meal and a bottle: it cures the zombie infection, the fever and the food poisoning. */
    public static final Item SERUM = register("serum", p -> new CureItem(p, CureItem.Kind.SERUM),
            new Item.Properties().stacksTo(8).rarity(Rarity.UNCOMMON).component(DataComponents.CONSUMABLE,
                    Consumable.builder().consumeSeconds(1.4F).animation(ItemUseAnimation.DRINK).sound(SoundEvents.HONEY_DRINK).hasConsumeParticles(false).build()));
    /** A piece of a heart (mobs and chests): four make a vital heart. */
    public static final Item HEART_FRAGMENT = register("heart_fragment", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** One more heart for the rest of the attempt. */
    public static final Item VITAL_HEART = register("vital_heart", VitalHeartItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE).component(DataComponents.CONSUMABLE,
                    Consumable.builder().consumeSeconds(1.6F).animation(ItemUseAnimation.EAT).sound(SoundEvents.GENERIC_EAT).build()));
    /** The sniper skeletons' rifle (one in 25 leaves it): right click to aim, let go to shoot. Arrows are its bullets. */
    public static final Item SNIPER_RIFLE = register("sniper_rifle", SniperRifleItem::new,
            new Item.Properties().durability(96).rarity(Rarity.RARE));
    /** The witches' lightning in a bottle: where it breaks, lightning strikes. */
    public static final Item LIGHTNING_FLASK = register("lightning_flask", p -> new ThrowItem(p, true),
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    /** A spider's ball of web: whoever it hits is stuck for a moment. */
    /** An equipment asset with a transparent layer: without one vanilla draws the mask item on top of the head (the mask itself is drawn by IllnessLayer). */
    public static final ResourceKey<EquipmentAsset> MASK_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, Letale.id("mask"));
    public static final Item WEB_BALL = register("web_ball", p -> new ThrowItem(p, false), new Item.Properties().stacksTo(16));
    /** A paper mask on the face: much less cold and chickenpox in and out; you cannot eat or drink with it on. */
    public static final Item MASK = register("mask", TipItem::new, new Item.Properties().stacksTo(16)
            .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).setAsset(ModItems.MASK_ASSET)
                    .setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER).setDamageOnHurt(false).build()));
    /** Reads the temperature and what a player has (also what is still brewing). */
    public static final Item THERMOMETER = register("thermometer", ThermometerItem::new, new Item.Properties().stacksTo(1));
    /** The leper's bell: whoever gets it has leprosy. Not craftable. */
    public static final Item LEPER_BELL = register("leper_bell", LeperBellItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** A piece of a leper ("Naso di Red"). */
    public static final Item LEPER_PIECE = register("leper_piece", LeperPieceItem::new, new Item.Properties().stacksTo(1));

    private static Consumable wrap(float seconds) {
        return Consumable.builder().consumeSeconds(seconds).animation(ItemUseAnimation.BRUSH)
                .sound(Holder.direct(SoundEvents.WOOL_PLACE)).hasConsumeParticles(false).build();
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Letale.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    public static List<Item> all() {
        return List.of(LEAF_POULTICE, BANDAGE, SPLINT, SERUM, HEART_FRAGMENT, VITAL_HEART, SNIPER_RIFLE, LIGHTNING_FLASK, WEB_BALL,
                MASK, THERMOMETER, LEPER_BELL);
    }

    public static void init() {
        CreativeModeTab tab = FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.letale"))
                .icon(() -> new ItemStack(VITAL_HEART))
                .displayItems((params, out) -> all().forEach(out::accept))
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Letale.id("letale"), tab);
    }
}
