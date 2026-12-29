package com.elementi.rule;

import com.elementi.Elementi;
import com.elementi.ModSounds;
import com.elementi.config.Settings;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.game.MatchData;
import com.elementi.item.ModItems;
import com.elementi.net.Fx;
import java.util.List;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** With three players an element is missing: its relic waits in a chest, and more surely with every chest opened. */
public final class Relics {
    private Relics() {
    }

    /** In the first chest one time in four, in the second one in two, in the fourth for sure. */
    private static final float CHANCE = 0.25F;
    /** In the order they are needed. */
    private static final List<Element> ORDER = List.of(Element.ACQUA, Element.TERRA, Element.FUOCO, Element.ARIA);

    public static void init() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> table.unwrapKey().ifPresent(key -> {
            if (key.identifier().getPath().startsWith("chests/")) {
                ItemStack relic = roll(context.getLevel().getServer(), context.getRandom());
                if (relic != null) {
                    drops.add(relic);
                }
            }
        }));
    }

    /** The element whose relic is still to be found, or null. */
    public static @Nullable Element wanted(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (d.phase != MatchData.Phase.RUNNING) {
            return null;
        }
        for (Element e : ORDER) {
            if (d.missing(e) && !d.relics.contains(e) && Settings.get().exclusive(Exclusive.of(e))) {
                return e;
            }
        }
        return null;
    }

    private static @Nullable ItemStack roll(MinecraftServer server, RandomSource random) {
        Element e = wanted(server);
        if (e == null) {
            return null;
        }
        MatchData d = MatchData.get(server);
        d.chests++;
        d.changed();
        if (random.nextFloat() >= CHANCE * d.chests) {
            return null;
        }
        d.chests = 0;
        d.relics.add(e);
        Elementi.LOG.info("The relic of {} is in a chest", e.id);
        return new ItemStack(ModItems.RELICS.get(e));
    }

    /** Somebody has it in his pockets for the first time. */
    public static void everySecond(MinecraftServer server, MatchData d) {
        if (d.phase != MatchData.Phase.RUNNING || d.relics.isEmpty()) {
            return;
        }
        for (Element e : ORDER) {
            if (d.found.contains(e) || !d.relics.contains(e)) {
                continue;
            }
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!p.isSpectator() && Rules.hasRelic(p, e)) {
                    d.found.add(e);
                    d.changed();
                    Fx.all(server, Fx.RELIC, e.ordinal(), 0, p.getGameProfile().name());
                    Bodies.sound(p, ModSounds.RELIC, 2.0F, 1.0F);
                    break;
                }
            }
        }
    }

    /** /elementi reliquia. */
    public static void give(ServerPlayer p, Element e) {
        MatchData d = MatchData.get(p.level().getServer());
        d.relics.add(e);
        d.found.remove(e);
        d.changed();
        p.getInventory().placeItemBackInInventory(new ItemStack(ModItems.RELICS.get(e)), Prediction.SERVER_ONLY);
    }
}
