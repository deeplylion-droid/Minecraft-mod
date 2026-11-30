package com.naufraghi.survival;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.naufraghi.Naufraghi;
import com.naufraghi.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.level.Level;

/**
 * Rubbing something on the skin: aloe cools a burn ({@code cool} points at once, then it heals twice as
 * fast and the sun burns half as much for {@code aloeTicks}); coconut oil keeps the sun off for
 * {@code oilTicks}.
 */
public record SkinCareEffect(int cool, int aloeTicks, int oilTicks) implements ConsumeEffect {
    public static final MapCodec<SkinCareEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("cool", 0).forGetter(SkinCareEffect::cool),
            Codec.INT.optionalFieldOf("aloe_ticks", 0).forGetter(SkinCareEffect::aloeTicks),
            Codec.INT.optionalFieldOf("oil_ticks", 0).forGetter(SkinCareEffect::oilTicks)).apply(i, SkinCareEffect::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, SkinCareEffect> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast(), SkinCareEffect::cool,
            ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast(), SkinCareEffect::aloeTicks,
            ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast(), SkinCareEffect::oilTicks, SkinCareEffect::new);
    public static final ConsumeEffect.Type<SkinCareEffect> TYPE = Registry.register(BuiltInRegistries.CONSUME_EFFECT_TYPE,
            Naufraghi.id("skin_care"), new ConsumeEffect.Type<>(CODEC, STREAM_CODEC));

    @Override
    public ConsumeEffect.Type<? extends ConsumeEffect> getType() {
        return TYPE;
    }

    @Override
    public boolean apply(Level level, ItemStack stack, LivingEntity user) {
        if (user instanceof ServerPlayer p) {
            SunburnLogic.care(p, this.cool, this.aloeTicks, this.oilTicks);
            ServerLevel sl = p.level();
            sl.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SKIN_RUB, SoundSource.PLAYERS, 0.8F, this.oilTicks > 0 ? 0.85F : 1.1F);
            for (ServerPlayer other : sl.players()) {
                if (other != p && other.distanceToSqr(p) < 32 * 32) {
                    sl.sendParticles(other, this.oilTicks > 0 ? ParticleTypes.WAX_ON : ParticleTypes.HAPPY_VILLAGER, false, false,
                            p.getX(), p.getY() + 1.0, p.getZ(), 8, 0.3, 0.45, 0.3, 0.0);
                }
            }
            String key = this.oilTicks > 0 ? "naufraghi.sunburn.oil" : "naufraghi.sunburn.aloe";
            p.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.GREEN));
        }
        return true;
    }

    public static void init() {
    }
}
