package com.canta.client.render;

import com.canta.Canta;
import com.canta.client.ClientShow;
import com.canta.game.ShowData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The spotlight on the singer: bright while she sings, almost out when she stops. */
public final class Spotlight {
    private Spotlight() {
    }

    private static final RenderType BEAM = RenderTypes.entityTranslucent(Canta.id("textures/entity/riflettore.png"));
    private static final RenderType POOL = RenderTypes.entityTranslucent(Canta.id("textures/entity/riflettore_terra.png"));
    private static final float HIGH = 5.2F;
    private static final float TOP = 0.3F;
    private static final float FOOT = 1.25F;
    private static final int SIDES = 20;

    private static float glow;
    private static float glowBefore;

    public static void reset() {
        glow = glowBefore = 0.0F;
    }

    public static void tick(Minecraft mc) {
        glowBefore = glow;
        float want = switch (ClientShow.phase()) {
            case IDLE -> 0.0F;
            case OPENING, FINISHED -> 1.0F;
            case RUNNING -> ClientShow.counts() && ClientShow.green() ? 1.0F : 0.22F;
        };
        glow += (want - glow) * (want > glow ? 0.5F : 0.3F);
        if (Math.abs(want - glow) < 0.01F) {
            glow = want;
        }
    }

    /** She is lit as by day, wherever she is. */
    public static int light(Entity entity, int light) {
        if (glow < 0.5F || !(entity instanceof Player) || !ClientShow.isSinger(entity.getUUID())) {
            return light;
        }
        return LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), Math.round(15.0F * glow)), LightCoordsUtil.sky(light));
    }

    private static @Nullable Player singer(ClientLevel level) {
        return ClientShow.state() == null || ClientShow.phase() == ShowData.Phase.IDLE ? null : level.getPlayerByUUID(ClientShow.state().singer().id());
    }

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || glow <= 0.02F && glowBefore <= 0.02F) {
            return;
        }
        Player p = singer(level);
        if (p == null || p.isSpectator() || p.isInvisible()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float k = Mth.lerp(partial, glowBefore, glow);
        Vec3 at = p.getPosition(partial);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        double floor = floor(level, at);
        float time = level.getGameTime() + partial;
        // warm when it is on, cold when it is waiting
        int rgb = ARGB.srgbLerp(Mth.clamp((k - 0.2F) / 0.6F, 0.0F, 1.0F), 0xFFFF6A5A, 0xFFFFEDB3) & 0xFFFFFF;
        PoseStack ps = context.poseStack();
        ps.pushPose();
        ps.translate(at.x - camera.x, floor - camera.y, at.z - camera.z);
        int pool = ARGB.color((int) (255 * Math.min(1.0F, k)), rgb);
        context.submitNodeCollector().submitCustomGeometry(ps, POOL, (pose, buffer) -> pool(pose, buffer, pool));
        if (p != mc.player || !mc.options.getCameraType().isFirstPerson()) {
            float lean = Mth.sin(time * 0.02F) * 0.35F;
            int beam = ARGB.color((int) (215 * Math.min(1.0F, k)), rgb);
            float up = (float) (at.y - floor);
            context.submitNodeCollector().submitCustomGeometry(ps, BEAM, (pose, buffer) -> beam(pose, buffer, beam, up + HIGH, lean));
        }
        ps.popPose();
    }

    /** The ground under her feet, at most six blocks down. */
    private static double floor(ClientLevel level, Vec3 at) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(at.y + 0.1); y > Mth.floor(at.y) - 6; y--) {
            pos.set(Mth.floor(at.x), y, Mth.floor(at.z));
            VoxelShape s = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!s.isEmpty()) {
                double top = y + s.max(Direction.Axis.Y);
                if (top <= at.y + 0.1) {
                    return top + 0.02;
                }
            }
        }
        return at.y - 6.0;
    }

    private static void pool(PoseStack.Pose pose, VertexConsumer buffer, int colour) {
        float r = 1.7F;
        vertex(buffer, pose, -r, 0.0F, -r, 0.0F, 0.0F, colour);
        vertex(buffer, pose, -r, 0.0F, r, 0.0F, 1.0F, colour);
        vertex(buffer, pose, r, 0.0F, r, 1.0F, 1.0F, colour);
        vertex(buffer, pose, r, 0.0F, -r, 1.0F, 0.0F, colour);
    }

    private static void beam(PoseStack.Pose pose, VertexConsumer buffer, int colour, float high, float lean) {
        for (int i = 0; i < SIDES; i++) {
            float a = Mth.TWO_PI * i / SIDES;
            float b = Mth.TWO_PI * (i + 1) / SIDES;
            float u0 = 4.0F * i / SIDES;
            float u1 = 4.0F * (i + 1) / SIDES;
            vertex(buffer, pose, Mth.cos(a) * TOP + lean, high, Mth.sin(a) * TOP, u0, 0.0F, colour);
            vertex(buffer, pose, Mth.cos(a) * FOOT, 0.03F, Mth.sin(a) * FOOT, u0, 1.0F, colour);
            vertex(buffer, pose, Mth.cos(b) * FOOT, 0.03F, Mth.sin(b) * FOOT, u1, 1.0F, colour);
            vertex(buffer, pose, Mth.cos(b) * TOP + lean, high, Mth.sin(b) * TOP, u1, 0.0F, colour);
        }
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int colour) {
        buffer.addVertex(pose, x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
