package com.dolci.money;

import com.dolci.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Stage money: banknotes of 1, 10 and 100. */
public final class Money {
    private Money() {
    }

    /** The value of a stack (0 if it is not money). */
    public static long valueOf(ItemStack stack) {
        return stack.getItem() instanceof BanknoteItem note ? (long) note.value() * stack.getCount() : 0;
    }

    /** The banknotes for a sum: as few as possible, hundreds first. */
    public static List<ItemStack> split(long value) {
        List<ItemStack> out = new ArrayList<>();
        add(out, ModItems.BANKNOTE_100.get(), value / 100);
        add(out, ModItems.BANKNOTE_10.get(), value % 100 / 10);
        add(out, ModItems.BANKNOTE_1.get(), value % 10);
        return out;
    }

    private static void add(List<ItemStack> out, Item item, long count) {
        while (count > 0) {
            int n = (int) Math.min(count, item.getMaxStackSize());
            out.add(new ItemStack(item, n));
            count -= n;
        }
    }

    /** "1.250 €" */
    public static String format(long value) {
        String digits = Long.toString(Math.abs(value));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) {
                sb.append('.');
            }
            sb.append(digits.charAt(i));
        }
        return (value < 0 ? "-" : "") + sb + " €";
    }
}
