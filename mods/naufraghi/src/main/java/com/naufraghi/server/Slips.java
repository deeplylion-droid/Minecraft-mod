package com.naufraghi.server;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.data.ModData;
import com.naufraghi.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Banana peels: who steps on one flies forward and lies on their back for a couple of seconds; and a
 * peel dropped on the ground (Q) settles there as a trap by itself.
 */
public final class Slips {
    private Slips() {
    }

    /** How long the victim stays down (ticks). */
    public static final int DOWN = 34;
    /** A dropped peel settles after this long on the ground. */
    private static final int SETTLE = 16;
    private static final List<ItemEntity> PEELS = new ArrayList<>();
    /** Creatures that never slip (the monkeys that leave the peels, old Tobia with his stick). */
    public static final java.util.Set<net.minecraft.world.entity.EntityType<?>> SURE_FOOTED = new java.util.HashSet<>();

    /** Still down from the last slip. */
    public static boolean sureFooted(LivingEntity e) {
        return e.getType() == com.naufraghi.entity.ModEntities.TOBIA || SURE_FOOTED.contains(e.getType());
    }

    public static boolean down(LivingEntity e) {
        Long until = e.getAttached(ModData.SLIPPED);
        return until != null && e.level().getGameTime() < until && until - e.level().getGameTime() <= DOWN;
    }

    public static void slip(ServerLevel level, LivingEntity e, Vec3 movement, BlockPos peel) {
        Vec3 dir = new Vec3(movement.x, 0.0, movement.z);
        dir = dir.lengthSqr() < 1.0E-6 ? Vec3.directionFromRotation(0.0F, e.getYRot()) : dir.normalize();
        double speed = Math.min(0.95, 0.55 + Math.sqrt(movement.horizontalDistanceSqr()) * 1.6);
        e.setDeltaMovement(dir.x * speed, 0.34, dir.z * speed);
        e.needsSync = true;
        e.setAttached(ModData.SLIPPED, level.getGameTime() + DOWN);
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DOWN, 6, false, false, false));
        e.hurtServer(level, level.damageSources().source(ModDamage.SLIP), 1.0F);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.BANANA_SLIP, SoundSource.PLAYERS, 1.3F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ModItems.BANANA_PEEL), peel.getX() + 0.5, peel.getY() + 0.15, peel.getZ() + 0.5,
                10, 0.15, 0.05, 0.15, 0.12);
        if (e instanceof ServerPlayer p) {
            p.sendSystemMessage(Component.translatable("naufraghi.slip.you"), true);
            for (ServerPlayer other : level.players()) {
                if (other != p && other.distanceToSqr(p) < 48.0 * 48.0) {
                    other.sendSystemMessage(Component.translatable("naufraghi.slip.other", p.getDisplayName()), true);
                }
            }
        }
    }

    /** A peel thrown on the ground: watched until it lies still, then it becomes the trap. */
    public static void dropped(ItemEntity item) {
        if (item.getItem().is(ModItems.BANANA_PEEL) && !PEELS.contains(item)) {
            PEELS.add(item);
        }
    }

    public static void tick(ServerLevel level) {
        if (PEELS.isEmpty()) {
            return;
        }
        for (Iterator<ItemEntity> it = PEELS.iterator(); it.hasNext(); ) {
            ItemEntity item = it.next();
            if (item.isRemoved() || !item.getItem().is(ModItems.BANANA_PEEL)) {
                it.remove();
                continue;
            }
            if (item.level() != level || !item.onGround() || item.getAge() < SETTLE) {
                continue;
            }
            BlockPos pos = item.blockPosition();
            BlockState here = level.getBlockState(pos);
            if (!here.isAir() || !level.getFluidState(pos).isEmpty()
                    || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                // not a place for a trap: it stays an item
                if (item.getAge() > 100) {
                    it.remove();
                }
                continue;
            }
            ItemStack stack = item.getItem();
            level.setBlock(pos, ModBlocks.BANANA_PEEL.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,
                    Direction.Plane.HORIZONTAL.getRandomDirection(level.getRandom())), 3);
            level.playSound(null, pos, ModSounds.BANANA_PEEL_DROP, SoundSource.BLOCKS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            stack.shrink(1);
            if (stack.isEmpty()) {
                item.discard();
                it.remove();
            } else {
                // the rest of the stack hops to the side, to settle on another block
                item.setItem(stack);
                double a = level.getRandom().nextDouble() * Math.PI * 2.0;
                item.setDeltaMovement(Math.cos(a) * 0.22, 0.3, Math.sin(a) * 0.22);
                item.setPickUpDelay(20);
            }
        }
    }
}
