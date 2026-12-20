package com.letale.illness;

import com.letale.data.ModData;
import com.letale.data.PoxState;
import com.letale.effect.ModEffects;
import com.letale.hazard.Hazards;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.AABB;

/**
 * Chickenpox, very contagious. Some children of the villages have it (red spots). Caught, nothing shows
 * for a few minutes (and in the last of them you already pass it on, without knowing); then the spots
 * come out, the skin itches, a little fever. Who had it is immune for the whole live.
 */
public final class Pox {
    private Pox() {
    }

    /** The hidden incubation, and how long before the spots you already pass it on. */
    public static final int INCUBATE_MIN = 3600;
    public static final int INCUBATE_MAX = 6000;
    public static final int CONTAGIOUS_BEFORE = 1200;
    public static final int RASH_MIN = 7200;
    public static final int RASH_MAX = 9600;
    /** One child of the villages in this many has it. */
    public static final int KIDS = 5;
    /** Every 5 seconds near a sick child, or near someone who passes it on. */
    public static final double KID_RANGE = 4.0;
    public static final float KID_CHANCE = 0.12F;
    public static final double NEAR_RANGE = 5.0;
    public static final float NEAR_CHANCE = 0.1F;
    /** On average a scratch every this many seconds. */
    public static final int SCRATCH_EVERY = 30;
    /** "Who passed it" when it was a child of a village. */
    public static final String KID = "#kid";

    public static boolean kidHasPox(Entity e) {
        return e instanceof Villager v && v.isBaby() && Math.floorMod(e.getUUID().getMostSignificantBits() >>> 11, KIDS) == 0;
    }

    public static PoxState state(ServerPlayer p) {
        return ModData.pox(p);
    }

    /** Caught: the incubation starts (nothing shows). False if immune or already caught. */
    public static boolean expose(ServerPlayer p, String from, boolean force) {
        PoxState s = state(p);
        if ((s.immune() && !force) || s.incubating() || p.hasEffect(ModEffects.POX)) {
            return false;
        }
        long now = p.level().getGameTime();
        p.setAttached(ModData.POX, new PoxState(s.immune(), now + Mth.nextInt(p.getRandom(), INCUBATE_MIN, INCUBATE_MAX), from, false));
        return true;
    }

    /** The spots come out. */
    public static void rash(ServerPlayer p) {
        PoxState s = state(p);
        p.addEffect(ModEffects.quiet(ModEffects.POX, Mth.nextInt(p.getRandom(), RASH_MIN, RASH_MAX), 0));
        p.setAttached(ModData.POX, new PoxState(s.immune(), 0L, s.from(), true));
        if (s.from().isEmpty()) {
            Hazards.warn(p, "letale.pox.out");
        } else if (s.from().equals(KID)) {
            Hazards.warn(p, "letale.pox.out_kid");
        } else {
            Hazards.warn(p, "letale.pox.out_from", s.from());
        }
        Component all = Component.translatable("letale.pox.out_all", p.getName()).withStyle(ChatFormatting.RED);
        for (ServerPlayer o : p.level().players()) {
            if (o != p) {
                o.sendSystemMessage(all);
            }
        }
    }

    /** Passes it on now: the spots are out, or they are coming soon. */
    public static boolean contagious(ServerPlayer p, long now) {
        PoxState s = state(p);
        return p.hasEffect(ModEffects.POX) || (s.incubating() && s.incubateUntil() - now <= CONTAGIOUS_BEFORE);
    }

    static void second(ServerPlayer p, Sick.State st, long now, boolean fiveSeconds) {
        ServerLevel level = p.level();
        PoxState s = state(p);
        if (s.incubating() && now >= s.incubateUntil()) {
            rash(p);
            s = state(p);
        }
        boolean spots = p.hasEffect(ModEffects.POX);
        if (s.rash() && !spots) {
            // over: immune from now on
            p.setAttached(ModData.POX, new PoxState(true, 0L, "", false));
            Hazards.relief(p, "letale.pox.over");
            return;
        }
        if (spots && st.scratchUntil == 0L && level.getRandom().nextInt(SCRATCH_EVERY) == 0) {
            Lice.scratch(p, false);
        }
        if (!fiveSeconds || !Contagion.open(p)) {
            return;
        }
        if (contagious(p, now)) {
            for (ServerPlayer o : Contagion.near(level, p.getEyePosition(), NEAR_RANGE, p)) {
                if (Contagion.roll(level, Contagion.breath(NEAR_CHANCE, p, o))) {
                    expose(o, p.getName().getString(), false);
                }
            }
        } else if (!s.immune() && !s.incubating()) {
            for (Villager kid : level.getEntitiesOfClass(Villager.class, new AABB(p.blockPosition()).inflate(KID_RANGE), Pox::kidHasPox)) {
                if (Contagion.roll(level, KID_CHANCE * (Contagion.masked(p) ? Contagion.MASK_IN : 1.0F))) {
                    expose(p, KID, false);
                    break;
                }
            }
        }
    }

    /** Starting again: a cold of the old world does not come along; who had the spots is immune. */
    public static void reset(ServerPlayer p) {
        PoxState s = state(p);
        if (s.rash() || p.hasEffect(ModEffects.POX)) {
            p.setAttached(ModData.POX, new PoxState(true, 0L, "", false));
        } else if (s.incubating()) {
            p.setAttached(ModData.POX, new PoxState(s.immune(), 0L, "", false));
        }
    }

    /** The command: clear everything (immunity too). */
    public static void forget(ServerPlayer p) {
        p.removeAttached(ModData.POX);
    }
}
