package com.letale.mob;

import com.letale.ModSounds;
import com.letale.data.ModData;
import com.letale.entity.LightningFlask;
import com.letale.item.ModItems;
import com.letale.mixin.LargeFireballAccessor;
import com.letale.run.Run;
import com.letale.server.ModRules;
import com.letale.util.Fx;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What makes every mob deadly (each one has its own catch), and the spawning of the rabid animals. */
public final class Mobs {
    private Mobs() {
    }

    /** Skeletons that get a sniper rifle instead of the bow. */
    public static final float SNIPER_SHARE = 0.7F;
    /** The rifle falls one time in 25. */
    public static final float RIFLE_DROP = 0.04F;
    /** A spider's egg sac: this many babies when it dies. */
    public static final int SPIDERLINGS_MIN = 4;
    public static final int SPIDERLINGS_MAX = 7;
    /** Witches: this share of their potions is lightning in a bottle. */
    public static final float WITCH_LIGHTNING = 0.35F;
    /** An enderman's blow throws you this high (with the fall it is usually fatal). */
    public static final double TOSS = 1.55;
    /** The dragon's health. */
    public static final float DRAGON_HEALTH = 300.0F;
    /** Heart fragments: the chance that a hostile mob killed by a player leaves one. */
    public static final float FRAGMENT_CHANCE = 0.03F;

    public static boolean isSniper(Mob mob) {
        return mob.getMainHandItem().is(ModItems.SNIPER_RIFLE);
    }

    public static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register(Mobs::afterDamage);
        ServerLivingEntityEvents.AFTER_DEATH.register(Mobs::afterDeath);
        ServerEntityEvents.ENTITY_LOAD.register(Mobs::loaded);
        Rabid.init();
    }

    private static void afterDamage(LivingEntity victim, DamageSource source, float base, float taken, boolean blocked) {
        if (blocked || taken <= 0.0F || !(victim.level() instanceof ServerLevel level)) {
            return;
        }
        Entity attacker = source.getEntity();
        if (!(victim instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) {
            return;
        }
        if (attacker instanceof Zombie && source.getDirectEntity() == attacker) {
            Infection.bitten(level, player);
        } else if (attacker instanceof Enderman && source.getDirectEntity() == attacker) {
            Vec3 away = player.position().subtract(attacker.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize().scale(0.45);
            player.setDeltaMovement(away.x, TOSS, away.z);
            player.needsSync = true;
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ENDERMAN_TOSS, SoundSource.HOSTILE, 1.2F, 1.0F);
            Fx.send(level, Fx.TOSS, player, 0.0F);
        }
        if (attacker instanceof Drowned && player.isInWater()) {
            // it drags you down and takes your breath
            player.setDeltaMovement(player.getDeltaMovement().add(0, -0.6, 0));
            player.needsSync = true;
            player.setAirSupply(Math.max(0, player.getAirSupply() - 90));
        }
    }

    private static void afterDeath(LivingEntity dead, DamageSource source) {
        if (!(dead.level() instanceof ServerLevel level)) {
            return;
        }
        if (dead instanceof Spider spider && !(dead instanceof CaveSpider) && !ModData.spiderling(spider)) {
            burstSac(level, spider);
        }
        if (dead instanceof net.minecraft.world.entity.monster.Enemy && source.getEntity() instanceof ServerPlayer
                && level.getRandom().nextFloat() < FRAGMENT_CHANCE * (dead instanceof Mob m && m.isBaby() ? 0.5F : 1.0F)) {
            dead.spawnAtLocation(level, new ItemStack(ModItems.HEART_FRAGMENT));
        }
    }

    /** The egg sac on the dead spider's back bursts: little spiders everywhere. */
    public static void burstSac(ServerLevel level, Spider mother) {
        int n = SPIDERLINGS_MIN + level.getRandom().nextInt(SPIDERLINGS_MAX - SPIDERLINGS_MIN + 1);
        for (int i = 0; i < n; i++) {
            Spider baby = EntityTypes.SPIDER.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (baby == null) {
                continue;
            }
            baby.setAttached(ModData.SPIDERLING, true);
            set(baby, Attributes.SCALE, 0.35);
            set(baby, Attributes.MAX_HEALTH, 4.0);
            set(baby, Attributes.MOVEMENT_SPEED, 0.36);
            set(baby, Attributes.ATTACK_DAMAGE, 1.0);
            baby.setHealth(4.0F);
            float a = level.getRandom().nextFloat() * (float) (Math.PI * 2);
            baby.snapTo(mother.getX(), mother.getY() + 0.4, mother.getZ(), level.getRandom().nextFloat() * 360.0F, 0.0F);
            baby.setDeltaMovement(Math.cos(a) * 0.32, 0.35 + level.getRandom().nextFloat() * 0.2, Math.sin(a) * 0.32);
            if (mother.getTarget() != null) {
                baby.setTarget(mother.getTarget());
            }
            level.addFreshEntity(baby);
        }
        level.playSound(null, mother.getX(), mother.getY(), mother.getZ(), ModSounds.EGG_BURST, SoundSource.HOSTILE, 1.2F, 1.0F);
        Fx.send(level, Fx.EGG_BURST, mother, mother.position().add(0, 0.6, 0), n, 64.0);
    }

    private static void set(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        AttributeInstance a = e.getAttribute(attribute);
        if (a != null) {
            a.setBaseValue(value);
        }
    }

    private static void loaded(Entity entity, ServerLevel level) {
        if (entity instanceof AbstractThrownPotion potion && potion.getOwner() instanceof Witch witch && potion.tickCount == 0
                && level.getRandom().nextFloat() < WITCH_LIGHTNING) {
            // lightning in a bottle instead of the potion, thrown the same way
            LightningFlask flask = new LightningFlask(level, witch, new ItemStack(ModItems.LIGHTNING_FLASK));
            flask.snapTo(potion.getX(), potion.getY(), potion.getZ(), potion.getYRot(), potion.getXRot());
            flask.setDeltaMovement(potion.getDeltaMovement());
            potion.discard();
            level.addFreshEntity(flask);
            return;
        }
        if (entity instanceof LargeFireball ball && ball.getOwner() instanceof Ghast && ball.tickCount == 0) {
            LargeFireballAccessor acc = (LargeFireballAccessor) ball;
            if (acc.letale$power() < 3) {
                acc.letale$setPower(3);
            }
            return;
        }
        if (entity instanceof EnderDragon dragon) {
            AttributeInstance max = dragon.getAttribute(Attributes.MAX_HEALTH);
            if (max != null && max.getBaseValue() < DRAGON_HEALTH) {
                boolean full = dragon.getHealth() >= max.getBaseValue();
                max.setBaseValue(DRAGON_HEALTH);
                if (full) {
                    dragon.setHealth(DRAGON_HEALTH);
                }
            }
            return;
        }
        if (entity instanceof AbstractSkeleton skeleton && isSniper(skeleton)) {
            skeleton.reassessWeaponGoal();
            return;
        }
        if (entity instanceof Spider spider && !ModData.spiderling(spider)) {
            WebShotGoal.addTo(spider);
            return;
        }
        if (entity instanceof Animal animal) {
            Rabid.loaded(level, animal);
        }
    }

    /** Minutes since the start of the attempt (the first minutes are the worst). */
    public static boolean early(ServerLevel level) {
        Run run = Run.get(level.getServer());
        if (run.runStart < 0) {
            return true;
        }
        return run.elapsed(level.getGameTime()) < ModRules.get(level.getServer(), ModRules.EARLY_MINUTES) * 1200L;
    }

    static void warn(ServerPlayer p, String key) {
        p.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
    }
}
