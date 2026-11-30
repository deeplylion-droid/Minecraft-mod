package com.naufraghi.pile;

import com.naufraghi.entity.Assembly;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Server side: finished piles near players build themselves. */
public final class PileCrafting {
    private PileCrafting() {
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % 5 != 0 || level.players().isEmpty()) {
            return;
        }
        Set<Integer> seen = new HashSet<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) {
                continue;
            }
            for (Piles.Pile pile : Piles.find(level, p.getBoundingBox().inflate(24.0, 12.0, 24.0))) {
                if (!seen.add(pile.items().getFirst().getId())) {
                    continue;
                }
                hold(level, pile);
                if (pile.youngest() < Piles.SETTLE_TICKS) {
                    continue;
                }
                PileRecipe r = Piles.match(pile);
                if (r == null) {
                    continue;
                }
                // someone must have thrown at least one piece (not items spilled by a broken chest...)
                Player thrower = null;
                for (ItemEntity e : pile.items()) {
                    if (e.getOwner() instanceof Player pl) {
                        thrower = pl;
                    }
                }
                if (thrower == null) {
                    continue;
                }
                Vec3 c = pile.centre();
                float yaw = (float) (Math.toDegrees(Math.atan2(thrower.getX() - c.x, c.z - thrower.getZ())));
                for (ItemEntity e : pile.items()) {
                    e.discard();
                }
                Assembly.create(level, r, c.x, c.y, c.z, yaw);
            }
        }
    }

    /**
     * Pieces thrown into a pile stay there: nobody picks them up by walking over them (the thrower
     * stands right next to the pile while adding pieces), unless they crouch next to it.
     */
    private static void hold(ServerLevel level, Piles.Pile pile) {
        boolean thrown = false;
        for (ItemEntity e : pile.items()) {
            if (e.getOwner() instanceof Player) {
                thrown = true;
                break;
            }
        }
        if (!thrown) {
            return;
        }
        PileRecipe.Compare hint = Piles.hint(pile);
        if (hint == null || hint.extra() > 0) {
            return;
        }
        Vec3 c = pile.centre();
        for (Player p : level.players()) {
            if (p.isCrouching() && p.distanceToSqr(c) < 3.0 * 3.0) {
                return;
            }
        }
        for (ItemEntity e : pile.items()) {
            e.setPickUpDelay(10);
        }
    }

    public static boolean ownedByPlayer(Entity e) {
        return e instanceof ItemEntity i && i.getOwner() instanceof Player;
    }
}
