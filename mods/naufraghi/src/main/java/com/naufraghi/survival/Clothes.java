package com.naufraghi.survival;

import com.naufraghi.Naufraghi;
import com.naufraghi.item.ModItems;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Fibre sandals: quicker on sand. */
public final class Clothes {
    private Clothes() {
    }

    private static final Identifier SANDALS = Naufraghi.id("sandals_on_sand");

    public static void tick(ServerPlayer p) {
        if (p.tickCount % 5 != 0) {
            return;
        }
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        boolean on = p.onGround() && p.getItemBySlot(EquipmentSlot.FEET).is(ModItems.FIBER_SANDALS)
                && p.level().getBlockState(p.getOnPos()).is(BlockTags.SAND);
        boolean has = speed.getModifier(SANDALS) != null;
        if (on && !has) {
            speed.addTransientModifier(new AttributeModifier(SANDALS, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        } else if (!on && has) {
            speed.removeModifier(SANDALS);
        }
    }
}
