package com.letale.item;

import com.letale.ModDamage;
import com.letale.ModSounds;
import com.letale.util.Fx;
import com.letale.util.Shots;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The sniper skeletons' rifle, now yours: hold right click to look through the scope, let go to shoot
 * (it uses arrows as bullets). A shot in the head counts almost double.
 */
public class SniperRifleItem extends Item {
    /** Ticks in the scope before a shot is steady enough to fire. */
    public static final int STEADY = 10;
    public static final double RANGE = 96.0;
    public static final float DAMAGE = 14.0F;
    public static final float HEADSHOT = 1.75F;
    public static final int COOLDOWN = 25;

    public SniperRifleItem(Properties properties) {
        super(properties);
    }

    private static ItemStack ammo(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ItemTags.ARROWS)) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.hasInfiniteMaterials() && ammo(player).isEmpty()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("letale.rifle.no_ammo").withStyle(ChatFormatting.RED));
            }
            return InteractionResult.FAIL;
        }
        player.playSound(ModSounds.SCOPE_IN, 0.7F, 1.0F);
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (!(entity instanceof Player player) || this.getUseDuration(stack, entity) - remaining < STEADY) {
            return false;
        }
        if (!(level instanceof ServerLevel server)) {
            return true;
        }
        ItemStack bullet = ammo(player);
        if (!player.hasInfiniteMaterials()) {
            if (bullet.isEmpty()) {
                return false;
            }
            bullet.shrink(1);
        }
        Vec3 eye = player.getEyePosition();
        Vec3 dir = player.getViewVector(1.0F);
        Shots.Hit hit = Shots.fire(level, player, eye, dir, RANGE, e -> true);
        Entity target = hit.entity();
        if (target != null) {
            float amount = DAMAGE * (hit.headshot() ? HEADSHOT : 1.0F);
            if (target instanceof EnderDragonPart part) {
                part.parentMob.hurt(server, part, ModDamage.source(server, ModDamage.RIFLE, player, player), amount);
            } else if (target instanceof LivingEntity living) {
                ModDamage.hurt(living, ModDamage.RIFLE, amount, player, player);
                if (hit.headshot()) {
                    player.sendOverlayMessage(Component.translatable("letale.rifle.headshot").withStyle(ChatFormatting.GOLD));
                }
            } else {
                target.hurtServer(server, ModDamage.source(server, ModDamage.RIFLE, player, player), amount);
            }
        }
        server.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.SNIPER_SHOT, SoundSource.PLAYERS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        Vec3 muzzle = eye.add(dir.scale(0.8)).add(0, -0.12, 0);
        Fx.send(server, Fx.SHOT, player, target, muzzle, hit.end(), 0.0F, 160.0);
        stack.hurtAndBreak(1, player, player.getUsedItemHand());
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.letale.sniper_rifle.tip").withStyle(ChatFormatting.GRAY));
    }
}
