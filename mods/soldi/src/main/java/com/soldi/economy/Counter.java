package com.soldi.economy;

import com.soldi.config.PriceList;
import com.soldi.game.MatchData;
import com.soldi.game.Wallet;
import com.soldi.net.Fx;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The counter buys: only whole euros, so it takes just the pieces that make them and leaves the rest. */
public final class Counter {
    private Counter() {
    }

    /** What one piece is worth now (0 = it does not buy it). A worn tool is worth less. */
    public static double price(MatchData d, ItemStack stack) {
        double p = PriceList.get().salePrice(stack) * d.saleFactor;
        if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
            p *= 1.0 - stack.getDamageValue() / (double) stack.getMaxDamage();
        }
        return p;
    }

    /** Sells one stack (or one piece). */
    public static boolean sell(ServerPlayer p, ItemStack stack, boolean one) {
        Wallet w = open(p);
        if (w == null || stack.isEmpty()) {
            return false;
        }
        MatchData d = MatchData.get(p.level().getServer());
        double price = price(d, stack);
        if (price <= 0.0) {
            p.sendOverlayMessage(Component.translatable("soldi.msg.not_bought", stack.getHoverName()));
            Fx.to(p, Fx.ERROR, 0, 0, "");
            return false;
        }
        int euros = euros(price, one ? 1 : stack.getCount());
        if (euros < 1) {
            tooFew(p, stack, price);
            return false;
        }
        Component name = stack.getItemName();
        int used = pieces(price, euros, stack.getCount());
        stack.shrink(used);
        p.getInventory().setChanged();
        Till.give(p, Reason.SALE, euros, Component.translatable("soldi.receipt.sale", used, name));
        return true;
    }

    /** Sells everything of one kind the player has on him (from the counter's screen). */
    public static boolean sellAll(ServerPlayer p, Item item, boolean one) {
        Wallet w = open(p);
        if (w == null) {
            return false;
        }
        MatchData d = MatchData.get(p.level().getServer());
        Inventory inv = p.getInventory();
        int count = 0;
        ItemStack sample = ItemStack.EMPTY;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                if (s.isDamageableItem()) {
                    // tools one by one: each has its own wear
                    return sell(p, s, false);
                }
                count += s.getCount();
                sample = sample.isEmpty() ? s : sample;
            }
        }
        if (sample.isEmpty()) {
            return false;
        }
        double price = price(d, sample);
        if (price <= 0.0) {
            return false;
        }
        int euros = one ? Math.max(1, euros(price, 1)) : euros(price, count);
        int used = pieces(price, euros, Integer.MAX_VALUE);
        if (euros < 1 || used > count) {
            tooFew(p, sample, price);
            return false;
        }
        Component name = sample.getItemName();
        int left = used;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
        inv.setChanged();
        Till.give(p, Reason.SALE, euros, Component.translatable("soldi.receipt.sale", used, name));
        return true;
    }

    /** The wallet if the counter works for this player now. */
    private static Wallet open(ServerPlayer p) {
        Wallet w = Till.wallet(p);
        if (w == null || MatchData.get(p.level().getServer()).paused) {
            p.sendOverlayMessage(Component.translatable(w == null ? "soldi.msg.counter_closed" : "soldi.msg.paused"));
            return null;
        }
        return w;
    }

    private static void tooFew(ServerPlayer p, ItemStack stack, double price) {
        p.sendOverlayMessage(Component.translatable("soldi.msg.too_few", pieces(price, 1, Integer.MAX_VALUE), stack.getItemName()));
        Fx.to(p, Fx.ERROR, 0, 0, "");
    }

    public static int euros(double price, int count) {
        return (int) Math.min(1_000_000_000L, (long) Math.floor(price * count + 1.0e-6));
    }

    /** How many pieces make {@code euros}. */
    public static int pieces(double price, int euros, int most) {
        return (int) Math.min(most, Math.max(1L, (long) Math.ceil(euros / price - 1.0e-6)));
    }
}
