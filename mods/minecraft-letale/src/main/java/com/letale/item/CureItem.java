package com.letale.item;

import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.util.Fx;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** The cures: used (held for a moment) only when there is something to cure. */
public class CureItem extends Item {
    public enum Kind {
        /** Leaves pressed on the wound: stops the bleeding. */
        POULTICE,
        /** A bandage: stops the bleeding and pulls the splinters out. */
        BANDAGE,
        /** A splint on the broken leg: it heals in half a minute. */
        SPLINT,
        /** The serum: cures the zombie infection, the fever and the food poisoning. */
        SERUM
    }

    private final Kind kind;

    public CureItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    private boolean needed(LivingEntity e) {
        return switch (this.kind) {
            case POULTICE -> e.hasEffect(ModEffects.BLEEDING);
            case BANDAGE -> e.hasEffect(ModEffects.BLEEDING) || e.hasEffect(ModEffects.SPLINTERS) || e.hasEffect(ModEffects.CALLUSES);
            case SPLINT -> e.hasEffect(ModEffects.BROKEN_LEG);
            case SERUM -> e.hasEffect(ModEffects.INFECTION) || e.hasEffect(ModEffects.FEVER) || e.hasEffect(ModEffects.FOOD_POISONING);
        };
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!this.needed(player)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("letale.cure.not_needed").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof ServerPlayer p) {
            switch (this.kind) {
                case POULTICE -> p.removeEffect(ModEffects.BLEEDING);
                case BANDAGE -> {
                    p.removeEffect(ModEffects.BLEEDING);
                    if (p.hasEffect(ModEffects.SPLINTERS)) {
                        p.removeEffect(ModEffects.SPLINTERS);
                        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SPLINTER, SoundSource.PLAYERS, 0.6F, 1.6F);
                    }
                    // the bandage on the calloused hands
                    p.removeEffect(ModEffects.CALLUSES);
                }
                case SPLINT -> {
                    p.removeEffect(ModEffects.BROKEN_LEG);
                    p.addEffect(ModEffects.quiet(ModEffects.SPLINTED, 600, 0));
                }
                case SERUM -> {
                    p.removeEffect(ModEffects.INFECTION);
                    p.removeEffect(ModEffects.FEVER);
                    p.removeEffect(ModEffects.FOOD_POISONING);
                    Fx.send(p.level(), Fx.HEART, p, 0.0F);
                }
            }
            p.sendOverlayMessage(Component.translatable("letale.cure." + this.kind.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GREEN));
        }
        return super.finishUsingItem(stack, level, entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.letale." + this.kind.name().toLowerCase(java.util.Locale.ROOT) + ".tip").withStyle(ChatFormatting.GRAY));
    }
}
