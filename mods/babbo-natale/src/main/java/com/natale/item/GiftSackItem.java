package com.natale.item;

import com.natale.entity.Gift;
import com.natale.role.ModData;
import com.natale.sound.ModSounds;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Santa's sack: right click throws a wrapped gift (only Santa can). It holds up to {@link #MAX} gifts and
 * a new one appears every {@link #RECHARGE} ticks while Santa carries it.
 */
public class GiftSackItem extends Item {
    public static final int START = 3;
    public static final int MAX = 5;
    public static final int RECHARGE = 1200;

    public GiftSackItem(Properties properties) {
        super(properties);
    }

    public static int charges(ItemStack stack) {
        Integer c = stack.get(ModComponents.CHARGES);
        return c == null ? 0 : c;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!ModData.isSanta(player) && !player.isCreative()) {
            if (level.isClientSide()) {
                return InteractionResult.FAIL;
            }
            player.sendOverlayMessage(Component.translatable("natale.sack.not_santa").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        int charges = charges(stack);
        if (charges <= 0 && !player.isCreative()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("natale.sack.empty", RECHARGE / 20).withStyle(ChatFormatting.GOLD));
            }
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            Gift gift = Gift.thrown(server, player);
            Vec3 look = player.getLookAngle();
            gift.setDeltaMovement(look.scale(0.85).add(0.0, 0.22, 0.0).add(player.getDeltaMovement().multiply(1.0, 0.0, 1.0)));
            server.addFreshEntity(gift);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.GIFT_THROW, SoundSource.PLAYERS, 1.0F, 0.9F + player.getRandom().nextFloat() * 0.2F);
            if (!player.isCreative()) {
                stack.set(ModComponents.CHARGES, charges - 1);
            }
            player.getCooldowns().addCooldown(stack, 8);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (owner instanceof ServerPlayer player && ModData.isSanta(player) && level.getGameTime() % RECHARGE == 0) {
            int c = charges(stack);
            if (c < MAX) {
                stack.set(ModComponents.CHARGES, c + 1);
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                        net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.SACK_DING), SoundSource.PLAYERS,
                        player.getX(), player.getY(), player.getZ(), 0.8F, 1.0F, level.getRandom().nextLong()));
                player.sendOverlayMessage(Component.translatable("natale.sack.ready", c + 1, MAX).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * charges(stack) / MAX);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xFFD54F;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("natale.sack.tip", charges(stack), MAX).withStyle(ChatFormatting.GOLD));
        out.accept(Component.translatable("natale.sack.tip2", RECHARGE / 20).withStyle(ChatFormatting.GRAY));
    }
}
