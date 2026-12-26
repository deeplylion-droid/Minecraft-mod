package com.ondate.abyss;

import com.ondate.ModSounds;
import com.ondate.block.ModBlocks;
import com.ondate.item.ModItems;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Repairing: hold the right button on a cracked block or on its mark, with anything in the hand (the sealant gun is four times
 * faster). The same rule on both sides: the client knows which blocks are cracked, so nothing is placed there by mistake.
 */
public final class Repairs {
    private Repairs() {
    }

    /** What a press of the button takes away from a crack (vanilla repeats it five times a second while it is held). */
    private static final float BY_HAND = 0.11F;
    private static final float BY_GUN = 0.45F;
    /** Reach of the sealant gun, which shoots its foam: the roof of the tallest house, from its floor. */
    public static final double GUN_REACH = 9.0;
    /** Pointing at the mark of a crack is pointing at the crack: how far the line of sight may pass from the middle of the block. */
    private static final double ON_THE_MARK = 0.5;

    /** The cracked blocks as the client knows them (written by the client's packets). */
    public static final Set<BlockPos> CLIENT = ConcurrentHashMap.newKeySet();

    /** Who was at work on a crack, and when (server ticks): the button is often still down when the crack is gone. */
    private static final java.util.Map<java.util.UUID, Long> WORKED = new java.util.HashMap<>();

    /** The button is still down after a repair: the clicks that vanilla repeats are not meant for what is in the hand. */
    public static boolean stillHeld(ServerPlayer p) {
        Long t = WORKED.get(p.getUUID());
        long now = p.level().getServer().getTickCount();
        if (t == null || now < t || now - t >= 14L) {
            return false;
        }
        WORKED.put(p.getUUID(), now);
        return true;
    }

    static void init() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.dimension() != Abyss.DIMENSION || player.isSpectator()) {
                return InteractionResult.PASS;
            }
            double reach = player.blockInteractionRange() + 0.6;
            if (level.isClientSide()) {
                return aimed(player, CLIENT, reach, hit.getBlockPos(), ON_THE_MARK) != null ? InteractionResult.SUCCESS : InteractionResult.PASS;
            }
            AbyssData d = AbyssData.get(((ServerLevel) level).getServer());
            // (a little more generous than the client, whose crosshair may be a tick ahead)
            BlockPos pos = d.phase.under() ? aimed(player, d.cracks.keySet(), reach, hit.getBlockPos(), ON_THE_MARK + 0.15) : null;
            if (pos == null) {
                return InteractionResult.PASS;
            }
            if (hand == InteractionHand.MAIN_HAND || player.getMainHandItem().isEmpty()) {
                fix((ServerPlayer) player, d, pos, player.getItemInHand(hand), hand);
            }
            return InteractionResult.SUCCESS;
        });
    }

    /**
     * The crack somebody points at: the very block under the crosshair, or the one whose mark is under it. The mark is in the
     * middle of the block: on a ceiling, or on a wall seen from the side, the line of sight meets the glass beside it first.
     */
    static @Nullable BlockPos aimed(Player player, Set<BlockPos> cracks, double reach, @Nullable BlockPos hit, double slack) {
        if (cracks.isEmpty()) {
            return null;
        }
        if (hit != null && cracks.contains(hit)) {
            return hit.immutable();
        }
        Level level = player.level();
        if (hit != null && isUsed(level.getBlockState(hit))) {
            return null;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        BlockPos best = null;
        double least = slack;
        for (BlockPos c : cracks) {
            Vec3 to = Vec3.atCenterOf(c).subtract(eye);
            double along = to.dot(look);
            if (along <= 0.0 || to.lengthSqr() > reach * reach) {
                continue;
            }
            double off = to.subtract(look.scale(along)).length();
            if (off < least && inSight(player, c, hit)) {
                least = off;
                best = c.immutable();
            }
        }
        return best;
    }

    /** Doors, chests and the like do their own thing when they are clicked. */
    private static boolean isUsed(BlockState state) {
        return state.hasBlockEntity() || state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS) || state.is(BlockTags.BUTTONS) || state.is(BlockTags.BEDS)
                || state.is(BlockTags.FENCE_GATES) || state.getBlock() instanceof LeverBlock;
    }

    /** Nothing between the eyes and a crack but the blocks that touch it. */
    private static boolean inSight(Player player, BlockPos crack, @Nullable BlockPos hit) {
        BlockPos first = hit;
        if (first == null) {
            HitResult r = player.level().clip(new ClipContext(player.getEyePosition(), Vec3.atCenterOf(crack), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            if (!(r instanceof BlockHitResult b) || r.getType() == HitResult.Type.MISS) {
                return true;
            }
            first = b.getBlockPos();
        }
        return Math.abs(first.getX() - crack.getX()) <= 1 && Math.abs(first.getY() - crack.getY()) <= 1 && Math.abs(first.getZ() - crack.getZ()) <= 1;
    }

    /** The gun aimed at a crack too far for a hand, or at nothing solid. Returns true if it worked on one. */
    public static boolean spray(ServerPlayer p, ItemStack gun, InteractionHand hand) {
        ServerLevel level = p.level();
        AbyssData d = AbyssData.get(level.getServer());
        if (level.dimension() != Abyss.DIMENSION || !d.phase.under()) {
            return false;
        }
        BlockPos pos = aimed(p, d.cracks.keySet(), GUN_REACH, null, ON_THE_MARK + 0.15);
        if (pos == null) {
            return false;
        }
        fix(p, d, pos, gun, hand);
        return true;
    }

    /** The foam on its way from the gun to where it lands (when it is not under one's nose). */
    private static void jet(ServerLevel level, ServerPlayer p, Vec3 at) {
        Vec3 from = p.getEyePosition().add(p.getLookAngle().scale(0.8)).add(0.0, -0.25, 0.0);
        Vec3 way = at.subtract(from);
        double far = way.length();
        for (double t = 0.6; t < far - 0.4; t += 0.45) {
            Vec3 v = from.add(way.scale(t / far));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.SCHIUMA.defaultBlockState()), v.x, v.y, v.z, 1, 0.03, 0.03, 0.03, 0.0);
        }
    }

    /** A bit of work on a crack. */
    static void fix(ServerPlayer p, AbyssData d, BlockPos pos, ItemStack tool, InteractionHand hand) {
        AbyssData.Crack c = d.cracks.get(pos);
        if (c == null) {
            return;
        }
        ServerLevel level = p.level();
        WORKED.put(p.getUUID(), (long) level.getServer().getTickCount());
        boolean gun = tool.is(ModItems.SIGILLANTE);
        c.progress -= gun ? BY_GUN : BY_HAND;
        p.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        Vec3 at = Vec3.atCenterOf(pos);
        Vec3 near = p.getEyePosition().subtract(at).normalize().scale(0.6).add(at);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.SCHIUMA.defaultBlockState()), near.x, near.y, near.z, gun ? 10 : 4, 0.18, 0.18, 0.18, 0.02);
        Abyss.sound(level, pos, ModSounds.FOAM, gun ? 0.9F : 0.5F, 0.9F + level.getRandom().nextFloat() * 0.25F);
        if (gun) {
            jet(level, p, at);
            tool.hurtAndBreak(1, p, hand.asEquipmentSlot());
        }
        if (c.progress <= 0.0F) {
            d.cracks.remove(pos);
            Abyss.sound(level, pos, net.minecraft.sounds.SoundEvents.GLASS_PLACE, 1.0F, 1.2F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, 8, 0.4, 0.4, 0.4, 0.0);
        }
        d.changed();
    }

    /** The gun aimed at a hole: foam in it. Returns true if it closed one. */
    public static boolean plug(ServerPlayer p, ItemStack gun, InteractionHand hand) {
        ServerLevel level = p.level();
        AbyssData d = AbyssData.get(level.getServer());
        if (level.dimension() != Abyss.DIMENSION || !d.phase.under()) {
            return false;
        }
        Hull h = Abyss.hull(d);
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        BlockPos best = null;
        double bestAngle = 0.9;
        for (Hull.Opening o : h.openings) {
            Vec3 to = Vec3.atCenterOf(o.pos()).subtract(eye);
            double far = to.length();
            if (far > GUN_REACH) {
                continue;
            }
            // generous: a hole is a block wide, the nearest to the crosshair
            double cos = to.scale(1.0 / Math.max(far, 0.01)).dot(look);
            if (cos > bestAngle) {
                bestAngle = cos;
                best = o.pos();
            }
        }
        if (best == null || !level.getBlockState(best).canBeReplaced() || !level.getEntities(null, new net.minecraft.world.phys.AABB(best).deflate(0.05)).stream()
                .filter(e -> e.blocksBuilding && !e.isSpectator()).toList().isEmpty()) {
            return false;
        }
        level.setBlock(best, ModBlocks.SCHIUMA.defaultBlockState(), Hull.QUIET);
        Vec3 at = Vec3.atCenterOf(best);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.SCHIUMA.defaultBlockState()), at.x, at.y, at.z, 24, 0.45, 0.45, 0.45, 0.05);
        Abyss.sound(level, best, ModSounds.FOAM, 1.2F, 0.75F);
        jet(level, p, at);
        gun.hurtAndBreak(2, p, hand.asEquipmentSlot());
        return true;
    }
}
