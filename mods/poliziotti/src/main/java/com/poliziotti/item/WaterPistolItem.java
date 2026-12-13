package com.poliziotti.item;

import com.poliziotti.ModSounds;
import com.poliziotti.entity.Crook;
import com.poliziotti.entity.Graffiti;
import com.poliziotti.server.Gadgets;
import com.poliziotti.util.Fx;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The 1 € gun: hold right click for a jet of water (9 blocks). A wet crook is slow and loses a little grit;
 * the jet washes graffiti off and puts fires out. The tank lasts 10 seconds: look at water and right click to
 * fill it up.
 */
public class WaterPistolItem extends Item {
    /** Ticks of water in a full tank. */
    public static final int TANK = 200;
    public static final double RANGE = 9.0;

    public WaterPistolItem(Properties properties) {
        super(properties);
    }

    public static int water(ItemStack stack) {
        return TANK - stack.getDamageValue();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (water(stack) < TANK && this.lookingAtWater(level, player)) {
            stack.setDamageValue(0);
            level.playSound(player, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1.0F, 1.3F);
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("poliziotti.msg.water_full").withStyle(ChatFormatting.AQUA));
            }
            return InteractionResult.SUCCESS;
        }
        if (water(stack) <= 0) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("poliziotti.msg.water_empty").withStyle(ChatFormatting.YELLOW));
                level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.WATER_EMPTY, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    private boolean lookingAtWater(Level level, Player player) {
        if (player.isInWater()) {
            return true;
        }
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getViewVector(1.0F).scale(4.5)), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.SOURCE_ONLY, player));
        return hit.getType() == HitResult.Type.BLOCK && level.getFluidState(hit.getBlockPos()).is(net.minecraft.tags.FluidTags.WATER);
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
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof Player player)) {
            return;
        }
        int used = this.getUseDuration(stack, user) - remaining;
        stack.setDamageValue(Math.min(TANK, stack.getDamageValue() + 1));
        if (water(stack) <= 0) {
            user.releaseUsingItem();
            server.playSound(null, user.getX(), user.getY(), user.getZ(), ModSounds.WATER_EMPTY, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("poliziotti.msg.water_empty").withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (used % 6 == 0) {
            server.playSound(null, user.getX(), user.getY(), user.getZ(), ModSounds.WATER_SQUIRT, SoundSource.PLAYERS, 0.7F,
                    0.9F + server.getRandom().nextFloat() * 0.2F);
        }
        if (used % 2 != 0) {
            return;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(RANGE));
        HitResult block = server.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult hit = Gadgets.aim(player, RANGE, e -> e instanceof LivingEntity || e instanceof Graffiti);
        if (hit != null && hit.getLocation().distanceToSqr(eye) <= stop.distanceToSqr(eye) + 0.01) {
            Entity e = hit.getEntity();
            stop = hit.getLocation();
            if (e instanceof Crook crook) {
                crook.wet(server, player);
            } else if (e instanceof Graffiti g) {
                g.scrub(server, 0.05F);
            } else if (e instanceof LivingEntity l) {
                l.clearFire();
                Vec3 push = player.getViewVector(1.0F).scale(0.06);
                Fx.push(l, l.getDeltaMovement().add(push.x, 0.0, push.z));
                if (l instanceof ServerPlayer target && used % 10 == 0) {
                    target.sendOverlayMessage(Component.translatable("poliziotti.msg.wet", player.getDisplayName()).withStyle(ChatFormatting.AQUA));
                }
            }
        } else if (block instanceof BlockHitResult bh) {
            // graffiti on the wall it hits, fires it puts out
            for (Graffiti g : server.getEntitiesOfClass(Graffiti.class, new net.minecraft.world.phys.AABB(stop, stop).inflate(0.3))) {
                g.scrub(server, 0.05F);
            }
            BlockPos fire = bh.getBlockPos().relative(bh.getDirection());
            if (server.getBlockState(fire).is(BlockTags.FIRE)) {
                server.setBlock(fire, Blocks.AIR.defaultBlockState(), 3);
                server.playSound(null, fire, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.4F);
            }
        }
        if (used % 4 == 0) {
            server.sendParticles(ParticleTypes.SPLASH, stop.x, stop.y, stop.z, 6, 0.15, 0.15, 0.15, 0.1);
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return water(stack) < TANK;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * water(stack) / TANK);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x3FA8FF;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.poliziotti.water_pistol.tip").withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("item.poliziotti.water_pistol.tank", water(stack) * 100 / TANK).withStyle(ChatFormatting.AQUA));
    }
}
