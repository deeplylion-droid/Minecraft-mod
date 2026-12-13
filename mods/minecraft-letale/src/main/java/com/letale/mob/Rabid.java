package com.letale.mob;

import com.letale.data.ModData;
import com.letale.mixin.MobAccessor;
import com.letale.server.ModRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;

/** Farm animals gone rabid: red eyes, foam at the mouth, they charge and bite. */
public final class Rabid {
    private Rabid() {
    }

    /** In the first minutes of an attempt there are more of them. */
    public static final float EARLY_BOOST = 1.6F;

    public static boolean canBe(Animal a) {
        return a instanceof Pig || a instanceof AbstractCow || a instanceof Sheep || a instanceof Chicken;
    }

    public static void init() {
    }

    static void loaded(ServerLevel level, Animal animal) {
        if (!canBe(animal)) {
            return;
        }
        if (!animal.getAttachedOrElse(ModData.CHECKED, false)) {
            animal.setAttached(ModData.CHECKED, true);
            if (!animal.isBaby() && !animal.hasCustomName()) {
                float chance = ModRules.get(level.getServer(), ModRules.RABID_PERCENT) / 100.0F * (Mobs.early(level) ? EARLY_BOOST : 1.0F);
                if (level.getRandom().nextFloat() < chance) {
                    animal.setAttached(ModData.RABID, true);
                }
            }
        }
        if (ModData.rabid(animal)) {
            addGoal(animal);
        }
    }

    /** Makes an animal rabid now (the command). */
    public static void make(Animal animal) {
        animal.setAttached(ModData.CHECKED, true);
        animal.setAttached(ModData.RABID, true);
        addGoal(animal);
    }

    private static void addGoal(Animal animal) {
        GoalSelector goals = ((MobAccessor) animal).letale$goals();
        for (WrappedGoal g : goals.getAvailableGoals()) {
            if (g.getGoal() instanceof RabidGoal) {
                return;
            }
        }
        goals.addGoal(0, new RabidGoal(animal));
    }
}
