package com.disabilities.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * "Every disability at once" (1.3.0), one player: what they have got rid of so far (one for every death), how many
 * they may still get rid of now, and how long each one has been waiting for its turn. Those that cannot go together
 * (dwarf and giant, blind and short-sighted...) take turns: {@link #turn} picks the next set.
 *
 * @param in      this player is in the challenge
 * @param removed what they no longer have (a bit per {@link Condition})
 * @param owed    deaths they have not used yet: that many to take off
 * @param deaths  deaths since the challenge started
 * @param waited  how many turns each paused condition has been waiting (saved by name)
 * @param game    which challenge this hand belongs to (see {@link AllClock#game})
 */
public record AllHand(boolean in, long removed, int owed, int deaths, Map<String, Integer> waited, int game) {
    public static final AllHand NONE = new AllHand(false, 0L, 0, 0, Map.of(), 0);

    /** Everything, except what the file leaves out. */
    public static AllHand start(long leftOut, int game) {
        return new AllHand(true, leftOut, 0, 0, Map.of(), game);
    }

    public static final Codec<AllHand> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("in", false).forGetter(AllHand::in),
            Codec.STRING.listOf().optionalFieldOf("removed", List.of()).forGetter(h -> Picks.list(h.removed()).stream().map(Condition::id).toList()),
            Codec.INT.optionalFieldOf("owed", 0).forGetter(AllHand::owed),
            Codec.INT.optionalFieldOf("deaths", 0).forGetter(AllHand::deaths),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("waited", Map.of()).forGetter(AllHand::waited),
            Codec.INT.optionalFieldOf("game", 0).forGetter(AllHand::game)
    ).apply(i, (in, removed, owed, deaths, waited, game) -> {
        long mask = 0;
        for (String id : removed) {
            Condition c = Condition.byId(id);
            if (c != null) {
                mask |= c.bit();
            }
        }
        return new AllHand(in, mask, owed, deaths, waited, game);
    }));

    /** The clients need everything but the turns. */
    public static final StreamCodec<ByteBuf, AllHand> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, AllHand::in,
            ByteBufCodecs.VAR_LONG, AllHand::removed,
            ByteBufCodecs.VAR_INT, AllHand::owed,
            ByteBufCodecs.VAR_INT, AllHand::deaths,
            (in, removed, owed, deaths) -> new AllHand(in, removed, owed, deaths, Map.of(), 0));

    /** What this player still has, active or waiting. */
    public long pool() {
        return this.in ? Condition.allMask() & ~this.removed : 0L;
    }

    /** How many are left. */
    public int left() {
        return Long.bitCount(this.pool());
    }

    /** What is waiting for its turn, given what is at work now. */
    public long paused(long active) {
        return this.pool() & ~active;
    }

    /** One more death: {@code more} to take off (never more than there are). */
    public AllHand died(int more) {
        return new AllHand(this.in, this.removed, Math.min(this.owed + more, this.left()), this.deaths + 1, this.waited, this.game);
    }

    /** Without everything in the mask (the file leaves it out). */
    public AllHand withoutAll(long mask) {
        return new AllHand(this.in, this.removed | mask, this.owed, this.deaths, this.waited, this.game);
    }

    public AllHand without(Condition c) {
        return new AllHand(this.in, this.removed | c.bit(), Math.max(0, this.owed - 1), this.deaths, this.waited, this.game);
    }

    public AllHand with(Condition c) {
        return new AllHand(this.in, this.removed & ~c.bit(), this.owed, this.deaths, this.waited, this.game);
    }

    /** The conditions of the pool that never get in the way of another one of the pool: always at work. */
    public static long free(long pool) {
        long free = 0;
        for (Condition c : Picks.list(pool)) {
            boolean alone = true;
            for (Condition o : Picks.list(pool)) {
                if (o != c && !c.compatibleWith(o)) {
                    alone = false;
                    break;
                }
            }
            if (alone) {
                free |= c.bit();
            }
        }
        return free;
    }

    /** The next turn: as many as can stay together, those who have waited longest first. */
    public long turn(Random random) {
        long pool = this.pool();
        return fill(pool, free(pool), this.waited, random);
    }

    /** What is at work, plus whatever of the pool now goes with it (after something was taken off). */
    public long refill(long active, Random random) {
        long pool = this.pool();
        return fill(pool, active & pool, this.waited, random);
    }

    private static long fill(long pool, long mask, Map<String, Integer> waited, Random random) {
        List<Condition> rest = new ArrayList<>(Picks.list(pool & ~mask));
        java.util.Collections.shuffle(rest, random);
        rest.sort((a, b) -> waited.getOrDefault(b.id(), 0) - waited.getOrDefault(a.id(), 0));
        for (Condition c : rest) {
            if (Condition.compatible(mask | c.bit())) {
                mask |= c.bit();
            }
        }
        return mask;
    }

    /** After a turn has been picked: who is out has waited one more, who is in starts again from nothing. */
    public AllHand counted(long active) {
        Map<String, Integer> next = new HashMap<>();
        for (Condition c : Picks.list(this.paused(active))) {
            next.put(c.id(), this.waited.getOrDefault(c.id(), 0) + 1);
        }
        return new AllHand(this.in, this.removed, this.owed, this.deaths, Map.copyOf(next), this.game);
    }
}
