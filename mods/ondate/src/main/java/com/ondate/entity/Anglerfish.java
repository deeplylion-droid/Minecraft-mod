package com.ondate.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** The anglerfish of the abyss: in the dark you see its lamp first. */
public class Anglerfish extends DeepCreature {
    public Anglerfish(EntityType<? extends Anglerfish> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 26.0).add(Attributes.ATTACK_DAMAGE, 5.0).add(Attributes.MOVEMENT_SPEED, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** Its animations are made for a pane 38 pixels in front of its middle: nothing of it goes through. */
    @Override
    public double reach() {
        return 38.0 / 16.0 * this.getScale();
    }

    @Override
    protected int deathTicks() {
        return 44;
    }
}
