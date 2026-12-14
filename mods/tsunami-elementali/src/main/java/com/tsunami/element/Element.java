package com.tsunami.element;

import com.tsunami.Tsunami;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * The five elements, in the order the titans come. Every number of a tsunami is here: how tall and fast
 * the wave is, how high the flood stands over the bunker's platform and for how long, how hard it presses
 * on the dome, and the colours the client paints it with.
 */
public enum Element {
    //        name      wave  speed  flood  hold  recede  pressure  impact  colour      fog colour   fog end  dark
    ACQUA("acqua",   26.0F, 6.0F,  16.0F, 50,   12,     0.90F,    8.0F,   0x2E8BD8,  0x1C4F86,    26.0F,   0.10F),
    LAVA("lava",     30.0F, 6.5F,  16.0F, 70,   20,     1.40F,    10.0F,  0xFF7A1A,  0xC2410C,    3.5F,    0.0F),
    ACIDO("acido",   34.0F, 9.0F,  17.0F, 60,   14,     1.90F,    12.0F,  0x7CFF2A,  0x3E8F12,    9.0F,    0.0F),
    NATURA("natura", 46.0F, 7.0F,  18.0F, 55,   14,     2.00F,    15.0F,  0x4E7A2A,  0x2B3D16,    6.0F,    0.25F),
    VUOTO("vuoto",   60.0F, 11.0F, 20.0F, 70,   16,     2.60F,    20.0F,  0x8A3CFF,  0x150A26,    8.0F,    0.0F);

    /** The font with the essences' icons (glyph U+E000 + ordinal) and the HUD's other icons. */
    public static final FontDescription ICONS = new FontDescription.Resource(Tsunami.id("icone"));

    public static final Element[] ALL = values();

    /** Name used in commands and in the ids of the essences ("essenza_acqua"...). */
    public final String id;
    /** Height of the wave's crest above the bunker's platform, in blocks. */
    public final float waveHeight;
    /** Speed of the wave, blocks per second. */
    public final float speed;
    /** Height of the flood above the platform while it stands. */
    public final float floodHeight;
    /** Seconds the flood stands before it recedes. */
    public final int floodSeconds;
    /** Seconds it takes to go away. */
    public final int recedeSeconds;
    /** Percent of the dome's integrity lost per second under the flood, before any reinforcement. */
    public final float pressure;
    /** Percent of integrity the dome loses when the wall of the wave hits it. */
    public final float impact;
    /** Main colour (wave, particles, HUD). */
    public final int colour;
    /** Colour of the fog when you are in it. */
    public final int fogColour;
    /** How far you see inside it, in blocks. */
    public final float fogEnd;
    /** How much of the light it lets through is lost (for the screen tint under it). */
    public final float darkness;

    Element(String id, float waveHeight, float speed, float floodHeight, int floodSeconds, int recedeSeconds, float pressure,
            float impact, int colour, int fogColour, float fogEnd, float darkness) {
        this.id = id;
        this.waveHeight = waveHeight;
        this.speed = speed;
        this.floodHeight = floodHeight;
        this.floodSeconds = floodSeconds;
        this.recedeSeconds = recedeSeconds;
        this.pressure = pressure;
        this.impact = impact;
        this.colour = colour;
        this.fogColour = fogColour;
        this.fogEnd = fogEnd;
        this.darkness = darkness;
    }

    /** The element whose powers hurt this one's creatures twice as much (null: none). */
    public Element weakness() {
        return switch (this) {
            case ACQUA -> NATURA;
            case LAVA -> ACQUA;
            case ACIDO -> LAVA;
            case NATURA -> LAVA;
            case VUOTO -> null;
        };
    }

    /** Damage multiplier of a power of element {@code power} against a creature of this element. */
    public float hitBy(Element power) {
        if (power == null) {
            return 1.0F;
        }
        if (power == this) {
            return 0.5F;
        }
        return power == weakness() ? 2.0F : 1.0F;
    }

    public Element next() {
        return this.ordinal() + 1 < ALL.length ? ALL[this.ordinal() + 1] : null;
    }

    public String key() {
        return "element.tsunami." + this.id;
    }

    public static Element byId(String id) {
        String s = id.toLowerCase(Locale.ROOT);
        for (Element e : ALL) {
            if (e.id.equals(s)) {
                return e;
            }
        }
        return null;
    }

    public static Element byIndex(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : null;
    }

    /** The essence's icon in the {@link #ICONS} font. */
    public String glyph() {
        return String.valueOf((char) (0xE000 + this.ordinal()));
    }

    public Style fontStyle() {
        return Style.EMPTY.withFont(ICONS).withColor(ChatFormatting.WHITE);
    }

    /** "12 [icon]". */
    public MutableComponent amount(int n) {
        return Component.literal(n + " ").append(Component.literal(this.glyph()).withStyle(this.fontStyle()));
    }

    public MutableComponent title() {
        return Component.translatable(this.key()).withStyle(Style.EMPTY.withColor(this.colour));
    }

    /** One of the other icons of the font (see the order in the README of the assets). */
    public static MutableComponent icon(int index) {
        return Component.literal(String.valueOf((char) (0xE000 + index))).withStyle(Style.EMPTY.withFont(ICONS).withColor(ChatFormatting.WHITE));
    }

    public float red() {
        return ((this.colour >> 16) & 255) / 255.0F;
    }

    public float green() {
        return ((this.colour >> 8) & 255) / 255.0F;
    }

    public float blue() {
        return (this.colour & 255) / 255.0F;
    }
}
