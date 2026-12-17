package com.prigioni.prison;

import com.prigioni.data.Side;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where the prisons stand. The road runs along {@code u} (to the right of whoever made the complex), the plots
 * are on one side of it, along {@code v}. {@code origin} is the ground block at the corner of the poor plot on
 * the road: the poor plot is u 0..55, the market u 62..89, the rich plot u 96..151, all from v 0 inwards; the
 * road is v -7..-1. A template is built with x across the plot and z from the road inwards; placed with the
 * rotation that turns its +z to {@code facing} its +x points to the left (-u), so its origin is at the plot's
 * right end.
 */
public record Complex(BlockPos origin, Direction facing) {
    public static final int PLOT_W = 56;
    public static final int PLOT_D = 64;
    public static final int MARKET_U = 62;
    public static final int MARKET_W = 28;
    public static final int RICH_U = 96;
    public static final int ROAD_FROM = -7;
    public static final int ROAD_TO = -1;
    /** Where the road starts and ends (beyond the plots, so vehicles drive in from far away). */
    public static final int ROAD_U0 = -40;
    public static final int ROAD_U1 = 192;
    /** The lane near the plots (vehicles going to the left: their right side faces the plots). */
    public static final double LANE_V = -2.5;
    /** The far lane (vehicles going to the right). */
    public static final double FAR_LANE_V = -5.5;

    public Direction right() {
        return this.facing.getClockWise();
    }

    public Rotation rotation() {
        return switch (this.facing) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    public static int plotU(Side side) {
        return side == Side.POOR ? 0 : RICH_U;
    }

    /** The ground block at grid (u, v), {@code dy} above the ground. */
    public BlockPos block(int u, int dy, int v) {
        Direction r = this.right();
        return this.origin.offset(r.getStepX() * u + this.facing.getStepX() * v, dy, r.getStepZ() * u + this.facing.getStepZ() * v);
    }

    /** A point on the grid: (u, v) are block coordinates (u + 0.5 = the block's middle), {@code y} above the ground block's bottom. */
    public Vec3 point(double u, double y, double v) {
        Direction r = this.right();
        return new Vec3(this.origin.getX() + 0.5 + r.getStepX() * u + this.facing.getStepX() * v, this.origin.getY() + y,
                this.origin.getZ() + 0.5 + r.getStepZ() * u + this.facing.getStepZ() * v);
    }

    /** The grid coordinates (u, v) of a world point. */
    public double u(Vec3 p) {
        Direction r = this.right();
        return (p.x - this.origin.getX() - 0.5) * r.getStepX() + (p.z - this.origin.getZ() - 0.5) * r.getStepZ();
    }

    public double v(Vec3 p) {
        return (p.x - this.origin.getX() - 0.5) * this.facing.getStepX() + (p.z - this.origin.getZ() - 0.5) * this.facing.getStepZ();
    }

    /** The yaw (degrees) of someone looking along +u (to the right along the road). */
    public float yawRight() {
        return this.right().toYRot();
    }

    public float yawForward() {
        return this.facing.toYRot();
    }

    /** The template origin of a plot that starts at {@code u0} and is {@code width} wide. */
    public BlockPos templateOrigin(int u0, int width, int groundY) {
        return this.block(u0 + width - 1, -groundY, 0);
    }

    public BlockPos toWorld(int u0, int width, int groundY, BlockPos local) {
        return this.templateOrigin(u0, width, groundY).offset(StructureTemplate.transform(local, Mirror.NONE, this.rotation(), BlockPos.ZERO));
    }

    public BlockPos toLocal(int u0, int width, int groundY, BlockPos world) {
        BlockPos rel = world.subtract(this.templateOrigin(u0, width, groundY));
        return StructureTemplate.transform(rel, Mirror.NONE, inverse(this.rotation()), BlockPos.ZERO);
    }

    /** A direction of the template's frame, in the world. */
    public Direction toWorld(Direction local) {
        return this.rotation().rotate(local);
    }

    public static Rotation inverse(Rotation r) {
        return switch (r) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> r;
        };
    }

    /** The world box of a plot area (u0..u0+w-1, v0..v1), from {@code below} under the ground to {@code above} over it. */
    public AABB area(int u0, int w, int v0, int v1, int below, int above) {
        BlockPos a = this.block(u0, -below, v0);
        BlockPos b = this.block(u0 + w - 1, above, v1);
        return new AABB(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1, Math.max(a.getY(), b.getY()) + 1, Math.max(a.getZ(), b.getZ()) + 1);
    }

    public AABB plot(Side side) {
        return this.area(plotU(side), PLOT_W, 0, PLOT_D - 1, 3, 37);
    }

    public AABB market() {
        return this.area(MARKET_U, MARKET_W, 0, MARKET_W - 1, 3, 17);
    }
}
