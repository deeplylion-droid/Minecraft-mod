package com.troll.item;

import com.troll.ModSounds;
import com.troll.config.TrollConfig;
import com.troll.data.ModData;
import com.troll.server.Kings;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * The antivirus stick: hold right click for a second (installation), then the king's powers cannot
 * touch you for 30 seconds, you see him when he is invisible and you see his fake copies; and every
 * hit you give him cleans him a little (the finale). It does not work on the king himself.
 */
public class AntivirusItem extends Item {
    public static final int INSTALL_TICKS = 24;
    /** With more protection left than this another stick is refused. */
    private static final int RENEW_TICKS = 200;

    public AntivirusItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (ModData.isKing(player)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("troll.antivirus.king", TrollConfig.get().name()).withStyle(ChatFormatting.RED));
            }
            return InteractionResult.FAIL;
        }
        if (ModData.status(player).immuneUntil() - level.getGameTime() > RENEW_TICKS) {
            // holding the button too long must not eat another stick
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("troll.antivirus.already").withStyle(ChatFormatting.GREEN));
            }
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer sp) {
            sp.setAttached(ModData.STATUS, ModData.status(sp).withInstall(level.getGameTime() + INSTALL_TICKS));
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.INSTALL, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.troll.antivirus.tip.1").withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("item.troll.antivirus.tip.2").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return INSTALL_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TOOT_HORN;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer sp) {
            Kings.protect(sp, TrollConfig.get().antivirusSeconds() * 20);
            sp.getCooldowns().addCooldown(stack, 40);
            sp.sendOverlayMessage(Component.translatable("troll.antivirus.on", TrollConfig.get().antivirusSeconds()).withStyle(ChatFormatting.GREEN));
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return stack;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        if (entity instanceof ServerPlayer sp) {
            sp.setAttached(ModData.STATUS, ModData.status(sp).withInstall(0L));
        }
        return true;
    }
}
