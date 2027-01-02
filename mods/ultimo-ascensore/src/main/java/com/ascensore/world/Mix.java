package com.ascensore.world;

import com.ascensore.Ascensore;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Blocks written the way commands write them ("red_wool", "lever[face=wall]"), alone or in a random mix ("bricks*5 cracked_stone_bricks"). */
public final class Mix {
    private static final Map<String, BlockState> STATES = new ConcurrentHashMap<>();

    private final BlockState[] states;

    private Mix(BlockState[] states) {
        this.states = states;
    }

    public static BlockState state(String text) {
        return STATES.computeIfAbsent(text, t -> {
            try {
                return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, t, false).blockState();
            } catch (CommandSyntaxException e) {
                Ascensore.LOG.error("No block called {}: {}", t, e.getMessage());
                return Blocks.STONE.defaultBlockState();
            }
        });
    }

    public static Mix of(String text) {
        java.util.List<BlockState> out = new java.util.ArrayList<>();
        for (String one : text.trim().split("\\s+")) {
            int star = one.lastIndexOf('*');
            int n = star > 0 ? Integer.parseInt(one.substring(star + 1)) : 1;
            BlockState s = state(star > 0 ? one.substring(0, star) : one);
            for (int i = 0; i < n; i++) {
                out.add(s);
            }
        }
        return new Mix(out.toArray(new BlockState[0]));
    }

    public BlockState pick(RandomSource random) {
        return this.states.length == 1 ? this.states[0] : this.states[random.nextInt(this.states.length)];
    }
}
