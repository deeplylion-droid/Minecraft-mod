package com.dolci.money;

import com.dolci.shop.CashRegisterBlock;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;

/** A stage banknote. It is only an item: it goes in the cash register, or from hand to hand. */
public class BanknoteItem extends Item {
    private final int value;

    public BanknoteItem(int value, Item.Properties properties) {
        super(properties);
        this.value = value;
    }

    public int value() {
        return value;
    }

    /**
     * Sneaking with banknotes in hand still clicks the cash register (it puts in all the banknotes you carry):
     * without this, vanilla would skip the block when sneaking with something in hand.
     */
    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        return level.getBlockState(pos).getBlock() instanceof CashRegisterBlock;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (stack.getCount() > 1) {
            tooltip.add(Component.translatable("item.dolci.banknote.total", Money.format(Money.valueOf(stack))).withStyle(ChatFormatting.GOLD));
        }
        tooltip.add(Component.translatable("item.dolci.banknote.desc").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
