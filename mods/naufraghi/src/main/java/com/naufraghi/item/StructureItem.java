package com.naufraghi.item;

import com.naufraghi.entity.Structure;
import com.naufraghi.entity.Structures;
import com.naufraghi.raft.RaftAim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A structure taken back as an item: right click on the ground or on a raft tile to set it down again. */
public class StructureItem extends Item {
    private final String kind;

    public StructureItem(String kind, Item.Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getClickedFace() != Direction.UP || ctx.getPlayer() == null) {
            return InteractionResult.PASS;
        }
        BlockPos above = ctx.getClickedPos().above();
        Vec3 pos = new Vec3(ctx.getClickLocation().x, ctx.getClickLocation().y, ctx.getClickLocation().z);
        return this.place(ctx.getLevel(), ctx.getPlayer(), ctx.getHand(), pos, above);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        RaftAim.Aim aim = RaftAim.aim(player, 5.0, true);
        if (aim == null) {
            return InteractionResult.PASS;
        }
        return this.place(level, player, hand, aim.centre(), null);
    }

    private InteractionResult place(Level level, Player player, InteractionHand hand, Vec3 pos, BlockPos block) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        if (!level.getEntitiesOfClass(Structure.class, new AABB(pos, pos).inflate(0.45, 0.5, 0.45)).isEmpty()) {
            player.sendOverlayMessage(Component.translatable("naufraghi.structure.occupied"));
            return InteractionResult.FAIL;
        }
        if (block != null && !level.getBlockState(block).canBeReplaced()) {
            return InteractionResult.FAIL;
        }
        if (Structures.create(this.kind, server, pos, player.getYRot() + 180.0F) == null) {
            return InteractionResult.FAIL;
        }
        server.playSound(null, pos.x, pos.y, pos.z, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
        if (!player.isCreative()) {
            player.getItemInHand(hand).shrink(1);
        }
        return InteractionResult.SUCCESS;
    }
}
