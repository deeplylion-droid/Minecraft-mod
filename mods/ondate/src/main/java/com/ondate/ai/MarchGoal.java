package com.ondate.ai;

import com.ondate.game.Game;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;

/**
 * The goal that walks a wave creature to the bunker (priority -1: before all of its own). It lets go when the
 * creature is near a player it can see, so its own attack can take over.
 */
public final class MarchGoal extends net.minecraft.world.entity.ai.goal.Goal {
    private final Raider raider;

    public MarchGoal(Raider raider) {
        this.raider = raider;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        Game.View game = Game.view();
        return game != null && Horde.isActive(this.raider) && this.raider.wantsControl(game);
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public void start() {
        this.raider.mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        Game.View game = Game.view();
        if (game != null && this.raider.mob.level() instanceof ServerLevel level) {
            this.raider.march(level, game);
        }
    }
}
