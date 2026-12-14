package com.tsunami.item;

import com.tsunami.bunker.Bunker;
import com.tsunami.game.TsunamiData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** The bunker kit: used on the ground, the bunker builds itself there with its door towards the player. */
public class KitItem extends Item {
    public KitItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!(level instanceof ServerLevel sl) || ctx.getPlayer() == null) {
            return InteractionResult.SUCCESS;
        }
        TsunamiData d = TsunamiData.get(sl.getServer());
        if (d.bunker) {
            ctx.getPlayer().sendOverlayMessage(Component.translatable("tsunami.kit.already").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        if (sl.dimension() != Level.OVERWORLD) {
            ctx.getPlayer().sendOverlayMessage(Component.translatable("tsunami.kit.overworld").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        BlockPos at = ctx.getClickedPos().above();
        Direction facing = ctx.getHorizontalDirection().getOpposite();
        Bunker.create(sl, at, facing);
        ctx.getItemInHand().consume(1, ctx.getPlayer());
        return InteractionResult.SUCCESS;
    }
}
