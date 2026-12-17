package com.prigioni.client.cctv;

import com.prigioni.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The director watches the prison through its security cameras: the view jumps into the lens of a camera, which
 * pans slowly left and right; arrows (or A/D, or a click) go to the next camera, Esc comes back. The camera mixin
 * puts the view there; {@link CameraScreen} draws the screen of the monitor and takes the keys.
 */
public final class CameraView {
    private CameraView() {
    }

    /** How far the camera turns each way, and how long a full sweep takes (ticks). */
    public static final float PAN = 35.0F;
    public static final float PAN_TICKS = 240.0F;
    /** Cameras look down this much. */
    public static final float PITCH = 26.0F;

    public record View(Vec3 position, float yaw, float pitch) {
    }

    private static final List<BlockPos> POSITIONS = new ArrayList<>();
    private static final List<Direction> FACINGS = new ArrayList<>();
    private static int index;
    private static boolean active;
    /** When the view changed camera (for the static noise of the switch). */
    private static int switched;
    private static int ticks;

    public static void open(Net.Cameras p) {
        POSITIONS.clear();
        FACINGS.clear();
        for (int i = 0; i < p.positions().size(); i++) {
            POSITIONS.add(p.positions().get(i));
            FACINGS.add(Direction.from2DDataValue(i < p.facings().size() ? p.facings().get(i) : 0));
        }
        if (POSITIONS.isEmpty()) {
            return;
        }
        index = Mth.clamp(index, 0, POSITIONS.size() - 1);
        active = true;
        switched = ticks;
        Minecraft mc = Minecraft.getInstance();
        mc.gui.setScreen(new CameraScreen());
    }

    public static boolean active() {
        return active;
    }

    public static void close() {
        active = false;
    }

    public static void next(int d) {
        if (POSITIONS.isEmpty()) {
            return;
        }
        index = Math.floorMod(index + d, POSITIONS.size());
        switched = ticks;
    }

    public static int index() {
        return index;
    }

    public static int count() {
        return POSITIONS.size();
    }

    /** Ticks since the last switch of camera. */
    public static int sinceSwitch() {
        return ticks - switched;
    }

    public static void tick(Minecraft mc) {
        ticks++;
        if (active && (mc.player == null || mc.level == null)) {
            active = false;
        }
        if (active && !(mc.gui.screen() instanceof CameraScreen)) {
            active = false;
        }
    }

    public static @Nullable View view(float partial) {
        if (!active || POSITIONS.isEmpty()) {
            return null;
        }
        BlockPos b = POSITIONS.get(index);
        Direction f = FACINGS.get(index);
        float t = ticks + partial;
        float yaw = f.toYRot() + Mth.sin(t * Mth.TWO_PI / PAN_TICKS) * PAN;
        Vec3 out = Vec3.atLowerCornerOf(f.getUnitVec3i()).scale(0.45);
        Vec3 position = Vec3.atCenterOf(b).add(out).add(0.0, -0.12, 0.0);
        return new View(position, yaw, PITCH);
    }

    public static void reset() {
        active = false;
        POSITIONS.clear();
        FACINGS.clear();
        index = 0;
    }
}
