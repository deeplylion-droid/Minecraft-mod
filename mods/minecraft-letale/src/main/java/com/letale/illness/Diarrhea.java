package com.letale.illness;

import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.hazard.Hazards;
import com.letale.util.Fx;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

/**
 * The runs. They come from raw chicken and rotten flesh above all, a little from other raw meat and fish,
 * from suspicious stew and river water, and from food dropped by someone who has them and has not washed
 * their hands (in the water or under the rain in the last half minute). Now and then you have to go,
 * NOW: ten seconds to crouch for a couple of seconds and it is done; otherwise you do it in your pants,
 * everybody gets told, and you stink (the others feel sick near you) until you wash. Hungry twice as
 * fast. Dry food (bread, dried kelp, a baked potato) helps; milk makes it worse. Sometimes it leaves
 * hemorrhoids behind.
 */
public final class Diarrhea {
    private Diarrhea() {
    }

    public static final int MIN_TICKS = 4800;
    public static final int MAX_TICKS = 7200;
    /** The first urge after catching it, and the time between urges. */
    public static final int FIRST_MIN = 300;
    public static final int FIRST_MAX = 700;
    public static final int GAP_MIN = 1200;
    public static final int GAP_MAX = 2400;
    /** Ticks to make it, and how long to stay crouched. */
    public static final int URGE_TICKS = 200;
    public static final int SQUAT_TICKS = 50;
    /** Running while holding it in: the chance every second that it ends badly. */
    public static final float SPRINT_RISK = 0.15F;
    /** Food exhaustion every second (vanilla walking is about 0.01 a block). */
    public static final float EXHAUSTION = 0.08F;
    /** After an urge: the chance of hemorrhoids. */
    public static final float PILES_AFTER = 0.12F;
    public static final int STINK_TICKS = 6000;
    public static final double STINK_RANGE = 3.5;
    /** Washing: in the water it takes 3 seconds, under the rain 20. */
    public static final int WASHED = 60;
    /** Food dropped by someone with the runs and dirty hands. */
    public static final float DIRTY_CHANCE = 0.4F;
    public static final int CLEAN_HANDS = 600;
    public static final String DIRTY = "letale_dirty";
    /** Eaten: the chance of the runs. */
    public static final Map<Item, Float> FOODS = Map.ofEntries(
            Map.entry(Items.ROTTEN_FLESH, 0.3F),
            Map.entry(Items.CHICKEN, 0.25F),
            Map.entry(Items.BEEF, 0.08F),
            Map.entry(Items.PORKCHOP, 0.08F),
            Map.entry(Items.MUTTON, 0.08F),
            Map.entry(Items.RABBIT, 0.08F),
            Map.entry(Items.COD, 0.1F),
            Map.entry(Items.SALMON, 0.1F),
            Map.entry(Items.TROPICAL_FISH, 0.1F),
            Map.entry(Items.SUSPICIOUS_STEW, 0.15F),
            Map.entry(Items.SPIDER_EYE, 0.1F),
            Map.entry(Items.POISONOUS_POTATO, 0.1F));
    public static final float RIVER_WATER = 0.12F;
    public static final Set<Item> DRY = Set.of(Items.BREAD, Items.DRIED_KELP, Items.BAKED_POTATO);
    public static final int DRY_TICKS = 1200;
    public static final int MILK_TICKS = 1200;

    public static boolean give(ServerPlayer p, boolean force) {
        if (p.hasEffect(ModEffects.DIARRHEA)) {
            return false;
        }
        p.addEffect(ModEffects.quiet(ModEffects.DIARRHEA, Mth.nextInt(p.getRandom(), MIN_TICKS, MAX_TICKS), 0));
        Sick.State st = Sick.of(p);
        st.urgeUntil = 0L;
        st.nextUrge = p.level().getGameTime() + Mth.nextInt(p.getRandom(), FIRST_MIN, FIRST_MAX);
        Hazards.warn(p, "letale.diarrhea.caught");
        return true;
    }

    public static boolean dirty(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr(DIRTY, false);
    }

    /** Called when {@code p} finishes eating or drinking {@code stack}. */
    public static void eaten(ServerPlayer p, ItemStack stack) {
        ServerLevel level = p.level();
        MobEffectInstance runs = p.getEffect(ModEffects.DIARRHEA);
        if (runs != null) {
            if (DRY.contains(stack.getItem())) {
                int left = runs.getDuration() - DRY_TICKS;
                p.removeEffect(ModEffects.DIARRHEA);
                if (left > 20) {
                    p.addEffect(ModEffects.quiet(ModEffects.DIARRHEA, left, 0));
                    Hazards.relief(p, "letale.diarrhea.dry");
                } else {
                    end(p);
                    Hazards.relief(p, "letale.diarrhea.gone");
                }
            } else if (stack.is(Items.MILK_BUCKET)) {
                p.removeEffect(ModEffects.DIARRHEA);
                p.addEffect(ModEffects.quiet(ModEffects.DIARRHEA, runs.getDuration() + MILK_TICKS, 0));
                Hazards.warn(p, "letale.diarrhea.milk");
            }
            return;
        }
        if (!Contagion.open(p)) {
            return;
        }
        float chance = FOODS.getOrDefault(stack.getItem(), 0.0F);
        if (stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) {
            chance = RIVER_WATER;
        }
        if (dirty(stack)) {
            chance = Math.max(chance, DIRTY_CHANCE);
        }
        if (Contagion.roll(level, chance)) {
            give(p, false);
        }
    }

    /** Food thrown down by someone with the runs and dirty hands is dirty too (you cannot see it). */
    public static void dropped(ItemEntity item) {
        if (!(item.getOwner() instanceof ServerPlayer p) || !p.hasEffect(ModEffects.DIARRHEA)) {
            return;
        }
        ItemStack stack = item.getItem();
        if (!stack.has(DataComponents.FOOD) || p.level().getGameTime() - Sick.of(p).lastWet < CLEAN_HANDS || dirty(stack)) {
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(DIRTY, true));
        item.setItem(stack);
    }

    /** Every tick, while it lasts: the urge, crouching in time. */
    static void tick(ServerPlayer p, Sick.State st, long now) {
        if (!p.hasEffect(ModEffects.DIARRHEA)) {
            if (st.urgeUntil > 0L) {
                end(p);
            }
            return;
        }
        if (st.urgeUntil > 0L) {
            if (p.isShiftKeyDown() && p.onGround() && !p.isPassenger()) {
                if (++st.squat >= SQUAT_TICKS) {
                    relief(p, st, now);
                    return;
                }
            } else {
                st.squat = Math.max(0, st.squat - 2);
            }
            if (now >= st.urgeUntil) {
                accident(p, st, now);
            }
        } else if (now >= st.nextUrge && Contagion.open(p)) {
            urge(p, st, now);
        }
    }

    /** Every second: hungry, the belly rumbles, running while holding it in is a bad idea. */
    static void second(ServerPlayer p, Sick.State st, long now) {
        ServerLevel level = p.level();
        if (p.hasEffect(ModEffects.DIARRHEA)) {
            p.causeFoodExhaustion(EXHAUSTION);
            if (level.getRandom().nextInt(st.urgeUntil > 0L ? 4 : 18) == 0) {
                level.playSound(null, p.getX(), p.getY() + 0.9, p.getZ(), ModSounds.STOMACH, SoundSource.PLAYERS, 0.8F, 0.8F + level.getRandom().nextFloat() * 0.4F);
            }
            if (st.urgeUntil > 0L && p.isSprinting() && level.getRandom().nextFloat() < SPRINT_RISK) {
                accident(p, st, now);
            }
        }
        MobEffectInstance stink = p.getEffect(ModEffects.STINK);
        if (stink == null) {
            st.wash = 0;
            return;
        }
        st.wash += p.isInWater() ? 20 : p.isInWaterOrRain() ? 3 : 0;
        if (st.wash >= WASHED) {
            p.removeEffect(ModEffects.STINK);
            st.wash = 0;
            Hazards.relief(p, "letale.stink.washed");
            return;
        }
        for (ServerPlayer o : Contagion.near(level, p.position().add(0, 1.0, 0), STINK_RANGE, p)) {
            o.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0, false, false, false));
            Sick.State os = Sick.of(o);
            if (now - os.smeltAt > 200) {
                os.smeltAt = now;
                Hazards.note(o, "letale.stink.smell", p.getName());
            }
        }
        if (level.getRandom().nextInt(5) == 0) {
            level.playSound(null, p.getX(), p.getY() + 0.8, p.getZ(), ModSounds.FLIES, SoundSource.PLAYERS, 0.35F, 0.9F + level.getRandom().nextFloat() * 0.3F);
        }
    }

    public static void urge(ServerPlayer p, Sick.State st, long now) {
        st.urgeUntil = now + URGE_TICKS;
        st.squat = 0;
        Fx.to(p, Fx.URGE, URGE_TICKS);
        ServerLevel level = p.level();
        level.playSound(null, p.getX(), p.getY() + 0.9, p.getZ(), ModSounds.STOMACH, SoundSource.PLAYERS, 1.0F, 0.7F);
        Hazards.warn(p, "letale.diarrhea.urge");
    }

    private static void end(ServerPlayer p) {
        Sick.State st = Sick.of(p);
        if (st.urgeUntil > 0L) {
            st.urgeUntil = 0L;
            st.squat = 0;
            Fx.to(p, Fx.URGE, 0.0F);
        }
    }

    private static void relief(ServerPlayer p, Sick.State st, long now) {
        st.urgeUntil = 0L;
        st.squat = 0;
        st.nextUrge = now + Mth.nextInt(p.getRandom(), GAP_MIN, GAP_MAX);
        Fx.to(p, Fx.URGE, 0.0F);
        ServerLevel level = p.level();
        level.playSound(null, p.getX(), p.getY() + 0.4, p.getZ(), ModSounds.FART, SoundSource.PLAYERS, 1.0F, 0.85F + level.getRandom().nextFloat() * 0.3F);
        Fx.send(level, Fx.RELIEF, p, 0.0F);
        Hazards.relief(p, "letale.diarrhea.relief");
        maybePiles(p);
    }

    private static void accident(ServerPlayer p, Sick.State st, long now) {
        st.urgeUntil = 0L;
        st.squat = 0;
        st.nextUrge = now + Mth.nextInt(p.getRandom(), GAP_MIN, GAP_MAX);
        Fx.to(p, Fx.URGE, 0.0F);
        ServerLevel level = p.level();
        level.playSound(null, p.getX(), p.getY() + 0.4, p.getZ(), ModSounds.ACCIDENT, SoundSource.PLAYERS, 1.2F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        Fx.send(level, Fx.ACCIDENT, p, 0.0F);
        MobEffectInstance old = p.getEffect(ModEffects.STINK);
        p.addEffect(ModEffects.quiet(ModEffects.STINK, Math.max(STINK_TICKS, old == null ? 0 : old.getDuration()), 0));
        p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 160, 0, false, false, true));
        Hazards.warn(p, "letale.diarrhea.accident");
        Component all = Component.translatable("letale.diarrhea.accident_all", p.getName()).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer o : level.players()) {
            if (o != p) {
                o.sendSystemMessage(all);
            }
        }
        maybePiles(p);
    }

    private static void maybePiles(ServerPlayer p) {
        if (Contagion.roll(p.level(), PILES_AFTER)) {
            Piles.give(p, "letale.piles.caught_runs", false);
        }
    }

    /** The command: you have to go, now. */
    public static boolean urgeNow(ServerPlayer p) {
        if (!p.hasEffect(ModEffects.DIARRHEA)) {
            give(p, true);
        }
        Sick.State st = Sick.of(p);
        urge(p, st, p.level().getGameTime());
        return true;
    }

    public static void stink(ServerPlayer p, @Nullable Integer ticks) {
        p.addEffect(ModEffects.quiet(ModEffects.STINK, ticks == null ? STINK_TICKS : ticks, 0));
    }
}
