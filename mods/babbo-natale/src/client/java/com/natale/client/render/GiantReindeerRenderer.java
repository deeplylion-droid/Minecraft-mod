package com.natale.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.natale.Natale;
import com.natale.boss.ReindeerBoss;
import com.natale.boss.ReindeerShape;
import com.natale.client.fx.GiantReindeerFx;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The Ender Dragon drawn as the Giant Reindeer: the model galloping in the air (tilted when it climbs or dives
 * like the dragon), down on its knees when perched, its fairy lights glowing; the healing beams of the baubles are
 * candy canes; when it dies it rolls belly up, kicks, spins and dissolves in golden, red and green rays.
 */
public class GiantReindeerRenderer extends EntityRenderer<EnderDragon, GiantReindeerRenderer.State> {
    public static final Identifier TEXTURE = Natale.id("textures/entity/giant_reindeer.png");
    public static final Identifier GLOW = Natale.id("textures/entity/giant_reindeer_glow.png");
    /** The vanilla noise that eats the dying dragon (same use here). */
    private static final Identifier DISSOLVE = Identifier.withDefaultNamespace("textures/entity/enderdragon/dragon_exploding.png");
    public static final Identifier BEAM_TEXTURE = Natale.id("textures/entity/candy_beam.png");
    private static final RenderType DYING = RenderTypes.entityCutoutDissolve(TEXTURE, DISSOLVE);
    private static final RenderType GLOW_TYPE = RenderTypes.eyes(GLOW);
    private static final RenderType BEAM = RenderTypes.endCrystalBeam(BEAM_TEXTURE);
    private static final float HALF_SQRT_3 = (float) (Math.sqrt(3.0) / 2.0);
    private static final int[] RAY_COLORS = {0xF3C33B, 0xE0222E, 0x1FA34F, 0xFFF4D6};

    public static class State extends EntityRenderState {
        public float yaw;
        public float tilt;
        public float flapTime;
        public float perch;
        /** Ticks since the last poop (the attack animation), or -1. */
        public float attackAge = -1.0F;
        /** The blizzard breath: 0-1. */
        public float breath;
        public float deathTime;
        public boolean hasRedOverlay;
        public @Nullable Vec3 beamOffset;
    }

    private final GiantReindeerModel model;
    private final GiantReindeerModel glowModel;

    public GiantReindeerRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 2.5F;
        Identifier file = Natale.id("geometry/giant_reindeer.bbmodel");
        this.model = new GiantReindeerModel(BbModel.load(context.getResourceManager(), file, "hitbox"), false);
        this.glowModel = new GiantReindeerModel(BbModel.load(context.getResourceManager(), file, "hitbox"), true);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected boolean affectedByCulling(EnderDragon entity) {
        return false;
    }

    @Override
    public void extractRenderState(EnderDragon e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = Mth.rotLerp(partial, e.yRotO, e.getYRot());
        float history = e.isDeadOrDying() ? 0.0F : partial;
        s.tilt = ReindeerShape.tilt(e.flightHistory.get(5, history).y(), e.flightHistory.get(10, history).y());
        s.flapTime = Mth.lerp(partial, e.oFlapTime, e.flapTime);
        s.perch = e instanceof ReindeerBoss boss ? boss.natale$perch(partial) : 0.0F;
        s.deathTime = e.dragonDeathTime > 0 ? e.dragonDeathTime + partial : 0.0F;
        s.hasRedOverlay = e.hurtTime > 0;
        s.attackAge = GiantReindeerFx.attackAge(e, partial, this.model.attackTicks());
        s.breath = GiantReindeerFx.breath(e, partial);
        EndCrystal crystal = e.nearestCrystal;
        if (crystal != null && s.deathTime <= 0.0F) {
            Vec3 at = crystal.getPosition(partial).add(0.0, EndCrystalRenderer.getY(crystal.time + partial), 0.0);
            s.beamOffset = at.subtract(e.getPosition(partial));
        } else {
            s.beamOffset = null;
        }
    }

    @Override
    public void submit(State s, PoseStack ps, SubmitNodeCollector collector, CameraRenderState camera) {
        float unit = ReindeerShape.UNIT;
        ps.pushPose();
        ps.rotateDegrees(Axis.YP, -s.yaw);
        float dying = s.deathTime / 200.0F;
        if (s.deathTime > 0.0F) {
            // belly up, then a slow spin while it rises (vanilla lifts the dragon 0.1 a tick)
            float roll = Math.min(1.0F, s.deathTime / 50.0F);
            roll = roll * roll * (3.0F - 2.0F * roll);
            ps.translate(0.0F, ReindeerShape.TILT_Y * unit, 0.0F);
            ps.rotateDegrees(Axis.YP, s.deathTime * s.deathTime * 0.012F);
            ps.rotateDegrees(Axis.ZP, 180.0F * roll);
            ps.translate(0.0F, -ReindeerShape.TILT_Y * unit, 0.0F);
        }
        // the climb tilt, round the middle of the barrel
        ps.translate(0.0F, ReindeerShape.TILT_Y * unit, 0.0F);
        ps.rotateDegrees(Axis.XP, s.tilt);
        ps.translate(0.0F, -ReindeerShape.TILT_Y * unit, 0.0F);
        // perched: the whole body bows round the hind hooves
        if (s.perch > 0.0F) {
            ps.translate(0.0F, ReindeerShape.BOW_Y * unit, ReindeerShape.BOW_Z * unit);
            ps.rotateDegrees(Axis.XP, ReindeerShape.BOW * s.perch);
            ps.translate(0.0F, -ReindeerShape.BOW_Y * unit, -ReindeerShape.BOW_Z * unit);
        }
        if (s.deathTime > 0.0F) {
            ps.pushPose();
            ps.translate(0.0F, ReindeerShape.TILT_Y * unit, 0.0F);
            submitRays(ps, dying, collector);
            ps.popPose();
        }
        ps.scale(-ReindeerShape.SCALE, -ReindeerShape.SCALE, ReindeerShape.SCALE);
        ps.translate(0.0F, -1.501F, 0.0F);
        if (s.deathTime > 0.0F) {
            int fade = ARGB.white(1.0F - dying);
            collector.submitModel(this.model, s, ps, DYING, s.lightCoords, OverlayTexture.NO_OVERLAY, fade, null, s.outlineColor);
            collector.order(1).submitModel(this.glowModel, s, ps, GLOW_TYPE, s.lightCoords, OverlayTexture.NO_OVERLAY, fade, null, s.outlineColor);
        } else {
            int overlay = OverlayTexture.pack(0.0F, s.hasRedOverlay);
            collector.submitModel(this.model, s, ps, TEXTURE, s.lightCoords, overlay, s.outlineColor);
            collector.order(1).submitModel(this.glowModel, s, ps, GLOW_TYPE, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
        }
        ps.popPose();
        if (s.beamOffset != null) {
            submitBeam((float) s.beamOffset.x, (float) s.beamOffset.y, (float) s.beamOffset.z, s.ageInTicks, ps, collector, s.lightCoords);
        }
        super.submit(s, ps, collector, camera);
    }

    /** The vanilla death rays, in Christmas colours: gold, red, green and warm white. */
    private static void submitRays(PoseStack ps, float deathTime, SubmitNodeCollector collector) {
        collector.submitCustomGeometry(ps, RenderTypes.dragonRays(), (pose, buffer) -> {
            float overDrive = Math.min(deathTime > 0.8F ? (deathTime - 0.8F) / 0.2F : 0.0F, 1.0F);
            RandomSource random = RandomSource.createThreadLocalInstance(1225L);
            Vector3f origin = new Vector3f();
            Vector3f left = new Vector3f();
            Vector3f right = new Vector3f();
            Vector3f bottom = new Vector3f();
            Quaternionf rotation = new Quaternionf();
            int count = Mth.floor((deathTime + deathTime * deathTime) / 2.0F * 60.0F);
            for (int i = 0; i < count; i++) {
                rotation.rotationXYZ(random.nextFloat() * Mth.TWO_PI, random.nextFloat() * Mth.TWO_PI, random.nextFloat() * Mth.TWO_PI)
                        .rotateXYZ(random.nextFloat() * Mth.TWO_PI, random.nextFloat() * Mth.TWO_PI,
                                random.nextFloat() * Mth.TWO_PI + deathTime * Mth.HALF_PI);
                pose.rotate(rotation);
                float length = random.nextFloat() * 20.0F + 5.0F + overDrive * 10.0F;
                float width = random.nextFloat() * 2.0F + 1.0F + overDrive * 2.0F;
                int rgb = RAY_COLORS[i % RAY_COLORS.length];
                int inner = ARGB.color(Mth.floor(255.0F * (1.0F - overDrive)), 0xFFFFFF);
                int outer = ARGB.color(0, rgb);
                int mid = ARGB.color(Mth.floor(200.0F * (1.0F - overDrive)), rgb);
                left.set(-HALF_SQRT_3 * width, length, -0.5F * width);
                right.set(HALF_SQRT_3 * width, length, -0.5F * width);
                bottom.set(0.0F, length, width);
                buffer.addVertex(pose, origin).setColor(inner);
                buffer.addVertex(pose, left).setColor(outer);
                buffer.addVertex(pose, right).setColor(mid);
                buffer.addVertex(pose, origin).setColor(inner);
                buffer.addVertex(pose, right).setColor(mid);
                buffer.addVertex(pose, bottom).setColor(outer);
                buffer.addVertex(pose, origin).setColor(inner);
                buffer.addVertex(pose, bottom).setColor(outer);
                buffer.addVertex(pose, left).setColor(outer);
            }
        });
    }

    /** A copy of the vanilla crystal beam with a candy cane texture (EnderDragonRenderer.submitCrystalBeams). */
    public static void submitBeam(float dx, float dy, float dz, float time, PoseStack ps, SubmitNodeCollector collector, int light) {
        float flat = Mth.sqrt(dx * dx + dz * dz);
        float length = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        ps.pushPose();
        ps.translate(0.0F, 2.0F, 0.0F);
        ps.rotate(Axis.YP, (float) (-Math.atan2(dz, dx)) - Mth.HALF_PI);
        ps.rotate(Axis.XP, (float) (-Math.atan2(flat, dy)) - Mth.HALF_PI);
        float v0 = -time * 0.02F;
        float v1 = length / 6.0F - time * 0.02F;
        collector.submitCustomGeometry(ps, BEAM, (pose, buffer) -> {
            float lastSin = 0.0F;
            float lastCos = 0.75F;
            float lastU = 0.0F;
            for (int i = 1; i <= 8; i++) {
                float sin = Mth.sin(i * Mth.TWO_PI / 8.0F) * 0.75F;
                float cos = Mth.cos(i * Mth.TWO_PI / 8.0F) * 0.75F;
                float u = i / 8.0F;
                buffer.addVertex(pose, lastSin * 0.4F, lastCos * 0.4F, 0.0F).setColor(0xFF808080).setUv(lastU, v0)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, -1.0F, 0.0F);
                buffer.addVertex(pose, lastSin, lastCos, length).setColor(-1).setUv(lastU, v1)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, -1.0F, 0.0F);
                buffer.addVertex(pose, sin, cos, length).setColor(-1).setUv(u, v1)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, -1.0F, 0.0F);
                buffer.addVertex(pose, sin * 0.4F, cos * 0.4F, 0.0F).setColor(0xFF808080).setUv(u, v0)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, -1.0F, 0.0F);
                lastSin = sin;
                lastCos = cos;
                lastU = u;
            }
        });
        ps.popPose();
    }
}
