package com.naufraghi.world;

import com.naufraghi.item.ModItems;
import com.naufraghi.shell.ShellKind;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/**
 * Shells and pearls in the chests of the sea: the golden shell lies in every buried treasure (the
 * only place it is found), the rare ones in the holds of the wrecks.
 */
public final class ShellLoot {
    private ShellLoot() {
    }

    public static void init() {
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (!source.isBuiltin()) {
                return;
            }
            if (key == BuiltInLootTables.BURIED_TREASURE) {
                table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(LootItem.lootTableItem(ShellKind.GOLDEN.item())));
                table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(ModItems.PEARL).setWeight(2))
                        .add(EmptyLootItem.emptyItem().setWeight(1)));
            } else if (key == BuiltInLootTables.SHIPWRECK_TREASURE) {
                table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(ShellKind.NAUTILUS.item()).setWeight(3))
                        .add(LootItem.lootTableItem(ShellKind.BLACK_OYSTER.item()).setWeight(3))
                        .add(LootItem.lootTableItem(ShellKind.QUEEN_CONCH.item()).setWeight(3))
                        .add(LootItem.lootTableItem(ModItems.PEARL).setWeight(3))
                        .add(EmptyLootItem.emptyItem().setWeight(6)));
            } else if (key == BuiltInLootTables.SHIPWRECK_SUPPLY) {
                table.withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(ShellKind.MUREX.item()).setWeight(2))
                        .add(LootItem.lootTableItem(ShellKind.COWRIE.item()).setWeight(2))
                        .add(LootItem.lootTableItem(ShellKind.TRITON.item()).setWeight(2))
                        .add(LootItem.lootTableItem(ShellKind.ABALONE.item()).setWeight(2))
                        .add(EmptyLootItem.emptyItem().setWeight(8)));
            }
        });
    }
}
