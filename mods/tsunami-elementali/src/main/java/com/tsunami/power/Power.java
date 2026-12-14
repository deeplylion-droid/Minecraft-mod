package com.tsunami.power;

import com.tsunami.element.Element;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** The ten powers of the elemental gauntlet: two per element, unlocked at the workshop with that element's essence. */
public enum Power {
    GETTO("getto", Element.ACQUA, 8, 30),
    LANCE("lance", Element.ACQUA, 12, 80),
    BOMBA("bomba", Element.LAVA, 10, 70),
    VULCANO("vulcano", Element.LAVA, 16, 200),
    NUBE("nube", Element.ACIDO, 10, 160),
    SPUTO("sputo", Element.ACIDO, 8, 50),
    RADICI("radici", Element.NATURA, 10, 120),
    ALBERO("albero", Element.NATURA, 14, 240),
    BUCONERO("buconero", Element.VUOTO, 14, 300),
    PASSO("passo", Element.VUOTO, 8, 80);

    public static final Power[] ALL = values();

    public final String id;
    public final Element element;
    /** Essence of its element to unlock it. */
    public final int cost;
    /** Ticks before the gauntlet can be used again. */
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
