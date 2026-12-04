package com.naufraghi.item;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.Flare;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The flare pistol of the Speranza: right click fires a signal flare from the inventory, high into the sky. */
public class FlareGunItem extends Item {
    public FlareGunItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack gun = player.getItemInHand(hand);
        ItemStack ammo = ItemStack.EMPTY;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ModItems.FLARE)) {
                ammo = s;
                break;
            }
        }
        if (ammo.isEmpty() && !player.isCreative()) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("naufraghi.flare.none"));
            }
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            Flare.shoot(server, player);
            player.setAttached(com.naufraghi.data.ModData.FIRED, server.getGameTime());
            if (!player.isCreative()) {
                ammo.shrink(1);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.FLARE_SHOT, SoundSource.PLAYERS, 4.0F, 1.0F);
        }
        player.getCooldowns().addCooldown(gun, 30);
        return InteractionResult.SUCCESS;
    }
}
