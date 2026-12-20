package com.disabilities.condition;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * The 33 disabilities a player can have. Each one has an icon (a glyph of the badge font, U+E000 + ordinal)
 * and a colour; some pairs make no sense together and are not allowed. New ones go at the end: the
 * ordinal is the glyph and the bit (saved worlds store the names, so they do not care).
 */
public enum Condition {
    BLIND(0x9AA0B4, "cieco"),
    ACHROMATOPSIA(0xC8C8C8, "acromatopsia"),
    MYOPIA(0x8CC8F0, "miope"),
    ONE_EYE(0x7A7A80, "monocolo"),
    ALBINISM(0xFFE680, "albino"),
    DEAF(0xE8B496, "sordo"),
    MUTE(0xE05A70, "muto"),
    DYSLEXIA(0x5AAAFF, "dislessico"),
    WHEELCHAIR(0x2A6AE0, "sedia"),
    ONE_LEG(0xC08C50, "stampelle"),
    ONE_ARM(0x50B070, "monco"),
    DWARFISM(0xD06040, "nano"),
    OBESITY(0x4A8CD2, "obeso"),
    PARKINSON(0xFFDC3C, "parkinson"),
    NARCOLEPSY(0xAAC8FF, "narcolessia"),
    TOURETTE(0xF04A4A, "tourette"),
    AMNESIA(0xBE78FF, "amnesia"),
    VERTIGO(0x5ADCC8, "vertigini"),
    ASTHMA(0xF08296, "asma"),
    HEMOPHILIA(0xC8141E, "emofilia"),
    ALLERGY(0xFF78B4, "allergia"),
    // added in 1.1.0
    GIGANTISM(0xB4B43C, "gigante"),
    STRABISMUS(0xE664E6, "strabico"),
    HYPERACUSIS(0xFF8C1A, "iperacusia"),
    KYPHOSIS(0x8C64DC, "gobbo"),
    ALIEN_HAND(0x96F046, "mano"),
    ANALGESIA(0x64DCA0, "insensibile"),
    // added in 1.2.0
    FRAGILE_BONES(0xD2E6FA, "ossa"),
    DIABETES(0x3C8CFF, "diabete"),
    CLAUSTROPHOBIA(0xC0824E, "claustrofobia"),
    MIGRAINE(0xFFB428, "emicrania"),
    MOTION_SICKNESS(0x9ACD32, "cinetosi"),
    SLEEPWALKING(0x7A88FF, "sonnambulo");

    /** How many random conditions everybody gets (random mode), unless the game rules say otherwise. */
    public static final int DEFAULT_PER_PLAYER = 3;
    /** How many conditions a player picks in the chooser (random mode off), unless the game rules say otherwise. */
    public static final int DEFAULT_MIN = 2;
    public static final int DEFAULT_MAX = 4;
    /** The game rules can ask for 1 to this many. */
    public static final int MOST = 6;

    public final int color;
    /** Short Italian name used by the /disabilita command. */
    public final String command;

    Condition(int color, String command) {
        this.color = color;
        this.command = command;
    }

    /** The bit of this condition in a mask (a long: there are more than 32 of them). */
    public long bit() {
        return 1L << this.ordinal();
    }

    /** Lower-case id used in commands, translation keys and textures. */
    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** The icon as a character of the badge font. */
    public char glyph() {
        return (char) (0xE000 + this.ordinal());
    }

    public MutableComponent displayName() {
        return Component.translatable("disabilities.condition." + this.id());
    }

    public MutableComponent forYou() {
        return Component.translatable("disabilities.condition." + this.id() + ".you");
    }

    public MutableComponent forOthers() {
        return Component.translatable("disabilities.condition." + this.id() + ".others");
    }

    private static final Set<Condition> SIGHT = EnumSet.of(ACHROMATOPSIA, MYOPIA, ONE_EYE, ALBINISM, DYSLEXIA, STRABISMUS, MIGRAINE);

    /** False for pairs that cannot go together (blind and short-sighted, wheelchair and crutches...). */
    public boolean compatibleWith(Condition other) {
        if (this == other) {
            return false;
        }
        return !excludes(this, other) && !excludes(other, this);
    }

    private static boolean excludes(Condition a, Condition b) {
        return switch (a) {
            // nothing left to see for the other eye conditions, nothing to read for dyslexia
            case BLIND -> SIGHT.contains(b);
            // the wheelchair replaces the crutches
            case WHEELCHAIR -> b == ONE_LEG;
            // crutches need both arms
            case ONE_LEG -> b == ONE_ARM;
            // one eye cannot see double
            case ONE_EYE -> b == STRABISMUS;
            case GIGANTISM -> b == DWARFISM;
            case HYPERACUSIS -> b == DEAF;
            // the bent back has its own way of standing and walking
            case KYPHOSIS -> b == WHEELCHAIR || b == ONE_LEG;
            // the hand that moves on its own is the one an amputee is missing
            case ALIEN_HAND -> b == ONE_ARM;
            // two ways of sleeping that would fight each other
            case SLEEPWALKING -> b == NARCOLEPSY;
            // the casts go on arms and legs that are there, and the crutches need a body that stands straight
            case FRAGILE_BONES -> b == ONE_LEG || b == ONE_ARM || b == WHEELCHAIR || b == KYPHOSIS;
            default -> false;
        };
    }

    /** Finds a condition by its id or its command name. */
    public static Condition byId(String id) {
        String key = id.toLowerCase(Locale.ROOT);
        for (Condition c : values()) {
            if (c.id().equals(key) || c.command.equals(key)) {
                return c;
            }
        }
        return null;
    }

    /** True if all the conditions in the mask go together. */
    public static boolean compatible(long mask) {
        Condition[] all = values();
        for (int i = 0; i < all.length; i++) {
            if ((mask & all[i].bit()) == 0) {
                continue;
            }
            for (int j = i + 1; j < all.length; j++) {
                if ((mask & all[j].bit()) != 0 && !all[i].compatibleWith(all[j])) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Every condition, as a mask. */
    public static long allMask() {
        return (1L << values().length) - 1;
    }

    /** True if {@code count} conditions that go together can be picked among {@code allowed}. */
    public static boolean canPick(long allowed, int count) {
        return pick(allowed, count, 0, 0) != -1;
    }

    private static long pick(long allowed, int count, int from, long chosen) {
        if (Long.bitCount(chosen) == count) {
            return chosen;
        }
        Condition[] all = values();
        for (int i = from; i < all.length; i++) {
            Condition c = all[i];
            if ((allowed & c.bit()) == 0 || !compatible(chosen | c.bit())) {
                continue;
            }
            long found = pick(allowed, count, i + 1, chosen | c.bit());
            if (found != -1) {
                return found;
            }
        }
        return -1;
    }

    /**
     * A random set of {@code count} conditions that go together, all among {@code allowed}; -1 if
     * there is none.
     */
    public static long randomSet(long allowed, int count, java.util.Random random) {
        java.util.List<Condition> pool = new java.util.ArrayList<>();
        for (Condition c : values()) {
            if ((allowed & c.bit()) != 0) {
                pool.add(c);
            }
        }
        for (int attempt = 0; attempt < 40; attempt++) {
            java.util.Collections.shuffle(pool, random);
            long mask = 0;
            for (Condition c : pool) {
                if (Long.bitCount(mask) == count) {
                    break;
                }
                if (compatible(mask | c.bit())) {
                    mask |= c.bit();
                }
            }
            if (Long.bitCount(mask) == count) {
                return mask;
            }
        }
        return pick(allowed, count, 0, 0);
    }

    public static Condition byOrdinal(int ordinal) {
        Condition[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }
}
