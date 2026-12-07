package com.natale.boss;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The Giant Reindeer's body in numbers, shared by the server (where the dragon's hit boxes go) and the client
 * (how the model is bent): both turn the same bones by the same angles, so the boxes stay on the body.
 *
 * <p>The model is giant_reindeer.bbmodel (Blockbench units, 1/16 block, front towards -Z), drawn {@link #SCALE}
 * times bigger with its origin on the dragon's position (the hind hooves {@link #BOW_Y} units below it). The
 * renderer and the parts use the same chain: the bones of the pose, the bow when perched (round the hind
 * hooves), the climb tilt (round the middle of the barrel, {@link #TILT_Y}), then the dragon's yaw.
 * Every angle here is in degrees as Blockbench writes it (a positive X rotation turns +Y towards +Z).
 */
public final class ReindeerShape {
    private ReindeerShape() {
    }

    public static final float SCALE = 2.5F;
    /** Blocks per model unit. */
    public static final float UNIT = SCALE / 16.0F;

    // bones that bend (Blockbench pivots and rest angles)
    private static final float NECK_Y = 20.0F, NECK_Z = -20.0F, NECK_REST = -38.0F;
    private static final float HEAD_Y = 37.5F, HEAD_Z = -19.5F, HEAD_REST = 18.0F;
    private static final float SHOULDER_Y = 9.0F, KNEE_Y = -5.0F, FRONT_Z = -19.4F;
    /** The bow when perched turns round the hind hooves. */
    public static final float BOW_Y = -23.4F, BOW_Z = 18.6F;
    /** The climb and dive tilt turns round the middle of the barrel. */
    public static final float TILT_Y = 13.5F;
    /** The tilt never goes past this (degrees), on the model and on the boxes. */
    public static final float MAX_TILT = 40.0F;

    // perched: down on the front knees with the head low, where the players can reach it
    public static final float BOW = -12.0F, NECK = -52.0F, HEAD = -12.0F, FRONT_LEG = 40.0F, FRONT_LOWER = -90.0F;
    /** How fast the perched pose comes and goes (weight per tick). */
    public static final float PERCH_RATE = 1.0F / 12.0F;

    /** The hit box sizes (width, height in blocks) by part name; the dragon makes its parts with these. */
    public static float[] partSize(String name, float width, float height) {
        return switch (name) {
            case "head" -> new float[]{2.6F, 2.6F};
            case "neck" -> new float[]{2.2F, 2.6F};
            case "body" -> new float[]{3.4F, 3.0F};
            case "tail" -> new float[]{3.0F, 3.0F};
            case "wing" -> new float[]{3.2F, 1.6F};
            default -> new float[]{width, height};
        };
    }

    /**
     * The middle of each part (index as in {@code EnderDragon.getSubEntities()}: head, neck, body, tail1-3,
     * wing1-2) in Blockbench units of the rest pose, and which bones carry it: 0 the body, 1 the neck, 2 neck
     * and head, 3 the front upper legs, 4 the front lower legs.
     */
    private static final float[][] PARTS = {
            {39.0F, -29.0F, 2},   // head: skull and muzzle
            {27.0F, -20.2F, 1},   // neck
            {13.5F, -8.0F, 0},    // body: the chest and the front of the barrel
            {14.0F, 15.0F, 0},    // tail1: the back of the barrel, the rump and the sack
            {-5.0F, FRONT_Z, 3},  // tail2: the front knees
            {-6.0F, BOW_Z, 0},    // tail3: the hind legs
            {-20.5F, FRONT_Z, 4}, // wing1: the front hooves
            {-20.5F, BOW_Z, 0},   // wing2: the hind hooves
    };

    /** A point (y, z) turned by {@code degrees} about the X axis through (py, pz), into {@code out}. */
    private static void turn(float[] p, float py, float pz, float degrees) {
        if (degrees == 0.0F) {
            return;
        }
        float a = degrees * Mth.DEG_TO_RAD;
        float c = Mth.cos(a), s = Mth.sin(a);
        float y = p[0] - py, z = p[1] - pz;
        p[0] = py + y * c - z * s;
        p[1] = pz + y * s + z * c;
    }

    /**
     * Where part {@code index} goes, relative to the dragon's position (blocks, world axes), for the dragon's
     * yaw, its climb tilt (degrees, see {@link #tilt}) and how perched it is (0-1).
     */
    public static Vec3 part(int index, float yaw, float tilt, float perch) {
        float[] spec = PARTS[index];
        float[] p = {spec[0], spec[1]};
        int bones = (int) spec[2];
        // the head and neck points are in their bones' own (unturned) frames: the rest angles come first
        if (bones == 2) {
            turn(p, HEAD_Y, HEAD_Z, HEAD_REST + HEAD * perch);
        }
        if (bones >= 1 && bones <= 2) {
            turn(p, NECK_Y, NECK_Z, NECK_REST + NECK * perch);
        }
        if (bones == 4) {
            turn(p, KNEE_Y, FRONT_Z, FRONT_LOWER * perch);
        }
        if (bones >= 3) {
            turn(p, SHOULDER_Y, FRONT_Z, FRONT_LEG * perch);
        }
        return place(p, yaw, tilt, perch);
    }

    /** A point given in Blockbench units of the body (no bending bone) turned into the world like the parts. */
    public static Vec3 bodyPoint(float y, float z, float yaw, float tilt, float perch) {
        return place(new float[]{y, z}, yaw, tilt, perch);
    }

    private static Vec3 place(float[] p, float yaw, float tilt, float perch) {
        turn(p, BOW_Y, BOW_Z, BOW * perch);
        turn(p, TILT_Y, 0.0F, tilt);
        // Blockbench units to blocks, then the yaw: front (-Z) goes to (sin yaw, 0, -cos yaw)
        double y = p[0] * UNIT;
        double z = p[1] * UNIT;
        double r = yaw * Mth.DEG_TO_RAD;
        return new Vec3(-Math.sin(r) * z, y, Math.cos(r) * z);
    }

    /** The climb tilt in degrees from the dragon's flight history (y 5 and 10 ticks ago), like the vanilla dragon. */
    public static float tilt(double y5, double y10) {
        return Mth.clamp((float) (y5 - y10) * 10.0F, -MAX_TILT, MAX_TILT);
    }

    /** The bow, neck and leg angles are given at full perch: the weight eases in and out. */
    public static float ease(float perch) {
        return perch * perch * (3.0F - 2.0F * perch);
    }

    // ------------------------------------------------------------------ attacks
    /** Where the poop leaves the reindeer: under the tail (Blockbench units of the body). */
    public static final float RUMP_Y = 14.0F, RUMP_Z = 31.5F;
    /** The sack on the back, where the gift bombs fly from. */
    public static final float SACK_Y = 36.0F, SACK_Z = 18.0F;
    /** The red nose (the blizzard blows from the head part, close to it). */
    public static final float NOSE_Y = 39.5F, NOSE_Z = -42.0F;
}
