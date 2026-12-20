package com.disabilities.item;

import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.server.MoreAilments;
import com.disabilities.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Diabetes: a shot brings the blood sugar down at once (too much and it goes low). Twenty shots. */
public class InsulinPenItem extends Item {
    public static final int COOLDOWN = 100;

    public InsulinPenItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!ModData.has(player, Condition.DIABETES)) {
            if (player instanceof ServerPlayer server) {
                server.sendOverlayMessage(Component.translatable("disabilities.msg.insulin_not_needed").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer server) {
            MoreAilments.insulin(server);
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.INSULIN, SoundSource.PLAYERS, 1.0F, 1.0F);
            stack.hurtAndBreak(1, player, hand);
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        return InteractionResult.SUCCESS;
    }
}
