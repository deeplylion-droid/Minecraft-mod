package com.troll.client.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.troll.Troll;
import com.troll.client.render.BbModel;
import com.troll.creature.CreatureAct;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The four sharks (cub, young, adult, giant): Blockbench models with their animations, used for the creature player and
 * for the sharks that swim by themselves. Everything about the moment to draw is in a {@link SharkPose}.
 */
public final class SharkModels {
    /** Pixels from the nose to the tip of the tail, and the height of the body's axis, of each model. */
    private static final float[] LONG = {22.0F, 41.98F, 84.05F, 150.04F};
    private static final float[] AXIS = {5.2F, 6.6F, 10.6F, 22.0F};

    private static final class Shape extends Model<SharkPose> {
        final BbModel bb;

        Shape(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.bb = bb;
        }

        private BbModel.@Nullable Animation clip(String name) {
            return this.bb.animations.get(name);
        }

        @Override
        public void setupAnim(SharkPose p) {
            super.setupAnim(p);
            float seconds = p.age / 20.0F;
            BbModel.Animation still = this.clip("fermo");
            BbModel.Animation swim = this.clip("nuota");
            BbModel.Animation out = this.clip("fuori");
            if (p.dead > 0.0F) {
                if (still != null) {
                    still.apply(seconds * 0.3F, 0.4F);
                }
            } else {
                // the smaller ones lie on their side out of the water: it fades in, or they would flip in one frame
                float land = out == null ? 0.0F : p.out;
                if (land > 0.0F) {
                    out.apply(seconds, land);
                }
                if (still != null) {
                    still.apply(seconds, (1.0F - p.going) * (1.0F - land));
                }
                if (swim != null) {
                    swim.apply(p.swim * swim.length, p.going * (1.0F - land));
                }
            }
            String name = switch (p.act) {
                case CreatureAct.BITE, CreatureAct.EAT, CreatureAct.CRUNCH -> "morso";
                case CreatureAct.DASH -> "scatto";
                case CreatureAct.WAVE -> "onda";
                case CreatureAct.CALL -> "richiamo";
                default -> null;
            };
            BbModel.Animation act = name == null ? null : this.clip(name);
            if (act != null && p.actAge >= 0.0F && p.actAge / 20.0F <= act.length) {
                act.apply(p.actAge / 20.0F, 1.0F);
            }
            BbModel.Animation grow = this.clip("cresce");
            if (grow != null && p.grown >= 0.0F) {
                // it springs open at 55% of the clip: just when the body becomes the next one (halfway through GROW)
                float t = p.grown / 20.0F - (CreatureAct.GROW / 40.0F - 0.55F * grow.length);
                if (t >= 0.0F && t < grow.length) {
                    grow.apply(t, 1.0F);
                }
            }
            // the body follows the turn: the head leads, the tail comes after
            float b = p.bend * Mth.DEG_TO_RAD;
            turn("testa", b * 0.35F);
            turn("coda1", -b * 0.35F);
            turn("coda2", -b * 0.35F);
            turn("coda3", -b * 0.3F);
        }

        private void turn(String bone, float angle) {
            ModelPart part = this.bb.find(bone);
            if (part != null) {
                part.yRot += angle;
            }
        }
    }

    private static final List<Shape> SHAPES = new ArrayList<>();

    private SharkModels() {
    }

    /** Called when the renderers are made (at the start, and at every resource reload). */
    public static void load(ResourceManager manager) {
        SHAPES.clear();
        for (int i = 1; i <= 4; i++) {
            SHAPES.add(new Shape(BbModel.load(manager, Troll.id("geometry/squalo_" + i + ".bbmodel"))));
        }
    }

    /** Which of the four bodies a stage has: with four stages one each, with more or fewer they are spread out. */
    public static int body(int stage, int last) {
        return last <= 0 ? 3 : Mth.clamp(Math.round(stage * 3.0F / last), 0, 3);
    }

    private static Identifier texture(int body, boolean hostile) {
        return Troll.id("textures/entity/squalo_" + (body + 1) + (hostile && (body == 1 || body == 2) ? "_ostile" : "") + ".png");
    }

    private static Identifier glow(int body, boolean hostile) {
        return Troll.id("textures/entity/squalo_" + (body + 1) + (hostile && (body == 1 || body == 2) ? "_ostile" : "") + "_glow.png");
    }

    /** Draws it with its feet (the bottom of its hitbox) at the origin of {@code pose}, in the world's axes. */
    public static void submit(SharkPose p, PoseStack poseStack, SubmitNodeCollector collector, int light, int outline) {
        if (SHAPES.size() < 4) {
            return;
        }
        int body = p.body;
        float length = p.length;
        float puff = 1.0F;
        if (p.grown >= 0.0F && p.grown < CreatureAct.GROW) {
            // it swells, and halfway through it is the next one
            float k = p.grown / CreatureAct.GROW;
            float to = p.length;
            float smooth = k * k * (3.0F - 2.0F * k);
            length = Mth.lerp(smooth, p.fromLength, to);
            if (k < 0.5F) {
                body = p.fromBody;
            }
            puff = 1.0F + 0.12F * Mth.sin(k * Mth.PI * 5.0F) * (1.0F - k);
        }
        Shape shape = SHAPES.get(body);
        float scale = length * 16.0F / LONG[body] * puff;
        poseStack.pushPose();
        // in the water it turns around the middle of its hitbox; on land its belly lies on the ground
        poseStack.translate(0.0F, Mth.lerp(p.out, p.height * 0.5F, AXIS[body] / 16.0F * scale), 0.0F);
        poseStack.rotateDegrees(Axis.YP, 180.0F - p.yaw);
        poseStack.rotateDegrees(Axis.XP, -p.pitch);
        if (p.dead > 0.0F) {
            poseStack.rotateDegrees(Axis.ZP, 180.0F * Math.min(1.0F, p.dead));
        }
        poseStack.scale(-scale, -scale, scale);
        poseStack.translate(0.0F, -1.501F + AXIS[body] / 16.0F, 0.0F);
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(p.red > 0.0F));
        collector.submitModel(shape, p, poseStack, RenderTypes.entityCutout(texture(body, p.hostile)), light, overlay, -1, null, outline);
        collector.order(1).submitModel(shape, p, poseStack, RenderTypes.eyes(glow(body, p.hostile)), light, OverlayTexture.NO_OVERLAY, -1, null, 0);
        poseStack.popPose();
    }
}
