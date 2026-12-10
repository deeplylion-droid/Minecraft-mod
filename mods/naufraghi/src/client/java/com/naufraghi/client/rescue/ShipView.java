package com.naufraghi.client.rescue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.net.Net;
import com.naufraghi.rescue.Ships;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The steamer on the horizon, drawn from the server's {@link Net.Ship}: it is not an entity, so it
 * shows however far the server tracks things. The model is a quarter scale (drawn x4: 44 blocks
 * long). Beyond the fog it is drawn nearer and smaller along the same line of sight: on the screen
 * it is exactly where and as big as the real one would be, but it does not fade away.
 */
public final class ShipView {
    private ShipView() {
    }

    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/ship.png");
    private static final Identifier GLOW = Naufraghi.id("textures/entity/ship_glow.png");
    private static Net.Ship state = new Net.Ship(Ships.NONE, 0L, 0, 0, 0, 0, 0, 0.0F, 0.0F);
    private static @Nullable ShipModel model;

    public static void receive(Net.Ship s) {
        state = s;
    }

    public static boolean present() {
        return state.phase() != Ships.NONE;
    }

    private static float progress(float now) {
        return state.duration() <= 0 ? 1.0F : Mth.clamp((now - state.start()) / state.duration(), 0.0F, 1.0F);
    }

    /** Where the ship is in the world (x, z) and its heading, at the client's game time. */
    public static double[] place(float now) {
        float t = progress(now);
        float k = switch (state.phase()) {
            case Ships.NOTICED -> t * t * (3.0F - 2.0F * t);
            case Ships.LEAVING -> t * t;
            case Ships.CRASHING -> Ships.crashEase(t);
            default -> t;
        };
        float turn = Mth.clamp(t / (state.phase() == Ships.CRASHING ? 0.25F : 0.45F), 0.0F, 1.0F);
        turn = turn * turn * (3.0F - 2.0F * turn);
        return new double[]{Mth.lerp(k, state.ax(), state.bx()), Mth.lerp(k, state.az(), state.bz()),
                state.yaw0() + Mth.wrapDegrees(state.yaw1() - state.yaw0()) * turn};
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || state.phase() == Ships.NONE || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float now = level.getGameTime() + partial;
        if (now - state.start() > state.duration() + 200) {
            return; // the server's next word is late: better no ship than a frozen one
        }
        if (model == null) {
            try {
                model = new ShipModel(BbModel.load(mc.getResourceManager(), Naufraghi.id("geometry/ship.bbmodel")));
            } catch (RuntimeException e) {
                state = new Net.Ship(Ships.NONE, 0L, 0, 0, 0, 0, 0, 0.0F, 0.0F);
                return;
            }
        }
        double[] at = place(now);
        Vec3 cam = context.levelState().cameraRenderState.pos;
        double y = level.getSeaLevel() - 0.12 + Math.sin(now * 0.045) * 0.1;
        Vec3 d = new Vec3(at[0] - cam.x, y - cam.y, at[1] - cam.z);
        double dist = Math.sqrt(d.x * d.x + d.z * d.z);
        double reach = Math.max(48.0, mc.options.getEffectiveRenderDistance() * 16.0 * 0.82);
        float k = dist > reach ? (float) (reach / dist) : 1.0F;
        PoseStack poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(d.x * k, d.y * k, d.z * k);
        poseStack.rotateDegrees(Axis.YP, 180.0F - (float) at[2]);
        float roll = Mth.sin(now * 0.035F) * 1.2F;
        float pitch = Mth.sin(now * 0.027F + 1.0F) * 0.6F;
        float grow = 4.0F;
        if (state.phase() == Ships.CRASHING) {
            // it grows to the size of the wreck's blocks as it comes, and heels over in the last seconds
            float t = progress(now);
            grow = Mth.lerp(t * t, 4.0F, Ships.WRECK_SCALE);
            float last = Mth.clamp((t - 0.85F) / 0.15F, 0.0F, 1.0F);
            roll += last * last * 5.0F;
            pitch += last * 2.5F + Mth.sin(now * 0.9F) * last * 0.6F;
        }
        poseStack.rotateDegrees(Axis.ZP, roll);
        poseStack.rotateDegrees(Axis.XP, pitch);
        float s = grow * k;
        poseStack.scale(s, s, s);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        int light = LightCoordsUtil.pack(0, 15);
        float[] time = {now};
        context.submitNodeCollector().submitModel(model, time, poseStack, RenderTypes.entityCutout(TEXTURE), light, OverlayTexture.NO_OVERLAY,
                EntityRenderState.NO_OUTLINE);
        if (level.isDarkOutside() || level.isRaining()) {
            context.submitNodeCollector().submitModel(model, time, poseStack, RenderTypes.eyes(GLOW), light, OverlayTexture.NO_OVERLAY,
                    EntityRenderState.NO_OUTLINE);
        }
        poseStack.popPose();
    }

    /** The model with its smoke and its flag moving (the state is the time). */
    private static final class ShipModel extends Model<float[]> {
        private final @Nullable ModelPart[] smoke = new ModelPart[4];
        private final @Nullable ModelPart flag;

        ShipModel(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            for (int i = 0; i < 4; i++) {
                this.smoke[i] = bb.find("smoke_" + (i + 1));
            }
            this.flag = bb.find("flag");
        }

        @Override
        public void setupAnim(float[] time) {
            this.resetPose();
            float t = time[0];
            // each puff swells as it leaves the funnel, drifts up and aft, thins out, and starts again
            for (int i = 0; i < 4; i++) {
                ModelPart p = this.smoke[i];
                if (p == null) {
                    continue;
                }
                float c = (t / 90.0F + i * 0.25F) % 1.0F;
                float size = c < 0.15F ? c / 0.15F : c > 0.75F ? (1.0F - c) / 0.25F : 1.0F;
                float sc = Math.max(0.02F, size * (0.5F + 0.8F * c));
                p.xScale = sc;
                p.yScale = sc;
                p.zScale = sc;
                // ModelPart y is downwards, z towards the stern
                p.y -= (c - 0.5F) * 9.0F;
                p.z += (c - 0.5F) * 5.0F;
                p.x += Mth.sin(t * 0.05F + i * 2.0F) * 0.6F;
            }
            if (this.flag != null) {
                this.flag.yRot += Mth.sin(t * 0.3F) * 0.25F + Mth.sin(t * 0.71F) * 0.1F;
            }
        }
    }
}
