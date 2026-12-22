package com.ondate.ai;

import com.ondate.scenario.Scenario;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The weak blocks the mobs are breaking: the cracks grow (the same crack animation a player sees when he
 * digs), the blows are heard (the zombie's bang on wooden doors), and with several mobs on the same block it
 * goes faster. A crack nobody hits for a few seconds heals.
 */
public final class Breaker {
    private Breaker() {
    }

    /** A crack heals after these ticks without blows. */
    private static final int HEAL_TICKS = 100;

    private static final class Crack {
        final int id;
        float progress;
        long lastHit;
        int stage = -1;

        Crack(int id) {
            this.id = id;
        }
    }

    private static final Map<BlockPos, Crack> CRACKS = new HashMap<>();
    private static final Map<Mob, Long> LAST_BLOW = new java.util.WeakHashMap<>();

    /** The id of a block's crack for the clients (negative, so it never meets a player's id). */
    private static int crackId(BlockPos pos) {
        return -1 - (pos.hashCode() & 0x3FFFFFFF);
    }

    /**
     * One tick of a mob working on a block. Returns true when the block breaks. {@code speed} multiplies the
     * scenario's time (the group's "scasso").
     */
    public static boolean work(ServerLevel level, Mob mob, BlockPos pos, Scenario scenario, float speed) {
        BlockState state = level.getBlockState(pos);
        float seconds = scenario.breakSeconds(state);
        if (seconds < 0.0F || speed <= 0.0F) {
            return false;
        }
        BlockPos key = pos.immutable();
        Crack crack = CRACKS.computeIfAbsent(key, p -> new Crack(crackId(p)));
        long now = level.getGameTime();
        crack.progress += seconds <= 0.0F ? 1.0F : speed / (seconds * 20.0F);
        crack.lastHit = now;
        Long last = LAST_BLOW.get(mob);
        int every = 10 + Math.floorMod(mob.getId(), 7);
        if (last == null || now - last >= every) {
            LAST_BLOW.put(mob, now);
            blow(level, mob, key, state);
        }
        if (crack.progress >= 1.0F) {
            level.destroyBlockProgress(crack.id, key, -1);
            CRACKS.remove(key);
            smash(level, mob, key, state, scenario.dropBlocks());
            return true;
        }
        int stage = Math.min(9, (int) (crack.progress * 10.0F));
        if (stage != crack.stage) {
            crack.stage = stage;
            level.destroyBlockProgress(crack.id, key, stage);
        }
        return false;
    }

    /** A blow on the block: the arm, the sound, a few chips. */
    private static void blow(ServerLevel level, Mob mob, BlockPos pos, BlockState state) {
        mob.swingForAttack(InteractionHand.MAIN_HAND);
        if (state.getBlock() instanceof DoorBlock && state.is(net.minecraft.tags.BlockTags.WOODEN_DOORS)) {
            // the zombie's bang on a wooden door
            level.levelEvent(1019, pos, 0);
        } else {
            SoundType sound = state.getSoundType();
            level.playSound(null, pos, sound.getHitSound(), SoundSource.HOSTILE, Math.max(0.6F, sound.getVolume()) * 1.4F,
                    sound.getPitch() * (0.6F + level.getRandom().nextFloat() * 0.2F));
        }
        Vec3 c = Vec3.atCenterOf(pos);
        Vec3 toMob = mob.position().add(0, mob.getBbHeight() * 0.5, 0).subtract(c);
        Vec3 face = toMob.lengthSqr() < 1.0E-4 ? Vec3.ZERO : toMob.normalize().scale(0.55);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), c.x + face.x, c.y + face.y, c.z + face.z, 6, 0.25, 0.25, 0.25,
                0.08);
    }

    /** The block gives way. */
    public static void smash(ServerLevel level, Mob mob, BlockPos pos, BlockState state, boolean drop) {
        if (state.getBlock() instanceof DoorBlock && state.is(net.minecraft.tags.BlockTags.WOODEN_DOORS)) {
            // the wooden door bursts open like when a zombie breaks it
            level.levelEvent(1021, pos, 0);
        }
        level.destroyBlock(pos, drop, mob);
        if (state.getSoundType() == SoundType.GLASS) {
            level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.0F, 0.9F);
        }
    }

    /** Breaks a block at once (the boss): no crack, only the burst. */
    public static void crush(ServerLevel level, Mob mob, BlockPos pos, boolean drop) {
        BlockState state = level.getBlockState(pos);
        Crack crack = CRACKS.remove(pos);
        if (crack != null) {
            level.destroyBlockProgress(crack.id, pos, -1);
        }
        level.levelEvent(2001, pos, Block.getId(state));
        smash(level, mob, pos, state, drop);
    }

    /** Heals the cracks nobody hit for a while. */
    public static void tick(ServerLevel level) {
        if (CRACKS.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        Iterator<Map.Entry<BlockPos, Crack>> it = CRACKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Crack> e = it.next();
            Crack c = e.getValue();
            boolean gone = level.getBlockState(e.getKey()).isAir();
            if (gone || now - c.lastHit > HEAL_TICKS || now < c.lastHit) {
                level.destroyBlockProgress(c.id, e.getKey(), -1);
                it.remove();
            }
        }
    }

    /** All the cracks away (end of a game). */
    public static void clear(ServerLevel level) {
        for (Map.Entry<BlockPos, Crack> e : CRACKS.entrySet()) {
            level.destroyBlockProgress(e.getValue().id, e.getKey(), -1);
        }
        CRACKS.clear();
        LAST_BLOW.clear();
    }

    public static void forget() {
        CRACKS.clear();
        LAST_BLOW.clear();
    }
}
