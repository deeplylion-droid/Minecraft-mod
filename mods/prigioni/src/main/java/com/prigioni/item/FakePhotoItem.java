package com.prigioni.item;

import com.prigioni.event.Riots;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** A doctored photo of a feast "in the other prison": shown to the rival's prisoners, it makes them furious. */
public class FakePhotoItem extends Item {
    public FakePhotoItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp && Riots.showPhoto(sp)) {
            player.getItemInHand(hand).shrink(1);
            return InteractionResult.SUCCESS;
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }
}
