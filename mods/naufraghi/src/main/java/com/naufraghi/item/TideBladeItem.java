package com.naufraghi.item;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.TideWave;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The tide blade, the relic of the sunken temple: a heavy sword of sea-green bronze (12 damage). Hold the
 * right button to call the sea (the blade drips and hums), let go to throw a wave ahead that knocks down
 * and sweeps away whoever stands in it (8 damage, pirates overboard). Under water it swims like a dolphin.
 */
public class TideBladeItem extends Item {
    /** Ticks of holding before a wave goes. */
    public static final int CHARGE = 14;
    /** Ticks before the next wave. */
    public static final int COOLDOWN = 160;

    public TideBladeItem(Item.Properties properties) {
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
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        if (!level.isClientSide()) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.TIDE_CHARGE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        int held = this.getUseDuration(stack, user) - remaining;
        if (level.isClientSide() && held % 2 == 0) {
            // the blade draws the water: drops climbing up round it, more when it is ready
            Vec3 look = user.getLookAngle();
            Vec3 at = user.getEyePosition().add(look.scale(0.8)).add(0, -0.4, 0);
            int n = held >= CHARGE ? 4 : 1;
            for (int i = 0; i < n; i++) {
                level.addParticle(held >= CHARGE ? ParticleTypes.SPLASH : ParticleTypes.FALLING_WATER,
                        at.x + user.getRandom().nextGaussian() * 0.25, at.y + user.getRandom().nextDouble() * 0.5,
                        at.z + user.getRandom().nextGaussian() * 0.25, 0.0, 0.05, 0.0);
            }
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        int held = this.getUseDuration(stack, entity) - remaining;
        if (held < CHARGE) {
            return false;
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        if (level instanceof ServerLevel sl) {
            TideWave.cast(sl, player);
            if (player instanceof ServerPlayer sp) {
                com.naufraghi.net.Net.shake(sp, 8, 0.5F);
            }
        }
        return true;
    }
}
