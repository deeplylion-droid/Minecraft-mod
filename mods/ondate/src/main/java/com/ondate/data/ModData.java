package com.ondate.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ondate.Ondate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/** The data attached to the creatures of the waves. */
public final class ModData {
    private ModData() {
    }

    /**
     * A creature of a wave (saved with it, so after a restart of the server it is still part of the game).
     *
     * @param game       the game it belongs to ({@code GameData.gameId})
     * @param wave       the wave (0-based; the number of waves for the boss and its escort)
     * @param breakSpeed how fast it breaks the weak blocks (0 = never)
     * @param attack     the damage of its blows when it has no attack of its own
     * @param flags      {@link #FLYING}, {@link #HEAVY}, {@link #BOSS}
     * @param toughness  the damage it takes is multiplied by this (a boss with more than 1024 life, Minecraft's limit,
     *                   has 1024 and takes less)
     */
    public record Raid(int game, int wave, float breakSpeed, float attack, int flags, float toughness) {
        public static final Codec<Raid> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("game").forGetter(Raid::game),
                Codec.INT.fieldOf("wave").forGetter(Raid::wave),
                Codec.FLOAT.fieldOf("break").forGetter(Raid::breakSpeed),
                Codec.FLOAT.fieldOf("attack").forGetter(Raid::attack),
                Codec.INT.fieldOf("flags").forGetter(Raid::flags),
                Codec.FLOAT.optionalFieldOf("toughness", 1.0F).forGetter(Raid::toughness)
        ).apply(i, Raid::new));

        public boolean flying() {
            return (this.flags & FLYING) != 0;
        }

        public boolean heavy() {
            return (this.flags & HEAVY) != 0;
        }

        public boolean boss() {
            return (this.flags & BOSS) != 0;
        }
    }

    public static final int FLYING = 1;
    public static final int HEAVY = 2;
    public static final int BOSS = 4;

    public static final AttachmentType<Raid> RAID = AttachmentRegistry.create(Ondate.id("ondata"), b -> b.persistent(Raid.CODEC));

    /** A creature of the deep (its {@code wave} is the stop; {@code breakSpeed} how much a blow hurts the glass). */
    public static final AttachmentType<Raid> SEA = AttachmentRegistry.create(Ondate.id("abisso"), b -> b.persistent(Raid.CODEC));

    public static void init() {
    }
}
