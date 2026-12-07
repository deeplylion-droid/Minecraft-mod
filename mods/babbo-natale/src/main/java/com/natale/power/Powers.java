package com.natale.power;

import com.natale.ModDamage;
import com.natale.net.Net;
import com.natale.role.Marks;
import com.natale.role.ModData;
import com.natale.role.Role;
import com.natale.server.Chooser;
import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The powers of the roles.
 * <ul>
 * <li>Santa, empty hand, hits an elf: a spanking. A red handprint on the bottom for a minute, Speed II and
 * Haste II for 30 seconds ("back to work!"), a hop forward, and the naughty list forgets the elf.</li>
 * <li>An elf, empty hand, right click on Santa: a poke in the belly (it wobbles, "ho ho!") and a little
 * regeneration.</li>
 * <li>Z, Santa: HO HO HO! Elves around get Strength, Speed and Regeneration; monsters close by are blown
 * away, weak and slow. Every 30 seconds.</li>
 * <li>Z, elf: a glittery fart that throws the elf four blocks up (no fall damage) and sickens whoever is
 * behind. Every 8 seconds.</li>
 * </ul>
 * Spank and poke are decided the same way on both sides (the data they need is synced), so the client
 * never swings a real punch at an elf.
 */
public final class Powers {
    private Powers() {
    }

    public static final int HO_COOLDOWN = 600;
    public static final int FART_COOLDOWN = 160;
    public static final int SPANK_COOLDOWN = 12;
    public static final int POKE_COOLDOWN = 20;
    public static final double HO_ELF_RANGE = 32.0;
    public static final double HO_MOB_RANGE = 10.0;
    public static final double FART_RANGE = 3.5;
    public static final float FART_DAMAGE = 2.0F;

    private static final Map<UUID, Long> LAST_SPANK = new HashMap<>();
    private static final Map<UUID, Long> LAST_POKE = new HashMap<>();
    /** Elves who farted themselves into the air: no fall damage until this game time. */
    private static final Map<UUID, Long> SOFT_LANDING = new HashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Power.TYPE, (payload, context) -> use(context.player()));
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!canSpank(player, entity)) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer santa && entity instanceof ServerPlayer elf) {
                spank(santa, elf);
            }
            return InteractionResult.SUCCESS;
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || !canPoke(player, entity)) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer elf && entity instanceof ServerPlayer santa) {
                poke(elf, santa);
            }
            return InteractionResult.SUCCESS;
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (source.is(DamageTypeTags.IS_FALL) && entity instanceof ServerPlayer p) {
                Long until = SOFT_LANDING.get(p.getUUID());
                if (until != null && p.level().getGameTime() <= until) {
                    SOFT_LANDING.remove(p.getUUID());
                    return false;
                }
            }
            return true;
        });
    }

    // ------------------------------------------------------------------ spank

    public static boolean canSpank(Player santa, Entity target) {
        return ModData.isSanta(santa) && santa.getMainHandItem().isEmpty() && target instanceof Player elf && ModData.isElf(elf)
                && !santa.isSpectator() && !elf.isSpectator();
    }

    private static void spank(ServerPlayer santa, ServerPlayer elf) {
        ServerLevel level = santa.level();
        long now = level.getGameTime();
        Long last = LAST_SPANK.get(santa.getUUID());
        if (last != null && now - last < SPANK_COOLDOWN || Chooser.isChoosing(elf)) {
            return;
        }
        LAST_SPANK.put(santa.getUUID(), now);
        elf.setAttached(ModData.MARKS, ModData.marks(elf).withSpanked(now));
        elf.addEffect(new MobEffectInstance(MobEffects.SPEED, 600, 1));
        elf.addEffect(new MobEffectInstance(MobEffects.HASTE, 600, 1));
        Vec3 dir = santa.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
        Fx.push(elf, elf.getDeltaMovement().add(dir.x * 0.55, 0.42, dir.z * 0.55));
        level.playSound(null, elf.getX(), elf.getY() + 0.5, elf.getZ(), ModSounds.SPANK, SoundSource.PLAYERS, 1.8F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        level.playSound(null, elf.getX(), elf.getY() + 0.8, elf.getZ(), ModSounds.ELF_YELP, SoundSource.PLAYERS, 1.2F, 0.95F + level.getRandom().nextFloat() * 0.25F);
        Fx.send(level, Fx.SPANK, elf, santa, elf.position().add(0.0, elf.getBbHeight() * 0.45, 0.0), 0.0F, 64.0);
        Fx.to(elf, Fx.SHAKE, 0.35F);
        elf.sendOverlayMessage(Component.translatable("natale.spank.elf", santa.getDisplayName()).withStyle(ChatFormatting.RED));
        santa.sendOverlayMessage(Component.translatable("natale.spank.santa", elf.getDisplayName()).withStyle(ChatFormatting.GOLD));
        if (Naughtiness.forgive(elf)) {
            level.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("natale.spank.forgiven", elf.getDisplayName()).withStyle(ChatFormatting.GREEN), false);
        }
    }

    // ------------------------------------------------------------------ belly

    public static boolean canPoke(Player elf, Entity target) {
        return ModData.isElf(elf) && elf.getMainHandItem().isEmpty() && target instanceof Player santa && ModData.isSanta(santa)
                && !elf.isSpectator() && !santa.isSpectator();
    }

    private static void poke(ServerPlayer elf, ServerPlayer santa) {
        ServerLevel level = elf.level();
        long now = level.getGameTime();
        Long last = LAST_POKE.get(elf.getUUID());
        if (last != null && now - last < POKE_COOLDOWN) {
            return;
        }
        LAST_POKE.put(elf.getUUID(), now);
        santa.setAttached(ModData.MARKS, ModData.marks(santa).withPoked(now));
        level.playSound(null, santa.getX(), santa.getY() + 1.0, santa.getZ(), ModSounds.BELLY_POKE, SoundSource.PLAYERS, 1.2F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        Fx.send(level, Fx.BELLY, santa, elf, santa.position().add(0.0, santa.getBbHeight() * 0.5, 0.0), 0.0F, 48.0);
        elf.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0));
        santa.sendOverlayMessage(Component.translatable("natale.poke.santa", elf.getDisplayName()).withStyle(ChatFormatting.GOLD));
    }

    // ------------------------------------------------------------------ Z

    private static void use(ServerPlayer player) {
        Role role = ModData.role(player);
        if (role == null || player.isSpectator() || Chooser.isChoosing(player)) {
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        Marks marks = ModData.marks(player);
        if (now < marks.powerReadyAt()) {
            long s = (marks.powerReadyAt() - now + 19) / 20;
            player.sendOverlayMessage(Component.translatable("natale.power.wait", s).withStyle(ChatFormatting.GRAY));
            return;
        }
        if (role.isSanta()) {
            hoHoHo(player, level);
            player.setAttached(ModData.MARKS, marks.withHo(now).withPowerReadyAt(now + HO_COOLDOWN));
        } else {
            fart(player, level, role);
            player.setAttached(ModData.MARKS, marks.withFart(now).withPowerReadyAt(now + FART_COOLDOWN));
        }
    }

    private static void hoHoHo(ServerPlayer santa, ServerLevel level) {
        level.playSound(null, santa.getX(), santa.getY() + 1.5, santa.getZ(), ModSounds.HO_HO_HO, SoundSource.PLAYERS, 4.0F, 1.0F);
        Fx.send(level, Fx.HO_HO_HO, santa, 0.0F);
        int elves = 0;
        for (ServerPlayer p : level.players()) {
            double d = p.distanceTo(santa);
            if (p != santa && d < 18.0) {
                Fx.to(p, Fx.SHAKE, (float) (0.5 * (1.0 - d / 18.0)));
            }
            if (p != santa && ModData.isElf(p) && d < HO_ELF_RANGE) {
                p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 400, 0));
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 400, 0));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
                p.sendOverlayMessage(Component.translatable("natale.ho.elf", santa.getDisplayName()).withStyle(ChatFormatting.GOLD));
                elves++;
            }
        }
        santa.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 0));
        int scared = 0;
        AABB box = santa.getBoundingBox().inflate(HO_MOB_RANGE);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e instanceof Enemy && e.isAlive() && !(e instanceof EnderDragon))) {
            Vec3 away = e.position().subtract(santa.position()).multiply(1.0, 0.0, 1.0);
            double d = away.length();
            if (d > HO_MOB_RANGE) {
                continue;
            }
            Vec3 dir = d < 0.01 ? new Vec3(1, 0, 0) : away.scale(1.0 / d);
            double strength = 1.6 * (1.0 - d / (HO_MOB_RANGE + 2.0));
            Fx.push(e, e.getDeltaMovement().add(dir.x * strength, 0.45 + strength * 0.2, dir.z * strength));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 120, 1));
            scared++;
        }
        santa.sendOverlayMessage(Component.translatable("natale.ho.santa", elves, scared).withStyle(ChatFormatting.GOLD));
    }

    private static void fart(ServerPlayer elf, ServerLevel level, Role role) {
        Vec3 look = elf.getLookAngle().multiply(1.0, 0.0, 1.0);
        Fx.push(elf, new Vec3(look.x * 0.45, 1.05, look.z * 0.45));
        SOFT_LANDING.put(elf.getUUID(), level.getGameTime() + 160);
        level.playSound(null, elf.getX(), elf.getY(), elf.getZ(), ModSounds.ELF_FART, SoundSource.PLAYERS, 1.5F, 0.85F + level.getRandom().nextFloat() * 0.3F);
        level.playSound(null, elf.getX(), elf.getY(), elf.getZ(), ModSounds.FART_JUMP, SoundSource.PLAYERS, 1.0F, 1.0F);
        Fx.send(level, Fx.FART, elf, null, elf.position(), role.color, 64.0);
        var source = level.damageSources().source(ModDamage.FART, elf, elf);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, elf.getBoundingBox().inflate(FART_RANGE), e -> e != elf && e.isAlive())) {
            if (e instanceof Player p && (ModData.isElf(p) || p.isSpectator() || p.isCreative())) {
                continue;
            }
            e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0));
            if (!(e instanceof Player)) {
                e.hurtServer(level, source, FART_DAMAGE);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
            } else if (e instanceof ServerPlayer p) {
                p.sendOverlayMessage(Component.translatable("natale.fart.victim", elf.getDisplayName()).withStyle(ChatFormatting.DARK_GREEN));
            }
        }
    }
}
