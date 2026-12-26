package com.soldi.client;

import com.soldi.game.MatchData.Phase;
import com.soldi.net.Net;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** The match and the prices as this client knows them (the times run on by themselves between two packets). */
public final class ClientMatch {
    private ClientMatch() {
    }

    private static final Net.Prices NO_PRICES = new Net.Prices(0, 0, 0, 0, 0, 0, Map.of(), Map.of(), Map.of());

    private static Net.@Nullable MatchState state;
    private static Net.Prices prices = NO_PRICES;
    private static long at;

    public static void receive(Net.MatchState s) {
        Minecraft mc = Minecraft.getInstance();
        state = s;
        at = mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void receive(Net.Prices p) {
        prices = p;
    }

    public static void clear() {
        state = null;
        prices = NO_PRICES;
    }

    public static Net.@Nullable MatchState state() {
        return state;
    }

    public static Net.Prices prices() {
        return prices;
    }

    public static Phase phase() {
        return state == null ? Phase.IDLE : Phase.byId(state.phase());
    }

    public static boolean running() {
        return phase() == Phase.RUNNING;
    }

    public static boolean paused() {
        return state != null && state.paused();
    }

    /** Ticks since the last packet (0 while the match is paused or over). */
    private static float passed(float partial) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null || !running() || paused() ? 0.0F : mc.level.getGameTime() - at + partial;
    }

    public static float taxLeft(float partial) {
        return state == null || state.taxLeft() < 0 ? -1.0F : Math.max(0.0F, state.taxLeft() - passed(partial));
    }

    public static float eventLeft(float partial) {
        return state == null ? 0.0F : Math.max(0.0F, state.eventLeft() - passed(partial));
    }

    public static float elapsed(float partial) {
        return state == null ? 0.0F : state.elapsed() + passed(partial);
    }

    // ------------------------------------------------------------------ the players

    public static Net.@Nullable Entry entry(UUID id) {
        if (state != null) {
            for (Net.Entry e : state.players()) {
                if (e.id().equals(id)) {
                    return e;
                }
            }
        }
        return null;
    }

    public static Net.@Nullable Entry mine() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? null : entry(mc.player.getUUID());
    }

    /** Am I in the match now (not out)? */
    public static boolean playing() {
        Net.Entry e = mine();
        return running() && e != null && !e.out();
    }

    /** From the winner (or the richest) to the first who went out. */
    public static List<Net.Entry> ranking() {
        List<Net.Entry> all = new ArrayList<>();
        if (state != null) {
            for (Net.Entry e : state.players()) {
                if (!e.watcher()) {
                    all.add(e);
                }
            }
        }
        all.sort(Comparator.comparing((Net.Entry e) -> !e.winner()).thenComparing(Net.Entry::out).thenComparing(e -> -e.total()).thenComparing(e -> -e.outNumber()));
        return all;
    }

    // ------------------------------------------------------------------ the prices now

    /** What something costs now, with the running event (like the server's Till.cost). */
    public static int cost(int price) {
        float factor = state == null ? 1.0F : state.cost();
        if (price <= 0 || factor <= 0.0F) {
            return 0;
        }
        return Math.max(1, Math.round(price * factor));
    }

    public static int food(ItemStack stack) {
        Item item = stack.getItem();
        return cost(prices.foods().getOrDefault(item, prices.eat()));
    }

    public static int craft(ItemStack stack) {
        return cost(prices.crafts().getOrDefault(stack.getItem(), prices.craft()));
    }

    /** What the counter pays now for one piece (0 = it does not buy it). */
    public static double sale(ItemStack stack) {
        double p = prices.sales().getOrDefault(stack.getItem(), 0.0F) * (state == null ? 1.0 : state.sale());
        if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
            p *= 1.0 - stack.getDamageValue() / (double) stack.getMaxDamage();
        }
        return p;
    }

    /** The next tax for somebody with this balance. */
    public static int tax(int balance) {
        return state == null ? 0 : state.tax() + (int) Math.ceil(balance * state.percent() / 100.0F);
    }

    // ------------------------------------------------------------------ words

    /** "€ 1.250" */
    public static String euros(long amount) {
        String s = String.valueOf(Math.abs(amount));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0 && (s.length() - i) % 3 == 0) {
                b.append('.');
            }
            b.append(s.charAt(i));
        }
        return "€ " + b;
    }

    /** "+€ 5" or "−€ 5" */
    public static String signed(long amount) {
        return (amount < 0 ? "−" : "+") + euros(amount);
    }

    public static String clock(float ticks) {
        int s = Math.max(0, Mth.ceil(ticks / 20.0F));
        return s / 60 + ":" + String.format("%02d", s % 60);
    }
}
