package com.soldi.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.soldi.client.ClientMatch;
import com.soldi.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** "−€ 5" in red or "+€ 20" in green that rises above the head of who pays or earns, for the others to see. */
public final class Popups {
    private Popups() {
    }

    private static final int TICKS = 34;

    private record Popup(int entity, Component text, int colour, long start, float side) {
    }

    private static final List<Popup> ACTIVE = new ArrayList<>();

    public static void receive(Net.Pop p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || p.amount() == 0) {
            return;
        }
        if (ACTIVE.size() > 40) {
            ACTIVE.removeFirst();
        }
        int same = 0;
        for (Popup o : ACTIVE) {
            if (o.entity == p.entity() && level.getGameTime() - o.start < 8) {
                same++;
            }
        }
        ACTIVE.add(new Popup(p.entity(), Component.literal(ClientMatch.signed(p.amount())), p.amount() > 0 ? 0x70FF78 : 0xFF5A48, level.getGameTime(),
                same % 3 == 0 ? 0.0F : same % 3 == 1 ? 0.5F : -0.5F));
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            ACTIVE.clear();
            return;
        }
        long now = mc.level.getGameTime();
        ACTIVE.removeIf(p -> now - p.start > TICKS || now < p.start);
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ACTIVE.isEmpty()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        CameraRenderState camera = context.levelState().cameraRenderState;
        PoseStack poseStack = context.poseStack();
        SubmitNodeCollector collector = context.submitNodeCollector();
        Font font = mc.font;
        long now = mc.level.getGameTime();
        for (Popup p : ACTIVE) {
            Entity e = mc.level.getEntity(p.entity);
            if (e == null || e.isInvisible()) {
                continue;
            }
            float age = now - p.start + partial;
            float k = Mth.clamp(age / TICKS, 0.0F, 1.0F);
            float rise = 0.75F + 0.9F * (1.0F - (1.0F - k) * (1.0F - k));
            Vec3 at = e.getPosition(partial).add(0.0, e.getBbHeight() + rise, 0.0);
            double dist = at.distanceTo(camera.pos);
            float alpha = Math.min(Math.min(1.0F, age / 3.0F), Mth.clamp((TICKS - age) / 8.0F, 0.0F, 1.0F));
            if (dist > 48.0 || alpha < 0.04F) {
                continue;
            }
            float s = 0.03F * (0.6F + 0.4F * Math.min(1.0F, age / 3.0F)) * (float) Math.max(1.0, dist / 9.0);
            poseStack.pushPose();
            poseStack.translate(at.x - camera.pos.x, at.y - camera.pos.y, at.z - camera.pos.z);
            poseStack.rotate(camera.orientation);
            poseStack.translate(p.side, 0.0F, 0.0F);
            poseStack.scale(s, -s, s);
            int w = font.width(p.text);
            collector.submitText(poseStack, -w / 2.0F, -4.0F, p.text.getVisualOrderText(), true, Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT,
                    (int) (255 * alpha) << 24 | p.colour, 0, 0);
            poseStack.popPose();
        }
    }
}
