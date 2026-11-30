package com.naufraghi.client.anaconda;

import com.naufraghi.client.render.BbModel;
import com.naufraghi.entity.Anaconda;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * The anaconda's head: the jaw opens to hiss, wide to strike, enormously to swallow (the head rises
 * and gulps), the forked tongue flicks out now and then. Angles in Blockbench degrees ({@link #rot}).
 */
public class AnacondaHeadModel extends EntityModel<AnacondaRenderer.State> {
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart tongue;
    private final ModelPart forkLeft;
    private final ModelPart forkRight;

    public AnacondaHeadModel(BbModel bb) {
        super(bb.root, RenderTypes::entityCutoutCull);
        this.head = bb.bone("head");
        this.jaw = bb.bone("jaw");
        this.tongue = bb.bone("tongue");
        this.forkLeft = bb.bone("fork_l");
        this.forkRight = bb.bone("fork_r");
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
    public void setupAnim(AnacondaRenderer.State s) {
        super.setupAnim(s);
        float open = 0.0F;
        float lift = 0.0F;
        float a = s.age;
        switch (s.mode) {
            case Anaconda.STALK -> open = 0.08F + 0.06F * Mth.sin(s.time * 0.3F);
            case Anaconda.STRIKE -> open = smooth(a / 4.0F);
            case Anaconda.COIL -> {
                open = 0.25F + 0.1F * Mth.sin(s.time * 0.5F);
                lift = 8.0F;
            }
            case Anaconda.SWALLOW -> {
                // unhinged jaw, the head pulling over the prey in gulps
                open = 0.75F + 0.25F * Mth.sin(a * 0.5F);
                lift = 14.0F * smooth(a / 6.0F) * (1.0F - smooth((a - Anaconda.SWALLOWED_AT) / 8.0F));
            }
            case Anaconda.SPIT -> {
                open = a < Anaconda.SPIT_AT ? smooth(a / Anaconda.SPIT_AT) : 1.0F - smooth((a - Anaconda.SPIT_AT - 4) / 8.0F);
                lift = 25.0F * (a < Anaconda.SPIT_AT ? smooth(a / Anaconda.SPIT_AT) : 1.0F - smooth((a - Anaconda.SPIT_AT) / 12.0F));
            }
            default -> {
            }
        }
        rot(this.head, lift, 0, 0);
        rot(this.jaw, -78.0F * open, 0, 0);
        // the tongue: out and back, the fork tips wagging
        float t = open > 0.3F ? 0.0F : s.tongue;
        this.tongue.visible = t > 0.02F;
        move(this.tongue, 0, 0, -4.5F * t);
        rot(this.tongue, -6.0F * t, 0, 0);
        float wag = 14.0F * Mth.sin(s.time * 2.4F) * t;
        rot(this.forkLeft, 0, wag, 0);
        rot(this.forkRight, 0, wag, 0);
    }
}
