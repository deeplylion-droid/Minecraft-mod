package com.ondate.item;

import com.ondate.ModSounds;
import com.ondate.Ondate;
import com.ondate.net.Net;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The sonar cannon: sound goes through glass and water, so from inside the house it hits what is outside. Hold the right
 * button to charge it, let go to fire. It hurts every creature on its line (never the players, nor their pets) and drives
 * off what was about to ram the glass.
 */
public class SonarCannonItem extends Item {
    public static final ResourceKey<DamageType> SONAR = ResourceKey.create(Registries.DAMAGE_TYPE, Ondate.id("sonar"));
    public static final double RANGE = 28.0;
    public static final int CHARGE = 14;
    private static final int COOLDOWN = 45;
    private static final float DAMAGE = 9.0F;
    /** Half the width of the pulse. */
    private static final double WIDE = 0.9;

    public SonarCannonItem(Properties properties) {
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
        if (this.getUseDuration(stack, user) - remaining < CHARGE || !(user instanceof Player player)) {
            return false;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer p) {
            fire(server, p);
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        return true;
    }

    private static void fire(ServerLevel level, ServerPlayer p) {
        Vec3 from = p.getEyePosition();
        Vec3 dir = p.getLookAngle();
        Vec3 to = from.add(dir.scale(RANGE));
        level.playSound(null, from.x, from.y, from.z, ModSounds.SONAR_SHOT, SoundSource.PLAYERS, 1.6F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(SONAR), p);
        int hits = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(WIDE + 3.0), x -> x != p && x.isAlive() && !(x instanceof Player)
                && !(x instanceof OwnableEntity o && o.getOwnerReference() != null))) {
            if (e.getBoundingBox().inflate(WIDE).clip(from, to).isEmpty() && !e.getBoundingBox().inflate(WIDE).contains(from)) {
                continue;
            }
            if (e.hurtServer(level, source, DAMAGE)) {
                hits++;
                e.push(dir.x * 0.5, dir.y * 0.3, dir.z * 0.5);
                e.syncVelocity = true;
            }
        }
        Vec3 muzzle = from.add(dir.scale(0.9)).add(0.0, -0.25, 0.0);
        Net.Sonar shot = new Net.Sonar(p.getId(), (float) muzzle.x, (float) muzzle.y, (float) muzzle.z, (float) dir.x, (float) dir.y, (float) dir.z, (float) RANGE);
        for (ServerPlayer o : level.players()) {
            if (o.distanceToSqr(p) < 96.0 * 96.0) {
                Net.send(o, shot);
            }
        }
        if (Ondate.DEBUG) {
            Ondate.LOG.info("[sonar] {} hits {}", p.getPlainTextName(), hits);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.ondate.cannone_sonar.tip").withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("item.ondate.cannone_sonar.tip2").withStyle(ChatFormatting.GRAY));
    }
}
