package com.poliziotti.item;

import com.poliziotti.ModSounds;
import com.poliziotti.crime.Director;
import com.poliziotti.entity.Crook;
import com.poliziotti.net.Net;
import com.poliziotti.util.Fx;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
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

/**
 * The 1,000,000 € detective kit: a pulse that lights up, through the walls, every crook (red) and every villager
 * that could turn bad (yellow) within 48 blocks, for 10 seconds. Once every 30 seconds.
 */
public class ScannerItem extends Item {
    public static final double RANGE = 48.0;
    public static final int GLOW_TICKS = 200;
    public static final int COOLDOWN = 600;

    public ScannerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer cop) {
            cop.getCooldowns().addCooldown(stack, COOLDOWN);
            server.playSound(null, cop.getX(), cop.getY(), cop.getZ(), ModSounds.SCANNER_PULSE, SoundSource.PLAYERS, 1.2F, 1.0F);
            Fx.send(server, Fx.SCAN, cop, (float) RANGE);
            List<Integer> crooks = new ArrayList<>();
            List<Integer> suspects = new ArrayList<>();
            for (Villager v : server.getEntitiesOfClass(Villager.class, cop.getBoundingBox().inflate(RANGE))) {
                if (v instanceof Crook c) {
                    if (!c.isCaught()) {
                        crooks.add(c.getId());
                    }
                } else if (Director.suspect(server, v)) {
                    suspects.add(v.getId());
                }
            }
            if (ServerPlayNetworking.canSend(cop, Net.Scan.TYPE)) {
                ServerPlayNetworking.send(cop, new Net.Scan(crooks, suspects, GLOW_TICKS));
            }
            cop.sendOverlayMessage(Component.translatable("poliziotti.msg.scan", crooks.size(), suspects.size()).withStyle(ChatFormatting.RED));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 20;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.SPYGLASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.poliziotti.crime_scanner.tip").withStyle(ChatFormatting.GRAY));
    }
}
