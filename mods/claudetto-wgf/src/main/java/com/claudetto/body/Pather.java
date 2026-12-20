package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.pathfinder.Path;
import org.jspecify.annotations.Nullable;

/**
 * Paths for a player-sized walker, found with Minecraft's own path finder: an invisible zombie that is never
 * added to the world (same size as a player, opens doors, swims, avoids lava and big falls) is put where the
 * bot stands and asked for the way.
 */
final class Pather {
    private @Nullable Zombie probe;

    @Nullable Path find(ServerPlayer p, BlockPos target, int accuracy, int maxLength) {
        ServerLevel level = (ServerLevel) p.level();
        Zombie z = probe;
        if (z == null || z.level() != level) {
            z = new Zombie(EntityTypes.ZOMBIE, level);
            AttributeInstance range = z.getAttribute(Attributes.FOLLOW_RANGE);
            if (range != null) range.setBaseValue(96);
            PathNavigation nav = z.getNavigation();
            nav.setCanOpenDoors(true);
            nav.setCanFloat(true);
            nav.setMaxVisitedNodesMultiplier(4f);
            probe = z;
        }
        z.setPos(p.getX(), p.getY(), p.getZ());
        z.setOnGround(true);
        return z.getNavigation().createPath(target, accuracy, maxLength);
    }
}
