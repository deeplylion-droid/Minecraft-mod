package com.poliziotti.client.crook;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.poliziotti.client.fx.ScanGlow;
import com.poliziotti.client.render.Ropes;
import com.poliziotti.crime.CrimeKind;
import com.poliziotti.entity.Crook;
import com.poliziotti.item.ModItems;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.state.HoldingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A crook: a villager (same clothes, same hat) whose arms come apart when it gets to work. Over its
 * head, once it shows its face, its nickname and how much fight it has left; when cuffed, the string
 * or the gold chain goes from its wrists to the cop's hand.
 */
public class CrookRenderer extends MobRenderer<Crook, CrookRenderState, CrookModel> {
    private static final Identifier BASE = Identifier.withDefaultNamespace("textures/entity/villager/villager.png");
    private static @Nullable ItemStack bat;
    private static @Nullable ItemStack spray;

    public CrookRenderer(EntityRendererProvider.Context context) {
        super(context, new CrookModel(CrookModel.create(false).bakeRoot()), 0.5F);
        CrookModel noHat = new CrookModel(CrookModel.create(true).bakeRoot());
        this.addLayer(new VillagerProfessionLayer<>(this, context.getResourceManager(), "villager", noHat, noHat));
        this.addLayer(new CrookGearLayer(this, context.getResourceManager()));
    }

    @Override
    public CrookRenderState createRenderState() {
        return new CrookRenderState();
    }

    @Override
    public Identifier getTextureLocation(CrookRenderState state) {
        return BASE;
    }

    private static ItemStack bat() {
        if (bat == null) {
            bat = new ItemStack(ModItems.BASEBALL_BAT);
        }
        return bat;
    }

    private static ItemStack spray() {
        if (spray == null) {
            spray = new ItemStack(ModItems.SPRAY_CAN);
        }
        return spray;
    }

    @Override
    public void extractRenderState(Crook e, CrookRenderState s, float partial) {
        super.extractRenderState(e, s, partial);
        HoldingEntityRenderState.extractHoldingEntityRenderState(e, s, this.itemModelResolver);
        s.isUnhappy = false;
        s.villagerData = e.getVillagerData();
        s.id = e.getId();
        long now = e.level().getGameTime();
        s.phase = e.phase();
        s.phaseAge = Math.max(0.0F, now - e.phaseAt() + partial);
        s.action = e.action();
        s.actionAge = s.action == Crook.Action.NONE ? 1000.0F : Math.max(0.0F, now - e.actionAt() + partial);
        s.crime = e.crime();
        s.masked = e.masked();
        s.cuffs = e.cuffs();
        s.sack = e.carries(Crook.CARRY_SACK);
        s.bat = e.carries(Crook.CARRY_BAT);
        s.spray = e.carries(Crook.CARRY_SPRAY) || s.phase == Crook.Phase.CRIME && s.crime == CrimeKind.GRAFFITI;
        s.holdsAnimal = e.getFirstPassenger() instanceof Animal;
        s.grit = Mth.clamp(e.grit() / Crook.MAX_GRIT, 0.0F, 1.0F);
        s.hitAge = Math.max(0.0F, now - e.hitAt() + partial);
        Vec3 v = e.getDeltaMovement();
        s.running = s.phase == Crook.Phase.ESCAPE || v.horizontalDistanceSqr() > 0.02;
        s.jailed = s.phase == Crook.Phase.JAILED;

        ItemStack hand = ItemStack.EMPTY;
        if (!s.crossedArms() && !s.holdsAnimal) {
            if (s.bat) {
                hand = bat();
            } else if (s.spray) {
                hand = spray();
            }
        }
        this.itemModelResolver.updateForLiving(s.handItem, hand, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, e);

        // the nickname, once it has shown its face
        s.nickname = null;
        s.showGrit = false;
        if (!e.isDisguised()) {
            s.nickname = e.nicknameText();
            switch (s.phase) {
                case STUNNED, SURRENDER -> s.nicknameColor = 0xFFFFD040;
                case CUFFED, JAILED -> s.nicknameColor = 0xFFB0B0B0;
                default -> s.nicknameColor = 0xFFFF5040;
            }
            s.showGrit = s.phase == Crook.Phase.FIGHT || s.phase == Crook.Phase.ESCAPE || s.phase == Crook.Phase.CRIME || s.hitAge < 60.0F
                    && !e.isCaught();
        }

        // the cuffs' string from the wrists to the cop
        s.tetherFrom = null;
        s.tetherTo = null;
        if (s.phase == Crook.Phase.CUFFED && e.holderId() >= 0) {
            Entity holder = e.level().getEntity(e.holderId());
            if (holder != null) {
                s.tetherFrom = wrists(e, partial);
                s.tetherTo = handOf(holder, partial);
            }
        }

        int glow = ScanGlow.color(e.getId());
        if (glow != 0) {
            s.outlineColor = glow;
        }
    }

    /** Where the crossed hands are (world position). */
    public static Vec3 wrists(Crook e, float partial) {
        float yaw = Mth.lerp(partial, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        return e.getPosition(partial).add(0.0, 1.13, 0.0).add(forward.scale(0.25));
    }

    /** About where an entity's right hand is; for yourself in first person, low on the right of the view. */
    public static Vec3 handOf(Entity holder, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (holder == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
            Camera camera = mc.gameRenderer.mainCamera();
            Vec3 look = Vec3.directionFromRotation(camera.xRot(), camera.yRot());
            Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
            return camera.position().add(look.scale(0.55)).add(right.scale(0.32)).add(0.0, -0.38, 0.0);
        }
        float yaw = (holder instanceof Player p ? Mth.lerp(partial, p.yBodyRotO, p.yBodyRot) : holder.getYRot(partial)) * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        Vec3 right = new Vec3(-Mth.cos(yaw), 0.0, -Mth.sin(yaw));
        return holder.getPosition(partial).add(0.0, holder.getBbHeight() * 0.42, 0.0).add(right.scale(0.36)).add(forward.scale(0.12));
    }

    @Override
    protected void setupRotations(CrookRenderState s, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(s, poseStack, bodyRot, scale);
        if (s.phase == Crook.Phase.STUNNED) {
            // dizzy: the whole body sways round the feet
            poseStack.rotate(Axis.ZP.rotation(Mth.sin(s.ageInTicks * 0.3F) * 0.09F));
            poseStack.rotate(Axis.XP.rotation(Mth.cos(s.ageInTicks * 0.23F) * 0.06F));
        } else if (s.action == Crook.Action.LAUGH && s.actionAge < CrookModel.duration(Crook.Action.LAUGH)) {
            poseStack.translate(0.0F, Math.abs(Mth.sin(s.ageInTicks * 1.6F)) * 0.04F, 0.0F);
        } else if (s.phase == Crook.Phase.ESCAPE) {
            // leaning into the run
            poseStack.rotate(Axis.XP.rotation(0.12F));
        }
    }

    @Override
    public void submit(CrookRenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(s, poseStack, collector, camera);
        Vec3 origin = new Vec3(s.x, s.y, s.z);
        if (s.tetherFrom != null && s.tetherTo != null) {
            double len = s.tetherFrom.distanceTo(s.tetherTo);
            double sag = Math.max(0.05, 0.45 - len * 0.06);
            if (s.cuffs == 2) {
                Ropes.chain(collector, poseStack, origin, camera.pos, Ropes.sag(s.tetherFrom, s.tetherTo, sag, 14), s.lightCoords);
            } else {
                Ropes.string(collector, poseStack, origin, camera.pos, Ropes.sag(s.tetherFrom, s.tetherTo, sag, 14), s.lightCoords);
            }
        }
        if (s.nickname != null && s.distanceToCameraSq < 24.0 * 24.0 && !s.isInvisible) {
            this.label(s, poseStack, collector, camera);
        }
    }

    /** The nickname and, under it, the bar of grit left. */
    private void label(CrookRenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Font font = Minecraft.getInstance().font;
        poseStack.pushPose();
        poseStack.translate(0.0F, s.boundingBoxHeight + 0.32F, 0.0F);
        poseStack.rotate(camera.orientation);
        poseStack.scale(0.025F, -0.025F, 0.025F);
        int light = LightCoordsUtil.FULL_BRIGHT;
        Component name = s.nickname;
        int w = font.width(name);
        collector.submitText(poseStack, -w / 2.0F, -10.0F, name.getVisualOrderText(), true, Font.DisplayMode.NORMAL, light, s.nicknameColor, 0x50000000, 0);
        if (s.showGrit) {
            float half = 20.0F;
            collector.submitTextBackground(poseStack, -half - 1.0F, 0.0F, half + 1.0F, 4.0F, 0xC0000000, Font.DisplayMode.NORMAL, light);
            poseStack.translate(0.0F, 0.0F, 0.01F);
            int color = s.grit > 0.5F ? 0xFFFF5040 : s.grit > 0.25F ? 0xFFFFA030 : 0xFFFFE040;
            if (s.hitAge < 4.0F) {
                color = 0xFFFFFFFF;
            }
            collector.submitTextBackground(poseStack, -half, 1.0F, -half + 2.0F * half * s.grit, 3.0F, color, Font.DisplayMode.NORMAL, light);
        }
        poseStack.popPose();
    }
}
