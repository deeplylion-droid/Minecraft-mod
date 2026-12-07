package com.natale.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.natale.Natale;
import com.natale.entity.Sleigh;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/**
 * Santa's sleigh with its team: the harnessed reindeer are not entities any more, the sleigh draws them in
 * front of itself (in pairs, galloping, in the air too), with leather traces from the rings of their breast
 * bands back to the sleigh. The whole team pitches and banks with the sleigh.
 *
 * <p>Layout (Blockbench pixels in the sleigh's frame, front = -Z): the first pair at z -41, the leaders at
 * z -64, x = ±11.5 (so that no hoof ever reaches the curls of the runners, at x ±11.8 up to z -29). A single
 * reindeer walks in the middle; with three, the leader goes on the right.
 */
public class SleighRenderer extends EntityRenderer<Sleigh, SleighRenderer.State> {
    public static final Identifier TEXTURE = Natale.id("textures/entity/sleigh.png");
    public static final Identifier GLOW = Natale.id("textures/entity/sleigh_glow.png");
    public static final Identifier STRAP = Natale.id("textures/entity/strap.png");
    private static final RenderType STRAP_TYPE = RenderTypes.entityCutout(STRAP);
    private static final RenderType GLOW_TYPE = RenderTypes.eyes(GLOW);
    private static final RenderType NOSE_TYPE = RenderTypes.eyes(ReindeerRenderer.GLOW);

    public static final float TEAM_SCALE = 0.85F;
    private static final float[][] SPOT_ONE = {{0.0F, -41.0F}};
    private static final float[][] SPOTS = {{11.5F, -41.0F}, {-11.5F, -41.0F}, {11.5F, -64.0F}, {-11.5F, -64.0F}};
    /** Where a trace starts on the breast band (reindeer pixels): just outside the gold ring. */
    private static final float RING_X = 7.05F, RING_Y = 13.9F, RING_Z = -11.2F;
    /** Where the traces of the first pair turn towards the sleigh: behind the rump (reindeer pixels). */
    private static final float KINK_Z = 13.0F;
    /** Trace anchors on the sleigh (sleigh pixels): the inner ones on the dash, the outer ones on the cheeks. */
    private static final float DASH_Y = 6.0F, DASH_Z = -20.25F, CHEEK_X = 13.7F, CHEEK_Y = 8.0F, CHEEK_Z = -18.5F;
    private static final float STRAP_WIDTH = 1.0F / 16.0F;
    private static final float STRAP_THICK = 0.3F / 16.0F;

    public static class State extends EntityRenderState {
        public float yRot;
        public float hurtTime;
        public float hurtDir;
        public float damageTime;
        public float pitch;
        public float bank;
        public int reindeer;
        public final ReindeerRenderer.State[] team = new ReindeerRenderer.State[Sleigh.MAX_REINDEER];

        public State() {
            for (int i = 0; i < this.team.length; i++) {
                this.team[i] = new ReindeerRenderer.State();
            }
        }
    }

    private final SleighModel model;
    private final ReindeerModel reindeerModel;

    public SleighRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.1F;
        this.model = new SleighModel(BbModel.load(context.getResourceManager(), Natale.id("geometry/sleigh.bbmodel")));
        this.reindeerModel = new ReindeerModel(BbModel.load(context.getResourceManager(), Natale.id("geometry/reindeer.bbmodel")));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Sleigh sleigh, float partial) {
        AABB box = super.getBoundingBoxForCulling(sleigh, partial);
        return sleigh.reindeer() > 0 ? box.inflate(6.0, 3.0, 6.0) : box;
    }

    @Override
    public void extractRenderState(Sleigh e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yRot = e.getYRot(partial);
        s.hurtTime = e.getHurtTime() - partial;
        s.hurtDir = e.getHurtDir();
        s.damageTime = Math.max(e.getDamage() - partial, 0.0F);
        s.pitch = Mth.lerp(partial, e.pitchO, e.pitch);
        s.bank = Mth.lerp(partial, e.bankO, e.bank);
        s.reindeer = Math.min(e.reindeer(), Sleigh.MAX_REINDEER);
        float gallop = Mth.lerp(partial, e.gallopO, e.gallop);
        float amount = Mth.lerp(partial, e.gallopAmountO, e.gallopAmount);
        boolean flying = e.flying();
        for (int i = 0; i < s.reindeer; i++) {
            ReindeerRenderer.State r = s.team[i];
            r.inTeam = true;
            r.flying = flying;
            // each reindeer a little out of step with the others
            r.gallop = gallop + i * 1.3F;
            r.gallopAmount = amount;
            r.redNose = e.redNose(i);
            r.saddled = false;
            r.tamed = true;
            r.isBaby = false;
            r.eat = 0.0F;
            r.stand = 0.0F;
            r.mouth = 0.0F;
            r.animateTail = false;
            r.seed = i * 1.7F;
            r.ageInTicks = s.ageInTicks + i * 37.0F;
            r.yRot = 0.0F;
            r.xRot = flying ? -8.0F : 0.0F;
            r.walkAnimationPos = 0.0F;
            r.walkAnimationSpeed = 0.0F;
            r.lightCoords = s.lightCoords;
            r.outlineColor = s.outlineColor;
        }
    }

    @Override
    public void submit(State s, PoseStack ps, SubmitNodeCollector collector, CameraRenderState camera) {
        ps.pushPose();
        ps.rotateDegrees(Axis.YP, 180.0F - s.yRot);
        if (s.hurtTime > 0.0F) {
            ps.rotateDegrees(Axis.XP, Mth.sin(s.hurtTime) * s.hurtTime * s.damageTime / 10.0F * s.hurtDir);
        }
        // nose up when climbing, leaning into the turns (about the middle of the tub)
        ps.translate(0.0F, 0.45F, 0.0F);
        ps.rotateDegrees(Axis.XP, s.pitch);
        ps.rotateDegrees(Axis.ZP, -s.bank);
        ps.translate(0.0F, -0.45F, 0.0F);
        ps.scale(-1.0F, -1.0F, 1.0F);
        ps.translate(0.0F, -1.501F, 0.0F);

        collector.submitModel(this.model, s, ps, TEXTURE, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        collector.order(1).submitModel(this.model, s, ps, GLOW_TYPE, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        if (s.reindeer > 0) {
            this.submitTeam(s, ps, collector);
        }
        ps.popPose();
        super.submit(s, ps, collector, camera);
    }

    /** The reindeer and their traces, in the sleigh model's space (blocks, Y down, X mirrored). */
    private void submitTeam(State s, PoseStack ps, SubmitNodeCollector collector) {
        int n = s.reindeer;
        float[][] spots = n == 1 ? SPOT_ONE : SPOTS;
        // rings[i][0] = right side (+X in Blockbench), rings[i][1] = left side
        Vector3f[][] rings = new Vector3f[n][2];
        Vector3f[][] kinks = new Vector3f[n][2];
        for (int i = 0; i < n; i++) {
            ReindeerRenderer.State r = s.team[i];
            float ox = spots[i][0];
            float oz = spots[i][1];
            ps.pushPose();
            ps.translate(-ox / 16.0F, 1.5F, oz / 16.0F);
            ps.scale(TEAM_SCALE, TEAM_SCALE, TEAM_SCALE);
            ps.translate(0.0F, -1.5F, 0.0F);
            collector.submitModel(this.reindeerModel, r, ps, ReindeerRenderer.TEXTURE, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
            if (r.redNose) {
                collector.order(1).submitModel(this.reindeerModel, r, ps, NOSE_TYPE, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
            }
            ps.popPose();
            // the same pose the model will be drawn with, to tie the traces to the rings
            this.reindeerModel.setupAnim(r);
            for (int side = 0; side < 2; side++) {
                float sx = side == 0 ? RING_X : -RING_X;
                rings[i][side] = place(this.reindeerModel.harnessPoint(sx, RING_Y, RING_Z, new Vector3f()), ox, oz);
                kinks[i][side] = place(new Vector3f(-sx / 16.0F, (24.0F - RING_Y) / 16.0F, KINK_Z / 16.0F), ox, oz);
            }
        }

        collector.submitCustomGeometry(ps, STRAP_TYPE, (pose, buffer) -> {
            int light = s.lightCoords;
            if (n == 1) {
                for (int side = 0; side < 2; side++) {
                    float x = side == 0 ? 6.0F : -6.0F;
                    strap(buffer, pose, light, rings[0][side], kinks[0][side], sleighPoint(x, DASH_Y, DASH_Z));
                }
                return;
            }
            for (int i = 0; i < Math.min(n, 2); i++) {
                int outer = spots[i][0] > 0 ? 0 : 1;
                float sign = spots[i][0] > 0 ? 1.0F : -1.0F;
                strap(buffer, pose, light, rings[i][outer], kinks[i][outer], sleighPoint(sign * CHEEK_X, CHEEK_Y, CHEEK_Z));
                float innerX = spots[i][0] - sign * RING_X * TEAM_SCALE;
                strap(buffer, pose, light, rings[i][1 - outer], kinks[i][1 - outer], sleighPoint(innerX, DASH_Y, DASH_Z));
            }
            for (int i = 2; i < n; i++) {
                for (int side = 0; side < 2; side++) {
                    segment(buffer, pose, light, rings[i][side], rings[i - 2][side]);
                }
            }
        });
    }

    /** A point of a team reindeer's model (its own model space) moved to where that reindeer stands. */
    private static Vector3f place(Vector3f p, float ox, float oz) {
        return p.set(-ox / 16.0F + TEAM_SCALE * p.x, 1.5F + TEAM_SCALE * (p.y - 1.5F), oz / 16.0F + TEAM_SCALE * p.z);
    }

    /** A point of the sleigh (Blockbench pixels) in the sleigh model's space. */
    private static Vector3f sleighPoint(float bx, float by, float bz) {
        return new Vector3f(-bx / 16.0F, (24.0F - by) / 16.0F, bz / 16.0F);
    }

    private static void strap(VertexConsumer buffer, PoseStack.Pose pose, int light, Vector3f a, Vector3f b, Vector3f c) {
        segment(buffer, pose, light, a, b);
        segment(buffer, pose, light, b, c);
    }

    /**
     * A flat leather strap from a to b: 1 px wide, standing on its edge (like a trace hanging along a flank),
     * 0.3 px thick. The texture runs along it with square texels.
     */
    private static void segment(VertexConsumer buffer, PoseStack.Pose pose, int light, Vector3f a, Vector3f b) {
        Vector3f d = new Vector3f(b).sub(a);
        float len = d.length();
        if (len < 1.0E-4F) {
            return;
        }
        d.div(len);
        // model space is Y down: "up" is -Y
        Vector3f side = new Vector3f(d).cross(0.0F, -1.0F, 0.0F);
        if (side.lengthSquared() < 1.0E-6F) {
            side.set(1.0F, 0.0F, 0.0F);
        }
        side.normalize();
        Vector3f wide = new Vector3f(side).cross(d).normalize();
        Vector3f w = new Vector3f(wide).mul(STRAP_WIDTH * 0.5F);
        Vector3f t = new Vector3f(side).mul(STRAP_THICK * 0.5F);
        float v1 = len / (8.0F * STRAP_WIDTH);
        // the two broad faces
        face(buffer, pose, light, a, b, w, t, side, 0.0F, 1.0F, v1);
        face(buffer, pose, light, a, b, w, new Vector3f(t).negate(), new Vector3f(side).negate(), 0.0F, 1.0F, v1);
        // the two edges (a thin line of the stitched border)
        face(buffer, pose, light, a, b, t, w, wide, 0.0F, 0.125F, v1);
        face(buffer, pose, light, a, b, t, new Vector3f(w).negate(), new Vector3f(wide).negate(), 0.0F, 0.125F, v1);
    }

    /** One long face: centred at offset {@code out} from the axis a-b, spanning ±{@code across}. */
    private static void face(VertexConsumer buffer, PoseStack.Pose pose, int light, Vector3f a, Vector3f b, Vector3f across, Vector3f out,
                             Vector3f normal, float u0, float u1, float v1) {
        vertex(buffer, pose, light, a.x + out.x - across.x, a.y + out.y - across.y, a.z + out.z - across.z, u0, 0.0F, normal);
        vertex(buffer, pose, light, b.x + out.x - across.x, b.y + out.y - across.y, b.z + out.z - across.z, u0, v1, normal);
        vertex(buffer, pose, light, b.x + out.x + across.x, b.y + out.y + across.y, b.z + out.z + across.z, u1, v1, normal);
        vertex(buffer, pose, light, a.x + out.x + across.x, a.y + out.y + across.y, a.z + out.z + across.z, u1, 0.0F, normal);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, int light, float x, float y, float z, float u, float v, Vector3f n) {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
    }
}
