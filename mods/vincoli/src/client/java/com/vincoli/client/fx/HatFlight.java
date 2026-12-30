package com.vincoli.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.vincoli.client.ClientGame;
import com.vincoli.client.render.BodyLayers;
import com.vincoli.game.Match;
import com.vincoli.net.Net;
import com.vincoli.vincolo.Vincolo;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** In a change the hats take off by themselves and fly to the heads of their new owners. */
public final class HatFlight {
    private HatFlight() {
    }

    private record Flight(UUID from, UUID to, int mask) {
    }

    /** The new owner puts it on when the server says so, a moment after it lands: until then it stays on his head. */
    private static final int OVER = Match.CHANGE_AT + 6;

    private static List<Flight> flights = List.of();
    private static int age = -1;

    public static void reset() {
        flights = List.of();
        age = -1;
    }

    public static void start(List<Net.Card> cards) {
        List<Flight> out = new ArrayList<>();
        for (Net.Card c : cards) {
            int jobs = c.mask() & Vincolo.JOBS;
            for (Net.Card o : cards) {
                if (jobs != 0 && !c.from().isEmpty() && o.name().equals(c.from()) && !o.id().equals(c.id())) {
                    out.add(new Flight(o.id(), c.id(), jobs));
                }
            }
        }
        flights = out;
        age = 0;
    }

    public static void tick() {
        if (age >= 0 && ++age > OVER) {
            reset();
        }
    }

    /** Is his head without a hat now, because hats are in the air? */
    public static boolean bare(UUID id) {
        if (age < Match.HATS_FLY || flights.isEmpty()) {
            return false;
        }
        for (Flight f : flights) {
            if (f.to.equals(id)) {
                // from the take-off until what he has is what was flying to him
                Net.Person p = ClientGame.person(id);
                Player here = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getPlayerByUUID(id);
                boolean arrived = here != null && (com.vincoli.data.ModData.mask(here) & Vincolo.JOBS) == f.mask;
                return p == null || !(arrived && age >= Match.CHANGE_AT);
            }
        }
        return false;
    }

    private static @Nullable Vec3 neck(Minecraft mc, UUID id, float partial) {
        Player p = mc.level == null ? null : mc.level.getPlayerByUUID(id);
        return p == null ? null : p.getPosition(partial).add(0.0, 1.406 * p.getScale() - (p.isCrouching() ? 0.25 : 0.0), 0.0);
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (age < Match.HATS_FLY || flights.isEmpty() || mc.level == null) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float t = age + partial;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        PoseStack poseStack = context.poseStack();
        for (Flight f : flights) {
            Vec3 a = neck(mc, f.from, partial);
            Vec3 b = neck(mc, f.to, partial);
            boolean self = mc.player != null && f.to.equals(mc.player.getUUID()) && mc.options.getCameraType().isFirstPerson();
            float k = Mth.clamp((t - Match.HATS_FLY) / (Match.CHANGE_AT - Match.HATS_FLY), 0.0F, 1.0F);
            if (a == null || b == null || a.distanceToSqr(b) > 128.0 * 128.0 || k >= 1.0F && (self || !bare(f.to))) {
                continue;
            }
            float s = k * k * (3.0F - 2.0F * k);
            double high = Math.min(7.0, 1.6 + a.distanceTo(b) * 0.22);
            Vec3 at = a.lerp(b, s).add(0.0, Mth.sin(s * Mth.PI) * high, 0.0);
            if (at.distanceToSqr(camera) < 0.8) {
                continue;
            }
            Player owner = mc.level.getPlayerByUUID(k < 0.5F ? f.from : f.to);
            float yaw = owner == null ? 0.0F : owner.getViewYRot(partial);
            int light = LightCoordsUtil.getLightCoords(mc.level, BlockPos.containing(at.x, at.y + 0.6, at.z));
            poseStack.pushPose();
            poseStack.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
            poseStack.rotateDegrees(Axis.YP, 180.0F - yaw);
            // two somersaults on the way
            float roll = s * 720.0F * (f.to.hashCode() % 2 == 0 ? 1.0F : -1.0F);
            poseStack.translate(0.0, 0.55, 0.0);
            poseStack.rotateDegrees(Axis.XP, roll);
            poseStack.translate(0.0, -0.55, 0.0);
            BodyLayers.flying(poseStack, context.submitNodeCollector(), f.mask, t, light);
            poseStack.popPose();
        }
    }
}
