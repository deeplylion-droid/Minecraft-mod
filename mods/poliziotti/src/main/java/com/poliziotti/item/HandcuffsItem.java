package com.poliziotti.item;

import com.poliziotti.ModSounds;
import com.poliziotti.entity.Crook;
import com.poliziotti.role.Tier;
import com.poliziotti.server.Gadgets;
import com.poliziotti.util.Fx;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Handcuffs. The string ones only hold a crook that is down (stunned or with its hands up), fail one time in
 * three and give way after a minute or so; the golden ones also hold a crook that has taken a couple of
 * good hits, reach twice as far (right click in the air) and never give way.
 */
public class HandcuffsItem extends Item {
    public static final double RICH_REACH = 6.0;

    private final Tier tier;

    public HandcuffsItem(Properties properties, Tier tier) {
        super(properties);
        this.tier = tier;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Crook crook)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer cop && player.level() instanceof ServerLevel level && !player.getCooldowns().isOnCooldown(stack)) {
            this.tryCuff(level, cop, crook, stack);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!this.tier.rich()) {
            return InteractionResult.PASS;
        }
        EntityHitResult hit = Gadgets.aim(player, RICH_REACH, e -> e instanceof Crook c && !c.isCaught());
        if (hit == null) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer cop && level instanceof ServerLevel server) {
            this.tryCuff(server, cop, (Crook) hit.getEntity(), player.getItemInHand(hand));
        }
        return InteractionResult.SUCCESS;
    }

    private void tryCuff(ServerLevel level, ServerPlayer cop, Crook crook, ItemStack stack) {
        cop.getCooldowns().addCooldown(stack, 10);
        switch (crook.cuff(level, cop, this.tier)) {
            case DONE -> {
                level.playSound(null, crook.getX(), crook.getY(), crook.getZ(), this.tier.rich() ? ModSounds.CUFF_CLICK : ModSounds.STRING_TIE,
                        SoundSource.PLAYERS, 1.2F, 1.0F);
                level.playSound(null, cop.getX(), cop.getY(), cop.getZ(), this.tier.rich() ? ModSounds.ARREST_RICH : ModSounds.ARREST_POOR,
                        SoundSource.PLAYERS, 1.0F, 1.0F);
                Fx.send(level, Fx.ARREST, crook, this.tier.rich() ? 1.0F : 0.0F);
                cop.connection.send(new ClientboundSetTitlesAnimationPacket(4, 40, 12));
                cop.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(this.tier.rich() ? "poliziotti.title.arrest_rich"
                        : "poliziotti.title.arrest_poor").withStyle(this.tier.rich() ? ChatFormatting.GOLD : ChatFormatting.GRAY, ChatFormatting.BOLD)));
                cop.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("poliziotti.title.arrest_sub", crook.nicknameText(),
                        crook.crime().title()).withStyle(ChatFormatting.WHITE)));
                level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("poliziotti.msg.arrest_all", cop.getDisplayName(),
                        crook.nicknameText(), crook.crime().title()).withStyle(this.tier.rich() ? ChatFormatting.GOLD : ChatFormatting.GRAY), false);
                cop.sendSystemMessage(Component.translatable("poliziotti.msg.lead_hint").withStyle(ChatFormatting.DARK_GRAY));
            }
            case SNAPPED -> cop.sendOverlayMessage(Component.translatable("poliziotti.msg.cuff_snapped").withStyle(ChatFormatting.RED));
            case NOT_SUBDUED -> cop.sendOverlayMessage(Component.translatable(this.tier.rich() ? "poliziotti.msg.cuff_hint_rich"
                    : "poliziotti.msg.cuff_hint_poor").withStyle(ChatFormatting.YELLOW));
            case ALREADY -> {
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(this.tier.rich() ? "item.poliziotti.golden_handcuffs.tip" : "item.poliziotti.string_handcuffs.tip")
                .withStyle(ChatFormatting.GRAY));
    }
}
