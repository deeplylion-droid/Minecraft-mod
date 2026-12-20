package com.letale.client.pose;

import com.letale.data.Look;
import com.letale.data.ModData;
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
 * The bodies of the attempts: lying on the ground at the wake up (then sitting up and standing), the
 * dead who falls over during the cinematic, and who walks with a broken leg (limping, the leg stiff).
 * The curves depend only on synced game times, so every client sees the same thing.
 */
public final class Poses {
    private Poses() {
    }

    /** {kind, age or ticks left, a, b}. */
    public static final RenderStateDataKey<float[]> KEY = RenderStateDataKey.create(() -> "letale:pose");
    /** {pitch in degrees, pivot height, how far the pivot is lowered}: the whole body tipped on its back. */
    public static final RenderStateDataKey<float[]> LIE = RenderStateDataKey.create(() -> "letale:lie");
    public static final int WAKE = 1, DEAD = 2, LIMP = 3;
    /** {look flags, leper's lost pieces, gesture, its age, its length, walk position, walk speed, age in ticks}. */
    public static final RenderStateDataKey<float[]> ILL = RenderStateDataKey.create(() -> "letale:ill");
    /** The illnesses that change how the body moves. */
    private static final int MOVING = Look.URGE | Look.PILES | Look.CRAMP;
    /** The hips of a player above the feet, and where they rest when the body lies on the ground. */
    public static final float HIP = 0.703F;
    public static final float REST = 0.2F;
    /** The last ticks of lying: sitting up, then standing. */
    public static final float GET_UP = 30.0F;

    private static float smooth(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    /** Ticks left of lying on the ground at the wake up, or -1. */
    public static float wakeLeft(Entity entity, float partial) {
        Long until = entity.getAttached(ModData.LYING);
        if (until == null) {
            return -1.0F;
        }
        float left = until - entity.level().getGameTime() - partial;
        return left > 0.0F ? left : -1.0F;
    }

    /** Ticks since this one died (the cinematic), or -1. */
    public static float deadAge(Entity entity, float partial) {
        Long at = entity.getAttached(ModData.DEAD);
        if (at == null) {
            return -1.0F;
        }
        float age = entity.level().getGameTime() - at + partial;
        return age >= 0.0F ? age : -1.0F;
    }

    /** {pitch, lowering, legs forward}: lying still, then (the last {@link #GET_UP} ticks) sitting up and standing. */
    public static float[] wakeCurve(float left) {
        if (left >= GET_UP) {
            return new float[]{Mth.HALF_PI, 1.0F, 0.0F};
        }
        float a = GET_UP - left;
        float sit = smooth(a / 15.0F);
        float stand = smooth((a - 16.0F) / 14.0F);
        return new float[]{Mth.HALF_PI * (1.0F - sit), 1.0F - stand, Mth.HALF_PI * sit * (1.0F - stand)};
    }

    /** Fills the keys of the render state; true if the body lies on its back where it stands. */
    public static boolean extract(LivingEntity entity, LivingEntityRenderState state, float partial) {
        state.setData(KEY, null);
        state.setData(LIE, null);
        state.setData(ILL, null);
        if (!(entity instanceof Player)) {
            return false;
        }
        com.letale.data.Leper leper = ModData.leper(entity);
        int lost = leper == null ? 0 : leper.lost();
        if (lost != 0) {
            // whatever the body does, a piece that is gone stays gone
            state.setData(ILL, new float[]{0, lost, 0, 0, 0, 0, 0, state.ageInTicks});
        }
        float dead = deadAge(entity, partial);
        if (dead >= 0.0F) {
            // vanilla's fall of the dead (deathTime), tinted red a moment by the blow
            state.deathTime = Math.min(dead, 20.0F);
            state.hasRedOverlay = dead < 8.0F;
            state.setData(KEY, new float[]{DEAD, dead, 0.0F, 0.0F});
            state.walkAnimationSpeed = 0.0F;
            return false;
        }
        float left = wakeLeft(entity, partial);
        if (left >= 0.0F) {
            float[] c = wakeCurve(left);
            state.setData(LIE, new float[]{c[0] * Mth.RAD_TO_DEG, HIP, (HIP - REST) * c[1]});
            state.setData(KEY, new float[]{WAKE, left, c[2], 0.0F});
            state.walkAnimationSpeed = 0.0F;
            return true;
        }
        Look look = ModData.look(entity);
        if (look.has(Look.LEG) || look.has(Look.SPLINT)) {
            state.setData(KEY, new float[]{LIMP, state.walkAnimationPos, state.walkAnimationSpeed, look.has(Look.SPLINT) ? 1.0F : 0.0F});
        }
        float[] act = com.letale.client.illness.Acts.of(entity, partial);
        int moving = look.flags() & MOVING;
        if (moving != 0 || lost != 0 || act != null) {
            state.setData(ILL, new float[]{moving, lost, act == null ? 0 : act[0], act == null ? 0 : act[1], act == null ? 1 : act[2],
                    state.walkAnimationPos, state.walkAnimationSpeed, state.ageInTicks});
        }
        return false;
    }

    /** Where the eyes are while lying on the ground at the wake up (first person), or null. */
    public static @Nullable Vec3 eyes(Entity entity, float partial) {
        float left = wakeLeft(entity, partial);
        if (left < 0.0F) {
            return null;
        }
        float k = smooth(1.0F - left / GET_UP);
        Vec3 pos = entity.getPosition(partial);
        return new Vec3(pos.x, pos.y + Mth.lerp(k, 0.32F, entity.getEyeHeight()), pos.z);
    }

    private static void set(ModelPart part, float k, float x, float y, float z) {
        part.xRot = Mth.rotLerpRad(k, part.xRot, x);
        part.yRot = Mth.rotLerpRad(k, part.yRot, y);
        part.zRot = Mth.rotLerpRad(k, part.zRot, z);
    }

    /** The illnesses on the body: how they walk, the gestures, and the leper's missing arm and leg. After {@link #apply}. */
    public static void illness(PlayerModel m, AvatarRenderState s) {
        float[] d = s.getData(ILL);
        if (d == null) {
            return;
        }
        int flags = (int) d[0];
        int lost = (int) d[1];
        int kind = (int) d[2];
        float age = d[3];
        float k = Mth.clamp(age / Math.max(1.0F, d[4]), 0.0F, 1.0F);
        float pos = d[5] * 0.6662F;
        float speed = d[6];
        float t = d[7];
        boolean noLeg = (lost & com.letale.leprosy.LeperPart.LEG.bit()) != 0;
        boolean noArm = (lost & com.letale.leprosy.LeperPart.ARM.bit()) != 0;
        if ((flags & Look.URGE) != 0) {
            // holding it: knees together, little steps, hands behind, a shiver
            m.rightLeg.xRot *= 0.4F;
            m.leftLeg.xRot *= 0.4F;
            m.rightLeg.zRot = -0.08F;
            m.leftLeg.zRot = 0.08F;
            m.rightArm.xRot = 0.55F + Mth.sin(t * 1.9F) * 0.05F;
            m.rightArm.zRot = -0.25F;
            m.leftArm.xRot = 0.55F + Mth.sin(t * 2.1F + 1.0F) * 0.05F;
            m.leftArm.zRot = 0.25F;
            m.head.xRot += 0.15F;
            m.body.zRot += Mth.sin(t * 1.4F) * 0.03F;
        } else if ((flags & Look.PILES) != 0) {
            // the waddle: legs apart and stiff, the body rocking
            m.rightLeg.xRot *= 0.55F;
            m.leftLeg.xRot *= 0.55F;
            m.rightLeg.zRot += 0.12F;
            m.leftLeg.zRot -= 0.12F;
            m.body.zRot += Mth.sin(pos) * 0.09F * speed;
            m.head.zRot += Mth.sin(pos) * 0.06F * speed;
        }
        if ((flags & Look.CRAMP) != 0) {
            // the leg is locked: he holds it with both hands
            m.rightLeg.xRot = -1.0F + Mth.sin(t * 2.3F) * 0.05F;
            m.rightArm.xRot = -0.85F;
            m.rightArm.zRot = -0.2F;
            m.leftArm.xRot = -0.85F;
            m.leftArm.zRot = 0.35F;
            m.head.xRot += 0.35F;
        }
        if (noLeg) {
            // one leg: he hops, arms out to keep the balance
            m.leftLeg.yScale = 0.25F;
            m.leftLeg.xRot = 0.15F;
            m.leftLeg.zRot = 0.0F;
            m.rightLeg.xRot = Mth.cos(pos * 1.5F) * 0.45F * speed;
            m.rightLeg.zRot = 0.0F;
            m.rightArm.zRot += 0.45F * speed;
            m.leftArm.zRot -= 0.45F * speed;
        }
        switch (kind) {
            case com.letale.client.illness.Acts.AH -> {
                // the sneeze comes: the head goes back, the eyes squeeze
                m.head.xRot = Mth.lerp(smooth(k * 1.4F), m.head.xRot, -0.5F);
                m.rightArm.xRot = Mth.lerp(smooth(k), m.rightArm.xRot, -0.6F);
            }
            case com.letale.client.illness.Acts.SNEEZE -> {
                // ETCIU: the head snaps forward, the hands to the face
                float snap = age < 3.0F ? age / 3.0F : Math.max(0.0F, 1.0F - (age - 3.0F) / 11.0F);
                m.head.xRot = Mth.lerp(snap, m.head.xRot, 0.7F);
                m.body.xRot += 0.28F * snap;
                set(m.rightArm, snap, -1.75F, 0.0F, -0.45F);
                set(m.leftArm, snap, -1.75F, 0.0F, 0.45F);
            }
            case com.letale.client.illness.Acts.SCRATCH_HEAD -> {
                // scratching the head like mad
                float in = Math.min(1.0F, Math.min(age, d[4] - age) / 4.0F);
                set(m.rightArm, in, -2.65F + Mth.sin(age * 2.2F) * 0.18F, 0.0F, -0.4F + Mth.sin(age * 2.9F) * 0.14F);
                m.head.zRot += 0.18F * in;
                m.head.xRot += 0.1F * in;
            }
            case com.letale.client.illness.Acts.SCRATCH_BODY -> {
                // belly and back at once
                float in = Math.min(1.0F, Math.min(age, d[4] - age) / 4.0F);
                set(m.rightArm, in, -0.75F + Mth.sin(age * 2.4F) * 0.25F, 0.0F, -0.55F);
                set(m.leftArm, in, 0.65F + Mth.sin(age * 2.1F + 1.0F) * 0.25F, 0.0F, 0.45F);
                m.body.yRot += Mth.sin(age * 1.7F) * 0.08F * in;
            }
            case com.letale.client.illness.Acts.RELIEF -> {
                // sitting on an invisible toilet, arms on the knees, pushing
                float in = Math.min(1.0F, Math.min(age, d[4] - age) / 5.0F);
                set(m.rightLeg, in, -1.4137F, Mth.PI / 10.0F, 0.07F);
                set(m.leftLeg, in, -1.4137F, -Mth.PI / 10.0F, -0.07F);
                set(m.rightArm, in, -0.65F, 0.0F, -0.1F);
                set(m.leftArm, in, -0.65F, 0.0F, 0.1F);
                m.head.xRot += (0.25F + Mth.sin(age * 3.1F) * 0.04F) * in;
            }
            case com.letale.client.illness.Acts.ACCIDENT -> {
                // too late: knees together, hands behind, the head down
                float in = Math.min(1.0F, Math.min(age, d[4] - age) / 4.0F);
                set(m.rightLeg, in, -0.25F, 0.0F, -0.12F);
                set(m.leftLeg, in, -0.25F, 0.0F, 0.12F);
                set(m.rightArm, in, 0.7F, 0.0F, -0.3F);
                set(m.leftArm, in, 0.7F, 0.0F, 0.3F);
                m.head.xRot = Mth.lerp(in, m.head.xRot, 0.6F);
            }
            case com.letale.client.illness.Acts.HICCUP -> {
                // a jolt: up, shoulders up, the head back
                float j = Mth.sin(k * Mth.PI);
                m.root().y -= 1.1F * j;
                m.head.xRot -= 0.3F * j;
                m.rightArm.zRot += 0.18F * j;
                m.leftArm.zRot -= 0.18F * j;
            }
            case com.letale.client.illness.Acts.OUCH_BUM -> {
                // AHI: a jump, both hands to the bottom, the face to the sky
                float j = Mth.sin(Math.min(1.0F, k * 1.6F) * Mth.PI);
                float in = Math.min(1.0F, Math.min(age, d[4] - age) / 3.0F);
                m.root().y -= 2.5F * j;
                set(m.rightArm, in, 0.8F, 0.0F, -0.35F);
                set(m.leftArm, in, 0.8F, 0.0F, 0.35F);
                m.head.xRot = Mth.lerp(in, m.head.xRot, -0.45F);
            }
            default -> {
            }
        }
        if (noArm) {
            // a smooth stump at the shoulder
            m.leftArm.yScale = 0.22F;
            m.leftArm.xRot = 0.0F;
            m.leftArm.yRot = 0.0F;
            m.leftArm.zRot = -0.08F;
        }
    }

    public static void apply(PlayerModel m, AvatarRenderState s) {
        float[] p = s.getData(KEY);
        if (p == null) {
            return;
        }
        float t = p[1];
        switch ((int) p[0]) {
            case WAKE -> {
                float legs = p[2];
                float lying = t >= GET_UP ? 1.0F : 1.0F - smooth((GET_UP - t) / 8.0F);
                // thrown on the ground: one arm over the head, the other out, the legs apart; a slow breath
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
                    m.head.xRot += 0.35F * push;
                }
            }
            case DEAD -> {
                // limp: the arms fall open, the head rolls aside
                float k = smooth(t / 14.0F);
                set(m.rightArm, k, -0.25F, 0.0F, 0.9F);
                set(m.leftArm, k, 0.15F, 0.0F, -0.55F);
                set(m.rightLeg, k, 0.08F, 0.0F, 0.18F);
                set(m.leftLeg, k, -0.12F, 0.0F, -0.08F);
                m.head.xRot = Mth.lerp(k, m.head.xRot, 0.35F);
                m.head.zRot = Mth.lerp(k, m.head.zRot, 0.4F);
            }
            case LIMP -> {
                // the broken (right) leg barely bends and drags; the body dips on it at every step
                float pos = p[1] * 0.6662F;
                float speed = p[2];
                boolean splint = p[3] > 0.5F;
                float stiff = splint ? 0.15F : 0.3F;
                m.rightLeg.xRot = Mth.cos(pos) * 1.4F * speed * stiff;
                m.rightLeg.zRot = 0.12F * speed;
                float dip = Math.max(0.0F, Mth.cos(pos)) * speed;
                m.body.zRot += (splint ? 0.06F : 0.14F) * dip;
                m.head.zRot += (splint ? 0.04F : 0.09F) * dip;
                // arms out to keep the balance
                m.rightArm.zRot += 0.25F * speed;
                m.leftArm.zRot -= 0.12F * speed;
            }
            default -> {
            }
        }
    }
}
