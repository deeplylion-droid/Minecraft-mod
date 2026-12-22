package com.ondate.ai;

import com.ondate.game.Game;
import java.util.EnumSet;

/**
 * Holds the target slot of a wave creature (priority -1), so its own target goals (animals it hunts, villagers,
 * whoever hurt it) do not pick something else: the horde chooses its target among the players of the game.
 */
public final class HuntGoal extends net.minecraft.world.entity.ai.goal.Goal {
    private final Raider raider;

    public HuntGoal(Raider raider) {
        this.raider = raider;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        return Game.view() != null && Horde.isActive(this.raider);
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }
}
