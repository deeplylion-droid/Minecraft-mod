package com.naufraghi.item;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.MusketBall;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A pirate's flintlock pistol: right click fires a musket ball (one from the inventory) that hits hard
 * (9) and far; then two and a half seconds to load it again.
 */
public class FlintlockItem extends Item {
    public static final float DAMAGE = 9.0F;
    public static final int RELOAD = 50;
    public static final float SPEED = 4.2F;

    public FlintlockItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack gun = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(gun)) {
            return InteractionResult.FAIL;
        }
        ItemStack ammo = findAmmo(player);
        if (ammo.isEmpty() && !player.hasInfiniteMaterials()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("naufraghi.flintlock.empty"));
                level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.FLINTLOCK_CLICK, SoundSource.PLAYERS, 0.8F, 1.0F);
            }
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel sl) {
            MusketBall ball = new MusketBall(sl, player, DAMAGE);
            ball.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, SPEED, 0.6F);
            sl.addFreshEntity(ball);
            Vec3 muzzle = player.getEyePosition().add(player.getLookAngle().scale(0.9)).add(0, -0.2, 0);
            sl.sendParticles(ParticleTypes.POOF, muzzle.x, muzzle.y, muzzle.z, 8, 0.1, 0.1, 0.1, 0.02);
            sl.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 3, 0.03, 0.03, 0.03, 0.01);
            sl.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.MUSKET_SHOT, SoundSource.PLAYERS, 1.6F,
                    0.95F + player.getRandom().nextFloat() * 0.1F);
            if (!player.hasInfiniteMaterials()) {
                ammo.shrink(1);
            }
            if (player instanceof ServerPlayer sp) {
                com.naufraghi.net.Net.shake(sp, 5, 0.35F);
            }
        }
        player.getCooldowns().addCooldown(gun, RELOAD);
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResult.SUCCESS;
    }

    private static ItemStack findAmmo(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ModItems.MUSKET_BALL)) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }
}
