package com.tsunami.entity;

import com.tsunami.element.Element;
import com.tsunami.item.ElementalWeapon;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** A creature of an element: its own flood does not hurt it, the powers of its weakness hurt it twice. */
public interface Elemental {
    Element element();

    static boolean isOf(LivingEntity living, Element e) {
        return living instanceof Elemental el && el.element() == e;
    }

    static Element of(LivingEntity living) {
        return living instanceof Elemental el ? el.element() : null;
    }

    /** A blow with an elemental weapon in the hand: twice against its weakness, half against its own element. */
    static float weaponScale(DamageSource source, Element target) {
        if (target != null && source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker
                && attacker.getMainHandItem().getItem() instanceof ElementalWeapon w) {
            return target.hitBy(w.element());
        }
        return 1.0F;
    }
}
