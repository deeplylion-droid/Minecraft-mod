package com.natale.item;

import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** The candy cane: a sword (7 damage) whose crook hooks a creature up to {@link #REACH} blocks away and pulls it close. */
public class CandyCaneItem extends Item {
    public static final double REACH = 8.0;
    public static final int COOLDOWN = 50;

    public CandyCaneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        Vec3 from = player.getEyePosition();
        Vec3 to = from.add(player.getLookAngle().scale(REACH));
        AABB box = player.getBoundingBox().expandTowards(player.getLookAngle().scale(REACH)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, from, to, box,
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && !(e instanceof EnderDragon) && !(e instanceof WitherBoss), REACH * REACH);
        if (hit == null || server.clip(new net.minecraft.world.level.ClipContext(from, hit.getLocation(), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, player)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
            return InteractionResult.PASS;
        }
        Entity target = hit.getEntity();
        Vec3 toMe = player.position().subtract(target.position());
        double dist = toMe.length();
        Vec3 pull = toMe.normalize().scale(Math.min(dist, 9.0) * 0.17).add(0.0, 0.32 + dist * 0.015, 0.0);
        Fx.push(target, pull);
        server.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.CANE_HOOK, SoundSource.PLAYERS, 1.0F, 0.9F + player.getRandom().nextFloat() * 0.2F);
        Fx.send(server, Fx.HOOK, target, player, target.position(), 0.0F, 64.0);
        player.getCooldowns().addCooldown(player.getItemInHand(hand), COOLDOWN);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("natale.candy_cane.tip").withStyle(ChatFormatting.GRAY));
    }
}
