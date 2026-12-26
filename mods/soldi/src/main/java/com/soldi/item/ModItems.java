package com.soldi.item;

import com.mojang.serialization.Codec;
import com.soldi.Soldi;
import com.soldi.block.ModBlocks;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/** The banknotes and the director's remote. */
public final class ModItems {
    private ModItems() {
    }

    /** The match a banknote belongs to. */
    public static final DataComponentType<Integer> SERIAL = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Soldi.id("serie"),
            DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static final Map<Integer, Item> NOTES = new LinkedHashMap<>();

    static {
        for (int v : BanknoteItem.VALUES) {
            NOTES.put(v, register("banconota_" + v, p -> new BanknoteItem(v, p), new Item.Properties().stacksTo(64)
                    .rarity(v >= 100 ? Rarity.RARE : v >= 20 ? Rarity.UNCOMMON : Rarity.COMMON)));
        }
    }

    public static final Item REMOTE = register("telecomando", RemoteItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Soldi.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    public static Item note(int value) {
        return NOTES.get(value);
    }

    /** The remote in the director's inventory, if he does not have one. */
    public static void giveRemote(ServerPlayer p) {
        if (p.getInventory().contains(s -> s.is(REMOTE))) {
            return;
        }
        ItemStack stack = new ItemStack(REMOTE);
        if (!p.getInventory().add(stack)) {
            p.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(REMOTE);
            NOTES.values().forEach(entries::accept);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(ModBlocks.COUNTER_ITEM));
    }
}
