package com.claudetto.body;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** Eats the best food he has (or the one he was told). */
public final class EatTask implements Task {
    private final @Nullable Predicate<ItemStack> what;
    private @Nullable String outcome;
    private int ticks;
    private boolean started;
    private String eaten = "";

    public EatTask(@Nullable Predicate<ItemStack> what) {
        this.what = what;
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ticks++;
        if (!started) {
            Predicate<ItemStack> food = what != null
                    ? st -> st.has(DataComponents.FOOD) && what.test(st)
                    : st -> st.has(DataComponents.FOOD) && !st.is(net.minecraft.world.item.Items.ROTTEN_FLESH)
                            && !st.is(net.minecraft.world.item.Items.SPIDER_EYE) && !st.is(net.minecraft.world.item.Items.POISONOUS_POTATO)
                            && !st.is(net.minecraft.world.item.Items.PUFFERFISH) && !st.is(net.minecraft.world.item.Items.CHICKEN);
            Body.holdBest(p, st -> {
                if (!food.test(st)) return 0;
                FoodProperties f = st.get(DataComponents.FOOD);
                return f == null ? 0 : f.nutrition() + f.saturation();
            });
            ItemStack hand = p.getMainHandItem();
            if (!food.test(hand)) {
                outcome = "Non ho niente da mangiare.";
                return Status.FAILED;
            }
            if (!p.getFoodData().needsFood() && !hand.is(net.minecraft.world.item.Items.GOLDEN_APPLE)
                    && !hand.is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE)) {
                outcome = "Non ho fame adesso.";
                return Status.DONE;
            }
            eaten = hand.getHoverName().getString();
            p.gameMode.useItem(p, (ServerLevel) p.level(), hand, InteractionHand.MAIN_HAND);
            started = true;
            return Status.RUNNING;
        }
        if (p.isUsingItem()) return ticks > 20 * 6 ? Status.FAILED : Status.RUNNING;
        outcome = "Ho mangiato " + eaten + ".";
        return Status.DONE;
    }

    @Override
    public void stop(Body body) {
        // releasing the item happens by itself when the hand changes
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "sto mangiando";
    }
}
