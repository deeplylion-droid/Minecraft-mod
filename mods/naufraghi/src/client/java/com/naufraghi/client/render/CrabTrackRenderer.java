package com.naufraghi.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naufraghi.Naufraghi;
import com.naufraghi.entity.CrabTrack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The crab track: the Blockbench model (gates that flip up at the start, a bell, the banner over the
 * line, the winner's flag), four little crabs in the lanes' colours, the stakes on their plates, who
 * holds which lane, the countdown and the winner in the air above.
 */
public class CrabTrackRenderer extends EntityRenderer<CrabTrack, CrabTrackRenderer.State> {
    private static final Identifier TEXTURE = Naufraghi.id("textures/entity/crab_track.png");
    private static final Identifier[] RACERS = {Naufraghi.id("textures/entity/crab_racer_0.png"), Naufraghi.id("textures/entity/crab_racer_1.png"),
            Naufraghi.id("textures/entity/crab_racer_2.png"), Naufraghi.id("textures/entity/crab_racer_3.png")};
    /** How big a racer is next to a crab of the beach. */
    public static final float RACER_SCALE = 0.7F;
    /** The gates flip this far up (degrees). */
    public static final float GATE_OPEN = 82.0F;
    /** The beaten lanes' flags bow this far away from the track (degrees). */
    public static final float FLAG_BOW = 32.0F;
    private static final float PX = 1.0F / 16.0F;

    public static class State extends EntityRenderState {
        public float yaw;
        public float time;
        public float pop = 1.0F;
        public int phase;
        public float age;
        public int winner = -1;
        public final float[] progress = new float[CrabTrack.LANES];
        public final float[] legs = new float[CrabTrack.LANES];
        public final float[] speed = new float[CrabTrack.LANES];
        public final boolean[] cheered = new boolean[CrabTrack.LANES];
        public final String[] names = {"", "", "", ""};
        public String champion = "";
        public final ItemStackRenderState[] stakes = {new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState(),
                new ItemStackRenderState()};
        public final boolean[] staked = new boolean[CrabTrack.LANES];
        public boolean near;
        public boolean mine;
    }

    private final TrackModel track;
    private final RacerModel racer;
    private final ItemModelResolver itemModels;

    public CrabTrackRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.track = new TrackModel(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/crab_track.bbmodel")));
        this.racer = new RacerModel(BbModel.load(context.getResourceManager(), Naufraghi.id("geometry/crab.bbmodel")));
        this.itemModels = context.getItemModelResolver();
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(CrabTrack e, float partial) {
        return e.getBoundingBox().inflate(0.6, 2.4, 0.6);
    }

    @Override
    public void extractRenderState(CrabTrack e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot();
        s.time = e.level().getGameTime() + partial;
        s.pop = e.popScale(partial);
        s.phase = e.state();
        s.age = e.stateAge(partial);
        s.winner = e.winner();
        s.champion = e.champion();
        Minecraft mc = Minecraft.getInstance();
        String me = mc.player == null ? "" : mc.player.getGameProfile().name();
        s.mine = false;
        for (int i = 0; i < CrabTrack.LANES; i++) {
            s.progress[i] = Mth.lerp(partial, e.shownO[i], e.shown[i]);
            s.legs[i] = Mth.lerp(partial, e.legsO[i], e.legs[i]);
            s.speed[i] = Math.min(1.0F, Math.abs(e.legs[i] - e.legsO[i]) * 1.6F);
            s.cheered[i] = e.cheered(i);
            s.names[i] = e.laneName(i);
            s.mine |= !me.isEmpty() && me.equals(s.names[i]);
            ItemStack stake = e.stake(i);
            s.staked[i] = !stake.isEmpty();
            if (s.staked[i]) {
                this.itemModels.updateForNonLiving(s.stakes[i], stake, ItemDisplayContext.FIXED, e);
            }
        }
        s.near = mc.player != null && mc.player.distanceToSqr(e) < 5.5 * 5.5;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // in this frame +x is the track's right, +y up, -z the way the crabs run
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
        poseStack.scale(s.pop, s.pop, s.pop);
        poseStack.pushPose();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModel(this.track, s, poseStack, RenderTypes.entityCutout(TEXTURE), s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, s.outlineColor);
        poseStack.popPose();
        for (int i = 0; i < CrabTrack.LANES; i++) {
            float x = (CrabTrack.LANE_X0 + CrabTrack.LANE_STEP * i) * PX;
            float z = Mth.lerp(s.progress[i], CrabTrack.START_Z, CrabTrack.FINISH_Z) * PX;
            float mood = 0.0F;
            float turn = 90.0F;
            float hop = 0.0F;
            if (s.phase == CrabTrack.FINISHED && s.age < CrabTrack.FINISH_TICKS - CrabTrack.BACK_TICKS) {
                if (i == s.winner) {
                    // the winner dances: round and round, claws up, little hops
                    mood = 1.0F;
                    turn += s.age * 14.0F;
                    hop = Math.abs(Mth.sin(s.age * 0.45F)) * 1.6F * PX;
                } else {
                    mood = -1.0F;
                }
            } else if (s.cheered[i]) {
                mood = 0.5F;
            }
            poseStack.pushPose();
            poseStack.translate(x, CrabTrack.FLOOR_Y * PX + hop, z);
            // sideways, as crabs go
            poseStack.rotateDegrees(Axis.YP, turn);
            poseStack.scale(RACER_SCALE, RACER_SCALE, RACER_SCALE);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
            collector.submitModel(this.racer, new float[] {s.legs[i], s.speed[i], s.time, i * 7.3F, mood}, poseStack, RenderTypes.entityCutout(RACERS[i]),
                    s.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, s.outlineColor);
            poseStack.popPose();
            if (s.staked[i]) {
                poseStack.pushPose();
                poseStack.translate(x, CrabTrack.PLATE_Y * PX + 0.012F, CrabTrack.PLATE_Z * PX);
                poseStack.rotateDegrees(Axis.XP, 90.0F);
                poseStack.scale(0.3F, 0.3F, 0.3F);
                s.stakes[i].submit(poseStack, collector, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
                poseStack.popPose();
            }
        }
        poseStack.popPose();
        this.words(s, poseStack, collector, camera);
        super.submit(s, poseStack, collector, camera);
    }

    // ------------------------------------------------------------------ words in the air

    /** Blocks from the track's middle, in its own frame, to the world's (the entity's) frame. */
    private static float[] world(State s, float right, float forward) {
        float yaw = s.yaw * Mth.DEG_TO_RAD;
        // as Structure.local: forward (-sin, cos), right (-cos, -sin)
        return new float[] {-Mth.cos(yaw) * right - Mth.sin(yaw) * forward, -Mth.sin(yaw) * right + Mth.cos(yaw) * forward};
    }

    private static void word(PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, State s, float right, float up, float forward,
            Component text, float size, int colour, boolean plate) {
        Font font = Minecraft.getInstance().font;
        float[] at = world(s, right, forward);
        poseStack.pushPose();
        poseStack.translate(at[0], up, at[1]);
        poseStack.rotate(camera.orientation);
        poseStack.scale(size, -size, size);
        collector.submitText(poseStack, -font.width(text) / 2.0F, -4.0F, text.getVisualOrderText(), true, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT,
                colour, plate ? 0x55000000 : 0, 0);
        poseStack.popPose();
    }

    private void words(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float start = -CrabTrack.START_Z * PX;
        if (s.phase != CrabTrack.FINISHED) {
            // who holds which lane, over the gates
            for (int i = 0; i < CrabTrack.LANES; i++) {
                if (!s.names[i].isEmpty()) {
                    float x = (CrabTrack.LANE_X0 + CrabTrack.LANE_STEP * i) * PX;
                    word(poseStack, collector, camera, s, x, 0.95F + (i % 2) * 0.2F, start, Component.literal(s.names[i]), 0.016F,
                            0xFF000000 | CrabTrack.COLOURS[i], true);
                }
            }
        }
        if (s.phase == CrabTrack.IDLE) {
            if (!s.champion.isEmpty()) {
                String[] c = s.champion.split("\t");
                if (c.length == 2) {
                    word(poseStack, collector, camera, s, 0.0F, 1.75F, -CrabTrack.FINISH_Z * PX, Component.translatable("naufraghi.race.champion", c[0], c[1]),
                            0.016F, 0xFFFFD75E, true);
                }
            }
            if (s.near) {
                boolean any = false;
                for (String n : s.names) {
                    any |= !n.isEmpty();
                }
                word(poseStack, collector, camera, s, 0.0F, 1.5F, 0.0F,
                        Component.translatable(s.mine ? "naufraghi.race.hint_start" : any ? "naufraghi.race.hint_join" : "naufraghi.race.hint"), 0.014F, 0xFFFFFFFF, true);
            }
        } else if (s.phase == CrabTrack.COUNTDOWN) {
            int n = 3 - Math.min(2, (int) (s.age / 20.0F));
            float k = s.age % 20.0F / 20.0F;
            // each number pops in and shrinks
            float size = 0.075F * (1.25F - 0.45F * k);
            word(poseStack, collector, camera, s, 0.0F, 1.7F, 0.0F, Component.literal(String.valueOf(n)), size, n == 1 ? 0xFFFF5A3C : 0xFFFFE08A, false);
        } else if (s.phase == CrabTrack.RACING) {
            if (s.age < 22.0F) {
                float size = 0.07F * (1.0F + 0.5F * Math.min(1.0F, s.age / 6.0F));
                word(poseStack, collector, camera, s, 0.0F, 1.7F, 0.0F, Component.translatable("naufraghi.race.go"), size, 0xFF7CFF6B, false);
            } else if (s.near && s.mine) {
                word(poseStack, collector, camera, s, 0.0F, 1.5F, 0.0F, Component.translatable("naufraghi.race.hint_cheer"), 0.014F, 0xFFFFFFFF, true);
            }
        } else if (s.winner >= 0 && s.age < CrabTrack.FINISH_TICKS - 20) {
            String name = s.names[s.winner];
            Component who = name.isEmpty() ? Component.translatable("naufraghi.race.wins_crab", Component.translatable("naufraghi.race.crab." + s.winner))
                    : Component.translatable("naufraghi.race.wins", name);
            float size = 0.03F * (1.0F + 0.12F * Mth.sin(s.age * 0.35F));
            word(poseStack, collector, camera, s, 0.0F, 1.9F, -CrabTrack.FINISH_Z * PX * 0.5F, who, size, 0xFF000000 | CrabTrack.COLOURS[s.winner], true);
        }
    }

    // ------------------------------------------------------------------ models

    private static void rot(@Nullable ModelPart p, float rx, float ry, float rz) {
        if (p != null) {
            p.xRot += -rx * Mth.DEG_TO_RAD;
            p.yRot += -ry * Mth.DEG_TO_RAD;
            p.zRot += rz * Mth.DEG_TO_RAD;
        }
    }

    static final class TrackModel extends Model<State> {
        private final ModelPart[] gates = new ModelPart[CrabTrack.LANES];
        private final ModelPart[] flags = new ModelPart[CrabTrack.LANES];
        private final @Nullable ModelPart bell;
        private final @Nullable ModelPart banner;

        TrackModel(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            for (int i = 0; i < CrabTrack.LANES; i++) {
                this.gates[i] = bb.find("gate_" + i);
                this.flags[i] = bb.find("flag_" + i);
            }
            this.bell = bb.find("bell");
            this.banner = bb.find("banner");
        }

        @Override
        public void setupAnim(State s) {
            super.setupAnim(s);
            // the gates: shut, up with a bounce at the start, down again when the crabs are home
            float open;
            if (s.phase == CrabTrack.RACING) {
                float k = Math.min(1.0F, s.age / 5.0F);
                open = k + Mth.sin(Math.min(1.0F, s.age / 14.0F) * Mth.PI) * 0.12F;
            } else if (s.phase == CrabTrack.FINISHED) {
                open = Mth.clamp((CrabTrack.FINISH_TICKS - s.age) / 12.0F, 0.0F, 1.0F);
            } else {
                open = 0.0F;
            }
            for (int i = 0; i < CrabTrack.LANES; i++) {
                // a rattle while the countdown runs
                float rattle = s.phase == CrabTrack.COUNTDOWN ? Mth.sin(s.time * 2.3F + i * 1.9F) * 2.5F * Math.min(1.0F, s.age / 40.0F) : 0.0F;
                rot(this.gates[i], GATE_OPEN * open + rattle, 0.0F, 0.0F);
                ModelPart flag = this.flags[i];
                if (flag != null) {
                    // the four flags stand behind the line; at the finish the winner's grows and waves, the others bow
                    float show = s.phase == CrabTrack.FINISHED
                            ? Mth.clamp(s.age / 10.0F, 0.0F, 1.0F) * Mth.clamp((CrabTrack.FINISH_TICKS - s.age) / 12.0F, 0.0F, 1.0F) : 0.0F;
                    float sway = Mth.sin(s.time * 0.11F + i * 1.7F);
                    if (show > 0.0F && i == s.winner) {
                        float pop = 1.0F + show * (0.22F + 0.2F * Mth.sin(Math.min(1.0F, s.age / 12.0F) * Mth.PI));
                        flag.xScale = pop;
                        flag.yScale = pop;
                        flag.zScale = pop;
                        rot(flag, 0.0F, Mth.lerp(show, sway * 6.0F, Mth.sin(s.time * 0.5F) * 16.0F), Mth.lerp(show, sway * 2.5F, Mth.sin(s.time * 0.37F) * 7.0F));
                    } else {
                        float bow = show * show * (3.0F - 2.0F * show);
                        rot(flag, -FLAG_BOW * bow, sway * 6.0F * (1.0F - bow), Mth.sin(s.time * 0.09F + i) * 2.5F * (1.0F - bow));
                    }
                }
            }
            // the bell rings at the start and at the finish
            float ring = s.phase == CrabTrack.RACING ? s.age : s.phase == CrabTrack.FINISHED ? s.age : 999.0F;
            if (ring < 50.0F) {
                rot(this.bell, 0.0F, 0.0F, Mth.sin(ring * 0.9F) * 26.0F * (1.0F - ring / 50.0F));
            }
            rot(this.banner, Mth.sin(s.time * 0.08F) * 3.5F, 0.0F, 0.0F);
        }
    }

    /** A racing crab: {legs' phase, speed 0..1, time, seed, mood (-1 beaten, 0, 0.5 cheered, 1 the winner)}. */
    static final class RacerModel extends Model<float[]> {
        private final ModelPart body;
        private final ModelPart[] legs = new ModelPart[6];
        private final ModelPart armR;
        private final ModelPart armL;
        private final ModelPart fingerR;
        private final ModelPart fingerL;
        private final ModelPart eyeR;
        private final ModelPart eyeL;

        RacerModel(BbModel bb) {
            super(bb.root, RenderTypes::entityCutout);
            this.body = bb.bone("body");
            for (int i = 0; i < 3; i++) {
                this.legs[i] = bb.bone("leg_r" + (i + 1));
                this.legs[3 + i] = bb.bone("leg_l" + (i + 1));
            }
            this.armR = bb.bone("arm_r");
            this.armL = bb.bone("arm_l");
            this.fingerR = bb.bone("finger_r");
            this.fingerL = bb.bone("finger_l");
            this.eyeR = bb.bone("eye_r");
            this.eyeL = bb.bone("eye_l");
        }

        @Override
        public void setupAnim(float[] s) {
            super.setupAnim(s);
            float pos = s[0];
            float spd = s[1];
            float t = s[2];
            float seed = s[3];
            float mood = s[4];
            // at the gates they fidget; running, the legs fly
            float fidget = (1.0F - spd) * 0.18F;
            for (int i = 0; i < 6; i++) {
                boolean right = i < 3;
                float ph = pos + i * 2.1F + (right ? 0.0F : Mth.PI) + Mth.sin(t * 0.21F + seed + i) * fidget * 4.0F;
                float amp = spd + fidget;
                float lift = Math.max(0.0F, Mth.sin(ph)) * 24.0F * amp;
                rot(this.legs[i], 0.0F, Mth.cos(ph) * 13.0F * amp, right ? lift : -lift);
            }
            this.body.y += -Math.abs(Mth.sin(pos)) * 0.4F * spd;
            rot(this.body, 0.0F, 0.0F, Mth.sin(pos) * 4.0F * spd);
            if (mood >= 1.0F) {
                // claws to the sky, snapping
                float snap = Math.abs(Mth.sin(t * 0.9F)) * 38.0F;
                rot(this.armR, 46.0F + Mth.sin(t * 0.6F) * 8.0F, -14.0F, 12.0F);
                rot(this.armL, 46.0F + Mth.cos(t * 0.6F) * 8.0F, 14.0F, -12.0F);
                rot(this.fingerR, snap, 0.0F, 0.0F);
                rot(this.fingerL, 38.0F - snap, 0.0F, 0.0F);
            } else if (mood < 0.0F) {
                // beaten: claws down, eyes down
                rot(this.armR, -14.0F, 0.0F, 0.0F);
                rot(this.armL, -14.0F, 0.0F, 0.0F);
                rot(this.eyeR, -22.0F, 0.0F, 0.0F);
                rot(this.eyeL, -22.0F, 0.0F, 0.0F);
                this.body.y += 0.25F;
            } else {
                float k = Mth.sin(t * 0.11F + seed);
                float click = k > 0.9F ? (k - 0.9F) / 0.1F : 0.0F;
                rot(this.fingerR, click * 30.0F + mood * Math.abs(Mth.sin(t * 0.8F)) * 30.0F, 0.0F, 0.0F);
                rot(this.fingerL, Math.max(0.0F, Mth.sin(t * 0.09F + seed * 3.0F) - 0.9F) / 0.1F * 30.0F, 0.0F, 0.0F);
                rot(this.armR, Mth.sin(t * 0.05F + seed) * 4.0F + mood * 24.0F, 0.0F, 0.0F);
                rot(this.armL, Mth.cos(t * 0.05F + seed) * 4.0F + mood * 24.0F, 0.0F, 0.0F);
            }
            if (mood >= 0.0F) {
                rot(this.eyeR, Mth.sin(t * 0.2F + seed) * 6.0F, 0.0F, 0.0F);
                rot(this.eyeL, Mth.sin(t * 0.17F + seed * 2.0F) * 6.0F, 0.0F, 0.0F);
            }
        }
    }
}
