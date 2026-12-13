package com.naufraghi.item;

import com.naufraghi.escape.Diving;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * A diving tank made of a ship's air cylinder, tar and coconut shells: worn on the chest it breathes
 * for you under water for three minutes; out of the water it fills again by itself.
 */
public class ScubaTankItem extends Item {
    public ScubaTankItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return Diving.air(stack) < Diving.CAPACITY;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * Diving.air(stack) / Diving.CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x41B4F0;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        int seconds = Diving.air(stack) / 20;
        builder.accept(Component.translatable("item.naufraghi.scuba_tank.air", seconds / 60, String.format("%02d", seconds % 60))
                .withStyle(ChatFormatting.AQUA));
    }
}
