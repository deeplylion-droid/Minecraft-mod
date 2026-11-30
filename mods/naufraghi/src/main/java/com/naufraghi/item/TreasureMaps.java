package com.naufraghi.item;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * A real treasure map (the vanilla buried-treasure map: a red X on the nearest buried chest), found in
 * crates adrift and in some messages in a bottle. The island beaches have buried treasure and wrecks.
 */
public final class TreasureMaps {
    private TreasureMaps() {
    }

    /** A map to the nearest buried treasure from {@code from}, or empty if there is none within 50 chunks. */
    public static ItemStack create(ServerLevel level, BlockPos from) {
        BlockPos found = level.findNearestMapStructure(StructureTags.ON_TREASURE_MAPS, from, 50, false);
        if (found == null) {
            return ItemStack.EMPTY;
        }
        ItemStack map = new ItemStack(Items.BURIED_TREASURE_MAP);
        MapItem.applyNewSavedData(level, map, found.getX(), found.getZ(), (byte) 1, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, found, "+", MapDecorationTypes.RED_X);
        return map;
    }
}
