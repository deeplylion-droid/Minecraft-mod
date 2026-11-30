package com.naufraghi.client.shark;

import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Shark;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * The shark's movements, in Blockbench degrees and pixels ({@link #rot}, {@link #move}): a wave that
 * runs down the body and grows towards the tail, the body bending into turns, the bite (head up, jaws
 * wide, upper jaw sliding out, snap, shake), the raft hold (teeth in a log, thrashing), death.
 */
public class SharkModel extends EntityModel<SharkRenderer.State> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart upperJaw;
    private final ModelPart tail1;
    private final ModelPart tail2;
    private final ModelPart tail3;
    private final ModelPart caudal;
    private final ModelPart finLeft;
    private final ModelPart finRight;
    private final ModelPart dorsal;
    private final ModelPart pelvicLeft;
    private final ModelPart pelvicRight;

    public SharkModel(BbModel bb) {
        super(bb.root, RenderTypes::entityCutout);
        this.body = bb.bone("body");
        this.head = bb.bone("head");
        this.jaw = bb.bone("jaw");
        this.upperJaw = bb.bone("upper_jaw");
        this.tail1 = bb.bone("tail1");
        this.tail2 = bb.bone("tail2");
        this.tail3 = bb.bone("tail3");
        this.caudal = bb.bone("caudal");
        this.finLeft = bb.bone("fin_left");
        this.finRight = bb.bone("fin_right");
        this.dorsal = bb.bone("dorsal");
        this.pelvicLeft = bb.bone("pelvic_left");
        this.pelvicRight = bb.bone("pelvic_right");
    }

    private static void rot(ModelPart p, float rx, float ry, float rz) {
        p.xRot += -rx * Mth.DEG_TO_RAD;
        p.yRot += -ry * Mth.DEG_TO_RAD;
        p.zRot += rz * Mth.DEG_TO_RAD;
    }

    private static void move(ModelPart p, float x, float y, float z) {
        p.x += -x;
        p.y += -y;
        p.z += z;
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    @Override
    public void setupAnim(SharkRenderer.State s) {
        super.setupAnim(s);
        float t = s.swim;
        boolean dead = s.deathTime > 0.0F;
        float amp = switch (s.mode) {
            case Shark.CHARGE -> 1.45F;
            case Shark.RAFT -> s.holding ? 1.7F : 1.2F;
            case Shark.RETREAT -> 1.25F;
            default -> 1.0F;
        };
        if (dead) {
            amp = 0.25F;
        }
        float bend = s.bend;
        // the wave: small at the head, wide at the tail, each link a little later
        rot(this.head, 0, -2.5F * amp * Mth.sin(t) - bend * 0.12F, 0);
        rot(this.body, 0, 2.0F * amp * Mth.sin(t - 0.5F) + bend * 0.22F, 0);
        rot(this.tail1, 0, 5.5F * amp * Mth.sin(t - 1.2F) - bend * 0.32F, 0);
        rot(this.tail2, 0, 8.5F * amp * Mth.sin(t - 1.9F) - bend * 0.32F, 0);
        rot(this.tail3, 0, 11.0F * amp * Mth.sin(t - 2.6F) - bend * 0.28F, 0);
        rot(this.caudal, 0, 15.0F * amp * Mth.sin(t - 3.3F) - bend * 0.2F, 0);
        // pectorals steer: the inner one up in a turn, a slow breathing otherwise
        float fin = 3.0F * Mth.sin(t * 0.5F);
        rot(this.finLeft, 0, 0, fin + bend * 0.25F - s.pitch * 0.2F);
        rot(this.finRight, 0, 0, -fin + bend * 0.25F + s.pitch * 0.2F);
        rot(this.pelvicLeft, 0, 0, fin * 0.5F);
        rot(this.pelvicRight, 0, 0, -fin * 0.5F);
        rot(this.dorsal, 0, bend * 0.08F, 0);

        float open = 0.0F;
        if (s.mode == Shark.BITE) {
            float a = s.action;
            if (a < Shark.SNAP - 1) {
                open = smooth(a / (Shark.SNAP - 1));
                rot(this.head, 14.0F * open, 0, 0);
            } else if (a < Shark.SNAP + 1) {
                open = 1.0F - smooth((a - (Shark.SNAP - 1)) / 2.0F);
                rot(this.head, 14.0F * open - 5.0F * (1.0F - open), 0, 0);
            } else {
                float k = 1.0F - Mth.clamp((a - Shark.SNAP - 1) / 8.0F, 0.0F, 1.0F);
                open = 0.15F * k;
                rot(this.head, -5.0F * k, 16.0F * k * Mth.sin((a - Shark.SNAP) * 1.7F), 0);
                rot(this.body, 0, -6.0F * k * Mth.sin((a - Shark.SNAP) * 1.7F + 0.6F), 0);
            }
        } else if (s.mode == Shark.RAFT) {
            if (s.holding) {
                float a = s.action;
                float tug = a % 20.0F;
                float pull = tug < 10.0F ? smooth(tug / 10.0F) : 1.0F - smooth((tug - 10.0F) / 10.0F);
                open = 0.42F + 0.12F * Mth.sin(a * 0.9F);
                rot(this.head, 10.0F + 8.0F * pull, 18.0F * Mth.sin(a * 0.75F), 6.0F * Mth.sin(a * 0.5F));
                rot(this.body, -4.0F * pull, -7.0F * Mth.sin(a * 0.75F + 0.8F), 0);
            } else {
                // coming in: the mouth starts to open in the last metres
                open = 0.15F + 0.1F * Mth.sin(s.time * 0.3F);
            }
        } else if (s.mode == Shark.CHARGE) {
            open = 0.25F + 0.1F * Mth.sin(s.time * 0.4F);
            rot(this.head, 4.0F, 0, 0);
        } else if (dead) {
            open = 0.35F;
        } else {
            // breathing: the mouth hangs a little open now and then
            open = 0.06F * (1.0F + Mth.sin(s.time * 0.05F));
        }
        rot(this.jaw, -40.0F * open, 0, 0);
        move(this.upperJaw, 0, -1.5F * open, -1.0F * open);
    }
}
