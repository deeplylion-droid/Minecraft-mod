package com.prigioni.item;

import com.prigioni.defense.Guns;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The rifle: a shot every second along the look, up to {@link Guns#RIFLE_RANGE} blocks. */
public class RifleItem extends Item {
    public static final int COOLDOWN = 18;

    public RifleItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.getCooldowns().isOnCooldown(player.getItemInHand(hand))) {
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer sp) {
            Guns.playerShot(sp);
            player.getCooldowns().addCooldown(player.getItemInHand(hand), COOLDOWN);
        }
        return InteractionResult.SUCCESS;
    }
}
