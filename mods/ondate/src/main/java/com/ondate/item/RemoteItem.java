package com.ondate.item;

import com.ondate.server.Remote;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** The director's remote: right click opens its screen (on the server it checks who may use it). */
public class RemoteItem extends Item {
    public RemoteItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp && !com.ondate.abyss.Repairs.stillHeld(sp)) {
            Remote.open(sp);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        // three short lines: one long line ran off small screens
        out.accept(Component.translatable("item.ondate.telecomando.tip", Component.keybind("key.ondate.remote")).withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("item.ondate.telecomando.tip2").withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("item.ondate.telecomando.tip3").withStyle(ChatFormatting.GRAY));
    }
}
