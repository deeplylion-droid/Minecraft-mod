package com.canta.item;

import com.canta.Canta;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;

/** The singer's microphone. */
public final class ModItems {
    private ModItems() {
    }

    private static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, Canta.id("microfono"));
    /** It only shows who sings and which light is on (its ring): the voice comes from the real one. */
    public static final Item MICROPHONE = Registry.register(BuiltInRegistries.ITEM, KEY, new Item(new Item.Properties().setId(KEY).stacksTo(1).rarity(Rarity.EPIC)
            .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.canta.microfono.sotto").withColor(0xB0B0B0))))));

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(MICROPHONE));
    }
}
