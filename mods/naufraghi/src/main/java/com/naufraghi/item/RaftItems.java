package com.naufraghi.item;

import com.naufraghi.ModSounds;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.entity.Raft;
import com.naufraghi.raft.RaftAim;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The items that build, cover, repair and push the raft. */
public final class RaftItems {
    private RaftItems() {
    }

    /** Bound logs: right click on the water next to the raft to add a tile there. */
    public static class BoundLogs extends Item {
        public BoundLogs(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            RaftAim.Aim aim = RaftAim.aim(player, 5.0, false);
            if (aim == null) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("naufraghi.raft.no_spot"));
                }
                return InteractionResult.PASS;
            }
            if (level instanceof ServerLevel server) {
                aim.raft().addTile(aim.x(), aim.z(), Raft.LOG);
                Vec3 c = aim.centre();
                server.playSound(null, c.x, c.y, c.z, ModSounds.RAFT_BUILD, SoundSource.BLOCKS, 1.0F, 0.95F + server.getRandom().nextFloat() * 0.1F);
                if (!player.isCreative()) {
                    player.getItemInHand(hand).shrink(1);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Deck planks: right click on a tile of bare logs to cover it (sturdier: the shark bites it half as hard). */
    public static class DeckPlanks extends Item {
        public DeckPlanks(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            RaftAim.Aim aim = RaftAim.aim(player, 5.0, true);
            if (aim == null) {
                return InteractionResult.PASS;
            }
            int[] t = aim.raft().tiles().get(Raft.key(aim.x(), aim.z()));
            if (t == null || t[0] == Raft.PLANKS) {
                return InteractionResult.PASS;
            }
            if (level instanceof ServerLevel server) {
                aim.raft().setTile(aim.x(), aim.z(), Raft.PLANKS, Raft.PLANKS_HP);
                Vec3 c = aim.centre();
                server.playSound(null, c.x, c.y, c.z, ModSounds.RAFT_BUILD, SoundSource.BLOCKS, 1.0F, 1.15F);
                if (!player.isCreative()) {
                    player.getItemInHand(hand).shrink(1);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** The hammer: right click repairs the tile you look at (a palm plank each time); crouching, it takes the tile apart. */
    public static class Hammer extends Item {
        public Hammer(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            RaftAim.Aim aim = RaftAim.aim(player, 5.0, true);
            if (aim == null) {
                return InteractionResult.PASS;
            }
            if (!(level instanceof ServerLevel server)) {
                return InteractionResult.SUCCESS;
            }
            Raft raft = aim.raft();
            int[] t = raft.tiles().get(Raft.key(aim.x(), aim.z()));
            if (t == null) {
                return InteractionResult.PASS;
            }
            Vec3 c = aim.centre();
            ItemStack hammer = player.getItemInHand(hand);
            if (player.isShiftKeyDown()) {
                raft.damageTile(aim.x(), aim.z(), 10000);
                player.getInventory().placeItemBackInInventory(new ItemStack(t[0] == Raft.PLANKS ? ModItems.DECK_PLANKS : ModItems.BOUND_LOGS),
                        net.minecraft.util.Prediction.SERVER_ONLY);
                hammer.hurtAndBreak(1, player, hand.asEquipmentSlot());
                return InteractionResult.SUCCESS;
            }
            int max = t[0] == Raft.PLANKS ? Raft.PLANKS_HP : Raft.LOG_HP;
            if (t[1] >= max) {
                player.sendOverlayMessage(Component.translatable("naufraghi.raft.intact"));
                return InteractionResult.SUCCESS;
            }
            if (!player.isCreative() && !takeOne(player, ModBlocks.PALM_PLANKS.asItem())) {
                player.sendOverlayMessage(Component.translatable("naufraghi.raft.need_plank"));
                return InteractionResult.SUCCESS;
            }
            raft.setTile(aim.x(), aim.z(), t[0], Math.min(max, t[1] + max / 2));
            server.playSound(null, c.x, c.y, c.z, ModSounds.RAFT_REPAIR, SoundSource.BLOCKS, 1.0F, 1.0F);
            hammer.hurtAndBreak(1, player, hand.asEquipmentSlot());
            return InteractionResult.SUCCESS;
        }
    }

    static boolean takeOne(Player player, Item item) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }

    /** The paddle: on a raft, right click pushes it the way you look (more paddlers, more speed). */
    public static class Paddle extends Item {
        public Paddle(Item.Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            Raft raft = RaftAim.standingOn(player);
            if (raft == null) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("naufraghi.paddle.no_raft"));
                }
                return InteractionResult.PASS;
            }
            if (level instanceof ServerLevel server) {
                Vec3 look = player.getViewVector(1.0F);
                Vec3 dir = new Vec3(look.x, 0.0, look.z).normalize();
                raft.paddle(dir, Raft.PADDLE_PUSH);
                server.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.PADDLE_STROKE, SoundSource.PLAYERS, 0.9F,
                        0.9F + server.getRandom().nextFloat() * 0.2F);
                Vec3 side = player.position().add(-dir.z * 0.8, 0.1, dir.x * 0.8);
                server.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, side.x, raft.getY() + 0.05, side.z, 10, 0.2, 0.05, 0.2, 0.1);
                player.getCooldowns().addCooldown(player.getItemInHand(hand), 8);
                player.getItemInHand(hand).hurtAndBreak(1, player, hand.asEquipmentSlot());
            }
            return InteractionResult.SUCCESS;
        }
    }
}
