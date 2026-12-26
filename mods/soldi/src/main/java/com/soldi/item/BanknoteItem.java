package com.soldi.item;

import com.soldi.economy.Reason;
import com.soldi.economy.Till;
import com.soldi.game.MatchData;
import com.soldi.game.Wallet;
import com.soldi.net.Fx;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A banknote: money that can be passed from hand to hand, thrown, hidden in a chest, stolen from who dies.
 * Right click puts one back in the wallet (sneaking, all of them); right click on a player gives him one. Each
 * one belongs to its match ({@link ModItems#SERIAL}): with the next one it is only paper.
 */
public class BanknoteItem extends Item {
    public static final int[] VALUES = {1, 5, 10, 20, 50, 100, 500};

    public final int value;

    public BanknoteItem(int value, Properties properties) {
        super(properties);
        this.value = value;
    }

    /** One banknote of a match. */
    public static ItemStack note(int value, int serial) {
        ItemStack s = new ItemStack(ModItems.note(value));
        s.set(ModItems.SERIAL, serial);
        return s;
    }

    /** Is it money in this match? (Without a number it comes from the creative menu: it is.) */
    public static boolean valid(ItemStack s, int serial) {
        if (!(s.getItem() instanceof BanknoteItem)) {
            return false;
        }
        Integer n = s.get(ModItems.SERIAL);
        return n == null || n == serial;
    }

    /** The euros in banknotes a player has on him. */
    public static int count(ServerPlayer p, int serial) {
        long total = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (valid(s, serial)) {
                total += (long) ((BanknoteItem) s.getItem()).value * s.getCount();
            }
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (valid(carried, serial)) {
            total += (long) ((BanknoteItem) carried.getItem()).value * carried.getCount();
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    /** Takes banknotes out of the pockets, the small ones first, until they make {@code need} euros. Returns how much they were. */
    public static int empty(ServerPlayer p, int serial, int need) {
        if (!p.isAlive()) {
            return 0;
        }
        Inventory inv = p.getInventory();
        List<ItemStack> notes = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (valid(inv.getItem(i), serial)) {
                notes.add(inv.getItem(i));
            }
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (valid(carried, serial)) {
            notes.add(carried);
        }
        notes.sort(Comparator.comparingInt(s -> ((BanknoteItem) s.getItem()).value));
        int found = 0;
        for (ItemStack s : notes) {
            int v = ((BanknoteItem) s.getItem()).value;
            while (found < need && !s.isEmpty()) {
                s.shrink(1);
                found += v;
            }
        }
        inv.setChanged();
        return found;
    }

    /** From the wallet to the pocket: {@code count} notes of {@code value}, leaving at least one euro. */
    public static void withdraw(ServerPlayer p, int value, int count) {
        Wallet w = Till.wallet(p);
        MatchData d = MatchData.get(p.level().getServer());
        if (w == null || d.paused || p.isSpectator() || !p.isAlive()) {
            return;
        }
        boolean known = false;
        for (int v : VALUES) {
            known |= v == value;
        }
        int n = Math.min(Math.max(1, count), (w.balance - 1) / Math.max(1, value));
        if (!known || n < 1) {
            p.sendOverlayMessage(Component.translatable("soldi.msg.keep_one"));
            Fx.to(p, Fx.ERROR, 0, 0, "");
            return;
        }
        int total = n * value;
        w.balance -= total;
        ItemStack stack = note(value, d.serial).copyWithCount(n);
        if (!p.getInventory().add(stack)) {
            p.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        Till.move(p, w, Reason.CASH_OUT, -total, Component.translatable("soldi.receipt.out"));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            deposit(p, player.getItemInHand(hand), player.isSecondaryUseActive());
        }
        return InteractionResult.SUCCESS;
    }

    private void deposit(ServerPlayer p, ItemStack stack, boolean all) {
        Wallet w = Till.wallet(p);
        MatchData d = MatchData.get(p.level().getServer());
        if (w == null) {
            p.sendOverlayMessage(Component.translatable("soldi.msg.no_match"));
            return;
        }
        if (!valid(stack, d.serial)) {
            p.sendOverlayMessage(Component.translatable("soldi.msg.old_note").withStyle(ChatFormatting.RED));
            Fx.to(p, Fx.ERROR, 0, 0, "");
            return;
        }
        int n = all ? stack.getCount() : 1;
        stack.shrink(n);
        w.balance += n * this.value;
        Till.move(p, w, Reason.CASH_IN, n * this.value, Component.translatable("soldi.receipt.in"));
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player other)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer from && other instanceof ServerPlayer to && !to.isSpectator()) {
            int n = player.isSecondaryUseActive() ? stack.getCount() : 1;
            ItemStack given = stack.split(n);
            int euros = n * this.value;
            if (!to.getInventory().add(given)) {
                to.drop(given, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            to.sendOverlayMessage(Component.translatable("soldi.msg.received", from.getDisplayName(), euros).withStyle(ChatFormatting.GREEN));
            from.sendOverlayMessage(Component.translatable("soldi.msg.gave", to.getDisplayName(), euros));
            Fx.near(from, Fx.HANDED, from.getId(), to.getId(), "");
            com.soldi.Soldi.LOG.info("{} gives {} euros in banknotes to {}", from.getGameProfile().name(), euros, to.getGameProfile().name());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.soldi.banconota.tip").withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("item.soldi.banconota.tip2").withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("item.soldi.banconota.tip3").withStyle(ChatFormatting.GRAY));
    }
}
