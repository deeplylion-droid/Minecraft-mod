package com.naufraghi.survival;

import com.naufraghi.ModSounds;
import com.naufraghi.block.CoconutBlock;
import com.naufraghi.block.HangingCoconutBlock;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.item.ModItems;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Hands-on survival: crack a coconut on the ground with blows (a stone or a blade does it faster),
 * shake a palm trunk to make the ripe nuts fall, strip palm logs with an axe, fill a coconut shell
 * at a cauldron of rain water.
 */
public final class IslandInteractions {
    private IslandInteractions() {
    }

    private static final Map<UUID, Long> LAST_BLOW = new HashMap<>();

    public static void init() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.COCONUT) && !player.isShiftKeyDown() && !player.isSpectator()) {
                if (!level.isClientSide()) {
                    crack((ServerLevel) level, (ServerPlayer) player, pos, state);
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            ItemStack stack = player.getItemInHand(hand);
            // shake a palm trunk with bare hands
            if (state.is(ModBlocks.PALM_LOG) && stack.isEmpty() && hand == InteractionHand.MAIN_HAND && !player.isShiftKeyDown()) {
                if (!level.isClientSide()) {
                    shake((ServerLevel) level, player, pos);
                }
                return InteractionResult.SUCCESS;
            }
            // strip palm wood with an axe
            if (stack.is(ItemTags.AXES) && (state.is(ModBlocks.PALM_LOG) || state.is(ModBlocks.PALM_WOOD))) {
                Block to = state.is(ModBlocks.PALM_LOG) ? ModBlocks.STRIPPED_PALM_LOG : ModBlocks.STRIPPED_PALM_WOOD;
                level.playSound(player, pos, SoundEvents.AXE_STRIP.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
                if (!level.isClientSide()) {
                    level.setBlock(pos, to.defaultBlockState().setValue(RotatedPillarBlock.AXIS, state.getValue(RotatedPillarBlock.AXIS)),
                            Block.UPDATE_ALL_IMMEDIATE);
                    stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
                }
                return InteractionResult.SUCCESS;
            }
            // a coconut shell takes fresh water from a cauldron (rain water)
            if (stack.is(ModItems.COCONUT_SHELL) && state.is(Blocks.WATER_CAULDRON)) {
                if (!level.isClientSide()) {
                    give(player, hand, stack, new ItemStack(ModItems.SHELL_OF_WATER));
                    LayeredCauldronBlock.lowerFillLevel(state, level, pos);
                    level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.1F);
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    /** Replaces one item of the stack in hand with another (into the inventory if the stack had more). */
    public static void give(Player player, InteractionHand hand, ItemStack stack, ItemStack result) {
        if (player.isCreative()) {
            player.getInventory().placeItemBackInInventory(result, Prediction.SERVER_ONLY);
            return;
        }
        stack.shrink(1);
        if (stack.isEmpty()) {
            player.setItemInHand(hand, result);
        } else {
            player.getInventory().placeItemBackInInventory(result, Prediction.SERVER_ONLY);
        }
    }

    private static void crack(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        long now = level.getGameTime();
        Long last = LAST_BLOW.get(player.getUUID());
        // (a blow "in the future" was in another world: in single player this map outlives the world)
        if (last != null && now - last < 6 && last <= now) {
            return;
        }
        LAST_BLOW.put(player.getUUID(), now);
        ItemStack tool = player.getMainHandItem();
        boolean hard = tool.is(ItemTags.AXES) || tool.is(ItemTags.PICKAXES) || tool.is(ModItems.SHARP_STONE) || tool.is(ModItems.STONE_KNIFE)
                || tool.is(ModItems.STONE_HATCHET) || tool.is(ModBlocks.PEBBLES.asItem()) || tool.is(ItemTags.SWORDS);
        int cracks = state.getValue(CoconutBlock.CRACKS) + (hard ? 2 : 1);
        Vec3 c = Vec3.atBottomCenterOf(pos).add(0, 0.3, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), c.x, c.y, c.z, 6, 0.15, 0.1, 0.15, 0.05);
        if (cracks <= 3) {
            level.setBlock(pos, state.setValue(CoconutBlock.CRACKS, cracks).setValue(CoconutBlock.SPROUT, 0), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, ModSounds.COCONUT_CRACK, SoundSource.BLOCKS, 1.0F, 0.9F + 0.08F * cracks);
            return;
        }
        // split: two halves full of water and a tuft of husk fibre
        level.removeBlock(pos, false);
        level.playSound(null, pos, ModSounds.COCONUT_SPLIT, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.SPLASH, c.x, c.y + 0.1, c.z, 14, 0.15, 0.05, 0.15, 0.2);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ModItems.COCONUT_FLESH), c.x, c.y, c.z, 8, 0.1, 0.1, 0.1, 0.08);
        for (ItemStack drop : new ItemStack[]{new ItemStack(ModItems.COCONUT_HALF, 2), new ItemStack(ModItems.FIBER)}) {
            ItemEntity e = new ItemEntity(level, c.x, c.y, c.z, drop);
            e.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.15, 0.2, (level.getRandom().nextDouble() - 0.5) * 0.15);
            e.setDefaultPickUpDelay();
            level.addFreshEntity(e);
        }
    }

    /** Shaking the trunk: finds the top of the palm (the trunk may bend) and drops its ripe coconuts. */
    private static void shake(ServerLevel level, Player player, BlockPos pos) {
        BlockPos top = pos;
        for (int i = 0; i < 20; i++) {
            BlockPos next = null;
            if (level.getBlockState(top.above()).is(ModBlocks.PALM_LOG)) {
                next = top.above();
            } else {
                for (int dx = -1; dx <= 1 && next == null; dx++) {
                    for (int dz = -1; dz <= 1 && next == null; dz++) {
                        if ((dx != 0 || dz != 0) && level.getBlockState(top.offset(dx, 1, dz)).is(ModBlocks.PALM_LOG)) {
                            next = top.offset(dx, 1, dz);
                        }
                    }
                }
            }
            if (next == null) {
                break;
            }
            top = next;
        }
        level.playSound(null, top, ModSounds.COCONUT_RUSTLE, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.PALM_LEAVES.defaultBlockState()),
                top.getX() + 0.5, top.getY() + 1.5, top.getZ() + 0.5, 30, 1.6, 0.4, 1.6, 0.02);
        int n = HangingCoconutBlock.shake(level, top);
        if (n == 0) {
            player.sendOverlayMessage(Component.translatable("naufraghi.coconut.none"));
        }
    }

    /** Glass bottles filled at the sea give sea water (see BottleItemMixin); a shell refuses it. */
    public static boolean isSalty(Level level, BlockPos pos) {
        return level.getBiome(pos).is(com.naufraghi.world.ModTags.SALTY_WATER);
    }
}
