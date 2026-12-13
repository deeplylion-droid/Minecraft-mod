package com.poliziotti.item;

import com.poliziotti.ModSounds;
import com.poliziotti.crime.Radio;
import com.poliziotti.role.Tier;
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
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * The radio: just having it in the inventory brings the crime alerts (the golden one at once and exact, the
 * tin cans late and vague). Right click: "backup needed", to the other cops with a radio.
 */
public class RadioItem extends Item {
    private final Tier tier;

    public RadioItem(Properties properties, Tier tier) {
        super(properties);
        this.tier = tier;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        if (player instanceof ServerPlayer cop) {
            Radio.backup(cop);
            level.playSound(null, cop.getX(), cop.getY(), cop.getZ(), this.tier.rich() ? ModSounds.RADIO_BEEP : ModSounds.RADIO_STATIC,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            cop.sendOverlayMessage(Component.translatable("poliziotti.msg.backup_sent").withStyle(ChatFormatting.AQUA));
            cop.getCooldowns().addCooldown(player.getItemInHand(hand), 100);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 20;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TOOT_HORN;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(this.tier.rich() ? "item.poliziotti.golden_radio.tip" : "item.poliziotti.tin_can_phone.tip")
                .withStyle(ChatFormatting.GRAY));
    }
}
