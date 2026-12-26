package com.ondate.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The colossal squid: it wraps its arms around the house and squeezes. How open its arms are follows how far it is from the
 * window it goes for (the clients know which one), so they are never seen inside the room.
 */
public class ColossalSquid extends DeepCreature {
    /** From its middle to the pane its arms lie on, in the hug (the model's plane of the glass, pixels). */
    private static final double HUG_PLANE = 23.6;
    /** From its middle to the pane its two long tentacles slam on (pixels), and where the clubs land: to the sides, and up. */
    private static final double SLAM_PLANE = 92.0;
    public static final double CLUB_SIDE = 18.3;
    public static final double CLUB_UP = 12.9;
    /** Nearer than this (pixels) it must not turn away from the glass: its limbs would sweep through the room. */
    private static final double CLEAR = 104.0;
    /** The beak shuts on the glass at this tick of every half loop of the hug (the loop runs on the clock of the world). */
    public static final int GNAW_EVERY = 30;
    public static final int GNAW_AT = 25;
    /** How much of the hug its pose must have at a distance (pixels) from the pane: nothing crosses the glass. */
    private static final float[][] OPEN = {{23.6F, 1.0F}, {26.0F, 0.98F}, {34.0F, 0.91F}, {45.0F, 0.81F}, {58.0F, 0.715F}, {72.0F, 0.615F}, {84.0F, 0.52F},
            {90.0F, 0.47F}, {96.0F, 0.41F}, {104.0F, 0.33F}, {150.0F, 0.0F}};

    private static final EntityDataAccessor<BlockPos> PANE = SynchedEntityData.defineId(ColossalSquid.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> SIDE = SynchedEntityData.defineId(ColossalSquid.class, EntityDataSerializers.INT);

    public ColossalSquid(EntityType<? extends ColossalSquid> type, Level level) {
        super(type, level);
        this.xpReward = 40;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 110.0).add(Attributes.ATTACK_DAMAGE, 8.0).add(Attributes.MOVEMENT_SPEED, 1.0)
                .add(Attributes.FOLLOW_RANGE, 40.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PANE, BlockPos.ZERO);
        builder.define(SIDE, -1);
    }

    /** The window it goes for (server), or null when it swims off. */
    public void pane(@Nullable BlockPos at, Direction side) {
        if (at != null) {
            this.entityData.set(PANE, at);
        }
        this.entityData.set(SIDE, at == null ? -1 : side.get3DDataValue());
    }

    /** From its middle to the outer face of its window, in blocks; or a lot, with no window. */
    public double paneDistance() {
        int side = this.entityData.get(SIDE);
        if (side < 0) {
            return 1000.0;
        }
        Direction s = Direction.from3DDataValue(side);
        Vec3 face = Vec3.atCenterOf(this.entityData.get(PANE)).add(s.getStepX() * 0.5, s.getStepY() * 0.5, s.getStepZ() * 0.5);
        Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.5, 0.0).subtract(face);
        return from.x * s.getStepX() + from.y * s.getStepY() + from.z * s.getStepZ();
    }

    @Override
    protected float openArms() {
        float d = (float) (this.paneDistance() * 16.0 / Math.max(0.05, this.getScale()));
        if (d <= OPEN[0][0]) {
            return 1.0F;
        }
        for (int i = 1; i < OPEN.length; i++) {
            if (d < OPEN[i][0]) {
                return Mth.lerp((d - OPEN[i - 1][0]) / (OPEN[i][0] - OPEN[i - 1][0]), OPEN[i - 1][1], OPEN[i][1]);
            }
        }
        return 0.0F;
    }

    @Override
    public double reach() {
        return HUG_PLANE / 16.0 * this.getScale();
    }

    public double slamReach() {
        return SLAM_PLANE / 16.0 * this.getScale();
    }

    public double clear() {
        return CLEAR / 16.0 * this.getScale();
    }

    @Override
    protected float strokes(float speed) {
        return 0.012F + speed * 0.06F;
    }

    /** It lets go of the house and drifts away from it while it rolls over: its limbs never sweep through the room. */
    @Override
    protected Vec3 sinking(int tick) {
        int side = this.entityData.get(SIDE);
        if (side < 0) {
            return super.sinking(tick);
        }
        Direction s = Direction.from3DDataValue(side);
        double v = 0.25 * this.getScale() * Math.pow(0.965, tick - 1);
        this.noPhysics = true;
        return new Vec3(s.getStepX() * v, s.getStepY() * v - 0.02, s.getStepZ() * v);
    }

    @Override
    protected int deathTicks() {
        return 72;
    }
}
