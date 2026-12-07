package com.natale.item;

import com.natale.power.Naughtiness;
import com.natale.role.ModData;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Santa's naughty list. Right click on an elf: written in (ten minutes) or forgiven. Right click in the
 * air: who is on the list now.
 */
public class NaughtyListItem extends Item {
    public NaughtyListItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player victim) || !ModData.isSanta(player)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer santa && victim instanceof ServerPlayer elf) {
            Naughtiness.toggle(santa, elf);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) {
            Naughtiness.read(sp);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("natale.list.tip").withStyle(ChatFormatting.GRAY));
    }
}
