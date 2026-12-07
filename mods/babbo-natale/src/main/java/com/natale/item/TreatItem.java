package com.natale.item;

import com.natale.effect.ModEffects;
import com.natale.role.ModData;
import com.natale.sound.ModSounds;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Gingerbread (Santa's favourite: Regeneration II for him) and hot chocolate (warms up: no frost for a minute). */
public class TreatItem extends Item {
    public enum Kind {
        GINGERBREAD, HOT_CHOCOLATE
    }

    public static final int WARMTH_TICKS = 1200;
    private final Kind kind;

    public TreatItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level instanceof ServerLevel server) {
            if (this.kind == Kind.GINGERBREAD && ModData.isSanta(entity)) {
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                if (entity instanceof ServerPlayer p) {
                    p.sendOverlayMessage(Component.translatable("natale.gingerbread.santa").withStyle(ChatFormatting.GOLD));
                }
            } else if (this.kind == Kind.HOT_CHOCOLATE) {
                entity.setTicksFrozen(0);
                entity.removeEffect(ModEffects.FROST);
                entity.addEffect(new MobEffectInstance(ModEffects.WARMTH, WARMTH_TICKS, 0));
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
                server.playSound(null, entity.getX(), entity.getY(), entity.getZ(), ModSounds.SLURP, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(this.kind == Kind.GINGERBREAD ? "natale.gingerbread.tip" : "natale.hot_chocolate.tip").withStyle(ChatFormatting.GRAY));
    }
}
