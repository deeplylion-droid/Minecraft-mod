package com.letale.item;

import com.letale.illness.Illnesses;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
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
 * The thermometer: on a friend (or in the air, on yourself) it reads the temperature and what he has,
 * also what is still brewing (the chickenpox before the spots come out).
 */
public class ThermometerItem extends Item {
    /** Ticks between two readings. */
    public static final int COOLDOWN = 40;

    public ThermometerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer by && target instanceof ServerPlayer t) {
            measure(by, t, stack);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            measure(p, p, player.getItemInHand(hand));
        }
        return InteractionResult.SUCCESS;
    }

    private static void measure(ServerPlayer by, ServerPlayer target, ItemStack stack) {
        if (by.getCooldowns().isOnCooldown(stack)) {
            return;
        }
        by.getCooldowns().addCooldown(stack, COOLDOWN);
        by.level().playSound(null, by.getX(), by.getEyeY(), by.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.5F, 2.0F);
        by.sendSystemMessage(Illnesses.reading(target));
        if (target != by) {
            target.sendOverlayMessage(Component.translatable("letale.thermometer.measured_by", by.getName()).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.letale.thermometer.tip").withStyle(ChatFormatting.GRAY));
    }
}
