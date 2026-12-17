package com.prigioni.item;

import com.prigioni.prison.Staff;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** A contract (guard, armed guard) or a turret: used on the ground of your own prison, it appears there. */
public class PlacerItem extends Item {
    public enum Kind {
        GUARD, ARMED_GUARD, TURRET
    }

    public final Kind kind;

    public PlacerItem(Item.Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() instanceof ServerPlayer sp) {
            if (Staff.place(sp, this.kind, context.getClickedPos().relative(context.getClickedFace()))) {
                context.getItemInHand().shrink(1);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }
}
