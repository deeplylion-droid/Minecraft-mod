package com.naufraghi.survival;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.naufraghi.Naufraghi;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.level.Level;

/**
 * Drinking something changes thirst: fresh water quenches it, sea water makes it worse (and makes you
 * sick). Part of the item's "consumable" component, so it works for any item that has it.
 */
public record ThirstEffect(int amount) implements ConsumeEffect {
    public static final MapCodec<ThirstEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("amount").forGetter(ThirstEffect::amount)).apply(i, ThirstEffect::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ThirstEffect> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast(), ThirstEffect::amount, ThirstEffect::new);
    public static final ConsumeEffect.Type<ThirstEffect> TYPE = Registry.register(BuiltInRegistries.CONSUME_EFFECT_TYPE,
            Naufraghi.id("thirst"), new ConsumeEffect.Type<>(CODEC, STREAM_CODEC));

    @Override
    public ConsumeEffect.Type<? extends ConsumeEffect> getType() {
        return TYPE;
    }

    @Override
    public boolean apply(Level level, ItemStack stack, LivingEntity user) {
        if (user instanceof ServerPlayer p) {
            ThirstLogic.drink(p, this.amount);
        }
        return true;
    }

    public static void init() {
    }
}
