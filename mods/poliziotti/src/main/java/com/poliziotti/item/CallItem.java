package com.poliziotti.item;

import com.poliziotti.ModSounds;
import com.poliziotti.entity.Crook;
import com.poliziotti.role.Tier;
import com.poliziotti.server.Pets;
import com.poliziotti.util.Fx;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * The whistle (1 €): every crook within 16 blocks jumps and stops for a moment, then laughs; it also calls the
 * chicken. The megaphone (1,000,000 €): "STOP! POLICE!" over your head; the crooks within 24 blocks are slowed
 * and one in three gives up. While you hold the megaphone, what you write in chat is shouted too.
 */
public class CallItem extends Item {
    private final Tier tier;

    public CallItem(Properties properties, Tier tier) {
        super(properties);
        this.tier = tier;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer cop) {
            if (this.tier.rich()) {
                this.megaphone(server, cop);
            } else {
                this.whistle(server, cop);
            }
            player.getCooldowns().addCooldown(stack, this.tier.rich() ? 100 : 30);
        }
        return InteractionResult.CONSUME;
    }

    private void whistle(ServerLevel level, ServerPlayer cop) {
        level.playSound(null, cop.getX(), cop.getY(), cop.getZ(), ModSounds.WHISTLE, SoundSource.PLAYERS, 3.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        for (Crook c : level.getEntitiesOfClass(Crook.class, cop.getBoundingBox().inflate(16.0), c -> !c.isCaught() && !c.isDisguised())) {
            c.startle(level);
            if (level.getRandom().nextBoolean()) {
                c.laugh(level, cop);
                Fx.say(c, "poliziotti.say.whistle", 3, 40, Fx.STYLE_LAUGH);
            }
        }
        Pets.call(level, cop, false);
    }

    private void megaphone(ServerLevel level, ServerPlayer cop) {
        level.playSound(null, cop.getX(), cop.getY(), cop.getZ(), ModSounds.MEGAPHONE, SoundSource.PLAYERS, 4.0F, 1.0F);
        Fx.send(level, Fx.SHOUT, cop, 24.0F);
        Fx.say(cop, "poliziotti.say.shout", 4, 60, Fx.STYLE_SHOUT);
        for (Crook c : level.getEntitiesOfClass(Crook.class, cop.getBoundingBox().inflate(24.0), c -> !c.isCaught())) {
            c.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1, false, true));
            c.startle(level);
            if (!c.isDisguised() && level.getRandom().nextFloat() < 0.35F) {
                c.surrender(level, Crook.SURRENDER_TICKS);
            }
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return this.tier.rich() ? 30 : 16;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.TOOT_HORN;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(this.tier.rich() ? "item.poliziotti.megaphone.tip" : "item.poliziotti.whistle.tip").withStyle(ChatFormatting.GRAY));
    }
}
