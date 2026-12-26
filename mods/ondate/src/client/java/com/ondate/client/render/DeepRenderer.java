package com.ondate.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ondate.Ondate;
import com.ondate.client.abyss.Halo;
import com.ondate.entity.DeepCreature;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Draws the two creatures of the abyss from their Blockbench models: still and swimming melt one into the other, the action
 * the server wrote plays over them from its first tick; the light of their eyes (and of the lure) shines by itself.
 */
public class DeepRenderer<T extends DeepCreature> extends EntityRenderer<T, DeepRenderer.State> {
    public static class State extends EntityRenderState {
        float age;
        float swim;
        float going;
        float yaw;
        float pitch;
        float bend;
        float scale;
        float height;
        int action;
        float actionAge;
        float hug;
        float hugAge;
        float dead;
        boolean red;
    }

    /** What is peculiar to one of the two. */
    public record Kind(String name, float middle, float swimPeriod, String[] tail, boolean lure) {
    }

    /** {@code middle}: pixels from the ground of the model to the middle it turns around. */
    public static final Kind ANGLER = new Kind("rana_pescatrice", 13.5F, 1.0F, new String[]{"coda1", "coda2"}, true);
    public static final Kind SQUID = new Kind("calamaro_colossale", 17.8F, 1.0F, new String[]{"mantello", "mantello2"}, false);

    private final Kind kind;
    private final Shape shape;
    private final Identifier texture;
    private final Identifier glow;

    public DeepRenderer(EntityRendererProvider.Context context, Kind kind) {
        super(context);
        this.kind = kind;
        this.shadowRadius = 0.0F;
        this.shape = new Shape(BbModel.load(context.getResourceManager(), Ondate.id("geometry/" + kind.name() + ".bbmodel")), kind);
        this.texture = Ondate.id("textures/entity/" + kind.name() + ".png");
        this.glow = Ondate.id("textures/entity/" + kind.name() + "_glow.png");
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.age = e.tickCount + partial;
        s.swim = Mth.lerp(partial, e.swimO, e.swim);
        s.going = Mth.lerp(partial, e.goingO, e.going);
        s.bend = Mth.lerp(partial, e.bendO, e.bend);
        s.yaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        s.pitch = e.getXRot(partial);
        s.scale = e.getScale();
        s.height = e.getBbHeight();
        s.action = e.action();
        s.actionAge = e.actionAge(partial);
        s.hug = Mth.lerp(partial, e.hugO, e.hug);
        // on the clock of the world: the server strikes the glass when the beak shuts
        s.hugAge = Math.floorMod(e.level().getGameTime(), 60L) + partial;
        s.dead = e.deathTime <= 0 ? 0.0F : e.deathTime + partial;
        s.red = e.hurtTime > 0 && e.deathTime <= 0;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        // its own lights show it a little: the lamp of the anglerfish its teeth, the eyes of the squid not much more than a shape;
        // the tentacles that slam on the glass from far away are in the light of the house
        int own = s.dead > 0.0F && !this.kind.lure() ? (int) Mth.clamp(15.0F - s.dead * 0.08F, 8.0F, 15.0F) : this.kind.lure() ? s.action == DeepCreature.LURE ? 9 : 7 : s.action == DeepCreature.SLAM && s.actionAge < 32.0F ? 13 : 3;
        s.lightCoords = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(s.lightCoords), own), LightCoordsUtil.sky(s.lightCoords));
        poseStack.pushPose();
        float k = s.scale;
        poseStack.translate(0.0F, s.height * 0.5F, 0.0F);
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
        poseStack.rotateDegrees(Axis.XP, -s.pitch);
        poseStack.scale(-k, -k, k);
        poseStack.translate(0.0F, -1.501F + this.kind.middle() / 16.0F, 0.0F);
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(s.red));
        collector.submitModel(this.shape, s, poseStack, RenderTypes.entityCutout(this.texture), s.lightCoords, overlay, -1, null, s.outlineColor);
        // it dies: its lights go out, flickering
        float light = s.dead <= 0.0F ? 1.0F : Mth.clamp(1.0F - (s.dead - 8.0F) / 26.0F, 0.0F, 1.0F) * (Mth.sin(s.dead * 1.9F) > -0.4F ? 1.0F : 0.25F);
        if (light > 0.02F) {
            int c = Math.round(255.0F * light);
            collector.order(1).submitModel(this.shape, s, poseStack, RenderTypes.eyes(this.glow), s.lightCoords, OverlayTexture.NO_OVERLAY, 0xFF000000 | c << 16 | c << 8 | c, null, 0);
        }
        if (this.kind.lure() && light > 0.02F) {
            // the halo of the lamp, where the bulb is in this very pose
            this.shape.setupAnim(s);
            Halo.lure(this.shape.bb, poseStack, collector, camera, s.age, light, s.action == DeepCreature.LURE ? 1.35F : 1.0F);
        }
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    /** The name of the boss is in its bar: over its face it would only be in the way. */
    @Override
    protected boolean shouldShowName(T e, double distance) {
        return e.shouldShowName();
    }

    @Override
    protected AABB getBoundingBoxForCulling(T e, float partial) {
        // (its arms: about 7 blocks around its middle at scale 1, 9 while it dies)
        return e.getBoundingBox().inflate(e.getBbWidth() * (this.kind.lure() ? 2.2 : e.isDeadOrDying() ? 3.7 : 2.6));
    }

    private static final class Shape extends Model<State> {
        final BbModel bb;
        private final Kind kind;

        Shape(BbModel bb, Kind kind) {
            super(bb.root, RenderTypes::entityCutout);
            this.bb = bb;
            this.kind = kind;
        }

        private BbModel.@Nullable Animation clip(String name) {
            return this.bb.animations.get(name);
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            float seconds = s.age / 20.0F;
            BbModel.Animation still = this.clip("fermo");
            BbModel.Animation swim = this.clip("nuota");
            BbModel.Animation hug = this.clip("abbraccio");
            BbModel.Animation act = s.action == DeepCreature.HUG ? null : this.clip(name(s.action));
            float t = s.actionAge / 20.0F;
            // a blow takes the place of the other poses (added to them it would go through the glass)
            float gone = act == null || t < 0.0F || t > act.length ? 0.0F : Mth.smoothstep(Mth.clamp(Math.min(t / 0.12F, (act.length - t) / 0.25F), 0.0F, 1.0F));
            // dying, whatever it was doing fades out; the arms that were around the house open as it drifts off
            float alive = s.dead <= 0.0F ? 1.0F : Mth.clamp(1.0F - s.dead / 8.0F, 0.0F, 1.0F);
            gone *= alive;
            float over = hug == null ? 0.0F : s.hug;
            float rest = (1.0F - over) * (1.0F - gone);
            if (s.dead > 0.0F) {
                BbModel.Animation die = this.clip("morte");
                if (die != null) {
                    die.apply(Math.min(s.dead / 20.0F, die.length), rest);
                }
                rest *= alive;
            }
            if (over > 0.0F) {
                hug.apply(s.hugAge / 20.0F, s.action == DeepCreature.SLAM ? over * (1.0F - gone) : over);
            }
            if (still != null && rest > 0.0F) {
                still.apply(seconds, (1.0F - s.going) * rest);
            }
            if (swim != null && rest > 0.0F) {
                swim.apply(s.swim * swim.length, s.going * rest);
            }
            if (act != null && t >= 0.0F && t <= act.length) {
                act.apply(t, (s.action == DeepCreature.INK ? 1.0F - over : 1.0F) * (s.dead > 0.0F ? gone : 1.0F));
            }
            float b = s.bend * Mth.DEG_TO_RAD * rest;
            this.turn(this.kind.tail()[0], -b * 0.45F);
            this.turn(this.kind.tail()[1], -b * 0.55F);
        }

        private static String name(int action) {
            return switch (action) {
                case DeepCreature.BITE -> "morso";
                case DeepCreature.LURE -> "esca";
                case DeepCreature.BUTT -> "spinta";
                case DeepCreature.SLAM -> "colpo";
                case DeepCreature.INK -> "inchiostro";
                default -> "";
            };
        }

        private void turn(String bone, float angle) {
            ModelPart part = this.bb.find(bone);
            if (part != null) {
                part.yRot += angle;
            }
        }
    }
}
