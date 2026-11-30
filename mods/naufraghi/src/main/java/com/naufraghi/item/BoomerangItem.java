package com.naufraghi.item;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.Boomerang;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Right click throws the boomerang; it comes back to your hand. */
public class BoomerangItem extends Item {
    public BoomerangItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel sl) {
            Boomerang.throwFrom(sl, player, stack, hand);
            sl.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BOOMERANG_THROW, SoundSource.PLAYERS, 1.0F,
                    0.9F + sl.getRandom().nextFloat() * 0.2F);
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.hasInfiniteMaterials()) {
                stack.shrink(1);
            }
        }
        player.getCooldowns().addCooldown(stack, 10);
        return InteractionResult.SUCCESS;
    }
}
