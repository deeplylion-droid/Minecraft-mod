package com.naufraghi.item;

import com.naufraghi.entity.HookEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * The grappling hook: hold right click to wind up and let go to throw it (the longer, the farther);
 * with the hook out, right click again to reel it in with everything it caught.
 */
public class HookItem extends Item {
    public HookItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        HookEntity out = HookEntity.of(player);
        if (out != null) {
            if (!level.isClientSide()) {
                out.reel();
            }
            return InteractionResult.SUCCESS;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TRIDENT;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        int held = this.getUseDuration(stack, entity) - remainingTime;
        float power = Math.min(1.0F, held / 20.0F);
        if (power < 0.15F) {
            return false;
        }
        if (level instanceof ServerLevel server && HookEntity.of(player) == null) {
            HookEntity.throwFrom(server, player, power);
            stack.hurtAndBreak(1, player, player.getUsedItemHand().asEquipmentSlot());
        }
        return true;
    }
}
