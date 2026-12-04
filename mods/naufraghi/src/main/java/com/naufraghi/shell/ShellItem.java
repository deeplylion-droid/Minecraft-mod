package com.naufraghi.shell;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A collection shell in the hand: pin it on Tobia's board, or lay it on the ground as decoration. */
public class ShellItem extends BlockItem {
    public final ShellKind kind;

    public ShellItem(Block block, ShellKind kind, Item.Properties properties) {
        super(block, properties);
        this.kind = kind;
    }

    @Override
    protected @Nullable BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = super.getPlacementState(context);
        return state == null ? null : state.setValue(ShellBlock.KIND, this.kind.ordinal());
    }
}
