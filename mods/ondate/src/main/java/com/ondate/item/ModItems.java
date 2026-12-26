package com.ondate.item;

import com.ondate.Ondate;
import com.ondate.entity.ModEntities;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;

/** The director's remote, and what the glass house needs in the abyss: the sealant gun, the sonar cannon, the foam. */
public final class ModItems {
    private ModItems() {
    }

    public static final Item TELECOMANDO = register("telecomando", RemoteItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    /** The hull sealant gun and the sonar cannon of the glass house. */
    public static final Item SIGILLANTE = register("sigillante", SealantItem::new, new Item.Properties().durability(250).rarity(Rarity.UNCOMMON));
    public static final Item CANNONE_SONAR = register("cannone_sonar", SonarCannonItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final Item RANA_PESCATRICE_UOVO = register("rana_pescatrice_uovo", SpawnEggItem::new, new Item.Properties().spawnEgg(ModEntities.RANA_PESCATRICE));
    public static final Item CALAMARO_COLOSSALE_UOVO = register("calamaro_colossale_uovo", SpawnEggItem::new, new Item.Properties().spawnEgg(ModEntities.CALAMARO_COLOSSALE));
    /** The hardened foam as an item (registered with its block). */
    public static Item SCHIUMA;

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Ondate.id(name));
        Item item = factory.apply(properties.setId(key));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(TELECOMANDO);
            entries.accept(SIGILLANTE);
            entries.accept(CANNONE_SONAR);
            entries.accept(SCHIUMA);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(entries -> {
            entries.accept(RANA_PESCATRICE_UOVO);
            entries.accept(CALAMARO_COLOSSALE_UOVO);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.OP_BLOCKS).register(entries -> entries.accept(TELECOMANDO));
    }
}
