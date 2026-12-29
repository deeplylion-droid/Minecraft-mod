package com.elementi.rule;

import com.elementi.Elementi;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.net.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.level.Level;

/** With gas in the match the dragon never comes down by itself: it lands only to see who it was. */
public final class DragonFart {
    private DragonFart() {
    }

    /** The smell stays in the air this long. */
    private static final int SMELL_TICKS = 700;
    private static long until;

    public static void init() {
    }

    public static void reset() {
        until = 0;
    }

    /** The dragon wants to land: may it? */
    public static boolean mayLand(EnderDragon dragon) {
        if (!(dragon.level() instanceof ServerLevel level) || (Rules.locks(level.getServer()) & Exclusive.DRAGON.bit()) == 0) {
            return true;
        }
        long now = level.getGameTime();
        return now < until && until - now <= SMELL_TICKS;
    }

    /** Gas let one go: if the dragon is around, it comes to see. */
    public static void smelled(ServerPlayer p) {
        ServerLevel level = p.level();
        if (level.dimension() != Level.END || !Rules.is(p, Element.PUZZA) || (Rules.locks(level.getServer()) & Exclusive.DRAGON.bit()) == 0) {
            return;
        }
        for (EnderDragon dragon : level.getDragons()) {
            if (!dragon.isAlive() || dragon.distanceTo(p) > 220.0F) {
                continue;
            }
            EnderDragonPhase<?> phase = dragon.getPhaseManager().getCurrentPhase().getPhase();
            until = level.getGameTime() + SMELL_TICKS;
            if (phase == EnderDragonPhase.HOLDING_PATTERN || phase == EnderDragonPhase.STRAFE_PLAYER || phase == EnderDragonPhase.CHARGING_PLAYER) {
                dragon.getPhaseManager().setPhase(EnderDragonPhase.LANDING_APPROACH);
                Elementi.LOG.info("The dragon smelled {} and comes down", p.getGameProfile().name());
                Fx.all(level.getServer(), Fx.DRAGON, 0, 0, p.getGameProfile().name());
                Exclusives.done(p, Exclusive.DRAGON);
            }
        }
    }
}
