package com.poliziotti.item;

import com.poliziotti.crime.Director;
import com.poliziotti.entity.Crook;
import com.poliziotti.server.Gadgets;
import com.poliziotti.util.Fx;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/**
 * The 1 € detective kit: hold right click on a villager (6 blocks) for two seconds and the glass says what it
 * thinks: guilty, suspicious or innocent. It is right four times out of five (only you see the answer, and it
 * keeps the same idea for two minutes).
 */
public class MagnifierItem extends Item {
    public static final double RANGE = 6.0;
    public static final int LOOK_TICKS = 40;

    public MagnifierItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return LOOK_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.SPYGLASS;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (level instanceof ServerLevel server && user instanceof ServerPlayer cop) {
            cop.getCooldowns().addCooldown(stack, 20);
            EntityHitResult hit = Gadgets.aim(cop, RANGE, e -> e instanceof Villager);
            if (hit == null) {
                cop.sendOverlayMessage(Component.translatable("poliziotti.msg.magnifier_nobody"));
                return stack;
            }
            Villager v = (Villager) hit.getEntity();
            int verdict = verdict(server, v);
            String key = verdict == 2 ? "poliziotti.say.guilty" : verdict == 1 ? "poliziotti.say.suspicious" : "poliziotti.say.innocent";
            int style = verdict == 2 ? Fx.STYLE_GUILTY : verdict == 1 ? Fx.STYLE_SAY : Fx.STYLE_INNOCENT;
            Fx.sayTo(cop, v, key + "." + server.getRandom().nextInt(3), 80, style);
            server.playSound(null, cop.getX(), cop.getY(), cop.getZ(), verdict == 2 ? SoundEvents.NOTE_BLOCK_BASS.value() : SoundEvents.NOTE_BLOCK_BELL.value(),
                    SoundSource.PLAYERS, 0.8F, verdict == 2 ? 0.6F : 1.4F);
        }
        return stack;
    }

    /** 2 guilty, 1 suspicious, 0 innocent: right four times out of five, the same for two minutes. */
    public static int verdict(ServerLevel level, Villager v) {
        long window = level.getGameTime() / 2400;
        RandomSource r = RandomSource.create(v.getUUID().getLeastSignificantBits() ^ window * 31L);
        float roll = r.nextFloat();
        if (v instanceof Crook) {
            return roll < 0.8F ? 2 : roll < 0.9F ? 1 : 0;
        }
        if (Director.suspect(level, v)) {
            return roll < 0.5F ? 1 : roll < 0.65F ? 2 : 0;
        }
        return roll < 0.8F ? 0 : roll < 0.95F ? 1 : 2;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.poliziotti.magnifying_glass.tip").withStyle(ChatFormatting.GRAY));
    }
}
