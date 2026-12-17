package com.prigioni.item;

import java.util.function.Consumer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The director's phone: the apps (bus of prisoners, cameras, fire brigade, tip-off, prank calls...). */
public class PhoneItem extends Item {
    /** Set by the client: opens the phone screen. */
    public static Consumer<Player> CLIENT_OPEN = p -> { };

    public PhoneItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            CLIENT_OPEN.accept(player);
        } else {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), player.getSoundSource(), 0.3F, 1.8F);
        }
        return InteractionResult.SUCCESS;
    }
}
