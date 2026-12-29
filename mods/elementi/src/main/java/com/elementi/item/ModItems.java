package com.elementi.item;

import com.elementi.Elementi;
import com.elementi.element.Element;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** The four relics. */
public final class ModItems {
    private ModItems() {
    }

    public static final Map<Element, RelicItem> RELICS = new EnumMap<>(Element.class);

    static {
        for (Element e : Element.values()) {
            if (e.base()) {
                RELICS.put(e, (RelicItem) register("reliquia_" + e.id, p -> new RelicItem(e, p),
                        new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
            }
        }
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Elementi.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(out -> RELICS.values().forEach(out::accept));
    }
}
