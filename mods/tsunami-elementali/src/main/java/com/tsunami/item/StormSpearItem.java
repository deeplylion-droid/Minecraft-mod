package com.tsunami.item;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.entity.StormSpearEntity;
import com.tsunami.power.Storm;
import net.minecraft.core.particles.ParticleTypes;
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
 * Lancia della tempesta (from the armoury of floor 4): a spear of crystal steel with lightning in its veins. Its
 * blows shock; hold the right button and let go to throw it: a lightning falls where it hits, arcs jump to the
 * creatures near, and it flies back to your hand.
 */
public class StormSpearItem extends Item implements ElementalWeapon {
    /** Hold at least this long to throw. */
    public static final int THROW_TIME = 10;

    public StormSpearItem(Properties properties) {
        super(properties);
    }

    @Override
    public Element element() {
        return Element.TEMPESTA;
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
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        int held = this.getUseDuration(stack, entity) - remaining;
        if (held < THROW_TIME) {
            return false;
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        if (level instanceof ServerLevel sl) {
            ItemStack thrown = stack.consumeAndReturn(1, player);
            StormSpearEntity spear = Projectile.spawnProjectileFromRotation(StormSpearEntity::new, sl, thrown, player, 0.0F, 2.8F, 0.5F);
            if (player.hasInfiniteMaterials()) {
                spear.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            }
            sl.playSound(null, spear, ModSounds.SPEAR_THROW, SoundSource.PLAYERS, 1.2F, 1.0F);
        }
        return true;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        Storm.shock(target, 0.8F);
        if (attacker.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 12, 0.3, 0.4, 0.3,
                    0.3);
        }
    }
}
