package com.ondate.scenario;

import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A block (or a tag of blocks) the mobs break, and the seconds one mob takes to break it. */
public record WeakBlock(String source, @Nullable Block block, @Nullable TagKey<Block> tag, float seconds) {

    public boolean matches(BlockState state) {
        if (this.block != null) {
            return state.is(this.block);
        }
        return this.tag != null && state.is(this.tag);
    }
}
