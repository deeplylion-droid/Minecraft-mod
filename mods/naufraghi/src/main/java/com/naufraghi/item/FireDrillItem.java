package com.naufraghi.item;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.SignalPyre;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * The fire drill (a little bow, a spindle, a board): hold right click on the signal pyre or on an
 * unlit campfire and keep going: first smoke, then fire. Two castaways drilling together are twice
 * as fast; in the rain it takes three times as long.
 */
public class FireDrillItem extends Item {
    /** Ticks to light a campfire alone, in dry weather. */
    public static final int CAMPFIRE_TICKS = 90;
    private static final Map<Long, float[]> CAMPFIRES = new HashMap<>();

    public FireDrillItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BRUSH;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (pyre(player) == null && campfire(player) == null) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("naufraghi.drill.hint"));
            }
            return InteractionResult.PASS;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    /** The pyre the player is working on: within reach and roughly in front. */
    public static @Nullable SignalPyre pyre(Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        SignalPyre best = null;
        double bestD = 4.2 * 4.2;
        for (SignalPyre p : player.level().getEntitiesOfClass(SignalPyre.class, player.getBoundingBox().inflate(4.5))) {
            Vec3 to = new Vec3(p.getX() - eye.x, p.getY() + 0.5 - eye.y, p.getZ() - eye.z);
            double d = to.lengthSqr();
            if (d < bestD && (d < 1.0 || to.normalize().dot(look) > 0.55)) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    /** The unlit campfire the player looks at. */
    public static @Nullable BlockPos campfire(Player player) {
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(4.0)), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockState state = player.level().getBlockState(hit.getBlockPos());
        return state.is(BlockTags.CAMPFIRES) && state.hasProperty(CampfireBlock.LIT) && !state.getValue(CampfireBlock.LIT)
                && !state.getValue(CampfireBlock.WATERLOGGED) ? hit.getBlockPos() : null;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof Player player)) {
            return;
        }
        SignalPyre pyre = pyre(player);
        BlockPos fire = pyre == null ? campfire(player) : null;
        if (pyre == null && fire == null) {
            player.releaseUsingItem();
            return;
        }
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        int used = this.getUseDuration(stack, entity) - remaining;
        if (used % 18 == 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.DRILL_SPIN, SoundSource.PLAYERS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.25F);
        }
        if (used % 30 == 29) {
            stack.hurtAndBreak(1, player, player.getUsedItemHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }
        if (pyre != null) {
            pyre.drill(server, player);
            return;
        }
        long now = level.getGameTime();
        float[] p = CAMPFIRES.computeIfAbsent(fire.asLong(), k -> new float[]{0.0F, now});
        if (now - (long) p[1] > 40) {
            p[0] = 0.0F;
        }
        p[1] = now;
        boolean rain = level.isRainingAt(fire.above());
        p[0] += 1.0F / CAMPFIRE_TICKS * (rain ? 0.35F : 1.0F);
        if (used % 4 == 0) {
            server.sendParticles(ParticleTypes.SMOKE, fire.getX() + 0.5, fire.getY() + 0.45, fire.getZ() + 0.5, 1 + (int) (p[0] * 3), 0.2, 0.05, 0.2, 0.01);
        }
        if (used % 10 == 0) {
            player.sendOverlayMessage(Component.translatable("naufraghi.drill.progress", (int) (Math.min(1.0F, p[0]) * 100)));
        }
        if (p[0] >= 1.0F) {
            CAMPFIRES.remove(fire.asLong());
            BlockState state = level.getBlockState(fire);
            level.setBlock(fire, state.setValue(CampfireBlock.LIT, true), 11);
            level.playSound(null, fire, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 0.8F);
            level.playSound(null, fire, ModSounds.DRILL_EMBER, SoundSource.BLOCKS, 1.0F, 1.0F);
            server.sendParticles(ParticleTypes.FLAME, fire.getX() + 0.5, fire.getY() + 0.5, fire.getZ() + 0.5, 12, 0.2, 0.1, 0.2, 0.02);
            player.releaseUsingItem();
        }
        if (CAMPFIRES.size() > 64) {
            CAMPFIRES.clear();
        }
    }
}
