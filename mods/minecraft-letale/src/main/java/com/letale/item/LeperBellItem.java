package com.letale.item;

import com.letale.ModSounds;
import com.letale.leprosy.Leprosy;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * The leper's bell (only with /give or from the creative menu): right click on a player, or throw it
 * (Q) to him and let him pick it up, and he has leprosy. It then goes on his belt (and is gone from
 * the inventory). In the air it just rings.
 */
public class LeperBellItem extends Item {
    public LeperBellItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer by && target instanceof ServerPlayer t) {
            if (Leprosy.give(t, by)) {
                stack.shrink(1);
            } else {
                by.sendOverlayMessage(Component.translatable("letale.leper.already", t.getName()).withStyle(ChatFormatting.GRAY));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }
        player.getCooldowns().addCooldown(stack, 20);
        if (player instanceof ServerPlayer p) {
            p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.LEPER_BELL, SoundSource.PLAYERS, 1.0F, 1.0F);
            p.sendOverlayMessage(Component.translatable("letale.leper.bell_hint").withStyle(ChatFormatting.DARK_GREEN));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.letale.leper_bell.tip").withStyle(ChatFormatting.DARK_GREEN));
        out.accept(Component.translatable("item.letale.leper_bell.tip2").withStyle(ChatFormatting.GRAY));
    }
}
