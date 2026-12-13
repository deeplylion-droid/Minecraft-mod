package com.poliziotti.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.poliziotti.Poliziotti;
import com.poliziotti.item.ModItems;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The two uniforms in 3D, on the parts of the player model. The 1 € one: a cardboard cap with the
 * price tag still hanging from it, a shirt held up by a string belt, shorts and flip-flops. The
 * 1,000,000 € one: a cap with a gold plate and aviator glasses, a jacket with medals, aiguillettes,
 * epaulettes with fringes and tails, striped trousers and gold boots. The loose bits swing (Sway).
 */
public class UniformLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final RenderType CHEAP = RenderTypes.entityCutout(Poliziotti.id("textures/entity/cheap_uniform.png"));
    private static final RenderType LUXURY = RenderTypes.entityCutout(Poliziotti.id("textures/entity/luxury_uniform.png"));

    private final @Nullable Piece cap, shirt, sleeveRight, sleeveLeft, shortsRight, shortsLeft, flipRight, flipLeft;
    private final @Nullable Piece luxCap, jacket, luxSleeveRight, luxSleeveLeft, trousersRight, trousersLeft, bootRight, bootLeft;

    public UniformLayer(AvatarRenderer<?> renderer, ResourceManager manager) {
        super(renderer);
        BbModel c = BbModel.load(manager, Poliziotti.id("geometry/cheap_uniform.bbmodel"));
        this.cap = Piece.of(c, "cheap_cap", "price_tag");
        this.shirt = Piece.of(c, "cheap_shirt", "belt_ends");
        this.sleeveRight = Piece.of(c, "cheap_sleeve_right");
        this.sleeveLeft = Piece.of(c, "cheap_sleeve_left");
        this.shortsRight = Piece.of(c, "cheap_shorts_right");
        this.shortsLeft = Piece.of(c, "cheap_shorts_left");
        this.flipRight = Piece.of(c, "cheap_flipflop_right");
        this.flipLeft = Piece.of(c, "cheap_flipflop_left");
        BbModel l = BbModel.load(manager, Poliziotti.id("geometry/luxury_uniform.bbmodel"));
        this.luxCap = Piece.of(l, "lux_cap");
        this.jacket = Piece.of(l, "lux_jacket", "medal_0", "medal_1", "medal_2", "tail_front", "tail_back");
        this.luxSleeveRight = Piece.of(l, "lux_sleeve_right", "fringe_right");
        this.luxSleeveLeft = Piece.of(l, "lux_sleeve_left", "fringe_left");
        this.trousersRight = Piece.of(l, "lux_trousers_right");
        this.trousersLeft = Piece.of(l, "lux_trousers_left");
        this.bootRight = Piece.of(l, "lux_boot_right");
        this.bootLeft = Piece.of(l, "lux_boot_left");
    }

    private static boolean is(ItemStack stack, Item item) {
        return !stack.isEmpty() && stack.is(item);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible) {
            return;
        }
        boolean cheapCap = is(state.headEquipment, ModItems.CARDBOARD_CAP);
        boolean cheapShirt = is(state.chestEquipment, ModItems.CHEAP_SHIRT);
        boolean cheapLegs = is(state.legsEquipment, ModItems.CHEAP_TROUSERS);
        boolean cheapFeet = is(state.feetEquipment, ModItems.FLIP_FLOPS);
        boolean luxCap = is(state.headEquipment, ModItems.GOLDEN_CAP);
        boolean luxJacket = is(state.chestEquipment, ModItems.LUXURY_JACKET);
        boolean luxLegs = is(state.legsEquipment, ModItems.LUXURY_TROUSERS);
        boolean luxFeet = is(state.feetEquipment, ModItems.GOLDEN_BOOTS);
        if (!(cheapCap || cheapShirt || cheapLegs || cheapFeet || luxCap || luxJacket || luxLegs || luxFeet)) {
            return;
        }
        PlayerModel model = this.getParentModel();
        ModelPart root = model.root();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        Sway sway = Sway.of(state.id);
        sway.update(state.ageInTicks, state.x, state.y, state.z, state.bodyRot);
        float walk = state.walkAnimationSpeed;
        float bounce = walk * Mth.cos(state.walkAnimationPos * 1.3324F) * 0.25F + Mth.sin(state.ageInTicks * 0.08F + state.id) * 0.03F;
        float legFront = Math.min(0.0F, Math.min(model.rightLeg.xRot, model.leftLeg.xRot));
        float legBack = Math.max(0.0F, Math.max(model.rightLeg.xRot, model.leftLeg.xRot));

        if (cheapCap) {
            // the price tag on its string hangs down whatever the head does
            float[] tag = {hang(-model.head.xRot * 0.8F + sway.pitch * 0.6F + (sway.lift + bounce) * 0.4F), 0.0F, side(-model.head.zRot + sway.roll * 0.8F)};
            Piece.submit(poseStack, collector, root, model.head, this.cap, tag, CHEAP, light, overlay);
        }
        if (cheapShirt) {
            // the two loose ends of the string belt
            float[] ends = {hang(legFront * 0.6F + sway.pitch * 0.5F + bounce * 0.3F), 0.0F, side(sway.roll * 0.5F + bounce * 0.2F)};
            Piece.submit(poseStack, collector, root, model.body, this.shirt, ends, CHEAP, light, overlay);
            Piece.submit(poseStack, collector, root, model.rightArm, this.sleeveRight, Piece.NONE, CHEAP, light, overlay);
            Piece.submit(poseStack, collector, root, model.leftArm, this.sleeveLeft, Piece.NONE, CHEAP, light, overlay);
        }
        if (cheapLegs) {
            Piece.submit(poseStack, collector, root, model.rightLeg, this.shortsRight, Piece.NONE, CHEAP, light, overlay);
            Piece.submit(poseStack, collector, root, model.leftLeg, this.shortsLeft, Piece.NONE, CHEAP, light, overlay);
        }
        if (cheapFeet) {
            Piece.submit(poseStack, collector, root, model.rightLeg, this.flipRight, Piece.NONE, CHEAP, light, overlay);
            Piece.submit(poseStack, collector, root, model.leftLeg, this.flipLeft, Piece.NONE, CHEAP, light, overlay);
        }

        if (luxCap) {
            Piece.submit(poseStack, collector, root, model.head, this.luxCap, Piece.NONE, LUXURY, light, overlay);
        }
        if (luxJacket) {
            float[] t = new float[15];
            for (int i = 0; i < 3; i++) {
                // the medals swing on their ribbons, each a little out of step
                t[i * 3] = hang(sway.pitch * 0.9F + (sway.lift + bounce) * (0.5F + i * 0.15F) + Mth.sin(state.ageInTicks * 0.2F + i * 1.7F) * 0.04F);
                t[i * 3 + 2] = side(sway.roll * 0.9F + bounce * (i - 1) * 0.15F);
            }
            // the tails follow the legs: the front one only swings out, never into the thighs
            t[9] = hang(Math.min(0.0F, legFront * 0.9F - Math.max(0.0F, sway.pitch) * 0.3F) - 0.02F);
            t[12] = hang(Math.max(0.0F, legBack * 0.9F + Math.max(0.0F, sway.pitch) * 0.4F + Math.abs(bounce) * 0.2F) + 0.02F);
            Piece.submit(poseStack, collector, root, model.body, this.jacket, t, LUXURY, light, overlay);
            float[] fr = {0.0F, 0.0F, fringe(model.rightArm.zRot, sway.roll, bounce, 1.0F)};
            float[] fl = {0.0F, 0.0F, fringe(model.leftArm.zRot, sway.roll, bounce, -1.0F)};
            Piece.submit(poseStack, collector, root, model.rightArm, this.luxSleeveRight, fr, LUXURY, light, overlay);
            Piece.submit(poseStack, collector, root, model.leftArm, this.luxSleeveLeft, fl, LUXURY, light, overlay);
        }
        if (luxLegs) {
            Piece.submit(poseStack, collector, root, model.rightLeg, this.trousersRight, Piece.NONE, LUXURY, light, overlay);
            Piece.submit(poseStack, collector, root, model.leftLeg, this.trousersLeft, Piece.NONE, LUXURY, light, overlay);
        }
        if (luxFeet) {
            Piece.submit(poseStack, collector, root, model.rightLeg, this.bootRight, Piece.NONE, LUXURY, light, overlay);
            Piece.submit(poseStack, collector, root, model.leftLeg, this.bootLeft, Piece.NONE, LUXURY, light, overlay);
        }
    }

    /**
     * The epaulette's fringe hangs from the outer edge of the shoulder: it swings outwards only (so it
     * never goes into the sleeve), more when the arm is raised sideways or the body sways.
     */
    private static float fringe(float armZ, float roll, float bounce, float outward) {
        float out = Math.max(0.0F, armZ * outward) * 0.8F + Math.max(0.0F, roll * outward) * 0.6F + Math.abs(bounce) * 0.35F;
        return Mth.clamp(out, 0.0F, 0.9F) * outward;
    }

    private static float hang(float x) {
        return Mth.clamp(x, -1.2F, 1.2F);
    }

    private static float side(float z) {
        return Mth.clamp(z, -0.9F, 0.9F);
    }
}
