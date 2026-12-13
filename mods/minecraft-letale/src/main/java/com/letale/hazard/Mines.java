package com.letale.hazard;

import com.letale.effect.ModEffects;
import com.letale.ModParticles;
import com.letale.ModSounds;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Under ground: the ceiling can come down (grit falls and the rock creaks for a second and a half: run),
 * and deep down there are pockets of gas (poison and nausea; a flame in the gas and it explodes).
 */
public final class Mines {
    private Mines() {
    }

    /** Below this height, and with no sky above, the ceiling can cave in. */
    public static final int CAVE_IN_BELOW = 50;
    /** Chance per second of a cave-in for each player under ground. */
    public static final float CAVE_IN_CHANCE = 1.0F / 110.0F;
    public static final int CAVE_IN_WARN = 30;
    /** Below this height there are pockets of gas. */
    public static final int GAS_BELOW = 12;
    public static final float GAS_CHANCE = 1.0F / 150.0F;
    public static final int GAS_TICKS = 800;
    public static final float GAS_RADIUS = 3.5F;

    private record CaveIn(ResourceKey<Level> dimension, BlockPos over, long at) {
    }

    private record Gas(ResourceKey<Level> dimension, AreaEffectCloud cloud) {
    }

    private static final List<CaveIn> CAVE_INS = new ArrayList<>();
    private static final List<Gas> GAS = new ArrayList<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Mines::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> reset());
    }

    public static void reset() {
        CAVE_INS.clear();
        GAS.clear();
    }

    private static boolean underground(ServerPlayer p) {
        return !p.level().canSeeSky(p.blockPosition().above()) && !p.isInWater();
    }

    private static boolean rock(BlockState s) {
        return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.DIRT) || s.is(Blocks.GRAVEL);
    }

    /** The rock above {@code at} that can fall (up to 4 blocks up, in a 3×3). */
    private static List<BlockPos> ceiling(ServerLevel level, BlockPos at) {
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 2; dy <= 5; dy++) {
                    BlockPos pos = at.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(pos);
                    if (s.isAir()) {
                        continue;
                    }
                    if (rock(s) && level.getBlockState(pos.below()).isAir()) {
                        out.add(pos.immutable());
                    }
                    break;
                }
            }
        }
        return out;
    }

    /** The ceiling over {@code p} starts to give way (also from the command). */
    public static boolean caveIn(ServerPlayer p) {
        ServerLevel level = p.level();
        if (ceiling(level, p.blockPosition()).size() < 3) {
            return false;
        }
        CAVE_INS.add(new CaveIn(level.dimension(), p.blockPosition(), level.getGameTime() + CAVE_IN_WARN));
        level.playSound(null, p.getX(), p.getY() + 3, p.getZ(), ModSounds.CAVE_CREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
        Fx.send(level, Fx.DUST, null, Vec3.atCenterOf(p.blockPosition()).add(0, 2.5, 0), 2.5F, 40.0);
        Hazards.warn(p, "letale.cave.creak");
        return true;
    }

    private static void collapse(ServerLevel level, BlockPos over) {
        List<BlockPos> rocks = ceiling(level, over);
        int n = Math.min(rocks.size(), 4 + level.getRandom().nextInt(5));
        java.util.Collections.shuffle(rocks, new java.util.Random(level.getRandom().nextLong()));
        for (int i = 0; i < n; i++) {
            BlockPos pos = rocks.get(i);
            BlockState fall = level.getRandom().nextFloat() < 0.3F ? Blocks.GRAVEL.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
            level.setBlock(pos, fall, 2);
            FallingBlockEntity block = FallingBlockEntity.fall(level, pos, fall);
            block.setHurtsEntities(2.5F, 12);
        }
        level.playSound(null, over.getX() + 0.5, over.getY() + 2, over.getZ() + 0.5, ModSounds.CAVE_RUMBLE, SoundSource.BLOCKS, 1.0F, 1.0F);
        for (ServerPlayer p : level.players()) {
            double d = p.position().distanceTo(Vec3.atCenterOf(over));
            if (d < 16) {
                Fx.to(p, Fx.SHAKE, (float) (1.4 - d / 16));
            }
        }
    }

    /** A pocket of gas opens next to {@code p} (also from the command). */
    public static void gas(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 at = p.position().add(level.getRandom().nextGaussian() * 1.5, 0.2, level.getRandom().nextGaussian() * 1.5);
        AreaEffectCloud cloud = new AreaEffectCloud(level, at.x, at.y, at.z);
        cloud.setRadius(GAS_RADIUS);
        cloud.setDuration(GAS_TICKS);
        cloud.setRadiusPerTick(0.0F);
        cloud.setWaitTime(10);
        cloud.setCustomParticle(ModParticles.GAS);
        cloud.addEffect(ModEffects.quiet(MobEffects.POISON, 120, 0));
        cloud.addEffect(ModEffects.quiet(MobEffects.NAUSEA, 200, 0));
        level.addFreshEntity(cloud);
        GAS.add(new Gas(level.dimension(), cloud));
        level.playSound(null, at.x, at.y, at.z, ModSounds.GAS_HISS, SoundSource.BLOCKS, 1.5F, 1.0F);
        Fx.send(level, Fx.GAS, null, at, GAS_RADIUS, 48.0);
        for (ServerPlayer q : level.players()) {
            if (q.position().distanceTo(at) < 12) {
                Hazards.warn(q, "letale.gas.smell");
            }
        }
    }

    private static boolean flame(ItemStack s) {
        return s.is(Items.TORCH) || s.is(Items.SOUL_TORCH) || s.is(Items.FLINT_AND_STEEL) || s.is(Items.FIRE_CHARGE) || s.is(Items.LAVA_BUCKET);
    }

    private static boolean flameNear(ServerLevel level, Vec3 at, float r) {
        BlockPos c = BlockPos.containing(at);
        int ri = (int) Math.ceil(r);
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-ri, -1, -ri), c.offset(ri, 2, ri))) {
            BlockState s = level.getBlockState(pos);
            if (s.is(BlockTags.FIRE) || s.is(Blocks.LAVA) || s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH) || s.is(Blocks.SOUL_TORCH)
                    || s.is(Blocks.SOUL_WALL_TORCH) || (s.is(BlockTags.CAMPFIRES) && s.getValue(CampfireBlock.LIT))) {
                return true;
            }
        }
        AABB box = new AABB(at, at).inflate(r, 2, r);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            if (flame(p.getMainHandItem()) || flame(p.getOffhandItem()) || p.isOnFire()) {
                return true;
            }
        }
        return false;
    }

    private static void tick(MinecraftServer server) {
        if (!CAVE_INS.isEmpty()) {
            Iterator<CaveIn> it = CAVE_INS.iterator();
            while (it.hasNext()) {
                CaveIn c = it.next();
                ServerLevel level = server.getLevel(c.dimension());
                if (level == null) {
                    it.remove();
                } else if (level.getGameTime() >= c.at()) {
                    it.remove();
                    collapse(level, c.over());
                } else if (level.getGameTime() % 4 == 0) {
                    level.sendParticles(ModParticles.DUST, c.over().getX() + 0.5, c.over().getY() + 3.0, c.over().getZ() + 0.5, 6, 1.2, 0.2, 1.2, 0.0);
                }
            }
        }
        if (server.getTickCount() % 10 == 0 && !GAS.isEmpty()) {
            Iterator<Gas> it = GAS.iterator();
            while (it.hasNext()) {
                Gas g = it.next();
                ServerLevel level = server.getLevel(g.dimension());
                if (level == null || g.cloud().isRemoved()) {
                    it.remove();
                    continue;
                }
                Vec3 at = g.cloud().position();
                if (flameNear(level, at, g.cloud().getRadius())) {
                    g.cloud().discard();
                    it.remove();
                    level.explode(null, at.x, at.y + 0.5, at.z, 3.2F, true, Level.ExplosionInteraction.BLOCK);
                }
            }
        }
        if (server.getTickCount() % 20 != 0) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!Hazards.exposed(p) || p.level().dimension() != Level.OVERWORLD || !underground(p)) {
                continue;
            }
            if (p.getY() < CAVE_IN_BELOW && p.level().getRandom().nextFloat() < CAVE_IN_CHANCE) {
                caveIn(p);
            }
            if (p.getY() < GAS_BELOW && p.level().getRandom().nextFloat() < GAS_CHANCE) {
                gas(p);
            }
        }
    }
}
