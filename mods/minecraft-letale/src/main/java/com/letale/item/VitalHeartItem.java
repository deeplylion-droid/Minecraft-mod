package com.letale.item;

import com.letale.Sided;
import com.letale.data.ModData;
import com.letale.run.Hearts;
import com.letale.server.ModRules;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A vital heart: eaten, one more heart for the rest of the attempt (up to the rule's maximum). */
public class VitalHeartItem extends Item {
    public VitalHeartItem(Properties properties) {
        super(properties);
    }

    private static int most(Level level) {
        return level.getServer() != null ? ModRules.get(level.getServer(), ModRules.CRAFTED_HEARTS) : Sided.clientCraftedMax;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (ModData.vitals(player).crafted() >= most(level)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("letale.hearts.full").withStyle(ChatFormatting.RED));
            }
            return InteractionResult.FAIL;
        }
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof ServerPlayer p && !Hearts.eat(p)) {
            return stack;
        }
        return super.finishUsingItem(stack, level, entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.letale.vital_heart.tip").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
