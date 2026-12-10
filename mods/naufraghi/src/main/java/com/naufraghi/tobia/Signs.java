package com.naufraghi.tobia;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * Tobia does not talk: his bubbles are pictograms. A bubble is a string of glyphs of the font
 * {@code naufraghi:signs} (see {@link Glyphs}, generated) and plain characters (numbers, "×"), sent with
 * the bubble key {@link #KEY}; '\n' starts a new row. The client draws the glyphs in their own colours
 * and the rest in ink.
 */
public final class Signs {
    private Signs() {
    }

    public static final String KEY = "#signs";
    public static final String NEWLINE = "\n";

    /** Characters (glyphs), strings (numbers...), items and stacks (their glyph), in a row. */
    public static String of(Object... parts) {
        StringBuilder b = new StringBuilder();
        for (Object o : parts) {
            switch (o) {
                case null -> b.append(Glyphs.QUESTION);
                case Character c -> b.append(c.charValue());
                case String s -> b.append(s);
                case Integer n -> b.append(n.intValue());
                case ItemStack st -> b.append(item(st.getItem()));
                case ItemLike il -> b.append(item(il.asItem()));
                default -> b.append(Glyphs.QUESTION);
            }
        }
        return b.toString();
    }

    /** An item's glyph (a question mark if it has none). */
    public static char item(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        Character c = Glyphs.ITEMS.get(id);
        if (c == null && MISSING.add(id)) {
            com.naufraghi.Naufraghi.LOGGER.warn("No pictogram for {}: Tobia shows a question mark", id);
        }
        return c != null ? c : Glyphs.QUESTION;
    }

    private static final java.util.Set<String> MISSING = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static boolean hasGlyph(Item item) {
        return Glyphs.ITEMS.containsKey(BuiltInRegistries.ITEM.getKey(item).toString());
    }

    /** "×n" (nothing for one). */
    public static String times(int n) {
        return n > 1 ? "×" + n : "";
    }

    /** True for a character of the pictogram font. */
    public static boolean glyph(char c) {
        return c >= 0xE000 && c <= 0xE7FF;
    }

    /** The font of the pictograms. */
    public static final net.minecraft.network.chat.FontDescription FONT =
            new net.minecraft.network.chat.FontDescription.Resource(com.naufraghi.Naufraghi.id("signs"));

    /** A row of pictograms as a chat component (the action bar, a title): glyphs in their own colours. */
    public static net.minecraft.network.chat.MutableComponent component(String signs) {
        net.minecraft.network.chat.MutableComponent out = net.minecraft.network.chat.Component.empty();
        net.minecraft.network.chat.Style pictos = net.minecraft.network.chat.Style.EMPTY.withFont(FONT).withColor(0xFFFFFF);
        StringBuilder run = new StringBuilder();
        boolean inGlyphs = false;
        for (int i = 0; i <= signs.length(); i++) {
            boolean end = i == signs.length();
            char c = end ? 0 : signs.charAt(i);
            if (c == '\n') {
                c = ' ';
            }
            boolean g = !end && glyph(c);
            if (end || (g != inGlyphs && run.length() > 0)) {
                if (run.length() > 0) {
                    out.append(net.minecraft.network.chat.Component.literal(run.toString())
                            .withStyle(inGlyphs ? pictos : net.minecraft.network.chat.Style.EMPTY.withColor(0xFFFFFF)));
                }
                run.setLength(0);
            }
            if (!end) {
                run.append(c);
                inGlyphs = g;
            }
        }
        return out;
    }

    /** One of these at random. */
    public static String pick(net.minecraft.util.RandomSource r, String... options) {
        return options[r.nextInt(options.length)];
    }
}
