package com.letale.illness;

import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.hazard.Hazards;
import com.letale.util.Fx;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.AABB;

/**
 * Hiccups (not contagious): from eating too fast (three bites in ten seconds) or drinking right after
 * eating. Every few seconds "HIC!": a little jump (careful at the edges), and "*hic*" in your chat. A
 * scare cures it (a blow, a creeper hissing close by), holding your breath under water, or a sip of water.
 */
public final class Hiccups {
    private Hiccups() {
    }

    public static final int MIN_TICKS = 1800;
    public static final int MAX_TICKS = 3600;
    /** Three bites within this many ticks: this chance. A drink within {@link #DRINK_AFTER} ticks of eating: that chance. */
    public static final int FAST_TICKS = 200;
    public static final float FAST_CHANCE = 0.5F;
    public static final int DRINK_AFTER = 100;
    public static final float DRINK_CHANCE = 0.25F;
    /** Between one hiccup and the next. */
    public static final int HIC_MIN = 50;
    public static final int HIC_MAX = 130;
    /** The jump of a hiccup. */
    public static final double HOP = 0.32;
    /** Holding the breath under water this long cures it; a bottle of water cures it this often. */
    public static final int BREATH_TICKS = 160;
    public static final float WATER_CURE = 0.5F;
    public static final double CREEPER_SCARE = 5.0;

    public static boolean give(ServerPlayer p, boolean force) {
        if (p.hasEffect(ModEffects.HICCUPS) || (!force && !Contagion.open(p))) {
            return false;
        }
        p.addEffect(ModEffects.quiet(ModEffects.HICCUPS, Mth.nextInt(p.getRandom(), MIN_TICKS, MAX_TICKS), 0));
        Sick.of(p).nextHic = p.level().getGameTime() + 30;
        Hazards.note(p, "letale.hiccups.caught");
        return true;
    }

    public static void cure(ServerPlayer p, String key) {
        if (p.hasEffect(ModEffects.HICCUPS)) {
            p.removeEffect(ModEffects.HICCUPS);
            Hazards.relief(p, key);
        }
    }

    private static boolean drink(ItemStack stack) {
        Consumable c = stack.get(DataComponents.CONSUMABLE);
        return c != null && c.animation() == ItemUseAnimation.DRINK;
    }

    /** Eaten or drunk. */
    public static void eaten(ServerPlayer p, ItemStack stack) {
        Sick.State st = Sick.of(p);
        long now = p.level().getGameTime();
        if (p.hasEffect(ModEffects.HICCUPS)) {
            if (stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)
                    && Contagion.roll(p.level(), WATER_CURE)) {
                cure(p, "letale.hiccups.water");
            }
            return;
        }
        if (drink(stack)) {
            if (now - st.lastEat <= DRINK_AFTER && Contagion.roll(p.level(), DRINK_CHANCE)) {
                give(p, false);
            }
            return;
        }
        if (!stack.has(DataComponents.FOOD)) {
            return;
        }
        st.bites[st.bite] = now;
        st.bite = (st.bite + 1) % st.bites.length;
        st.lastEat = now;
        long oldest = Long.MAX_VALUE;
        for (long b : st.bites) {
            oldest = Math.min(oldest, b);
        }
        if (now - oldest <= FAST_TICKS && Contagion.roll(p.level(), FAST_CHANCE)) {
            give(p, false);
        }
    }

    static void tick(ServerPlayer p, Sick.State st, long now) {
        if (!p.hasEffect(ModEffects.HICCUPS)) {
            st.breath = 0;
            return;
        }
        if (now >= st.nextHic) {
            st.nextHic = now + Mth.nextInt(p.getRandom(), HIC_MIN, HIC_MAX);
            hic(p);
        }
        if (p.isUnderWater() && p.getAirSupply() < p.getMaxAirSupply()) {
            if (++st.breath >= BREATH_TICKS) {
                st.breath = 0;
                cure(p, "letale.hiccups.breath");
            }
        } else {
            st.breath = 0;
        }
    }

    static void second(ServerPlayer p) {
        if (!p.hasEffect(ModEffects.HICCUPS)) {
            return;
        }
        ServerLevel level = p.level();
        for (Creeper c : level.getEntitiesOfClass(Creeper.class, new AABB(p.blockPosition()).inflate(CREEPER_SCARE))) {
            if (c.getSwellDir() > 0) {
                cure(p, "letale.hiccups.scared");
                return;
            }
        }
    }

    public static void hic(ServerPlayer p) {
        ServerLevel level = p.level();
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.HICCUP, SoundSource.PLAYERS, 0.9F, 0.95F + level.getRandom().nextFloat() * 0.2F);
        Fx.send(level, Fx.HICCUP, p, 0.0F);
        if (p.onGround() && !p.isPassenger()) {
            p.setDeltaMovement(p.getDeltaMovement().add(0.0, HOP, 0.0));
            p.needsSync = true;
        }
    }

    /** A blow from someone or something: the scare cures it. */
    public static void scared(ServerPlayer p) {
        cure(p, "letale.hiccups.scared");
    }

    /** "*hic*" here and there in the chat. */
    public static String hic(String s, RandomSource random) {
        String[] words = s.split(" ", -1);
        StringBuilder b = new StringBuilder(s.length() + 12);
        boolean put = false;
        for (int i = 0; i < words.length; i++) {
            if (i > 0) {
                b.append(' ');
            }
            b.append(words[i]);
            if (i < words.length - 1 && (random.nextInt(5) == 0 || (!put && i == words.length / 2))) {
                b.append(" *hic*");
                put = true;
            }
        }
        if (!put) {
            b.append(" *hic*");
        }
        return b.toString();
    }
}
