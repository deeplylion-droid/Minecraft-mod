package com.elementi.rule;

import com.elementi.config.Settings;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.game.MatchData;
import com.elementi.item.RelicItem;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Who can do what, the same on the server and on the client (which is told which exclusive actions are in force). */
public final class Rules {
    private Rules() {
    }

    /** What the server told this client: a bit for every exclusive in force; and whether the match is on and not in pause. */
    public static volatile int clientLocks;
    public static volatile boolean clientPlaying;
    public static volatile int clientPrices;

    /** A bit for every exclusive action in force now. */
    public static int locks(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (d.phase != MatchData.Phase.RUNNING || d.paused) {
            return 0;
        }
        int bits = 0;
        for (Exclusive x : Exclusive.values()) {
            // thunder's and gas's only when somebody is thunder or gas (and is still around)
            if (Settings.get().exclusive(x) && (x.element.base() || !d.missing(x.element))) {
                bits |= x.bit();
            }
        }
        return bits;
    }

    private static int locks(Player p) {
        MinecraftServer server = p.level().getServer();
        return server == null || p.level().isClientSide() ? clientLocks : locks(server);
    }

    public static boolean can(Player p, Exclusive x) {
        if ((locks(p) & x.bit()) == 0 || p.isCreative()) {
            return true;
        }
        return ModData.element(p) == x.element || hasRelic(p, x.element);
    }

    public static boolean hasRelic(Player p, Element e) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (stack.getItem() instanceof RelicItem r && r.element == e) {
                return true;
            }
        }
        return false;
    }

    /** His element, if the match is going on (null in pause: no gifts and no prices). */
    public static Element active(Player p) {
        Element e = ModData.element(p);
        if (e == null) {
            return null;
        }
        MinecraftServer server = p.level().getServer();
        if (server == null || p.level().isClientSide()) {
            return clientPlaying ? e : null;
        }
        MatchData d = MatchData.get(server);
        return d.playing() && !d.paused ? e : null;
    }

    public static boolean is(Player p, Element e) {
        return active(p) == e;
    }

    /** Does his price count now? */
    public static boolean pays(Player p, Element e) {
        if (active(p) != e || p.isCreative() || p.isSpectator()) {
            return false;
        }
        MinecraftServer server = p.level().getServer();
        return server == null || p.level().isClientSide() ? (clientPrices & 1 << e.ordinal()) != 0 : Settings.get().price(e);
    }
}
