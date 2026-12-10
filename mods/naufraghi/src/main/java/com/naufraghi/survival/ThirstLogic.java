package com.naufraghi.survival;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.data.ModData;
import com.naufraghi.data.Thirst;
import com.naufraghi.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Thirst, server side. Water runs out faster than food: a full bar lasts about a quarter of an hour
 * standing still in the shade, much less running in the midday sun (the straw hat helps). Below three
 * droplets you can't sprint and you feel weak; at zero you lose health like when starving.
 */
public final class ThirstLogic {
    private ThirstLogic() {
    }

    /** Ticks for one point (half a droplet) standing still in the shade. */
    public static final float TICKS_PER_POINT = 900.0F;
    /** At or below this you can't sprint (like vanilla food). */
    public static final int NO_SPRINT = 6;

    /** Exhaustion lives here between saves, so the attachment (and its packet) changes only now and then. */
    private static final java.util.Map<java.util.UUID, Float> EXHAUSTION = new java.util.HashMap<>();

    public static void forget(ServerPlayer p) {
        EXHAUSTION.remove(p.getUUID());
    }

    public static void tick(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator() || !p.isAlive()) {
            return;
        }
        ServerLevel level = p.level();
        Thirst t = ModData.thirst(p);
        float rate = 0.0F;
        if (level.getDifficulty() != Difficulty.PEACEFUL && level.getGameRules().get(com.naufraghi.server.ModRules.THIRST)) {
            rate = 1.0F / TICKS_PER_POINT;
            if (p.isSprinting()) {
                rate *= 2.2F;
            } else if (p.isSwimming() || p.isInWater()) {
                rate *= 1.3F;
            }
            BlockPos head = BlockPos.containing(p.getEyePosition());
            boolean sun = level.isBrightOutside() && level.canSeeSky(head) && !p.isInWater() && !level.isRainingAt(head);
            if (sun) {
                rate *= p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.STRAW_HAT) ? 1.15F : 1.5F;
            } else if (!level.isBrightOutside()) {
                rate *= 0.75F;
            }
            if (p.isOnFire()) {
                rate *= 4.0F;
            }
            // the volcano's ash and hot rock dry you out, day and night
            if (com.naufraghi.world.Islands.onVolcano(level, p.blockPosition())) {
                rate *= 1.4F;
            }
            // burnt skin makes you thirstier
            rate *= SunburnLogic.thirstFactor(p);
            if (sun && com.naufraghi.entity.Parasol.shades(p)) {
                rate /= 1.5F;
            }
            // the castaway's clothes keep the sun off a little
            if (sun && p.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.CASTAWAY_SHIRT)) {
                rate *= 0.92F;
            }
            if (sun && p.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.CASTAWAY_TROUSERS)) {
                rate *= 0.95F;
            }
        }
        float ex = EXHAUSTION.getOrDefault(p.getUUID(), t.exhaustion()) + rate;
        int lv = t.level();
        if (ex >= 1.0F) {
            ex -= 1.0F;
            lv = Math.max(0, lv - 1);
        }
        EXHAUSTION.put(p.getUUID(), ex);
        if (lv != t.level() || p.tickCount % 600 == 0) {
            set(p, new Thirst(lv, ex));
        }
        // effects of thirst
        if (lv <= 2 && p.tickCount % 40 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0, true, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false, true));
        }
        if (lv <= 0 && p.tickCount % 80 == 0) {
            Difficulty d = level.getDifficulty();
            if (p.getHealth() > 10.0F || d == Difficulty.HARD || p.getHealth() > 1.0F && d == Difficulty.NORMAL) {
                p.hurtServer(level, level.damageSources().source(ModDamage.DEHYDRATION), 1.0F);
                level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.DEHYDRATION, SoundSource.PLAYERS, 0.6F, 1.0F);
            }
        }
    }

    private static void set(ServerPlayer p, Thirst t) {
        p.setAttached(ModData.THIRST, t);
    }

    /** Drinking: positive quenches, negative is sea water (worse thirst and a sick stomach). */
    public static void drink(ServerPlayer p, int amount) {
        Thirst t = ModData.thirst(p);
        float ex = amount > 0 ? 0.0F : EXHAUSTION.getOrDefault(p.getUUID(), t.exhaustion());
        EXHAUSTION.put(p.getUUID(), ex);
        set(p, new Thirst(Math.max(0, Math.min(Thirst.MAX, t.level() + amount)), ex));
        if (amount > 0) {
            // a cool drink takes some heat away
            SunburnLogic.care(p, 2 + amount / 2, 0, 0);
        }
        if (amount < 0) {
            p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0));
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SALT_SPIT, SoundSource.PLAYERS, 0.9F, 1.0F);
        }
    }
}
