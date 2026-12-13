package com.letale.hazard;

import com.letale.ModDamage;
import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.server.ModRules;
import com.letale.util.Fx;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Thunderstorms come often, and the lightning looks for you: who is under the open sky is "charged"
 * (sparks, crackling, the screen hums) and a few seconds later the bolt falls on them. Get under a roof!
 * Metal armour calls it sooner.
 */
public final class Storms {
    private Storms() {
    }

    /** Every minute without rain, the chance that a storm starts (more in the first minutes). */
    public static final float START_CHANCE = 0.06F;
    public static final float EARLY_START_CHANCE = 0.1F;
    public static final int MIN_TICKS = 3600;
    public static final int MAX_TICKS = 6000;
    /** A strike every this many ticks (plus up to half again) during a storm. */
    public static final int STRIKE_EVERY = 320;
    public static final int WARN_TICKS = 60;
    public static final int WARN_METAL = 8;
    public static final float DAMAGE = 14.0F;

    private static final Map<UUID, Long> PENDING = new HashMap<>();
    private static long nextStrike;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Storms::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> PENDING.clear());
    }

    public static void reset() {
        PENDING.clear();
        nextStrike = 0;
    }

    private static int metal(ServerPlayer p) {
        int n = 0;
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.is(Items.IRON_HELMET) || s.is(Items.IRON_CHESTPLATE) || s.is(Items.IRON_LEGGINGS) || s.is(Items.IRON_BOOTS)
                    || s.is(Items.CHAINMAIL_HELMET) || s.is(Items.CHAINMAIL_CHESTPLATE) || s.is(Items.CHAINMAIL_LEGGINGS) || s.is(Items.CHAINMAIL_BOOTS)
                    || s.is(Items.GOLDEN_HELMET) || s.is(Items.GOLDEN_CHESTPLATE) || s.is(Items.GOLDEN_LEGGINGS) || s.is(Items.GOLDEN_BOOTS)
                    || s.is(Items.NETHERITE_HELMET) || s.is(Items.NETHERITE_CHESTPLATE) || s.is(Items.NETHERITE_LEGGINGS) || s.is(Items.NETHERITE_BOOTS)) {
                n++;
            }
        }
        if (p.getMainHandItem().is(ItemTags.SWORDS) || p.getMainHandItem().is(Items.IRON_PICKAXE)) {
            n++;
        }
        return n;
    }

    public static boolean outdoors(ServerPlayer p) {
        return p.level().canSeeSky(BlockPos.containing(p.getX(), p.getEyeY(), p.getZ()));
    }

    /** The bolt is coming for {@code p} (also from the command). */
    public static void charge(ServerPlayer p) {
        ServerLevel level = p.level();
        int warn = Math.max(30, WARN_TICKS - WARN_METAL * metal(p));
        p.addEffect(ModEffects.quiet(ModEffects.ELECTRIFIED, warn + 10, 0));
        PENDING.put(p.getUUID(), level.getGameTime() + warn);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.STATIC_CRACKLE, SoundSource.WEATHER, 1.0F, 1.0F);
        Hazards.warn(p, "letale.storm.charged");
    }

    private static void tick(MinecraftServer server) {
        ServerLevel over = server.overworld();
        long now = over.getGameTime();
        if (!PENDING.isEmpty()) {
            Iterator<Map.Entry<UUID, Long>> it = PENDING.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Long> e = it.next();
                if (now < e.getValue()) {
                    continue;
                }
                it.remove();
                ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                if (p != null && p.isAlive()) {
                    strike(p);
                }
            }
        }
        if (server.getTickCount() % 20 != 0 || !ModRules.on(server, ModRules.STORMS) || !ModRules.on(server, ModRules.HAZARDS)) {
            return;
        }
        if (server.getTickCount() % 1200 == 0 && !over.isRaining()) {
            float chance = Hazards.early(over) ? EARLY_START_CHANCE : START_CHANCE;
            if (over.getRandom().nextFloat() < chance) {
                start(server, MIN_TICKS + over.getRandom().nextInt(MAX_TICKS - MIN_TICKS));
            }
        }
        if (!over.isThundering() || now < nextStrike) {
            return;
        }
        nextStrike = now + STRIKE_EVERY + over.getRandom().nextInt(STRIKE_EVERY / 2);
        List<ServerPlayer> targets = over.players().stream()
                .filter(p -> Hazards.exposed(p) && outdoors(p) && !PENDING.containsKey(p.getUUID()) && !p.isInWater()).toList();
        if (!targets.isEmpty()) {
            charge(targets.get(over.getRandom().nextInt(targets.size())));
        }
    }

    public static void start(MinecraftServer server, int ticks) {
        server.setWeatherParameters(0, ticks, true, true);
        nextStrike = server.overworld().getGameTime() + 200;
    }

    private static void strike(ServerPlayer p) {
        ServerLevel level = p.level();
        p.removeEffect(ModEffects.ELECTRIFIED);
        boolean hit = level.dimension() == Level.OVERWORLD && outdoors(p) && Hazards.exposed(p);
        Vec3 at = hit ? p.position() : p.position().add(level.getRandom().nextGaussian() * 3, 0, level.getRandom().nextGaussian() * 3);
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.snapTo(at);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        if (hit) {
            ModDamage.hurt(p, ModDamage.LIGHTNING, DAMAGE);
            p.igniteForSeconds(4.0F);
            Fx.to(p, Fx.FLASH, 1.0F);
            Fx.to(p, Fx.SHAKE, 1.6F);
        } else {
            Hazards.warn(p, "letale.storm.missed");
            Fx.to(p, Fx.FLASH, 0.5F);
        }
    }
}
