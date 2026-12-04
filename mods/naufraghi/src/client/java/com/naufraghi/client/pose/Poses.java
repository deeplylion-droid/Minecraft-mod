package com.naufraghi.client.pose;

import com.naufraghi.data.ModData;
import com.naufraghi.entity.GiantClam;
import com.naufraghi.entity.Hammock;
import com.naufraghi.server.Slips;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The bodies that are not standing: flat on the back after a banana peel, coming round on the sand
 * in the shipwreck scene, lying in a hammock, an arm caught in a giant clam. The curves are plain
 * numbers of the age, so everybody sees the same thing and the first person camera follows them.
 */
public final class Poses {
    private Poses() {
    }

    /** {kind, age, a, b, c}: what {@link #apply} does to the limbs. */
    public static final RenderStateDataKey<float[]> KEY = RenderStateDataKey.create(() -> "naufraghi:pose");
    /** {pitch in degrees, pivot height, how far the pivot is lowered}: the whole body tipped on its back. */
    public static final RenderStateDataKey<float[]> LIE = RenderStateDataKey.create(() -> "naufraghi:lie");
    public static final int SLIP = 1, WAKE = 2, HAMMOCK = 3, CLAM = 4, FLARE = 5;
    /** How long the arm stays up after a flare shot. */
    public static final float FLARE_TICKS = 18.0F;
    /** The hips of a player above the feet, and where they rest when the body lies on the ground. */
    public static final float HIP = 0.703F;
    public static final float REST = 0.2F;
    /** The last ticks of the shipwreck scene: sitting up, then standing. */
    public static final float GET_UP = 30.0F;
    private static final float HALF_PI = Mth.HALF_PI;

    private static float smooth(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    // ------------------------------------------------------------------ curves

    /** Since the slip, or -1. */
    public static float slipAge(Entity entity, float partial) {
        Long until = entity.getAttached(ModData.SLIPPED);
        if (until == null) {
            return -1.0F;
        }
        float age = Slips.DOWN - (until - entity.level().getGameTime()) + partial;
        return age >= 0.0F && age < Slips.DOWN ? age : -1.0F;
    }

    /** {pitch (radians, 0 standing, 90 degrees on the back), lowering 0..1, legs forward (radians), flailing 0..1}. */
    public static float[] slipCurve(float age) {
        float pitch, low, legs = 0.0F;
        float fall = 1.0F - (float) Math.pow(1.0F - Mth.clamp(age / 7.0F, 0.0F, 1.0F), 2.2);
        pitch = HALF_PI * fall;
        if (age > 7.0F && age < 13.0F) {
            // the back hits the ground and bounces once
            pitch += Mth.sin((age - 7.0F) / 6.0F * Mth.PI) * 0.11F * (1.0F - (age - 7.0F) / 6.0F);
        }
        low = smooth(age / 8.0F);
        float flail = 1.0F - smooth((age - 8.0F) / 4.0F);
        float up = Slips.DOWN - 10.0F;
        if (age > up) {
            float sit = smooth((age - up) / 5.0F);
            float stand = smooth((age - up - 5.0F) / 5.0F);
            pitch = HALF_PI * (1.0F - sit);
            legs = HALF_PI * sit * (1.0F - stand);
            low = 1.0F - stand;
        }
        return new float[]{pitch, low, legs, flail};
    }

    /** Ticks left of the shipwreck scene's lying, or -1. */
    public static float wakeLeft(Entity entity, float partial) {
        Long until = entity.getAttached(ModData.LYING);
        if (until == null) {
            return -1.0F;
        }
        float left = until - entity.level().getGameTime() - partial;
        return left > 0.0F ? left : -1.0F;
    }

    /** {pitch, lowering, legs forward, 0}: lying still, then (the last {@link #GET_UP} ticks) sitting up and standing. */
    public static float[] wakeCurve(float left) {
        if (left >= GET_UP) {
            return new float[]{HALF_PI, 1.0F, 0.0F, 0.0F};
        }
        float a = GET_UP - left;
        float sit = smooth(a / 15.0F);
        float stand = smooth((a - 16.0F) / 14.0F);
        return new float[]{HALF_PI * (1.0F - sit), 1.0F - stand, HALF_PI * sit * (1.0F - stand), 0.0F};
    }

    // ------------------------------------------------------------------ render state

    /** Fills the keys for this entity; true if it lies by one of these poses (the yaw to lie along is its own). */
    public static boolean extract(LivingEntity entity, LivingEntityRenderState state, float partial) {
        state.setData(KEY, null);
        state.setData(LIE, null);
        boolean player = entity instanceof Player;
        float pivot = player ? HIP : state.boundingBoxHeight / 2.0F;
        float rest = player ? REST : Math.min(pivot, state.boundingBoxWidth * 0.4F);
        float age = slipAge(entity, partial);
        if (age >= 0.0F) {
            float[] c = slipCurve(age);
            state.setData(LIE, new float[]{c[0] * Mth.RAD_TO_DEG, pivot, (pivot - rest) * c[1]});
            state.setData(KEY, new float[]{SLIP, age, c[2], c[3], 0.0F});
            return true;
        }
        float left = wakeLeft(entity, partial);
        if (left >= 0.0F) {
            float[] c = wakeCurve(left);
            state.setData(LIE, new float[]{c[0] * Mth.RAD_TO_DEG, pivot, (pivot - rest) * c[1]});
            state.setData(KEY, new float[]{WAKE, left, c[2], 0.0F, 0.0F});
            return true;
        }
        if (entity.getVehicle() instanceof Hammock) {
            state.setData(KEY, new float[]{HAMMOCK, entity.tickCount + partial, 0.0F, 0.0F, 0.0F});
            return false;
        }
        Long fired = entity.getAttached(ModData.FIRED);
        if (fired != null) {
            float since = entity.level().getGameTime() - fired + partial;
            if (since >= 0.0F && since < FLARE_TICKS) {
                state.setData(KEY, new float[]{FLARE, since, 0.0F, 0.0F, 0.0F});
                return false;
            }
        }
        if (player) {
            GiantClam clam = clam(entity);
            if (clam != null) {
                // where the clam is, seen from the shoulder: sideways (radians, + to the right) and down
                Vec3 to = clam.getPosition(partial).add(0.0, 0.45, 0.0).subtract(entity.getPosition(partial).add(0.0, 1.35, 0.0));
                float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
                float side = Mth.wrapDegrees(yaw - Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot)) * Mth.DEG_TO_RAD;
                float down = (float) Mth.atan2(-to.y, Math.sqrt(to.x * to.x + to.z * to.z));
                boolean held = clam.trappedId() == entity.getId();
                float reach = held ? 1.0F : smooth((clam.reachAge(partial)) / 8.0F);
                state.setData(KEY, new float[]{CLAM, entity.tickCount + partial, side, down, held ? -reach : reach});
            }
        }
        return false;
    }

    /** The giant clam this one has a hand in (reaching or caught), or null. */
    public static @Nullable GiantClam clam(Entity entity) {
        for (GiantClam clam : entity.level().getEntitiesOfClass(GiantClam.class, entity.getBoundingBox().inflate(3.0))) {
            if (clam.trappedId() == entity.getId() || clam.reachingId() == entity.getId()) {
                return clam;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ the eyes, in first person

    /** Where the eyes are while this body is down (banana peel), or null. */
    public static @Nullable Vec3 eyes(Entity entity, float partial) {
        float age = slipAge(entity, partial);
        if (age < 0.0F) {
            return null;
        }
        float[] c = slipCurve(age);
        float r = entity.getEyeHeight() - HIP;
        float yaw = (entity instanceof LivingEntity living ? Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot) : entity.getYRot(partial)) * Mth.DEG_TO_RAD;
        double back = Mth.sin(c[0]) * r;
        double y = HIP - (HIP - REST) * c[1] + Mth.cos(c[0]) * r + Mth.sin(c[0]) * 0.22;
        Vec3 pos = entity.getPosition(partial);
        Vec3 eyes = new Vec3(pos.x + Mth.sin(yaw) * back, pos.y + y, pos.z - Mth.cos(yaw) * back);
        if (entity.level().getBlockState(net.minecraft.core.BlockPos.containing(eyes)).isSuffocating(entity.level(), net.minecraft.core.BlockPos.containing(eyes))) {
            // a wall behind: the head stays over the hips
            return new Vec3(pos.x, pos.y + y, pos.z);
        }
        return eyes;
    }

    // ------------------------------------------------------------------ the limbs

    private static void set(ModelPart part, float k, float x, float y, float z) {
        part.xRot = Mth.rotLerpRad(k, part.xRot, x);
        part.yRot = Mth.rotLerpRad(k, part.yRot, y);
        part.zRot = Mth.rotLerpRad(k, part.zRot, z);
    }

    public static void apply(PlayerModel m, AvatarRenderState s) {
        float[] p = s.getData(KEY);
        if (p == null) {
            return;
        }
        float t = p[1];
        switch ((int) p[0]) {
            case SLIP -> {
                float flail = p[3];
                float legs = p[2];
                float down = 1.0F - flail;
                // in the air: arms thrown up and wheeling, feet flying forward
                float wheel = t * 1.9F;
                set(m.rightArm, 1.0F, Mth.lerp(flail, -0.25F, -2.5F + Mth.sin(wheel) * 0.55F), 0.0F, Mth.lerp(flail, 1.25F, 0.5F + Mth.cos(wheel) * 0.3F));
                set(m.leftArm, 1.0F, Mth.lerp(flail, -0.25F, -2.5F - Mth.sin(wheel) * 0.55F), 0.0F, Mth.lerp(flail, -1.25F, -0.5F + Mth.cos(wheel) * 0.3F));
                float kick = Mth.sin(t * 1.5F) * 0.5F * flail;
                set(m.rightLeg, 1.0F, -legs - 0.75F * flail + kick, 0.0F, 0.12F * down);
                set(m.leftLeg, 1.0F, -legs - 0.75F * flail - kick, 0.0F, -0.12F * down);
                // stars in the head: it lolls a little while down
                float daze = down * (1.0F - smooth((t - (Slips.DOWN - 10.0F)) / 5.0F));
                m.head.xRot = Mth.lerp(daze, m.head.xRot, -0.2F);
                m.head.zRot += Mth.sin(t * 0.45F) * 0.22F * daze;
                if (legs > 0.01F) {
                    // sitting up: the hands push on the sand
                    float push = Mth.sin(Math.min(1.0F, legs / Mth.HALF_PI) * Mth.PI);
                    set(m.rightArm, push, 0.75F, 0.0F, 0.35F);
                    set(m.leftArm, push, 0.75F, 0.0F, -0.35F);
                }
            }
            case WAKE -> {
                float legs = p[2];
                float lying = t >= GET_UP ? 1.0F : 1.0F - smooth((GET_UP - t) / 8.0F);
                // washed up: one arm over the head, the other out on the sand, the legs apart; a slow breath
                float breath = Mth.sin(t * 0.09F) * 0.03F;
                set(m.rightArm, lying, -2.75F, 0.0F, 0.45F + breath);
                set(m.leftArm, lying, -0.15F, 0.0F, -1.15F - breath);
                set(m.rightLeg, 1.0F, -legs + 0.05F * lying, 0.0F, 0.16F * lying);
                set(m.leftLeg, 1.0F, -legs - 0.12F * lying, 0.0F, -0.2F * lying);
                m.head.xRot = Mth.lerp(lying, m.head.xRot, 0.1F);
                m.head.yRot = Mth.lerp(lying, m.head.yRot, 0.55F);
                if (legs > 0.01F) {
                    float push = Mth.sin(Math.min(1.0F, legs / Mth.HALF_PI) * Mth.PI);
                    set(m.rightArm, push, 0.8F, 0.0F, 0.3F);
                    set(m.leftArm, push, 0.8F, 0.0F, -0.3F);
                    // a hand to the head: where am I?
                    m.head.xRot += 0.35F * push;
                }
            }
            case HAMMOCK -> {
                // hands behind the head, one knee up
                set(m.rightArm, 1.0F, -2.85F, 0.0F, -0.62F);
                set(m.leftArm, 1.0F, -2.85F, 0.0F, 0.62F);
                set(m.rightLeg, 1.0F, -0.62F + Mth.sin(t * 0.05F) * 0.03F, 0.0F, 0.1F);
                set(m.leftLeg, 1.0F, 0.04F, 0.0F, -0.06F);
                m.head.xRot = 0.12F;
                m.head.yRot *= 0.3F;
            }
            case CLAM -> {
                boolean held = p[4] < 0.0F;
                float reach = Math.abs(p[4]);
                float side = Mth.clamp(p[2], -1.0F, 1.0F);
                float down = p[3];
                // the arm straight into the shell; caught, the whole body pulls back from it
                float tug = held ? Mth.sin(t * 0.9F) * 0.07F + Math.max(0.0F, Mth.sin(t * 0.31F)) * 0.1F : 0.0F;
                set(m.rightArm, reach, -Mth.HALF_PI + down + tug, -side, 0.0F);
                if (held) {
                    m.body.xRot += 0.28F + tug;
                    m.leftArm.zRot -= 0.5F + tug * 2.0F;
                    m.leftArm.xRot = Mth.sin(t * 0.7F) * 0.5F - 0.4F;
                    m.rightLeg.xRot = 0.5F + Mth.sin(t * 0.8F) * 0.35F;
                    m.leftLeg.xRot = 0.3F - Mth.sin(t * 0.8F) * 0.35F;
                    m.head.xRot += 0.2F;
                }
            }
            case FLARE -> {
                // the pistol straight up at arm's length (arm at -108 degrees = barrel vertical), the kick, then down
                float up = smooth(t / 1.6F) * (1.0F - smooth((t - (FLARE_TICKS - 7.0F)) / 7.0F));
                float kick = (float) Math.exp(-t / 2.2F) * 0.42F;
                boolean right = s.getMainHandItemStack().is(com.naufraghi.item.ModItems.FLARE_GUN) == (s.mainArm == net.minecraft.world.entity.HumanoidArm.RIGHT);
                ModelPart arm = right ? m.rightArm : m.leftArm;
                set(arm, up, -1.885F + kick, 0.0F, (right ? -0.06F : 0.06F));
                m.head.xRot = Mth.lerp(up * 0.6F, m.head.xRot, -0.6F);
                m.body.xRot += kick * 0.12F;
            }
            default -> {
            }
        }
    }
}
