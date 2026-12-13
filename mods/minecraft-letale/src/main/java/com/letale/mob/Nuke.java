package com.letale.mob;

import com.letale.ModDamage;
import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.server.ModRules;
import com.letale.util.Fx;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The creeper's atomic bomb: a much bigger blast (with fire), a burning flash that reaches farther (also
 * through walls, weaker), radiation sickness, scorched ground, and a radioactive zone that stays for
 * three quarters of a minute. Everybody far away sees the flash and the mushroom cloud.
 */
public final class Nuke {
    private Nuke() {
    }

    /** The flash and the radiation reach this many times the blast radius. */
    public static final float PULSE = 2.6F;
    /** Damage of the flash right at the centre (it falls with the square of the distance). */
    public static final float FLASH_DAMAGE = 10.0F;
    /** How long the radioactive zone stays, and how big it is (times the radius). */
    public static final int ZONE_TICKS = 900;
    public static final float ZONE_SCALE = 1.3F;

    private record Zone(ResourceKey<Level> dimension, Vec3 at, double radius, long until) {
    }

    private static final List<Zone> ZONES = new ArrayList<>();

    public static float radius(ServerLevel level, boolean powered) {
        float r = ModRules.get(level.getServer(), ModRules.NUKE_RADIUS);
        return powered ? r * 1.5F : r;
    }

    /** Called instead of the creeper's own explosion. */
    public static void detonate(ServerLevel level, Creeper creeper, double x, double y, double z, boolean powered) {
        float r = radius(level, powered);
        Vec3 at = new Vec3(x, y + 0.6, z);
        level.explode(creeper, x, y, z, r, true, Level.ExplosionInteraction.MOB);
        flash(level, creeper, at, r);
        scorch(level, BlockPos.containing(x, y, z), r, level.getRandom());
        ZONES.add(new Zone(level.dimension(), at, r * ZONE_SCALE, level.getGameTime() + ZONE_TICKS));
        level.playSound(null, x, y, z, ModSounds.NUKE_EXPLOSION, SoundSource.HOSTILE, 1.0F, 1.0F);
        level.playSound(null, x, y, z, ModSounds.NUKE_WIND, SoundSource.HOSTILE, 1.0F, 0.9F);
        Fx.send(level, Fx.NUKE, creeper, null, at, Vec3.ZERO, r, 320.0);
        Fx.send(level, Fx.RADZONE, null, null, at, new Vec3(ZONE_TICKS / 20.0, 0, 0), (float) (r * ZONE_SCALE), 320.0);
    }

    private static void flash(ServerLevel level, Creeper creeper, Vec3 at, float r) {
        double reach = r * PULSE;
        AABB box = new AABB(at, at).inflate(reach * 1.4);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != creeper && e.isAlive() && !e.isSpectator())) {
            if (e instanceof ServerPlayer p && p.isCreative()) {
                continue;
            }
            Vec3 eye = e.getEyePosition();
            double d = eye.distanceTo(at);
            boolean seen = level.clip(new ClipContext(at, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, creeper)).getType() == HitResult.Type.MISS;
            if (d < reach) {
                float k = (float) (1.0 - d / reach);
                float dmg = FLASH_DAMAGE * k * k * (seen ? 1.0F : 0.45F);
                if (dmg > 0.5F) {
                    ModDamage.hurt(e, ModDamage.NUKE, dmg, creeper, creeper);
                }
                if (seen) {
                    e.igniteForSeconds(2.0F + 6.0F * k);
                }
            }
            if (d < reach * 0.5) {
                e.addEffect(ModEffects.quiet(ModEffects.RADIATION, 1200, 1));
            } else if (d < reach) {
                e.addEffect(ModEffects.quiet(ModEffects.RADIATION, 800, 0));
            } else if (d < reach * 1.4) {
                e.addEffect(ModEffects.quiet(ModEffects.RADIATION, 400, 0));
            }
            if (e instanceof ServerPlayer p) {
                Fx.to(p, Fx.SHAKE, (float) Mth.clamp(2.5 - d / reach * 1.6, 0.4, 2.5));
            }
        }
    }

    /** Burnt ground round the blast: grass to coarse dirt, plants dead, leaves gone, some fires. */
    private static void scorch(ServerLevel level, BlockPos centre, float r, RandomSource random) {
        int reach = Mth.ceil(r + 5);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > reach || random.nextFloat() < (float) (d / reach) * 0.55F) {
                    continue;
                }
                for (int dy = Mth.ceil(r) + 6; dy >= -Mth.ceil(r) - 3; dy--) {
                    BlockPos pos = centre.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    if (state.is(BlockTags.LEAVES)) {
                        if (random.nextFloat() < 0.6F) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                        }
                        continue;
                    }
                    if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
                            || state.is(BlockTags.FLOWERS)) {
                        level.setBlock(pos, random.nextFloat() < 0.3F ? Blocks.DEAD_BUSH.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                        continue;
                    }
                    if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM) || state.is(Blocks.MOSS_BLOCK)) {
                        level.setBlock(pos, random.nextFloat() < 0.7F ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
                    }
                    if (random.nextFloat() < 0.06F && level.getBlockState(pos.above()).isAir() && state.isFaceSturdy(level, pos, net.minecraft.core.Direction.UP)) {
                        level.setBlockAndUpdate(pos.above(), BaseFireBlock.getState(level, pos.above()));
                    }
                    break;
                }
            }
        }
    }

    public static void clear() {
        ZONES.clear();
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Nuke::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> ZONES.clear());
    }

    private static void tick(MinecraftServer server) {
        if (ZONES.isEmpty() || server.getTickCount() % 20 != 0) {
            return;
        }
        Iterator<Zone> it = ZONES.iterator();
        while (it.hasNext()) {
            Zone z = it.next();
            ServerLevel level = server.getLevel(z.dimension());
            if (level == null || level.getGameTime() > z.until()) {
                it.remove();
                continue;
            }
            AABB box = new AABB(z.at(), z.at()).inflate(z.radius());
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator())) {
                if (e.position().distanceTo(z.at()) > z.radius() || e instanceof ServerPlayer p && p.isCreative()) {
                    continue;
                }
                MobEffectInstance old = e.getEffect(ModEffects.RADIATION);
                if (old == null || old.getDuration() < 120) {
                    e.addEffect(ModEffects.quiet(ModEffects.RADIATION, 160, old == null ? 0 : old.getAmplifier()));
                }
            }
        }
    }
}
