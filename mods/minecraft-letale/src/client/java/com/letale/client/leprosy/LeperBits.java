package com.letale.client.leprosy;

import com.letale.Letale;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;

/**
 * The leper's cartoon bits, built in code on {@code textures/entity/leper.png} (64x32, drawn 4x): big
 * ears, a big nose, buck teeth, a googly eye and three stubby fingers (white, tinted with the colour of
 * his skin, or white for teeth and eye), the bell on his belt, and the smooth holes left behind.
 * Pixels of the vanilla model: +x is the player's left, -z the front, +y down. The texture offsets must
 * match the generator's (gen_leper.py).
 */
public final class LeperBits {
    private LeperBits() {
    }

    public static final Identifier TEXTURE = Letale.id("textures/entity/leper.png");

    private static ModelPart box(int u, int v, float x, float y, float z, float w, float h, float d) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("bit", CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32).bakeRoot().getChild("bit");
    }

    // on the head (tinted with the skin)
    public static final ModelPart EAR_L = box(0, 0, 4.0F, -5.5F, -1.0F, 2.0F, 3.0F, 2.0F);
    public static final ModelPart EAR_R = box(8, 0, -6.0F, -5.5F, -1.0F, 2.0F, 3.0F, 2.0F);
    public static final ModelPart NOSE = box(16, 0, -1.0F, -4.5F, -7.0F, 2.0F, 2.0F, 3.0F);
    // on the head (white)
    /** The red nose of a cold, on anybody who is not a leper (a leper with a cold gets his own nose red). */
    public static final ModelPart COLD_NOSE = box(58, 0, -1.0F, -4.5F, -5.0F, 2.0F, 2.0F, 1.0F);
    public static final ModelPart TEETH = box(30, 0, -1.0F, -2.0F, -4.75F, 2.0F, 2.0F, 1.0F);
    public static final ModelPart EYE = box(36, 0, 0.5F, -5.0F, -5.3F, 3.0F, 3.0F, 1.0F);
    public static final ModelPart PUPIL = box(44, 0, 1.5F, -4.0F, -5.5F, 1.0F, 1.0F, 0.25F);
    // the holes
    public static final ModelPart HOLE_EAR_L = box(0, 8, 4.45F, -5.25F, -1.0F, 0.1F, 2.5F, 2.0F);
    public static final ModelPart HOLE_EAR_R = box(0, 8, -4.55F, -5.25F, -1.0F, 0.1F, 2.5F, 2.0F);
    public static final ModelPart HOLE_NOSE = box(8, 8, -1.0F, -4.5F, -4.6F, 2.0F, 2.0F, 0.1F);
    /** In front of the hole of the nose (they overlap a little): never on the same plane. */
    public static final ModelPart HOLE_EYE = box(14, 8, 0.5F, -5.0F, -4.75F, 3.0F, 3.0F, 0.1F);
    public static final ModelPart GUM = box(22, 8, -1.5F, -2.0F, -4.6F, 3.0F, 1.0F, 0.1F);
    // under the right hand (tinted): wide and slim arms
    public static final ModelPart[] FINGERS = {
            box(26, 0, -2.6F, 10.0F, -1.6F, 1.0F, 2.0F, 1.0F),
            box(26, 0, -1.5F, 10.0F, -1.6F, 1.0F, 2.0F, 1.0F),
            box(26, 0, -0.4F, 10.0F, -1.6F, 1.0F, 2.0F, 1.0F)};
    public static final ModelPart[] FINGERS_SLIM = {
            box(26, 0, -2.0F, 10.0F, -1.6F, 1.0F, 2.0F, 1.0F),
            box(26, 0, -1.0F, 10.0F, -1.6F, 1.0F, 2.0F, 1.0F),
            box(26, 0, 0.0F, 10.0F, -1.6F, 1.0F, 2.0F, 1.0F)};
    // on the belt (gold), hanging from the cord: it swings about the top of the cord
    public static final ModelPart BELL = box(48, 0, -1.0F, 1.0F, -1.0F, 2.0F, 2.0F, 2.0F);
    public static final ModelPart CORD = box(56, 0, -0.25F, 0.0F, -0.25F, 0.5F, 1.0F, 0.5F);
    /** Where the cord hangs from, on the body (left front of the belt). */
    public static final float BELL_X = 2.5F, BELL_Y = 8.0F, BELL_Z = -2.9F;

    /** The pieces on the ground: the same bits, without their place on the body (centred on 0). */
    public static final ModelPart GROUND_EAR = box(0, 0, -1.0F, -1.5F, -1.0F, 2.0F, 3.0F, 2.0F);
    public static final ModelPart GROUND_NOSE = box(16, 0, -1.0F, -1.0F, -1.5F, 2.0F, 2.0F, 3.0F);
    public static final ModelPart GROUND_TEETH = box(30, 0, -1.0F, -1.0F, -0.5F, 2.0F, 2.0F, 1.0F);
    public static final ModelPart GROUND_FINGER = box(26, 0, -0.5F, -1.0F, -0.5F, 1.0F, 2.0F, 1.0F);
    public static final ModelPart GROUND_EYE = box(36, 0, -1.5F, -1.5F, -0.5F, 3.0F, 3.0F, 1.0F);
    public static final ModelPart GROUND_PUPIL = box(44, 0, -0.5F, -0.5F, -0.75F, 1.0F, 1.0F, 0.25F);
}
