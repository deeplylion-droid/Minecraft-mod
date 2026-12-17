package com.prigioni.prison;

import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.net.Sync;
import com.prigioni.npc.Prisoner;
import com.prigioni.server.ModRules;
import com.prigioni.util.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The meals: every few minutes the bell rings, the prisoners go to the canteen and eat what is in its barrel
 * (one food each). An empty barrel makes them hungry and angry; a full meal calms them down.
 */
public final class Meals {
    private Meals() {
    }

    /** Anger for each prisoner who found nothing to eat, and the calm of a full meal. */
    public static final float HUNGER_ANGER = 6.0F;
    public static final float FED_CALM = 12.0F;

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        if (now % 20 != 0) {
            return;
        }
        long every = Math.max(30, level.getGameRules().get(ModRules.MEAL_SECONDS)) * 20L;
        PrisonData data = PrisonData.get(server);
        for (Side side : Side.ALL) {
            Prison p = data.prison(side);
            if (p.tier == 0 || p.building()) {
                continue;
            }
            if (p.lastMeal == 0 || p.lastMeal > now) {
                p.lastMeal = now;
                continue;
            }
            if (now - p.lastMeal >= every) {
                p.lastMeal = now;
                serve(server, side);
            }
        }
    }

    /** Rings the bell and feeds whoever is in the prison. */
    public static void serve(MinecraftServer server, Side side) {
        ServerLevel level = server.overworld();
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        int mouths = p.occupied() + p.occupiedSupers();
        if (mouths == 0) {
            p.hungry = false;
            return;
        }
        BlockPos canteen = Places.canteen(server, side);
        int eaten = 0;
        if (canteen != null) {
            level.playSound(null, canteen, ModSounds.BELL, SoundSource.BLOCKS, 3.0F, 1.0F);
            BlockEntity be = level.getBlockEntity(canteen);
            if (be instanceof Container box) {
                for (int i = 0; i < box.getContainerSize() && eaten < mouths; i++) {
                    ItemStack s = box.getItem(i);
                    while (!s.isEmpty() && isFood(s) && eaten < mouths) {
                        s.shrink(1);
                        eaten++;
                    }
                }
                box.setChanged();
            }
            for (Prisoner pr : level.getEntitiesOfClass(Prisoner.class, Places.complex(server).plot(side), e -> e.side() == side)) {
                pr.callToMeal(level, server);
            }
        }
        int missing = mouths - eaten;
        com.prigioni.Prigioni.LOG.info("Meal in the {} prison: {} mouths, {} ate", side, mouths, eaten);
        boolean was = p.hungry;
        p.hungry = missing > 0;
        if (missing > 0) {
            p.anger = Math.min(100.0F, p.anger + HUNGER_ANGER * missing);
            for (ServerPlayer d : Prisons.directors(server, side)) {
                Fx.bannerTo(d, "prigioni.banner.hungry", 0xFFAA33, 60, Fx.SOUND_BELL, String.valueOf(missing));
            }
        } else {
            p.anger = Math.max(0.0F, p.anger - FED_CALM);
            if (was) {
                for (ServerPlayer d : Prisons.directors(server, side)) {
                    Fx.bannerTo(d, "prigioni.banner.fed", 0x55FF55, 40, Fx.SOUND_BELL);
                }
            }
        }
        // the players in prison eat too
        for (ServerPlayer sp : level.players()) {
            if (ModData.prisonerSide(sp) == side && !ModData.onTheRun(sp)) {
                sp.getFoodData().eat(missing > 0 ? 2 : 8, missing > 0 ? 0.1F : 0.6F);
            }
        }
        data.changed();
        Sync.dirty();
    }

    public static boolean isFood(ItemStack s) {
        return s.has(DataComponents.FOOD);
    }
}
