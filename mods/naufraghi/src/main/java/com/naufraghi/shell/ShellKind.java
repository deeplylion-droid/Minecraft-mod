package com.naufraghi.shell;

import com.naufraghi.item.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.jspecify.annotations.Nullable;

/**
 * The fifteen shells of Tobia's collection, in the order of the board (five to a row: the common
 * ones, the uncommon ones, the rare ones). The index is the block's {@code kind} and the bit in the
 * collection.
 */
public enum ShellKind {
    SCALLOP("scallop", Tier.COMMON, 0xF2ECDC),
    TELLIN("tellin", Tier.COMMON, 0xF2A7B8),
    CONE("cone", Tier.COMMON, 0xE8863A),
    MUSSEL("mussel", Tier.COMMON, 0x4A5FA8),
    TURBAN("turban", Tier.COMMON, 0x5FA657),
    MUREX("murex", Tier.UNCOMMON, 0x9A5FC5),
    COWRIE("cowrie", Tier.UNCOMMON, 0xD9B98A),
    TRITON("triton", Tier.UNCOMMON, 0xB9814A),
    ABALONE("abalone", Tier.UNCOMMON, 0x6FD3C9),
    QUEEN_CONCH("queen_conch", Tier.RARE, 0xF58FA9),
    NAUTILUS("nautilus", Tier.RARE, 0xE9803A),
    BLACK_OYSTER("black_oyster", Tier.RARE, 0x6B6A86),
    STORM("storm", Tier.RARE, 0x7A96C8),
    GHOST("ghost", Tier.RARE, 0xA9F3F0),
    GOLDEN("golden", Tier.LEGENDARY, 0xF5C542);

    public enum Tier {
        COMMON(Rarity.COMMON), UNCOMMON(Rarity.UNCOMMON), RARE(Rarity.RARE), LEGENDARY(Rarity.EPIC);

        public final Rarity rarity;

        Tier(Rarity rarity) {
            this.rarity = rarity;
        }
    }

    public static final ShellKind[] ALL = values();
    public static final int COUNT = ALL.length;
    public static final int ROW = 5;
    public static final int ROWS = COUNT / ROW;
    /** Every shell: the bits of a complete collection. */
    public static final int FULL = (1 << COUNT) - 1;

    public final String id;
    public final Tier tier;
    /** Its colour (particles, the name of the shell in Tobia's lines). */
    public final int color;

    ShellKind(String id, Tier tier, int color) {
        this.id = id;
        this.tier = tier;
        this.color = color;
    }

    public int bit() {
        return 1 << this.ordinal();
    }

    public int row() {
        return this.ordinal() / ROW;
    }

    public Item item() {
        return ModItems.SHELLS[this.ordinal()];
    }

    public static ShellKind byIndex(int i) {
        return ALL[Math.floorMod(i, COUNT)];
    }

    public static @Nullable ShellKind of(ItemStack stack) {
        return stack.getItem() instanceof ShellItem s ? s.kind : null;
    }

    /** The bits of row {@code row} (0-2). */
    public static int rowBits(int row) {
        return ((1 << ROW) - 1) << (row * ROW);
    }
}
