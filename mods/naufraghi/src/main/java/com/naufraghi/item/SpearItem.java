package com.naufraghi.item;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.ThrownSpear;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * The stone spear: left click stabs far (like the vanilla spears), hold right click to wind up and let
 * go to throw it (half a second at least; a full second throws it harder).
 */
public class SpearItem extends Item {
    public static final int THROW_TIME = 10;
    public static final int FULL_TIME = 20;

    public SpearItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TRIDENT;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.nextDamageWillBreak()) {
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        int held = this.getUseDuration(stack, entity) - remaining;
        if (held < THROW_TIME || stack.nextDamageWillBreak()) {
            return false;
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        if (level instanceof ServerLevel sl) {
            stack.hurtWithoutBreaking(1, player);
            float power = Math.min(1.0F, held / (float) FULL_TIME);
            ItemStack thrown = stack.consumeAndReturn(1, player);
            ThrownSpear spear = Projectile.spawnProjectileFromRotation(ThrownSpear::new, sl, thrown, player, 0.0F, 1.7F + 0.9F * power, 1.0F);
            if (player.hasInfiniteMaterials()) {
                spear.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            }
            sl.playSound(null, spear, ModSounds.SPEAR_THROW, SoundSource.PLAYERS, 1.0F, 0.9F + 0.2F * power);
            if (com.naufraghi.entity.Shark.DEBUG) {
                com.naufraghi.Naufraghi.LOGGER.info("[spear] thrown from {} rot {} {} vel {}", spear.position(), player.getXRot(), player.getYRot(),
                        spear.getDeltaMovement());
            }
        }
        return true;
    }
}
