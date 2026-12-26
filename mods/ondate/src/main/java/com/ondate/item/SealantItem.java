package com.ondate.item;

import com.ondate.abyss.Repairs;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * The hull sealant gun: held on a cracked block it repairs it, also one far above the head (see {@link Repairs}); aimed at a hole
 * it fills it with foam.
 */
public class SealantItem extends Item {
    public SealantItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            ItemStack gun = player.getItemInHand(hand);
            return Repairs.plug(p, gun, hand) || Repairs.spray(p, gun, hand) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        // the water in a hole is not something one can point at: the click lands on the wall next to it
        if (context.getPlayer() instanceof ServerPlayer p && Repairs.plug(p, context.getItemInHand(), context.getHand())) {
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.ondate.sigillante.tip").withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("item.ondate.sigillante.tip2").withStyle(ChatFormatting.GRAY));
    }
}
