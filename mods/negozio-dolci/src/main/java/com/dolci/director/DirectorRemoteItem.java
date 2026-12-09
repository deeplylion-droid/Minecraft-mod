package com.dolci.director;

import com.dolci.registry.ModSounds;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The director's remote. The first player who uses it becomes the director, and from then on it works only
 * for them. A click opens the buttons of the plot twists.
 */
public class DirectorRemoteItem extends Item {
    public DirectorRemoteItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        ServerPlayer sp = (ServerPlayer) player;
        DirectorData data = DirectorData.get(sp.server);
        if (data.owner() == null) {
            data.setOwner(sp);
            sp.displayClientMessage(Component.translatable("dolci.director.claimed").withStyle(ChatFormatting.GOLD), false);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.FANFARE.get(), SoundSource.PLAYERS, 0.6F, 1.2F);
        }
        if (!data.isDirector(sp)) {
            sp.displayClientMessage(Component.translatable("dolci.director.not_yours", data.ownerName()).withStyle(ChatFormatting.RED), true);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6F, 1.0F);
            return InteractionResultHolder.fail(stack);
        }
        stack.getOrCreateTag().putString("Director", sp.getName().getString());
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.REMOTE_CLICK.get(), SoundSource.PLAYERS, 0.5F, 1.0F);
        Scenes.openFor(sp);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains("Director");
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        if (stack.hasTag() && stack.getTag().contains("Director")) {
            lines.add(Component.translatable("item.dolci.director_remote.owner", stack.getTag().getString("Director"))
                    .withStyle(ChatFormatting.GOLD));
        }
        lines.add(Component.translatable("item.dolci.director_remote.desc").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
