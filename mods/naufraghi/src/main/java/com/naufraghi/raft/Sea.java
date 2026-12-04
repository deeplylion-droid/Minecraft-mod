package com.naufraghi.raft;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The sea's moods, one per world: the wind (direction and strength, stronger in storms) and the
 * current that makes everything adrift slowly move. They turn little by little; clients get them
 * every few seconds (Net.SeaState) for the sails and the debris.
 */
public final class Sea {
    private static final Map<ServerLevel, Sea> BY_LEVEL = new WeakHashMap<>();

    private float windAngle;
    private float windStrength = 0.6F;
    private float currentAngle;
    private final RandomSource random = RandomSource.create();

    public static Sea get(ServerLevel level) {
        return BY_LEVEL.computeIfAbsent(level, l -> {
            Sea s = new Sea();
            s.windAngle = l.getRandom().nextFloat() * Mth.TWO_PI;
            s.currentAngle = s.windAngle + 0.4F;
            return s;
        });
    }

    public void tick(ServerLevel level) {
        this.windAngle += (this.random.nextFloat() - 0.5F) * 0.004F;
        this.currentAngle += (this.windAngle - this.currentAngle) * 0.0005F + (this.random.nextFloat() - 0.5F) * 0.001F;
        float target = level.isThundering() ? 1.0F : level.isRaining() ? 0.85F : 0.45F + 0.2F * Mth.sin(level.getGameTime() * 0.0004F);
        float storm = com.naufraghi.server.Storm.strength(level);
        // in a storm the wind is stronger than a sail has ever seen, and it comes up fast
        target += storm * 0.6F;
        this.windStrength += (target - this.windStrength) * (storm > 0.0F ? 0.01F : 0.002F);
    }

    /** Unit vector the wind blows towards. */
    public Vec3 wind() {
        return new Vec3(Mth.cos(this.windAngle), 0.0, Mth.sin(this.windAngle));
    }

    public float windAngle() {
        return this.windAngle;
    }

    public float windStrength() {
        return this.windStrength;
    }

    /** The drift of the current, in blocks per tick (small). */
    public Vec3 current() {
        return new Vec3(Mth.cos(this.currentAngle), 0.0, Mth.sin(this.currentAngle)).scale(0.012);
    }

    public float currentAngle() {
        return this.currentAngle;
    }
}
