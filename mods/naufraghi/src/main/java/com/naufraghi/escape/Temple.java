package com.naufraghi.escape;

import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.block.PearlSocketBlock;
import com.naufraghi.entity.Relic;
import com.naufraghi.entity.Shark;
import com.naufraghi.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * The sunken temple at the bottom of the atoll's blue hole: three pearls in the three sockets of its
 * façade open the seal (the stones sink row by row); inside, the relic floats over its altar. Who takes
 * it wakes the temple's guardian.
 */
public final class Temple {
    private Temple() {
    }

    /** How far round a socket the other sockets and the seal are looked for. */
    private static final int REACH = 6;
    /** Ticks between two rows of the seal going down. */
    private static final int ROW_EVERY = 12;

    private record Opening(ServerLevel level, List<BlockPos> stones, long start) {
    }

    private static final List<Opening> OPENING = new ArrayList<>();

    public static void socketFilled(ServerLevel level, BlockPos pos) {
        int sockets = 0;
        int filled = 0;
        List<BlockPos> stones = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-REACH, -REACH, -REACH), pos.offset(REACH, REACH, REACH))) {
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.PEARL_SOCKET)) {
                sockets++;
                if (s.getValue(PearlSocketBlock.FILLED)) {
                    filled++;
                }
            } else if (s.is(ModBlocks.TEMPLE_SEAL)) {
                stones.add(p.immutable());
            }
        }
        Naufraghi.LOGGER.info("A pearl in a socket of the temple at {}: {} of {} filled, {} seal stones", pos.toShortString(), filled, sockets, stones.size());
        if (filled < sockets || sockets < 3 || stones.isEmpty()) {
            return;
        }
        // the top row first
        stones.sort(Comparator.comparingInt((BlockPos b) -> b.getY()).reversed());
        OPENING.add(new Opening(level, stones, level.getGameTime()));
        level.playSound(null, pos, ModSounds.SEAL_OPEN, SoundSource.BLOCKS, 3.0F, 1.0F);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(Vec3.atCenterOf(pos)) < 64 * 64) {
                com.naufraghi.net.Net.shake(p, 18, 0.6F);
            }
        }
    }

    public static void tick() {
        Iterator<Opening> it = OPENING.iterator();
        while (it.hasNext()) {
            Opening o = it.next();
            long age = o.level().getGameTime() - o.start();
            if (age < 20 || age % ROW_EVERY != 0) {
                continue;
            }
            if (o.stones().isEmpty()) {
                it.remove();
                continue;
            }
            int y = o.stones().get(0).getY();
            BlockPos row = o.stones().get(0);
            Iterator<BlockPos> st = o.stones().iterator();
            while (st.hasNext()) {
                BlockPos p = st.next();
                if (p.getY() != y) {
                    break;
                }
                row = p;
                BlockState was = o.level().getBlockState(p);
                if (was.is(ModBlocks.TEMPLE_SEAL)) {
                    o.level().setBlock(p, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                    o.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, was), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                            24, 0.4, 0.4, 0.4, 0.1);
                    o.level().sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 12, 0.4, 0.3, 0.4, 0.05);
                }
                st.remove();
            }
            o.level().playSound(null, row, ModSounds.SEAL_GRIND,
                    SoundSource.BLOCKS, 2.0F, 0.8F + o.level().getRandom().nextFloat() * 0.2F);
        }
    }

    /** The relic is taken: the blade to who took it, the temple's guardian awake. */
    public static void takeRelic(ServerPlayer player, Relic relic) {
        ServerLevel level = (ServerLevel) player.level();
        ItemStack blade = new ItemStack(ModItems.TIDE_BLADE);
        if (!player.getInventory().add(blade)) {
            player.drop(blade, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        relic.discard();
        level.playSound(null, relic.getX(), relic.getY(), relic.getZ(), ModSounds.RELIC_TAKE, SoundSource.PLAYERS, 3.0F, 1.0F);
        level.sendParticles(ParticleTypes.NAUTILUS, relic.getX(), relic.getY() + 0.5, relic.getZ(), 80, 1.0, 1.0, 1.0, 1.2);
        level.sendParticles(ParticleTypes.GLOW, relic.getX(), relic.getY() + 0.5, relic.getZ(), 40, 0.6, 0.8, 0.6, 0.1);
        EscapeData data = EscapeData.get(level.getServer());
        data.relic = true;
        data.setDirty();
        Naufraghi.LOGGER.info("{} took the tide blade", player.getName().getString());
        Escape.tobiaSays(level, com.naufraghi.tobia.Pictos.relicTaken(), com.naufraghi.entity.Tobia.NOD);
        for (ServerPlayer p : level.players()) {
            if (p.distanceTo(player) < 48) {
                com.naufraghi.net.Net.shake(p, 30, 0.9F);
            }
        }
        BlockPos guard = relic.guardSpot();
        Vec3 at = guard != null ? Vec3.atCenterOf(guard) : relic.position().add(0, 12, 0);
        Shark shark = com.naufraghi.raft.SharkSpawner.spawn(level, at, player.getYRot() + 180.0F);
        if (shark != null) {
            shark.guard(player);
            Naufraghi.LOGGER.info("The temple's guardian wakes at {}", BlockPos.containing(at).toShortString());
        }
    }

    public static @Nullable Relic nearestRelic(Player p, double r) {
        Relic best = null;
        for (Relic rel : p.level().getEntitiesOfClass(Relic.class, p.getBoundingBox().inflate(r))) {
            if (best == null || rel.distanceTo(p) < best.distanceTo(p)) {
                best = rel;
            }
        }
        return best;
    }
}
