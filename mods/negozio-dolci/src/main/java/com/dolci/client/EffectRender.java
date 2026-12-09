package com.dolci.client;

import com.dolci.npc.Customer;
import com.dolci.sweet.Effects;
import com.dolci.sweet.Sweet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;

/**
 * How the sweets look on bodies: the whole model is scaled, leaned and shaken with the pose stack (pushed in
 * {@code RenderLivingEvent.Pre}, popped in {@code Post}), the arms of players dance with their own arm pose,
 * the villagers' crossed arms are lifted directly (vanilla never touches that part).
 */
public final class EffectRender {
    /** Arm pose of a dancing player (both arms up and down, in turns). */
    public static HumanoidModel.ArmPose DANCE_POSE;
    /** Arm pose of a player breathing fire or being sick: hands on the belly. */
    public static HumanoidModel.ArmPose BELLY_POSE;

    private EffectRender() {
    }

    /** Must run before the first player is drawn (it adds values to a vanilla enum). */
    public static void init() {
        if (DANCE_POSE != null) {
            return;
        }
        DANCE_POSE = HumanoidModel.ArmPose.create("DOLCI_DANCE", false, (model, entity, arm) -> {
            Effects.Active a = Effects.get(entity);
            float t = a == null ? 0 : ClientEffects.age(entity, a, net.minecraft.client.Minecraft.getInstance().getFrameTime());
            float beat = Mth.sin(t * 0.42F);
            boolean right = arm == HumanoidArm.RIGHT;
            ModelPart part = right ? model.rightArm : model.leftArm;
            float phase = right ? beat : -beat;
            part.xRot = -2.6F + phase * 0.5F;
            part.yRot = 0.0F;
            part.zRot = (right ? 0.35F : -0.35F) + phase * 0.25F;
        });
        BELLY_POSE = HumanoidModel.ArmPose.create("DOLCI_BELLY", false, (model, entity, arm) -> {
            boolean right = arm == HumanoidArm.RIGHT;
            ModelPart part = right ? model.rightArm : model.leftArm;
            part.xRot = -0.65F;
            part.yRot = right ? -0.55F : 0.55F;
            part.zRot = 0.0F;
        });
    }

    /** 0..1: how inflated the balloon is (with a springy overshoot when it fills and when the air goes out). */
    public static float inflation(float age) {
        if (age < 0) {
            return 0.0F;
        }
        if (age < Sweet.BALLOON_UP) {
            float t = age / Sweet.BALLOON_UP;
            return (float) (1.0 - Math.pow(2, -8 * t) * Math.cos(t * 9.0));
        }
        if (age < Sweet.BALLOON_ZIP) {
            return 1.0F + 0.04F * Mth.sin(age * 0.2F);
        }
        float t = Mth.clamp((age - Sweet.BALLOON_ZIP) / (Sweet.DURATION - Sweet.BALLOON_ZIP), 0.0F, 1.0F);
        return (1.0F - t) * (1.0F + 0.12F * Mth.sin(age * 1.9F));
    }

    public static void pre(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        if (event.getRenderer().getModel() instanceof VillagerModel<?> villager) {
            ModelPart arms = villager.root().getChild("arms");
            arms.resetPose();
            ModelPart head = villager.getHead();
            head.resetPose();
        }
        Effects.Active a = Effects.get(e);
        if (a == null) {
            return;
        }
        float partial = event.getPartialTick();
        float age = ClientEffects.age(e, a, partial);
        float bodyYaw = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        switch (a.sweet()) {
            case JUMP -> {
                double vy = e.getY() - e.yo;
                float s = (float) Mth.clamp(Math.abs(vy) * 0.9, 0.0, 0.35);
                pose.scale(1.0F - s * 0.45F, 1.0F + s, 1.0F - s * 0.45F);
            }
            case RUN -> {
                lean(pose, bodyYaw, 18.0F + Mth.sin(age * 1.6F) * 4.0F, 0.0F);
                pose.translate(0.0, Math.abs(Mth.sin(age * 1.6F)) * 0.08, 0.0);
            }
            case BALLOON -> {
                float inf = inflation(age);
                float xz = 1.0F + 1.1F * inf;
                float y = 1.0F + 0.45F * inf;
                if (age >= Sweet.BALLOON_ZIP) {
                    pose.translate(0.0, e.getBbHeight() * 0.5, 0.0);
                    pose.mulPose(Axis.YP.rotationDegrees((age - Sweet.BALLOON_ZIP) * 37.0F));
                    pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 1.3F) * 25.0F));
                    pose.translate(0.0, -e.getBbHeight() * 0.5, 0.0);
                } else if (age >= Sweet.BALLOON_UP) {
                    lean(pose, bodyYaw, Mth.sin(age * 0.11F) * 6.0F, Mth.cos(age * 0.09F) * 6.0F);
                }
                pose.scale(xz, y, xz);
            }
            case FIRE -> {
                if (Sweet.fireBurst((int) age)) {
                    lean(pose, bodyYaw, -8.0F + Mth.sin(age * 2.5F) * 2.0F, 0.0F);
                }
            }
            case TINY -> {
                float s = Sweet.TINY_SCALE;
                if (age < 6) {
                    s = Mth.lerp(age / 6.0F, 1.0F, Sweet.TINY_SCALE) * (1.0F + 0.1F * Mth.sin(age * 2.0F));
                }
                pose.scale(s, s, s);
            }
            case DANCE -> {
                float beat = Mth.sin(age * 0.42F);
                pose.translate(0.0, Math.abs(Mth.sin(age * 0.42F)) * 0.18, 0.0);
                pose.mulPose(Axis.YP.rotationDegrees(beat * 28.0F));
                lean(pose, bodyYaw, 0.0F, Mth.cos(age * 0.42F) * 9.0F);
                dancingVillagerArms(event, age);
            }
            case EXPIRED -> {
                boolean puke = Sweet.puking((int) age);
                float lean = puke ? 32.0F : 12.0F + Mth.sin(age * 0.15F) * 4.0F;
                lean(pose, bodyYaw, lean, Mth.sin(age * 0.23F) * 5.0F);
                if (puke) {
                    pose.translate(Mth.sin(age * 7.0F) * 0.02, 0.0, Mth.cos(age * 6.0F) * 0.02);
                }
                bellyVillagerArms(event);
            }
            case LOVE -> {
                lean(pose, bodyYaw, 0.0F, Mth.sin(age * 0.18F) * 7.0F);
                pose.translate(0.0, Math.abs(Mth.sin(age * 0.36F)) * 0.06, 0.0);
            }
            default -> {
            }
        }
    }

    public static void post(RenderLivingEvent.Post<?, ?> event) {
        event.getPoseStack().popPose();
    }

    /** Leans the body forward (pitch) and sideways (roll) around the feet, in the body's own frame. */
    private static void lean(PoseStack pose, float bodyYaw, float pitch, float roll) {
        pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.mulPose(Axis.YP.rotationDegrees(bodyYaw));
    }

    private static void dancingVillagerArms(RenderLivingEvent.Pre<?, ?> event, float age) {
        if (event.getRenderer().getModel() instanceof VillagerModel<?> villager) {
            ModelPart arms = villager.root().getChild("arms");
            arms.xRot = -2.2F + Mth.sin(age * 0.84F) * 0.55F;
            arms.y = 0.5F;
        }
    }

    private static void bellyVillagerArms(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getRenderer().getModel() instanceof VillagerModel<?> villager) {
            villager.root().getChild("arms").xRot = -0.25F;
        }
    }

    /** Players: the arms dance, or hold the belly. */
    public static void prePlayer(RenderPlayerEvent.Pre event) {
        AbstractClientPlayer player = (AbstractClientPlayer) event.getEntity();
        Effects.Active a = Effects.get(player);
        if (a == null) {
            return;
        }
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        HumanoidModel.ArmPose pose = switch (a.sweet()) {
            case DANCE -> DANCE_POSE;
            case EXPIRED -> Sweet.puking((int) ClientEffects.age(player, a, event.getPartialTick())) ? BELLY_POSE : null;
            default -> null;
        };
        if (pose == null) {
            return;
        }
        if (free(model.rightArmPose)) {
            model.rightArmPose = pose;
        }
        if (free(model.leftArmPose)) {
            model.leftArmPose = pose;
        }
    }

    private static boolean free(HumanoidModel.ArmPose pose) {
        return pose == HumanoidModel.ArmPose.EMPTY || pose == HumanoidModel.ArmPose.ITEM || pose == HumanoidModel.ArmPose.BLOCK;
    }

    static boolean isCustomer(LivingEntity e) {
        return e instanceof Customer;
    }
}
