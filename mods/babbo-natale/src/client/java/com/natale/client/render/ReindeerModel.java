package com.natale.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The reindeer (reindeer.bbmodel): walking, trotting, grazing, chewing and rearing are done here in code;
 * in the sleigh's team the same model gallops in the air. Bones that a model edited in Blockbench lacks
 * are simply skipped.
 */
public class ReindeerModel extends EntityModel<ReindeerRenderer.State> {
    private final @Nullable ModelPart body, neck, head, jaw, tail, earR, earL, nose, noseRed, antlerR, antlerL, collar, saddle, harness;
    private final @Nullable ModelPart[] legs = new ModelPart[4];
    private final @Nullable ModelPart[] lower = new ModelPart[4];

    public ReindeerModel(BbModel bb) {
        super(bb.root, RenderTypes::entityCutout);
        this.body = bb.find("body");
        this.neck = bb.find("neck");
        this.head = bb.find("head");
        this.jaw = bb.find("jaw");
        this.tail = bb.find("tail");
        this.earR = bb.find("ear_r");
        this.earL = bb.find("ear_l");
        this.nose = bb.find("nose");
        this.noseRed = bb.find("nose_red");
        this.antlerR = bb.find("antler_r");
        this.antlerL = bb.find("antler_l");
        this.collar = bb.find("collar");
        this.saddle = bb.find("saddle");
        this.harness = bb.find("harness");
        String[] names = {"leg_fr", "leg_fl", "leg_hr", "leg_hl"};
        for (int i = 0; i < 4; i++) {
            this.legs[i] = bb.find(names[i]);
            this.lower[i] = bb.find(names[i] + "_lo");
        }
    }

    private static void show(@Nullable ModelPart p, boolean visible) {
        if (p != null) {
            p.visible = visible;
        }
    }

    private static void turn(@Nullable ModelPart p, float x, float y, float z) {
        if (p != null) {
            p.xRot += x;
            p.yRot += y;
            p.zRot += z;
        }
    }

    @Override
    public void setupAnim(ReindeerRenderer.State s) {
        super.setupAnim(s);
        show(this.nose, !s.redNose);
        show(this.noseRed, s.redNose);
        show(this.saddle, s.saddled && !s.inTeam);
        show(this.collar, s.tamed && !s.inTeam);
        show(this.harness, s.inTeam);
        show(this.antlerR, !s.isBaby);
        show(this.antlerL, !s.isBaby);
        float age = s.ageInTicks;

        if (s.inTeam) {
            this.gallop(s.gallop, s.flying, s.gallopAmount);
        } else {
            this.walk(s.walkAnimationPos, Math.min(1.0F, s.walkAnimationSpeed * 1.6F));
        }

        // looking around: most of the turn in the neck, the rest in the head
        float yaw = Mth.clamp(s.yRot, -50.0F, 50.0F) * Mth.DEG_TO_RAD;
        float pitch = Mth.clamp(s.xRot, -30.0F, 40.0F) * Mth.DEG_TO_RAD;
        float graze = s.eat;
        float rear = s.stand;
        turn(this.neck, pitch * 0.5F * (1.0F - graze) + graze * 1.25F - rear * 0.35F, yaw * 0.6F * (1.0F - graze), 0.0F);
        turn(this.head, pitch * 0.5F * (1.0F - graze) + graze * 0.3F + rear * 0.25F, yaw * 0.4F * (1.0F - graze), 0.0F);
        // chewing while grazing, mouth open when fed or neighing
        float chew = graze > 0.1F ? (0.5F + 0.5F * Mth.sin(age * 0.9F)) * 0.25F * graze : 0.0F;
        turn(this.jaw, s.mouth * 0.45F + chew, 0.0F, 0.0F);
        // the tail flicks, the ears twitch now and then
        float flick = s.animateTail ? Mth.sin(age * 0.9F) * 0.45F : Mth.sin(age * 0.07F) * 0.08F;
        turn(this.tail, 0.0F, flick, 0.0F);
        float twitchR = Math.max(0.0F, Mth.sin(age * 0.11F + s.seed) - 0.92F) * 4.0F;
        float twitchL = Math.max(0.0F, Mth.sin(age * 0.13F + s.seed * 1.7F) - 0.92F) * 4.0F;
        turn(this.earR, 0.0F, 0.0F, -twitchR * 0.5F);
        turn(this.earL, 0.0F, 0.0F, twitchL * 0.5F);
        // breathing
        if (this.body != null) {
            this.body.y += Mth.sin(age * 0.1F + s.seed) * 0.08F;
        }
        // rearing: the whole body turns up in the renderer; the front legs paw the air
        if (rear > 0.0F) {
            float paw = Mth.sin(age * 0.6F);
            turn(this.legs[0], -rear * (0.9F + 0.3F * paw), 0.0F, 0.0F);
            turn(this.legs[1], -rear * (0.9F - 0.3F * paw), 0.0F, 0.0F);
            turn(this.lower[0], rear * 1.3F, 0.0F, 0.0F);
            turn(this.lower[1], rear * 1.3F, 0.0F, 0.0F);
            turn(this.legs[2], rear * 0.5F, 0.0F, 0.0F);
            turn(this.legs[3], rear * 0.5F, 0.0F, 0.0F);
            turn(this.lower[2], -rear * 0.4F, 0.0F, 0.0F);
            turn(this.lower[3], -rear * 0.4F, 0.0F, 0.0F);
        }
    }

    /** A walk with diagonal pairs (front right with hind left); the knees fold while a leg swings forward. */
    private void walk(float pos, float speed) {
        if (speed < 0.01F) {
            return;
        }
        float p = pos * 0.6662F;
        float[] phase = {0.0F, Mth.PI, Mth.PI, 0.0F};
        for (int i = 0; i < 4; i++) {
            float c = Mth.cos(p + phase[i]);
            float lift = Math.max(0.0F, Mth.sin(p + phase[i]));
            turn(this.legs[i], c * 0.9F * speed, 0.0F, 0.0F);
            // front knees fold the hoof back, hind hocks bring it forward
            turn(this.lower[i], (i < 2 ? 1.0F : -0.8F) * lift * 0.9F * speed, 0.0F, 0.0F);
        }
        turn(this.neck, Mth.sin(p * 2.0F) * 0.04F * speed, 0.0F, 0.0F);
    }

    /** The flying gallop of the sleigh's team: front legs together, hind legs together, a beat later. */
    private void gallop(float g, boolean flying, float amount) {
        if (amount < 0.01F) {
            return;
        }
        float p = g * 0.55F;
        float reach = (flying ? 1.0F : 0.85F) * amount;
        float[] off = {0.0F, 0.35F, 2.3F, 2.65F};
        for (int i = 0; i < 4; i++) {
            float sw = Mth.sin(p + off[i]);
            float tuck = Math.max(0.0F, Mth.cos(p + off[i]));
            turn(this.legs[i], (i < 2 ? -sw : sw) * 0.85F * reach, 0.0F, 0.0F);
            turn(this.lower[i], (i < 2 ? 1.1F : -0.9F) * tuck * reach, 0.0F, 0.0F);
        }
        turn(this.body, Mth.sin(p) * 0.06F * amount, 0.0F, 0.0F);
        turn(this.neck, Mth.sin(p + 0.8F) * 0.12F * amount, 0.0F, 0.0F);
        turn(this.head, -Mth.sin(p + 0.8F) * 0.08F * amount, 0.0F, 0.0F);
        turn(this.tail, -0.4F * amount, 0.0F, 0.0F);
    }

    /**
     * Where a point of the harness (Blockbench pixels) is after {@link #setupAnim}, in the model's own space
     * (blocks, Y down, the way the parts are drawn): used to tie the traces to the rings of the breast band.
     */
    public Vector3f harnessPoint(float bx, float by, float bz, Vector3f out) {
        if (this.body == null || this.harness == null) {
            return out.set(-bx / 16.0F, (24.0F - by) / 16.0F, bz / 16.0F);
        }
        PartPose b = this.body.getInitialPose();
        PartPose h = this.harness.getInitialPose();
        // the point in the harness bone's own frame (both bones have no rest rotation)
        float lx = -bx - b.x() - h.x();
        float ly = 24.0F - by - b.y() - h.y();
        float lz = bz - b.z() - h.z();
        PoseStack ps = new PoseStack();
        this.root().translateAndRotate(ps);
        this.body.translateAndRotate(ps);
        this.harness.translateAndRotate(ps);
        return ps.last().pose().transformPosition(lx / 16.0F, ly / 16.0F, lz / 16.0F, out);
    }
}
