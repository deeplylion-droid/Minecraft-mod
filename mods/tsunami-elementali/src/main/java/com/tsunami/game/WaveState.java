package com.tsunami.game;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Everything a client needs to draw the game the same way as the server sees it: the bunker, the titan,
 * the wave and the flood, the dome. Times are game ticks; the client works the positions out itself
 * ({@link WaveMath}) so the wave moves smoothly without packets every tick.
 *
 * @param element     the element of the titan / wave in course (-1 none)
 * @param phase       {@link Phase} ordinal
 * @param phaseStart  game time the phase started
 * @param phaseEnd    game time it is planned to end (0 = no plan: countdowns use it)
 * @param cx          bunker centre block x
 * @param base        y of the bunker's floor (where players stand under the dome)
 * @param cz          bunker centre block z
 * @param domeR       dome radius in blocks (0 = no bunker)
 * @param tx          titan position (feet), x
 * @param ty          titan feet y
 * @param tz          titan z
 * @param tyaw        titan yaw (degrees, Minecraft convention: it looks along {@code dx, dz})
 * @param titanStart  game time the titan started rising (0 = none)
 * @param ox          where the wave starts, x (in front of the titan)
 * @param oz          where the wave starts, z
 * @param dx          wave direction, x (unit)
 * @param dz          wave direction, z
 * @param waveStart   game time the wave starts running (0 = no wave)
 * @param speed       blocks per tick
 * @param height      crest height above {@code base}
 * @param floodTop    absolute y of the flood's surface while it stands
 * @param recedeStart game time the flood starts going down (0 = not yet)
 * @param recedeTicks how long it takes
 * @param breachStart game time the dome broke (0 = whole)
 * @param integrity   0..1
 * @param flags       {@link #REINFORCED}, {@link #SHIELD}...
 */
public record WaveState(int element, int phase, long phaseStart, long phaseEnd,
                        int cx, int base, int cz, float domeR,
                        double tx, double ty, double tz, float tyaw, long titanStart,
                        double ox, double oz, float dx, float dz, long waveStart, float speed, float height, float floodTop,
                        long recedeStart, int recedeTicks,
                        long breachStart, float integrity, int flags) {

    public static final int REINFORCED = 1;
    public static final int SHIELD = 2;
    public static final int ALARM = 4;
    public static final int RADAR = 8;
    public static final int DOOR_OPEN = 16;
    public static final int TURRETS = 32;
    public static final int LIGHTS = 64;
    public static final int REACTOR = 128;
    /** Bits 8-9 of the flags: the door's direction ({@link net.minecraft.core.Direction#get2DDataValue()}). */
    public static final int FACING_SHIFT = 8;

    public static final WaveState NONE = new WaveState(-1, 0, 0, 0, 0, 0, 0, 0.0F, 0, 0, 0, 0.0F, 0, 0, 0, 1.0F, 0.0F, 0, 0.0F,
            0.0F, 0.0F, 0, 0, 0, 1.0F, 0);

    public boolean has(int flag) {
        return (this.flags & flag) != 0;
    }

    /** Where the bunker's door looks. */
    public net.minecraft.core.Direction facing() {
        return net.minecraft.core.Direction.from2DDataValue((this.flags >> FACING_SHIFT) & 3);
    }

    public boolean hasBunker() {
        return this.domeR > 0.0F;
    }

    public Phase phaseEnum() {
        return Phase.byId(this.phase);
    }

    public static final StreamCodec<ByteBuf, WaveState> CODEC = StreamCodec.of(WaveState::write, WaveState::read);

    private static void write(ByteBuf b, WaveState s) {
        b.writeByte(s.element);
        b.writeByte(s.phase);
        b.writeLong(s.phaseStart);
        b.writeLong(s.phaseEnd);
        b.writeInt(s.cx);
        b.writeInt(s.base);
        b.writeInt(s.cz);
        b.writeFloat(s.domeR);
        b.writeDouble(s.tx);
        b.writeDouble(s.ty);
        b.writeDouble(s.tz);
        b.writeFloat(s.tyaw);
        b.writeLong(s.titanStart);
        b.writeDouble(s.ox);
        b.writeDouble(s.oz);
        b.writeFloat(s.dx);
        b.writeFloat(s.dz);
        b.writeLong(s.waveStart);
        b.writeFloat(s.speed);
        b.writeFloat(s.height);
        b.writeFloat(s.floodTop);
        b.writeLong(s.recedeStart);
        b.writeInt(s.recedeTicks);
        b.writeLong(s.breachStart);
        b.writeFloat(s.integrity);
        b.writeInt(s.flags);
    }

    private static WaveState read(ByteBuf b) {
        return new WaveState(b.readByte(), b.readByte(), b.readLong(), b.readLong(), b.readInt(), b.readInt(), b.readInt(), b.readFloat(),
                b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readLong(), b.readDouble(), b.readDouble(), b.readFloat(),
                b.readFloat(), b.readLong(), b.readFloat(), b.readFloat(), b.readFloat(), b.readLong(), b.readInt(), b.readLong(),
                b.readFloat(), b.readInt());
    }
}
