package com.troll.client.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.troll.creature.CreatureBody;
import com.troll.creature.CreatureFile;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.TagValueInput;
import org.jspecify.annotations.Nullable;

/**
 * What a creature player looks like: worked out when his render state is filled, drawn instead of his body (see
 * LivingEntityRendererMixin). Either the mod's shark, or any other animal the file names, drawn by its own renderer.
 */
public final class CreatureVisual {
    public static final RenderStateDataKey<CreatureVisual> KEY = RenderStateDataKey.create(() -> "troll:creature");

    public SharkPose shark = new SharkPose();
    /** The other animal, ready to be drawn, and how much bigger than itself. */
    public @Nullable EntityRenderState animal;
    public @Nullable EntityRenderer<?, ?> renderer;
    public float scale = 1.0F;

    /** The stand-in animals, one for each player (they live nowhere: only their look is used). */
    private static final Map<Integer, LivingEntity> DOUBLES = new HashMap<>();
    private static String doubleLook = "";

    public static void reset() {
        DOUBLES.clear();
    }

    public static void extract(Avatar entity, AvatarRenderState state, float partial) {
        if (!(entity instanceof Player p) || !CreatureBody.is(p)) {
            state.setData(KEY, null);
            return;
        }
        CreatureFile f = CreatureFile.client();
        CreatureVisual v = new CreatureVisual();
        v.shark = Swimmers.pose(p, partial);
        EntityType<?> type = f.lookType();
        if (type != null) {
            other(p, type, f, v, partial);
        }
        if (state.nameTag != null) {
            state.nameTag = Component.literal(CreatureBody.stage(p).name() + " ").withColor(0x7FE0FF)
                    .append(Component.literal("(").append(p.getName()).append(")").withColor(0xB8C8D0));
        }
        state.setData(KEY, v);
    }

    private static void other(Player p, EntityType<?> type, CreatureFile f, CreatureVisual v, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!doubleLook.equals(f.look)) {
            doubleLook = f.look;
            DOUBLES.clear();
        }
        LivingEntity d = DOUBLES.get(p.getId());
        if (d == null || d.level() != p.level()) {
            Entity e = type.create(p.level(), EntitySpawnReason.LOAD);
            if (!(e instanceof LivingEntity le)) {
                return;
            }
            if (!f.lookNbt().isEmpty()) {
                try {
                    CompoundTag tag = TagParser.parseCompoundFully(f.lookNbt());
                    le.load(TagValueInput.create(ProblemReporter.DISCARDING, p.registryAccess(), tag));
                } catch (Exception ex) {
                    com.troll.Troll.LOGGER.warn("Bad data in \"aspetto\": {}", f.look, ex);
                }
            }
            d = le;
            DOUBLES.put(p.getId(), d);
        }
        // it copies where the player is and how he moves
        d.setPos(p.getX(), p.getY(), p.getZ());
        d.xo = d.xOld = p.xo;
        d.yo = d.yOld = p.yo;
        d.zo = d.zOld = p.zo;
        d.setYRot(p.getYRot());
        d.yRotO = p.yRotO;
        d.setXRot(p.getXRot());
        d.xRotO = p.xRotO;
        d.yBodyRot = p.yBodyRot;
        d.yBodyRotO = p.yBodyRotO;
        d.yHeadRot = p.yHeadRot;
        d.yHeadRotO = p.yHeadRotO;
        d.setOnGround(p.onGround());
        d.hurtTime = p.hurtTime;
        d.deathTime = p.deathTime;
        if (d.tickCount != p.tickCount) {
            d.tickCount = p.tickCount;
            float moved = (float) Math.min(1.0, Math.sqrt((p.getX() - p.xo) * (p.getX() - p.xo) + (p.getZ() - p.zo) * (p.getZ() - p.zo)) * 4.0);
            d.walkAnimation.update(moved, 0.4F, 1.0F);
        }
        try {
            EntityRenderer<? super LivingEntity, ?> r = mc.getEntityRenderDispatcher().getRenderer(d);
            v.renderer = r;
            v.animal = r.createRenderState(d, partial);
            v.animal.nameTag = null;
            v.animal.lightCoords = mc.getEntityRenderDispatcher().getPackedLightCoords(p, partial);
            v.scale = CreatureBody.scale(f, v.shark.length);
        } catch (RuntimeException ex) {
            com.troll.Troll.LOGGER.warn("Could not draw {} as {}", p.getPlainTextName(), f.look, ex);
            v.animal = null;
        }
    }

    /** Draws it at the entity's position. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, int light, int outline) {
        if (this.animal != null && this.renderer != null) {
            poseStack.pushPose();
            poseStack.scale(this.scale, this.scale, this.scale);
            if (this.shark.dead > 0.0F) {
                poseStack.rotateDegrees(Axis.ZP, 90.0F * this.shark.dead);
            }
            ((EntityRenderer) this.renderer).submit(this.animal, poseStack, collector, camera);
            poseStack.popPose();
            return;
        }
        SharkModels.submit(this.shark, poseStack, collector, light, outline);
    }
}
