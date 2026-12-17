package com.tsunami.client.wave;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tsunami.Tsunami;
import com.tsunami.client.ClientGame;
import com.tsunami.client.render.AnimModel;
import com.tsunami.client.render.AnimState;
import com.tsunami.client.render.Specs;
import com.tsunami.element.Element;
import com.tsunami.entity.ModEntities;
import com.tsunami.game.WaveState;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The titan of the element: its boss drawn as a giant on the horizon, playing its {@code titan} animation
 * (it rises out of the ground, roars, raises its arms and slams them down at 9.5 s, when the wave starts),
 * then it sinks back. It is not an entity: every client draws it from the game state. Beyond the fog it
 * is drawn nearer and smaller along the same line of sight (it looks as big, but never fades away),
 * standing on the ground at the drawn distance.
 */
public final class TitanView {
    private TitanView() {
    }

    /** How tall the titan stands, in blocks. */
    public static final float HEIGHT = 56.0F;
    /** Seconds of the titan animation: out of the ground, the end of the animation, sinking back. */
    public static final float RISE = 3.0F;
    public static final float END = 12.0F;
    public static final float SINK = 4.0F;

    private static final AnimModel[][] MODELS = new AnimModel[Element.ALL.length][];
    private static final Identifier[] TEXTURES = new Identifier[Element.ALL.length];
    private static final Identifier[] GLOWS = new Identifier[Element.ALL.length];
    private static final AnimState STATE = new AnimState();

    /** After a resource reload the models are loaded again. */
    public static void reload() {
        for (int i = 0; i < MODELS.length; i++) {
            MODELS[i] = null;
        }
    }

    /** The boss's model of this element: opaque, gel (or null), glow (or null). */
    public static AnimModel[] models(Element e) {
        int i = e.ordinal();
        if (MODELS[i] == null) {
            var manager = Minecraft.getInstance().getResourceManager();
            AnimModel.Spec spec = Specs.boss(e);
            AnimModel gel = AnimModel.load(manager, spec, AnimModel.Pass.GEL);
            Identifier glow = Tsunami.id("textures/entity/" + spec.name() + "_glow.png");
            boolean hasGlow = manager.getResource(glow).isPresent();
            MODELS[i] = new AnimModel[] {AnimModel.load(manager, spec, AnimModel.Pass.OPAQUE), gel.hasGel() ? gel : null,
                    hasGlow ? AnimModel.load(manager, spec, AnimModel.Pass.ALL) : null};
            TEXTURES[i] = Tsunami.id("textures/entity/" + spec.name() + ".png");
            GLOWS[i] = hasGlow ? glow : null;
        }
        return MODELS[i];
    }

    public static Identifier texture(Element e) {
        models(e);
        return TEXTURES[e.ordinal()];
    }

    public static Identifier glow(Element e) {
        models(e);
        return GLOWS[e.ordinal()];
    }

    private static float smooth(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    private static double groundY = Double.NaN;
    private static long groundOf = 0L;

    /**
     * The height of the ground under the titan: where it really is when it is drawn there, else the
     * ground at the drawn point (smoothed, because that point moves with the camera).
     */
    private static double ground(ClientLevel level, WaveState w, Vec3 cam, double x, double z, float k) {
        if (k >= 1.0F) {
            return w.ty();
        }
        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(cam.x + x), Mth.floor(cam.z + z));
        double target = h > level.getMinY() ? h : w.ty();
        if (Double.isNaN(groundY) || groundOf != w.titanStart()) {
            groundY = target;
            groundOf = w.titanStart();
        } else {
            groundY += (target - groundY) * 0.08;
        }
        return w.ty() + (groundY - w.ty()) * Mth.clamp((1.0F - k) * 5.0F, 0.0F, 1.0F);
    }

    /** Seconds since the titan started rising, or -1 when there is no titan to draw. */
    public static float seconds(float now) {
        WaveState w = ClientGame.wave;
        if (w.titanStart() == 0L || w.element() < 0) {
            return -1.0F;
        }
        float t = (now - w.titanStart()) / 20.0F;
        return t < 0.0F || t > END + SINK ? -1.0F : t;
    }

    public static void submit(LevelRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Element e = ClientGame.element();
        if (level == null || e == null || !ClientGame.inOverworld()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float now = level.getGameTime() + partial;
        float t = seconds(now);
        if (t < 0.0F) {
            return;
        }
        WaveState w = ClientGame.wave;
        AnimModel[] m = models(e);
        if (m[0].empty) {
            return;
        }
        float bossHeight = ModEntities.boss(e).getDimensions().height();
        float scale = HEIGHT / bossHeight;
        float sink = 0.0F;
        if (t < RISE) {
            sink = (1.0F - smooth(t / RISE)) * HEIGHT * 1.05F;
        } else if (t > END) {
            sink = smooth((t - END) / SINK) * HEIGHT * 1.1F;
        }
        STATE.forced = "titan";
        STATE.forcedTime = Math.min(t, END);
        STATE.ageInTicks = now;
        STATE.dying = -1.0F;
        STATE.action = 0;
        STATE.walkAnimationSpeed = 0.0F;
        STATE.scale = scale;
        STATE.yRot = 0.0F;
        STATE.xRot = 0.0F;
        STATE.element = e;
        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        double dx = w.tx() - cam.x;
        double dz = w.tz() - cam.z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        double reach = Math.max(64.0, mc.options.getEffectiveRenderDistance() * 16.0 * 0.82);
        float k = dist > reach ? (float) (reach / dist) : 1.0F;
        // Drawn nearer and smaller, it keeps its size on screen; its feet stand on the ground that is
        // really there at the drawn distance (scaling the height too would leave it floating in the air
        // whenever the camera is above the ground).
        double dy = ground(level, w, cam, dx * k, dz * k, k) - cam.y - sink * k;
        PoseStack poseStack = ctx.poseStack();
        SubmitNodeCollector collector = ctx.submitNodeCollector();
        poseStack.pushPose();
        poseStack.translate(dx * k, dy, dz * k);
        poseStack.rotateDegrees(Axis.YP, 180.0F - w.tyaw());
        float s = scale * k;
        poseStack.scale(s, s, s);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        int i = e.ordinal();
        int light = LightCoordsUtil.pack(e == Element.LAVA || e == Element.VUOTO ? 15 : 4, 15);
        collector.submitModel(m[0], STATE, poseStack, RenderTypes.entityCutout(TEXTURES[i]), light, OverlayTexture.NO_OVERLAY,
                EntityRenderState.NO_OUTLINE);
        if (m[1] != null) {
            collector.order(1).submitModel(m[1], STATE, poseStack, RenderTypes.entityTranslucent(TEXTURES[i]), light, OverlayTexture.NO_OVERLAY,
                    EntityRenderState.NO_OUTLINE);
        }
        if (m[2] != null) {
            collector.order(2).submitModel(m[2], STATE, poseStack, RenderTypes.eyes(GLOWS[i]), light, OverlayTexture.NO_OVERLAY,
                    EntityRenderState.NO_OUTLINE);
        }
        poseStack.popPose();
    }
}
