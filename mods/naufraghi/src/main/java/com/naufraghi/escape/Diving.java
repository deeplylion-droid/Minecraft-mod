package com.naufraghi.escape;

import com.naufraghi.item.ModItems;
import com.naufraghi.ModSounds;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

/** The diving tank (worn on the chest) and the tide blade's gift under water. */
public final class Diving {
    private Diving() {
    }

    /** Three minutes of air. */
    public static final int CAPACITY = 3600;
    /** Out of the water it fills again in 15 seconds. */
    public static final int REFILL = CAPACITY / 300;
    /** Written to the item every so often (each write sends the slot to the client). */
    private static final int WRITE_EVERY = 10;

    public static int air(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? CAPACITY : data.copyTag().getIntOr("air", CAPACITY);
    }

    public static void setAir(ItemStack stack, int air) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putInt("air", air));
    }

    public static boolean wearing(net.minecraft.world.entity.LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.SCUBA_TANK);
    }

    public static void tick(ServerPlayer p) {
        ItemStack hand = p.getMainHandItem();
        if (hand.is(ModItems.TIDE_BLADE) && p.isInWater() && p.tickCount % 20 == 0) {
            // the sea's own blade: you swim like a dolphin while you hold it
            p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 50, 0, true, false, true));
        }
        ItemStack tank = p.getItemBySlot(EquipmentSlot.CHEST);
        if (!tank.is(ModItems.SCUBA_TANK)) {
            return;
        }
        EscapeData data = EscapeData.get(p.level().getServer());
        if (!data.tank) {
            data.tank = true;
            data.setDirty();
            Escape.tobiaSays((ServerLevel) p.level(), com.naufraghi.tobia.Pictos.tankOn(), com.naufraghi.entity.Tobia.POINT);
        }
        Held held = HELD.get(p.getUUID());
        int air = held != null && held.stack() == tank ? held.air() : air(tank);
        int before = air;
        boolean under = p.isEyeInFluid(FluidTags.WATER);
        if (under) {
            if (air > 0) {
                p.setAirSupply(p.getMaxAirSupply());
                air--;
                ServerLevel level = (ServerLevel) p.level();
                if (p.tickCount % 50 == 0) {
                    // a breath: bubbles out of the mouthpiece
                    Vec3 mouth = p.getEyePosition().add(p.getLookAngle().scale(0.3));
                    level.sendParticles(ParticleTypes.BUBBLE, mouth.x, mouth.y, mouth.z, 8, 0.12, 0.08, 0.12, 0.05);
                    level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.PLAYERS, 0.35F, 1.4F);
                }
                if (air == 600 || air == 200) {
                    p.sendOverlayMessage(Component.translatable("naufraghi.tank.low", air / 20));
                    level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.TANK_LOW, SoundSource.PLAYERS, 0.8F, 1.0F);
                } else if (air == 0) {
                    p.sendOverlayMessage(Component.translatable("naufraghi.tank.empty"));
                }
            }
        } else if (air < CAPACITY && !p.isUnderWater()) {
            air = Math.min(CAPACITY, air + REFILL);
            if (air == CAPACITY) {
                p.level().playSound(null, p.getX(), p.getY() + 1.2, p.getZ(), ModSounds.TANK_FULL, SoundSource.PLAYERS, 0.6F, 1.0F);
            }
        }
        if (air == before) {
            return;
        }
        if (air == 0 || air == CAPACITY || p.tickCount % WRITE_EVERY == 0) {
            setAir(tank, air);
            HELD.remove(p.getUUID());
        } else {
            HELD.put(p.getUUID(), new Held(tank, air));
        }
    }

    private record Held(ItemStack stack, int air) {
    }

    /** Air counted since the last write to the item (so that it is not written every tick). */
    private static final java.util.Map<java.util.UUID, Held> HELD = new java.util.HashMap<>();
}
