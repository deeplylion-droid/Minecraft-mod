package com.letale.hazard;

import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;

/** A bad fall can break a leg: half as fast and low jumps for a minute and a half (a splint helps). */
public final class Falls {
    private Falls() {
    }

    public static final float MIN_DAMAGE = 3.0F;
    public static final float CHANCE = 0.45F;
    public static final float BAD_DAMAGE = 6.0F;
    public static final float BAD_CHANCE = 0.8F;
    public static final int TICKS = 1800;

    public static void init() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (!(entity instanceof ServerPlayer p) || !p.isAlive() || taken < MIN_DAMAGE || !source.is(DamageTypeTags.IS_FALL) || !Hazards.exposed(p)) {
                return;
            }
            float chance = taken >= BAD_DAMAGE ? BAD_CHANCE : CHANCE;
            if (p.getRandom().nextFloat() < chance) {
                breakLeg(p);
            }
        });
    }

    public static void breakLeg(ServerPlayer p) {
        p.removeEffect(ModEffects.SPLINTED);
        p.addEffect(ModEffects.quiet(ModEffects.BROKEN_LEG, TICKS, 0));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.BONE_CRACK, SoundSource.PLAYERS, 1.2F, 1.0F);
        Hazards.warn(p, "letale.leg.broken");
    }
}
