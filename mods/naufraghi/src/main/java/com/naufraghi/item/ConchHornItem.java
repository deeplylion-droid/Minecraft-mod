package com.naufraghi.item;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.Tobia;
import com.naufraghi.net.Net;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/**
 * The conch horn: blow it (right click) and the whole island hears it; for twenty seconds the
 * other castaways see on their screen where you are. Tobia whistles back.
 */
public class ConchHornItem extends Item {
    public ConchHornItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TOOT_HORN;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 50;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.CONCH_HORN, SoundSource.PLAYERS, 6.0F, 1.0F);
            Net.Ping ping = new Net.Ping(sp.getGameProfile().name(), sp.getX(), sp.getY(), sp.getZ());
            for (ServerPlayer other : server.players()) {
                if (other != sp) {
                    Net.send(other, ping);
                }
            }
            Tobia tobia = Tobia.find(server);
            if (tobia != null && tobia.distanceToSqr(sp) < 96.0 * 96.0 && tobia.distanceToSqr(sp) > 6.0 * 6.0) {
                tobia.whistleBack(sp);
            }
        }
        player.getCooldowns().addCooldown(stack, 140);
        return InteractionResult.CONSUME;
    }
}
