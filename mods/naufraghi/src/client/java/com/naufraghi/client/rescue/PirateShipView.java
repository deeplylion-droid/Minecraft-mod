package com.naufraghi.client.rescue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.client.render.BbModel;
import com.naufraghi.escape.Pirates;
import com.naufraghi.net.Net;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The pirates' brig, drawn from the server's {@link Net.PirateShip} like the steamer ({@link ShipView}):
 * coming from the horizon with its sails full, and, once the captain is dead and its blocks are gone,
 * going down where it lay at anchor: it heels over, the bow dips, and it slides under in a boil of bubbles.
 * While it lies at anchor it is made of blocks, and nothing is drawn here.
 */
public final class PirateShipView {
    private PirateShipView() {
    }

    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/pirate_ship.png");
    private static final Identifier GLOW = Naufraghi.id("textures/entity/pirate_ship_glow.png");
    private static final Identifier MODEL = Naufraghi.id("geometry/pirate_ship.bbmodel");
    /** The model is a quarter scale: drawn x4 it is as big as the blocks. */
    public static final float SCALE = 4.0F;
    /** Going down: how far it heels over and dips the bow (degrees), and how deep it goes (blocks). */
    public static final float SINK_ROLL = 32.0F, SINK_PITCH = 16.0F, SINK_DEPTH = 46.0F;
    /** Half the hull's length and beam, for the bubbles (blocks). */
    public static final double HALF_LENGTH = 20.0, HALF_BEAM = 5.5;

    private static Net.PirateShip state = new Net.PirateShip(Pirates.NONE, 0L, 0, 0, 0, 0, 0, 0.0F, 0.0F);
    private static @Nullable ShipModel model;
    private static boolean failed;

    public static void receive(Net.PirateShip s) {
        state = s;
    }

    /** Called when the resources are reloaded: the model is read again the next time it is drawn. */
    public static void reload() {
        model = null;
        failed = false;
    }

    private static float progress(float now) {
        return state.duration() <= 0 ? 1.0F : Mth.clamp((now - state.start()) / state.duration(), 0.0F, 1.0F);
    }

    /** Where the ship is (x, z) and its heading, at the client's game time. */
    public static double[] place(float now) {
        float t = progress(now);
        if (state.phase() != Pirates.SAILING) {
            return new double[]{state.ax(), state.az(), state.yaw0()};
        }
        // it slows down in the last fifth as it rounds up to its anchorage
        float k = t < 0.8F ? t / 0.8F * 0.9F : 0.9F + 0.1F * Mth.sin((t - 0.8F) / 0.2F * Mth.HALF_PI);
        float turn = Mth.clamp((t - 0.7F) / 0.3F, 0.0F, 1.0F);
        turn = turn * turn * (3.0F - 2.0F * turn);
        return new double[]{Mth.lerp(k, state.ax(), state.bx()), Mth.lerp(k, state.az(), state.bz()),
                state.yaw0() + Mth.wrapDegrees(state.yaw1() - state.yaw0()) * turn};
    }

    /** How far under it has gone (0..1), and the heel, for a time t of the sinking (0..1). */
    private static float sinkDepth(float t) {
        // it hangs a moment on its side, then goes faster and faster
        float u = Mth.clamp((t - 0.18F) / 0.82F, 0.0F, 1.0F);
        return u * u * (1.6F - 0.6F * u);
    }

    private static float sinkHeel(float t) {
        float u = Mth.clamp(t / 0.3F, 0.0F, 1.0F);
        return u * u * (3.0F - 2.0F * u);
    }

    private static @Nullable ShipModel model(Minecraft mc) {
        if (model == null && !failed) {
            try {
                model = new ShipModel(BbModel.load(mc.getResourceManager(), MODEL));
            } catch (RuntimeException e) {
                failed = true;
                Naufraghi.LOGGER.error("The pirate ship's model could not be read: it will not be drawn", e);
            }
        }
        return model;
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        int phase = state.phase();
        if (level == null || (phase != Pirates.SAILING && phase != Pirates.GOING_DOWN)
                || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float now = level.getGameTime() + partial;
        float t = progress(now);
        if (phase == Pirates.GOING_DOWN && t >= 1.0F) {
            return; // gone: the wreck is on the sea bed
        }
        if (now - state.start() > state.duration() + 200) {
            return; // the server's next word is late: better no ship than a frozen one
        }
        ShipModel m = model(mc);
        if (m == null) {
            return;
        }
        double[] at = place(now);
        Vec3 cam = context.levelState().cameraRenderState.pos;
        double y = level.getSeaLevel() - 0.125;
        float roll;
        float pitch;
        if (phase == Pirates.SAILING) {
            y += Math.sin(now * 0.05) * 0.12;
            // it leans with the wind and pitches on the swell
            roll = 4.0F + Mth.sin(now * 0.033F) * 1.8F;
            pitch = Mth.sin(now * 0.029F + 1.0F) * 1.1F;
        } else {
            float heel = sinkHeel(t);
            float depth = sinkDepth(t);
            y -= depth * SINK_DEPTH;
            roll = heel * SINK_ROLL + depth * 10.0F + Mth.sin(now * 0.4F) * (1.0F - depth) * 0.8F;
            pitch = depth * SINK_PITCH;
        }
        Vec3 d = new Vec3(at[0] - cam.x, y - cam.y, at[1] - cam.z);
        double dist = Math.sqrt(d.x * d.x + d.z * d.z);
        double reach = Math.max(48.0, mc.options.getEffectiveRenderDistance() * 16.0 * 0.82);
        float k = dist > reach ? (float) (reach / dist) : 1.0F;
        PoseStack poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(d.x * k, d.y * k, d.z * k);
        poseStack.rotateDegrees(Axis.YP, 180.0F - (float) at[2]);
        poseStack.rotateDegrees(Axis.ZP, roll);
        // the bow (towards -Z) goes down first
        poseStack.rotateDegrees(Axis.XP, -pitch);
        float s = SCALE * k;
        poseStack.scale(s, s, s);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        int light = LightCoordsUtil.pack(0, 15);
        float[] anim = {now, phase == Pirates.SAILING ? 1.0F : 0.0F};
        context.submitNodeCollector().submitModel(m, anim, poseStack, RenderTypes.entityCutout(TEXTURE), light, OverlayTexture.NO_OVERLAY,
                EntityRenderState.NO_OUTLINE);
        if ((level.isDarkOutside() || level.isRaining()) && phase == Pirates.SAILING) {
            context.submitNodeCollector().submitModel(m, anim, poseStack, RenderTypes.eyes(GLOW), light, OverlayTexture.NO_OVERLAY,
                    EntityRenderState.NO_OUTLINE);
        }
        poseStack.popPose();
    }

    /** Each client tick: the foam at the bow while it sails, the bubbles and the splashes while it sinks. */
    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        int phase = state.phase();
        if (phase != Pirates.SAILING && phase != Pirates.GOING_DOWN) {
            return;
        }
        float now = level.getGameTime();
        float t = progress(now);
        double[] at = place(now);
        if (mc.player.distanceToSqr(at[0], mc.player.getY(), at[1]) > 160.0 * 160.0) {
            return;
        }
        RandomSource r = level.getRandom();
        double sea = level.getSeaLevel() - 0.1;
        Vec3 fwd = Vec3.directionFromRotation(0.0F, (float) at[2]);
        Vec3 side = new Vec3(-fwd.z, 0.0, fwd.x);
        if (phase == Pirates.SAILING) {
            if (t > 0.95F) {
                return;
            }
            for (int i = 0; i < 3; i++) {
                double a = (r.nextDouble() * 2.0 - 1.0) * 2.0;
                Vec3 p = new Vec3(at[0], sea, at[1]).add(fwd.scale(HALF_LENGTH - 1.0 + r.nextDouble())).add(side.scale(a));
                level.addParticle(ParticleTypes.SPLASH, p.x, p.y, p.z, side.x * a * 0.1, 0.1, side.z * a * 0.1);
            }
            return;
        }
        if (t >= 1.0F) {
            return;
        }
        float depth = sinkDepth(t);
        // a boil of bubbles over the whole hull, stronger as it goes under, and the sea closing over it
        int n = 6 + (int) (depth * 26.0F);
        for (int i = 0; i < n; i++) {
            double along = (r.nextDouble() * 2.0 - 1.0) * HALF_LENGTH;
            double across = (r.nextDouble() * 2.0 - 1.0) * HALF_BEAM;
            Vec3 p = new Vec3(at[0], sea, at[1]).add(fwd.scale(along)).add(side.scale(across));
            level.addParticle(r.nextInt(3) == 0 ? ParticleTypes.SPLASH : ParticleTypes.BUBBLE_POP, p.x, p.y + 0.05, p.z,
                    0.0, 0.04 + r.nextDouble() * 0.1, 0.0);
            if (r.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, p.x, p.y - 1.5 - r.nextDouble() * 4.0, p.z, 0.0, 0.3, 0.0);
            }
        }
        if (depth < 0.5F && r.nextInt(2) == 0) {
            Vec3 p = new Vec3(at[0], sea + 1.5 + r.nextDouble() * 4.0, at[1]).add(fwd.scale((r.nextDouble() * 2.0 - 1.0) * HALF_LENGTH));
            level.addParticle(ParticleTypes.CLOUD, p.x, p.y, p.z, 0.0, 0.02, 0.0);
        }
    }

    /**
     * The model with its sails and flag moving. The state is {time, sailing}: under sail they are full and
     * flap a little; going down they hang slack.
     */
    private static final class ShipModel extends Model<float[]> {
        private final List<ModelPart> sails = new ArrayList<>();
        private final @Nullable ModelPart flag;

        ShipModel(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            for (String mast : new String[]{"sail_fore_", "sail_main_", "sail_mizzen_", "sail_jib_"}) {
                for (int i = 1; i <= 8; i++) {
                    ModelPart p = bb.find(mast + i);
                    if (p != null) {
                        this.sails.add(p);
                    }
                }
            }
            this.flag = bb.find("flag");
        }

        @Override
        public void setupAnim(float[] s) {
            this.resetPose();
            float t = s[0];
            boolean sailing = s[1] > 0.5F;
            for (int i = 0; i < this.sails.size(); i++) {
                ModelPart p = this.sails.get(i);
                // the bottom of a sail swings towards the bow (ModelPart z points to the stern)
                float full = sailing ? 0.16F + 0.05F * Mth.sin(t * 0.07F + i * 1.3F) : 0.03F * Mth.sin(t * 0.05F + i);
                p.xRot -= full;
            }
            if (this.flag != null) {
                this.flag.yRot += Mth.sin(t * 0.3F) * 0.25F + Mth.sin(t * 0.71F) * 0.1F;
            }
        }
    }
}
