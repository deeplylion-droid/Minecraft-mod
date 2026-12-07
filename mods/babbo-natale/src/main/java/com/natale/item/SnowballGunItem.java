package com.natale.item;

import com.natale.entity.HardSnowball;
import com.natale.sound.ModSounds;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The snowball gun: hold right click and it fires a hard snowball every {@link #RATE} ticks (no ammunition).
 * After {@link #MAX_HEAT} shots in a row it overheats and must cool down for {@link #OVERHEAT_TICKS}.
 */
public class SnowballGunItem extends Item {
    public static final int RATE = 3;
    public static final int MAX_HEAT = 40;
    public static final int OVERHEAT_TICKS = 70;

    public SnowballGunItem(Properties properties) {
        super(properties);
    }

    public static int heat(ItemStack stack) {
        Integer h = stack.get(ModComponents.HEAT);
        return h == null ? 0 : h;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        int used = this.getUseDuration(stack, user) - remaining;
        if (!(level instanceof ServerLevel server) || used % RATE != 0) {
            return;
        }
        int heat = heat(stack);
        if (heat >= MAX_HEAT) {
            stack.set(ModComponents.HEAT, 0);
            user.releaseUsingItem();
            if (user instanceof Player p) {
                p.getCooldowns().addCooldown(stack, OVERHEAT_TICKS);
                p.sendOverlayMessage(Component.translatable("natale.snowball_gun.overheat").withStyle(ChatFormatting.AQUA));
            }
            server.playSound(null, user.getX(), user.getY(), user.getZ(), ModSounds.SNOW_OVERHEAT, SoundSource.PLAYERS, 1.0F, 1.0F);
            return;
        }
        HardSnowball ball = new HardSnowball(server, user);
        float spread = 1.2F + heat * 0.06F;
        ball.shootFromRotation(user, user.getXRot(), user.getYRot(), 0.0F, 2.1F, spread);
        server.addFreshEntity(ball);
        stack.set(ModComponents.HEAT, heat + 1);
        server.playSound(null, user.getX(), user.getY(), user.getZ(), ModSounds.SNOW_SHOT, SoundSource.PLAYERS, 0.7F, 0.9F + server.getRandom().nextFloat() * 0.25F);
        stack.hurtAndBreak(1, user, user.getUsedItemHand());
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        // cools down by itself when it is not firing
        if (level.getGameTime() % 4 == 0 && heat(stack) > 0 && !(owner instanceof LivingEntity l && l.isUsingItem() && l.getUseItem() == stack)) {
            stack.set(ModComponents.HEAT, heat(stack) - 1);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("natale.snowball_gun.tip").withStyle(ChatFormatting.GRAY));
    }
}
