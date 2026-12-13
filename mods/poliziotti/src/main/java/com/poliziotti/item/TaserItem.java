package com.poliziotti.item;

import com.poliziotti.ModDamage;
import com.poliziotti.ModSounds;
import com.poliziotti.entity.Crook;
import com.poliziotti.server.Gadgets;
import com.poliziotti.util.Fx;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The 1,000,000 € gun: hold right click to aim (a red dot), let go to shoot two darts on wires (16 blocks).
 * A crook drops at once, stunned; a player is shaken and slowed; any other creature takes 4 damage.
 */
public class TaserItem extends Item {
    public static final double RANGE = 16.0;
    public static final int COOLDOWN = 40;
    public static final int AIM_TICKS = 4;

    public TaserItem(Properties properties) {
        super(properties);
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
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (this.getUseDuration(stack, user) - remaining < AIM_TICKS || !(user instanceof Player player)) {
            return false;
        }
        if (level instanceof ServerLevel server) {
            this.fire(server, player);
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        return true;
    }

    private void fire(ServerLevel level, Player player) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.TASER_FIRE, SoundSource.PLAYERS, 1.2F, 1.0F);
        EntityHitResult hit = Gadgets.aim(player, RANGE, e -> e instanceof LivingEntity && e.isAlive());
        Vec3 end;
        LivingEntity target = null;
        if (hit != null) {
            target = (LivingEntity) hit.getEntity();
            end = hit.getLocation();
        } else {
            Vec3 eye = player.getEyePosition();
            HitResult block = level.clip(new ClipContext(eye, eye.add(player.getViewVector(1.0F).scale(RANGE)), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player));
            end = block.getLocation();
        }
        Fx.send(level, Fx.TASER, player, target, end, 1.0F, 96.0);
        if (target == null) {
            return;
        }
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.TASER_BUZZ, SoundSource.PLAYERS, 1.2F, 1.0F);
        if (target instanceof Crook crook) {
            crook.stun(level, Crook.STUN_TICKS, false);
        } else if (target instanceof ServerPlayer p) {
            p.hurtServer(level, level.damageSources().source(ModDamage.TASER, player), 1.0F);
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 3));
            p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0));
            Fx.to(p, Fx.SHAKE, 1.0F);
        } else {
            target.hurtServer(level, level.damageSources().source(ModDamage.TASER, player), 4.0F);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.poliziotti.taser.tip").withStyle(ChatFormatting.GRAY));
    }
}
