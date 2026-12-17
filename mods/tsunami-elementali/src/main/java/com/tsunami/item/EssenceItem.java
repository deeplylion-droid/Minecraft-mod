package com.tsunami.item;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.game.Game;
import com.tsunami.game.TsunamiData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** An essence as an item (from a chest or a command): a right click puts it in the team's bank. */
public class EssenceItem extends Item {
    public final Element element;

    public EssenceItem(Element element, Properties properties) {
        super(properties);
        this.element = element;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel sl) {
            ItemStack stack = player.getItemInHand(hand);
            TsunamiData d = TsunamiData.get(sl.getServer());
            int n = com.tsunami.bunker.Boosts.essence(d, stack.getCount());
            d.bank[this.element.ordinal()] += n;
            d.earned[this.element.ordinal()] += n;
            d.changed();
            stack.shrink(stack.getCount());
            Game.syncTeam(sl.getServer());
            sl.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ESSENCE, SoundSource.PLAYERS, 0.8F, 1.0F);
            player.sendOverlayMessage(Component.translatable("tsunami.essence.got", this.element.amount(n), d.bank[this.element.ordinal()]));
        }
        return InteractionResult.SUCCESS;
    }
}
