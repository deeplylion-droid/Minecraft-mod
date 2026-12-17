package com.prigioni.item;

import com.prigioni.ModSounds;
import com.prigioni.block.ModBlocks;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.prison.PrisonData;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The prisoner's spoon: hold right click on a block and scrape. Little by little it gives way (no drops: it
 * crumbles). Bars, cell doors, iron doors, fences and anything as hard as obsidian don't move. The walls of
 * the better prisons take longer.
 */
public class SpoonItem extends Item {
    /** Ticks of scraping per point of hardness (a stone wall, 1.5: about 4 seconds in the hut). */
    public static final float TICKS_PER_HARDNESS = 55.0F;
    /** How much longer every level of the prison makes it (the walls are better). */
    public static final float PER_TIER = 0.35F;
    public static final double REACH = 3.2;
    private static final Map<UUID, Dig> DIGS = new HashMap<>();

    private record Dig(BlockPos pos, float[] progress, long[] last) {
    }

    public SpoonItem(Item.Properties properties) {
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
        BlockPos pos = target(player);
        if (pos == null) {
            return InteractionResult.PASS;
        }
        if (!diggable(level.getBlockState(pos))) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("prigioni.spoon.too_hard"));
            }
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    /** The block the player scrapes. */
    public static @Nullable BlockPos target(Player player) {
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(REACH)), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    public static boolean diggable(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty()) {
            return false;
        }
        if (s.is(Blocks.IRON_BARS) || s.is(Blocks.IRON_DOOR) || s.is(Blocks.IRON_TRAPDOOR) || s.is(Blocks.BEDROCK) || s.is(Blocks.BARRIER)) {
            return false;
        }
        if (ModBlocks.isCellDoor(s.getBlock()) || s.is(ModBlocks.ELECTRIC_FENCE) || s.is(ModBlocks.TERMINAL) || s.getBlock() instanceof DoorBlock
                && !s.is(net.minecraft.tags.BlockTags.WOODEN_DOORS)) {
            return false;
        }
        float h = s.getBlock().defaultDestroyTime();
        return h >= 0.0F && h < 40.0F;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof Player player)) {
            return;
        }
        BlockPos pos = target(player);
        if (pos == null || !diggable(level.getBlockState(pos))) {
            player.releaseUsingItem();
            return;
        }
        int used = this.getUseDuration(stack, entity) - remaining;
        BlockState state = level.getBlockState(pos);
        if (used % 3 == 0) {
            Vec3 c = Vec3.atCenterOf(pos);
            Vec3 face = c.add(player.getEyePosition().subtract(c).normalize().scale(0.55));
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), face.x, face.y, face.z, 0.0, 0.05, 0.0);
        }
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (used % 7 == 0) {
            server.playSound(null, pos, ModSounds.SPOON_DIG, SoundSource.PLAYERS, 0.7F, 0.85F + level.getRandom().nextFloat() * 0.3F);
        }
        long now = level.getGameTime();
        Dig d = DIGS.get(player.getUUID());
        if (d == null || !d.pos.equals(pos) || now - d.last[0] > 60) {
            d = new Dig(pos.immutable(), new float[]{0.0F}, new long[]{now});
            DIGS.put(player.getUUID(), d);
        }
        d.last[0] = now;
        float need = ticksFor(server, player, state);
        d.progress[0] += 1.0F / need;
        int stage = (int) Math.min(9.0F, d.progress[0] * 10.0F);
        server.destroyBlockProgress(player.getId(), pos, stage);
        if (used % 10 == 0) {
            player.sendOverlayMessage(Component.translatable("prigioni.spoon.progress", (int) (Math.min(1.0F, d.progress[0]) * 100)));
        }
        if (d.progress[0] >= 1.0F) {
            DIGS.remove(player.getUUID());
            server.destroyBlockProgress(player.getId(), pos, -1);
            server.destroyBlock(pos, false, player);
            if (state.getBlock() instanceof DoorBlock) {
                // both halves crumble
                BlockPos other = state.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER ? pos.above() : pos.below();
                if (server.getBlockState(other).getBlock() instanceof DoorBlock) {
                    server.destroyBlock(other, false, player);
                }
            } else if (pos.getY() >= player.getBlockY() && pos.getY() <= player.getBlockY() + 2) {
                // a hole a person fits through: the whole column from the feet to just over the head goes (so it can
                // also be climbed into from the toilet or the bed in front of the wall)
                int feet = player.getBlockY();
                for (int y = feet; y <= feet + 2; y++) {
                    BlockPos other = new BlockPos(pos.getX(), y, pos.getZ());
                    if (!other.equals(pos) && !server.getBlockState(other).isAir() && diggable(server.getBlockState(other))) {
                        server.destroyBlock(other, false, player);
                    }
                }
            }
            player.releaseUsingItem();
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (level instanceof ServerLevel server && entity instanceof Player player) {
            Dig d = DIGS.get(player.getUUID());
            if (d != null) {
                server.destroyBlockProgress(player.getId(), d.pos, -1);
            }
        }
        return false;
    }

    /** How many ticks this block takes: its hardness, times the level of the prison it is in. */
    public static float ticksFor(ServerLevel level, Player player, BlockState state) {
        float h = Math.max(0.4F, state.getBlock().defaultDestroyTime());
        int tier = 1;
        Side side = ModData.prisonerSide(player);
        if (side != null) {
            tier = Math.max(1, PrisonData.get(level.getServer()).prison(side).tier);
        }
        return Math.max(12.0F, h * TICKS_PER_HARDNESS * (1.0F + PER_TIER * (tier - 1)));
    }
}
