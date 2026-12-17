package com.prigioni.item;

import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.prison.Money;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A banknote: a director puts it in the prison's safe with a right click (the whole stack). Bribes are allowed. */
public class BanknoteItem extends Item {
    public final long value;

    public BanknoteItem(Item.Properties properties, long value) {
        super(properties);
        this.value = value;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) {
            deposit(sp, player.getItemInHand(hand));
        }
        return InteractionResult.SUCCESS;
    }

    public static void deposit(ServerPlayer player, ItemStack stack) {
        Side side = ModData.directorSide(player);
        if (side == null) {
            player.sendOverlayMessage(Component.translatable("prigioni.money.not_director").withStyle(ChatFormatting.RED));
            return;
        }
        if (!(stack.getItem() instanceof BanknoteItem note)) {
            return;
        }
        long sum = note.value * stack.getCount();
        stack.setCount(0);
        Money.add(player.level().getServer(), side, sum, false);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.CASH, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable("prigioni.money.deposited", Money.format(sum)).withStyle(ChatFormatting.GREEN));
    }
}
