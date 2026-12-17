package com.prigioni.client.npc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.prigioni.Prigioni;
import com.prigioni.client.render.BbModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * What the people of the prisons wear in 3D: the guards' caps (shabby or with gold braid) or the tactical
 * helmet and vest of the armed ones, the driver's, pilot's and firefighter's hats, the boss's white fedora,
 * the striped caps of some prisoners, the handcuffs (gold for the super criminals) and the jetpack with its
 * flames. Every piece is a bone of a Blockbench model drawn on the vanilla part it sits on.
 */
public class NpcGearLayer extends RenderLayer<NpcRenderState, NpcModel> {
    private static final float[] NONE = new float[0];

    /** One bone of a model, drawn from the vanilla part's pivot. */
    static final class Piece extends Model<float[]> {
        private final @Nullable ModelPart moving;

        Piece(ModelPart root, @Nullable ModelPart moving) {
            super(root, RenderTypes::entityCutout);
            this.moving = moving;
        }

        @Override
        public void setupAnim(float[] v) {
            this.resetPose();
            if (this.moving != null && v.length >= 2) {
                // the jetpack's flame: stretched and hidden to flicker
                this.moving.yScale = v[0];
                this.moving.visible = v[1] > 0.5F;
            }
        }
    }

    private record Gear(@Nullable Piece piece, RenderType type, @Nullable RenderType glow) {
    }

    private final @Nullable Gear capPoor, capRich, driver, pilot, fire, fedora, prisonCap, helmetPoor, helmetRich, vestPoor, vestRich;
    private final @Nullable Gear cuffRight, cuffLeft, goldCuffRight, goldCuffLeft, jetpack;

    public NpcGearLayer(RenderLayerParent<NpcRenderState, NpcModel> parent, ResourceManager manager) {
        super(parent);
        this.capPoor = gear(manager, "police_cap", "hat", "police_cap_poor", null);
        this.capRich = gear(manager, "police_cap", "hat", "police_cap_rich", null);
        this.driver = gear(manager, "driver_cap", "hat", "driver_cap", null);
        this.pilot = gear(manager, "pilot_cap", "hat", "pilot_cap", null);
        this.fire = gear(manager, "fire_helmet", "hat", "fire_helmet", null);
        this.fedora = gear(manager, "fedora", "hat", "fedora", null);
        this.prisonCap = gear(manager, "prison_cap", "hat", "prison_cap", null);
        this.helmetPoor = gear(manager, "tactical", "helmet", "tactical_poor", null);
        this.helmetRich = gear(manager, "tactical", "helmet", "tactical_rich", "tactical_rich_glow");
        this.vestPoor = gear(manager, "tactical", "vest", "tactical_poor", null);
        this.vestRich = gear(manager, "tactical", "vest", "tactical_rich", "tactical_rich_glow");
        this.cuffRight = gear(manager, "cuffs", "cuff_right", "cuffs", null);
        this.cuffLeft = gear(manager, "cuffs", "cuff_left", "cuffs", null);
        this.goldCuffRight = gear(manager, "cuffs", "cuff_right", "cuffs_gold", null);
        this.goldCuffLeft = gear(manager, "cuffs", "cuff_left", "cuffs_gold", null);
        this.jetpack = gear(manager, "jetpack", "pack", "jetpack", "jetpack_glow");
    }

    private static @Nullable Gear gear(ResourceManager manager, String file, String bone, String texture, @Nullable String glow) {
        Identifier id = Prigioni.id("geometry/" + file + ".bbmodel");
        if (manager.getResource(id).isEmpty()) {
            return null;
        }
        try {
            BbModel bb = BbModel.load(manager, id);
            ModelPart p = bb.find(bone);
            if (p == null) {
                return null;
            }
            p.setInitialPose(PartPose.ZERO);
            p.resetPose();
            Identifier tex = Prigioni.id("textures/entity/accessories/" + texture + ".png");
            RenderType glowType = glow == null ? null : RenderTypes.eyes(Prigioni.id("textures/entity/accessories/" + glow + ".png"));
            return new Gear(new Piece(p, bb.find("flame")), RenderTypes.entityCutout(tex), glowType);
        } catch (RuntimeException e) {
            Prigioni.LOG.warn("Accessory {} not loaded", id, e);
            return null;
        }
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, NpcRenderState s, float yRot, float xRot) {
        if (s.isInvisible) {
            return;
        }
        NpcModel m = this.getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(s, 0.0F);
        boolean rich = s.side == 1;
        switch (s.kind) {
            case NpcRenderState.GUARD -> {
                if (s.armed) {
                    this.on(poseStack, collector, m, m.head, rich ? this.helmetRich : this.helmetPoor, NONE, light, overlay);
                    this.on(poseStack, collector, m, m.body, rich ? this.vestRich : this.vestPoor, NONE, light, overlay);
                } else {
                    this.on(poseStack, collector, m, m.head, rich ? this.capRich : this.capPoor, NONE, light, overlay);
                }
            }
            case NpcRenderState.WORKER -> {
                Gear hat = switch (s.job) {
                    case 1 -> this.driver;
                    case 2 -> this.pilot;
                    case 3 -> this.fire;
                    default -> null;
                };
                this.on(poseStack, collector, m, m.head, hat, NONE, light, overlay);
            }
            case NpcRenderState.PRISONER -> {
                if (s.prisonerKind == 1) {
                    this.on(poseStack, collector, m, m.head, this.fedora, NONE, light, overlay);
                } else if (s.prisonerKind == 0 && Math.floorMod(s.seed, 3) == 0) {
                    this.on(poseStack, collector, m, m.head, this.prisonCap, NONE, light, overlay);
                }
                if (s.cuffed) {
                    boolean gold = s.prisonerKind == 2;
                    this.on(poseStack, collector, m, m.rightArm, gold ? this.goldCuffRight : this.cuffRight, NONE, light, overlay);
                    this.on(poseStack, collector, m, m.leftArm, gold ? this.goldCuffLeft : this.cuffLeft, NONE, light, overlay);
                }
                if (s.flying) {
                    float flick = 0.75F + 0.25F * Mth.sin(s.ageInTicks * 2.3F) + 0.1F * Mth.sin(s.ageInTicks * 5.1F);
                    this.on(poseStack, collector, m, m.body, this.jetpack, new float[]{flick, 1.0F}, light, overlay);
                }
            }
            default -> {
            }
        }
    }

    private void on(PoseStack poseStack, SubmitNodeCollector collector, NpcModel model, ModelPart attach, @Nullable Gear gear, float[] v, int light,
                    int overlay) {
        if (gear == null || gear.piece == null) {
            return;
        }
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        attach.translateAndRotate(poseStack);
        collector.submitModel(gear.piece, v, poseStack, gear.type, light, overlay, EntityRenderState.NO_OUTLINE);
        if (gear.glow != null) {
            collector.order(1).submitModel(gear.piece, v, poseStack, gear.glow, light, overlay, EntityRenderState.NO_OUTLINE);
        }
        poseStack.popPose();
    }
}
