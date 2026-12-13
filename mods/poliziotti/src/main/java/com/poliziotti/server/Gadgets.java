package com.poliziotti.server;

import com.poliziotti.ModParticles;
import com.poliziotti.ModSounds;
import com.poliziotti.Poliziotti;
import com.poliziotti.item.ModItems;
import com.poliziotti.util.Fx;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Small helpers shared by the gadgets, and the megaphone's chat. */
public final class Gadgets {
    private Gadgets() {
    }

    public static void init() {
        // what a cop with the megaphone in hand writes in chat is shouted over their head
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            if (sender.getMainHandItem().is(ModItems.MEGAPHONE) || sender.getOffhandItem().is(ModItems.MEGAPHONE)) {
                String text = message.signedContent();
                if (text.length() > 60) {
                    text = text.substring(0, 60) + "...";
                }
                Fx.say(sender, "#", 1, 50 + text.length() * 2, Fx.STYLE_SHOUT, text);
                sender.level().playSound(null, sender.getX(), sender.getY(), sender.getZ(), ModSounds.MEGAPHONE, SoundSource.PLAYERS, 0.5F, 1.3F);
            }
        });
    }

    /** How much grit a hit with this takes off a crook. */
    public static float power(ItemStack hand, float damage) {
        if (hand.isEmpty()) {
            return 1.0F;
        }
        if (hand.is(ModItems.ROLLED_NEWSPAPER)) {
            return 1.5F;
        }
        if (hand.is(ModItems.SHOCK_BATON)) {
            return 4.0F;
        }
        if (hand.is(ModItems.BASEBALL_BAT)) {
            return 2.5F;
        }
        return Math.max(1.0F, Math.min(4.0F, damage * 0.5F));
    }

    /** Any item of this mod (the crooks let them through instead of trading). */
    public static boolean isPoliceThing(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(Poliziotti.MOD_ID);
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            player.spawnAtLocation(player.level(), stack);
        }
    }

    /** A smoke bomb going off: blinds and slows for a few seconds. */
    public static void smokeCloud(ServerLevel level, Vec3 at, @Nullable LivingEntity owner) {
        AreaEffectCloud cloud = new AreaEffectCloud(level, at.x, at.y, at.z);
        cloud.setRadius(3.5F);
        cloud.setRadiusPerTick(-0.006F);
        cloud.setDuration(200);
        cloud.setWaitTime(0);
        cloud.setCustomParticle(ModParticles.SMOKE_CLOUD);
        // no swirls of effect particles: in first person they would be big squares in front of the eyes
        cloud.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70, 0, false, false, true));
        cloud.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 0, false, false, true));
        if (owner != null) {
            cloud.setOwner(owner);
        }
        level.addFreshEntity(cloud);
        Fx.send(level, Fx.SMOKE, null, null, at, 3.5F, 96.0);
        level.playSound(null, at.x, at.y, at.z, ModSounds.SMOKE_BOMB, SoundSource.HOSTILE, 1.5F, 1.0F);
    }

    /** What a player looks at, up to {@code range} blocks (not through walls). */
    public static @Nullable EntityHitResult aim(Player player, double range, Predicate<Entity> what) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(range));
        HitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
        }
        AABB box = player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
        return ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, box, e -> e != player && !e.isSpectator() && what.test(e), 0.3F);
    }

    /** Where a player's right hand is, roughly (for effects that start there). */
    public static Vec3 hand(Player p) {
        float yaw = p.yBodyRot * ((float) Math.PI / 180.0F);
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        return p.position().add(right.scale(0.35)).add(p.getViewVector(1.0F).scale(0.5)).add(0, p.getBbHeight() * 0.62, 0);
    }
}
