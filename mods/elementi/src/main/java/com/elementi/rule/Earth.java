package com.elementi.rule;

import com.elementi.config.Settings;
import com.elementi.element.Element;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** How earth digs with bare hands (the same on both sides: the client breaks the block at the same moment). */
public final class Earth {
    private Earth() {
    }

    /** Like a diamond tool, whatever the block. */
    private static final float SPEED = 8.0F;
    /** Obsidian and what is as hard: three seconds. */
    private static final float HARD = 25.0F;

    public static boolean digs(Player p) {
        return Rules.is(p, Element.TERRA) && (p.level().isClientSide() || Settings.get().gift(Element.TERRA));
    }

    public static float speed(BlockState state) {
        return state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN) || state.is(Blocks.ANCIENT_DEBRIS) || state.is(Blocks.NETHERITE_BLOCK) ? HARD : SPEED;
    }
}
