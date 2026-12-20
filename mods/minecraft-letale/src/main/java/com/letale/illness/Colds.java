package com.letale.illness;

import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.hazard.Hazards;
import com.letale.util.Fx;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The cold. It comes from the sneezes of who has it (in front of them, or right next to them), from
 * standing close to them, from villagers with a cold, and a little from being wet and cold (rain,
 * water, snow; never next to a fire). It sneezes: "ah... ah...", then the eyes close, the head snaps,
 * and what you hold can fly out of your hand. The nose is blocked: in chat m and n come out as b and d.
 * A good sleep cures it; soups and honey make it shorter. After one, a while without.
 */
public final class Colds {
    private Colds() {
    }

    public static final int MIN_TICKS = 6000;
    public static final int MAX_TICKS = 9000;
    /** After a cold, no other one for this long. */
    public static final int IMMUNE_TICKS = 6000;
    /** On average a sneeze every this many seconds. */
    public static final int SNEEZE_EVERY = 35;
    /** "Ah... ah...": the ticks before the sneeze. */
    public static final int AH_TICKS = 22;
    /** A sneeze reaches this far in front (within 60 degrees of where you look), and this far all round. */
    public static final double SNEEZE_RANGE = 3.5;
    public static final double CLOSE_RANGE = 1.5;
    public static final float SNEEZE_CHANCE = 0.35F;
    public static final float CLOSE_CHANCE = 0.25F;
    /** Standing next to someone with a cold: the chance every 5 seconds. */
    public static final double NEAR_RANGE = 2.0;
    public static final float NEAR_CHANCE = 0.03F;
    /** What you hold flies out of your hand at a sneeze. */
    public static final float DROP_CHANCE = 0.25F;
    /** Catching it from the cold, every 5 seconds: wet and in the cold, only wet, only in the cold, in powder snow. */
    public static final float WET_AND_COLD = 0.012F;
    public static final float WET = 0.003F;
    public static final float COLD = 0.0015F;
    public static final float POWDER_SNOW = 0.03F;
    /** One villager in this many has a cold (and sneezes, every 40 seconds or so). */
    public static final int VILLAGERS = 12;
    public static final int VILLAGER_SNEEZE_EVERY = 40;
    /** What a soup and the honey take off. */
    public static final int SOUP_TICKS = 1800;
    public static final int HONEY_TICKS = 1200;

    public static boolean villagerHasCold(Entity e) {
        return e instanceof AbstractVillager && Math.floorMod(e.getUUID().getLeastSignificantBits() >>> 9, VILLAGERS) == 0;
    }

    /** {@code from} is who passed it ({@code null}: the weather); {@code force}: the command (no immunity). */
    public static boolean give(ServerPlayer p, @Nullable Component from, boolean force) {
        if (p.hasEffect(ModEffects.COLD)) {
            return false;
        }
        Sick.State st = Sick.of(p);
        if (!force && p.level().getGameTime() < st.coldImmuneUntil) {
            return false;
        }
        p.addEffect(ModEffects.quiet(ModEffects.COLD, Mth.nextInt(p.getRandom(), MIN_TICKS, MAX_TICKS), 0));
        st.hadCold = true;
        if (from == null) {
            Hazards.warn(p, "letale.cold.caught");
        } else {
            Hazards.warn(p, "letale.cold.caught_from", from);
        }
        return true;
    }

    /** Every tick: the sneeze that was on its way comes. */
    static void tick(ServerPlayer p, Sick.State st, long now) {
        if (st.sneezeAt > 0L && now >= st.sneezeAt) {
            st.sneezeAt = 0L;
            if (p.hasEffect(ModEffects.COLD)) {
                sneeze(p);
            }
        }
    }

    /** Every second. */
    static void second(ServerPlayer p, Sick.State st, long now, boolean fiveSeconds) {
        ServerLevel level = p.level();
        boolean has = p.hasEffect(ModEffects.COLD);
        if (!has) {
            if (st.hadCold) {
                st.hadCold = false;
                st.coldImmuneUntil = now + IMMUNE_TICKS;
            }
            if (fiveSeconds) {
                chill(level, p);
            }
            return;
        }
        st.hadCold = true;
        if (st.sneezeAt == 0L && level.getRandom().nextInt(SNEEZE_EVERY) == 0) {
            ahAh(p, st, now);
        } else if (level.getRandom().nextInt(14) == 0) {
            level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.SNIFF, SoundSource.PLAYERS, 0.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
        if (fiveSeconds) {
            for (ServerPlayer o : Contagion.near(level, p.getEyePosition(), NEAR_RANGE, p)) {
                if (Contagion.roll(level, Contagion.breath(NEAR_CHANCE, p, o))) {
                    give(o, p.getName(), false);
                }
            }
        }
    }

    /** "Ah... ah...": the sneeze comes in a moment. */
    public static void ahAh(ServerPlayer p, Sick.State st, long now) {
        st.sneezeAt = now + AH_TICKS;
        p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.SNEEZE_AH, SoundSource.PLAYERS, 0.8F, 0.95F + p.level().getRandom().nextFloat() * 0.15F);
        Fx.send(p.level(), Fx.SNEEZE, p, 0.0F);
        Hazards.note(p, "letale.cold.ah");
    }

    private static void chill(ServerLevel level, ServerPlayer p) {
        BlockPos pos = p.blockPosition();
        if (Hazards.nearFire(level, pos, 3)) {
            return;
        }
        boolean wet = p.isInWaterOrRain();
        boolean cold = level.getBiome(pos).value().coldEnoughToSnow(pos, level.getSeaLevel());
        boolean powder = p.isInPowderSnow || p.wasInPowderSnow;
        float chance = powder ? POWDER_SNOW : wet && cold ? WET_AND_COLD : wet ? WET : cold ? COLD : 0.0F;
        if (Contagion.roll(level, chance)) {
            give(p, null, false);
        }
    }

    public static void sneeze(ServerPlayer p) {
        ServerLevel level = p.level();
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.SNEEZE, SoundSource.PLAYERS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.25F);
        Fx.send(level, Fx.SNEEZE, p, 1.0F);
        Vec3 look = p.getViewVector(1.0F);
        // the head snaps forward, the body is pushed back a little
        p.setDeltaMovement(p.getDeltaMovement().add(-look.x * 0.12, 0.04, -look.z * 0.12));
        p.needsSync = true;
        if (!p.getMainHandItem().isEmpty() && level.getRandom().nextFloat() < DROP_CHANCE) {
            p.drop(true);
            Hazards.warn(p, "letale.cold.dropped");
        }
        spread(level, p, p.getEyePosition(), look, p.getName());
    }

    /** A sneeze from {@code eyes} looking {@code look}: who is in front, or right next to it, can catch it. */
    static void spread(ServerLevel level, LivingEntity from, Vec3 eyes, Vec3 look, Component name) {
        for (ServerPlayer o : Contagion.near(level, eyes, SNEEZE_RANGE, from)) {
            if (o.hasEffect(ModEffects.COLD)) {
                continue;
            }
            Vec3 d = o.getEyePosition().subtract(eyes);
            double dist = d.length();
            float chance;
            if (dist <= CLOSE_RANGE) {
                chance = CLOSE_CHANCE;
            } else if (dist > 1.0E-4 && d.scale(1.0 / dist).dot(look) >= 0.5) {
                chance = SNEEZE_CHANCE;
            } else {
                continue;
            }
            if (Contagion.roll(level, Contagion.breath(chance, from, o))) {
                give(o, name, false);
            }
        }
    }

    /** Every second: the villagers with a cold near the players sneeze now and then. */
    static void villagers(MinecraftServer server) {
        Set<Entity> done = new HashSet<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel level = p.level();
            for (AbstractVillager v : level.getEntitiesOfClass(AbstractVillager.class, new AABB(p.blockPosition()).inflate(20.0), Colds::villagerHasCold)) {
                if (!done.add(v) || !v.isAlive() || level.getRandom().nextInt(VILLAGER_SNEEZE_EVERY) != 0) {
                    continue;
                }
                level.playSound(null, v.getX(), v.getEyeY(), v.getZ(), ModSounds.SNEEZE, SoundSource.NEUTRAL, 0.9F, 1.1F + level.getRandom().nextFloat() * 0.2F);
                Fx.send(level, Fx.SNEEZE, v, 1.0F);
                Vec3 look = Vec3.directionFromRotation(0.0F, v.getYHeadRot());
                spread(level, v, v.getEyePosition(), look, Component.translatable("letale.cold.villager"));
            }
        }
    }

    /** Eaten or drunk: soups and honey make the cold shorter. */
    public static void eaten(ServerPlayer p, net.minecraft.world.item.ItemStack stack) {
        MobEffectInstance cold = p.getEffect(ModEffects.COLD);
        if (cold == null) {
            return;
        }
        int off = stack.is(net.minecraft.world.item.Items.MUSHROOM_STEW) || stack.is(net.minecraft.world.item.Items.RABBIT_STEW)
                || stack.is(net.minecraft.world.item.Items.BEETROOT_SOUP) ? SOUP_TICKS
                : stack.is(net.minecraft.world.item.Items.HONEY_BOTTLE) ? HONEY_TICKS : 0;
        if (off == 0) {
            return;
        }
        int left = cold.getDuration() - off;
        p.removeEffect(ModEffects.COLD);
        if (left > 20) {
            p.addEffect(ModEffects.quiet(ModEffects.COLD, left, 0));
            Hazards.relief(p, "letale.cold.better");
        } else {
            Hazards.relief(p, "letale.cold.gone");
        }
    }

    /** A real sleep (the night passed, or long enough in the bed) cures it. */
    public static void slept(ServerPlayer p) {
        if (p.hasEffect(ModEffects.COLD)) {
            p.removeEffect(ModEffects.COLD);
            Hazards.relief(p, "letale.cold.slept");
        }
    }

    /** The blocked nose: m and n come out as b and d. */
    public static String stuffy(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(switch (c) {
                case 'm' -> 'b';
                case 'n' -> 'd';
                case 'M' -> 'B';
                case 'N' -> 'D';
                default -> c;
            });
        }
        return b.toString();
    }
}
