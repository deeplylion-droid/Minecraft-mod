package com.tsunami.power;

import com.tsunami.element.Element;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * The fourteen powers of the elemental gauntlet: two per element of version 1.0 and one per element of version 1.1,
 * unlocked at the workshop with that element's essence. Since 1.1 they have no cooldown: only the few ticks of the
 * cast ({@link #cooldown}), so holding the right button keeps casting.
 */
public enum Power {
    GETTO("getto", Element.ACQUA, 8, 6),
    LANCE("lance", Element.ACQUA, 12, 10),
    BOMBA("bomba", Element.LAVA, 10, 10),
    VULCANO("vulcano", Element.LAVA, 16, 12),
    NUBE("nube", Element.ACIDO, 10, 8),
    SPUTO("sputo", Element.ACIDO, 8, 6),
    RADICI("radici", Element.NATURA, 10, 10),
    ALBERO("albero", Element.NATURA, 14, 14),
    BUCONERO("buconero", Element.VUOTO, 14, 16),
    PASSO("passo", Element.VUOTO, 8, 8),
    // version 1.1
    FULMINI("fulmini", Element.TEMPESTA, 14, 14),
    VERME("verme", Element.SABBIA, 16, 16),
    MIDA("mida", Element.ORO, 16, 12),
    CANCELLA("cancella", Element.GLITCH, 18, 18);

    public static final Power[] ALL = values();

    public final String id;
    public final Element element;
    /** Essence of its element to unlock it. */
    public final int cost;
    /** Ticks of the cast: the gauntlet can be used again right after (no real cooldown since 1.1). */
    public final int cooldown;

    Power(String id, Element element, int cost, int cooldown) {
        this.id = id;
        this.element = element;
        this.cost = cost;
        this.cooldown = cooldown;
    }

    public int bit() {
        return 1 << this.ordinal();
    }

    public static Power byIndex(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : null;
    }

    public MutableComponent title() {
        return Component.translatable("power.tsunami." + this.id).withStyle(Style.EMPTY.withColor(this.element.colour));
    }

    public MutableComponent description() {
        return Component.translatable("power.tsunami." + this.id + ".desc");
    }
}
