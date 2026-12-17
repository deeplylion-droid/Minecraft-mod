package com.prigioni.client.render;

import com.prigioni.Prigioni;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;

/**
 * A model drawn from Blockbench with its animations (the vehicles, the turret, the bomb): {@code idle} and
 * {@code walk} blended by how fast it moves, the action in course on top, {@code death} alone while it goes
 * (the code poses the moving parts on top of that). The same model is loaded once per pass: the opaque parts,
 * the translucent ones (bones whose name ends in {@code _gel}), and the glow; every pass plays exactly the
 * same pose. The {@code hitbox} bone is never drawn.
 */
public final class AnimModel extends EntityModel<AnimState> {
    public enum Pass {
        OPAQUE, GEL, ALL
    }

    /** What a creature plays for each action number (null = nothing more than idle/walk). */
    public record Spec(String name, Map<Integer, String> actions, float stride, float lookYaw, float lookPitch) {
        public Spec(String name, Map<Integer, String> actions) {
            this(name, actions, 9.4F, 0.6F, 0.5F);
        }
    }

    public final BbModel bb;
    private final Spec spec;
    private final BbModel.Animation idle;
    private final BbModel.Animation walk;
    private final BbModel.Animation death;
    private final Map<Integer, BbModel.Animation> actions = new HashMap<>();
    private final ModelPart head;
    /** True when the file was missing: nothing is drawn (better than a crash at the resource reload). */
    public final boolean empty;
    /** Extra posing in code after the animations (set by the renderer; the same for every pass). */
    public java.util.function.BiConsumer<AnimModel, AnimState> poser;
    /** Each bone's parent bone (null at the top). */
    private final Map<String, String> parents = new HashMap<>();

    private AnimModel(BbModel bb, Spec spec, Pass pass, boolean empty) {
        super(bb.root, pass == Pass.GEL ? RenderTypes::entityTranslucent : RenderTypes::entityCutout);
        this.bb = bb;
        this.spec = spec;
        this.empty = empty;
        this.idle = bb.animations.get("idle");
        this.walk = bb.animations.get("walk");
        this.death = bb.animations.get("death");
        for (Map.Entry<Integer, String> e : spec.actions().entrySet()) {
            BbModel.Animation a = bb.animations.get(e.getValue());
            if (a != null) {
                this.actions.put(e.getKey(), a);
            }
        }
        this.head = bb.find("head");
        for (Map.Entry<String, ModelPart> parent : bb.bones.entrySet()) {
            for (String child : bb.bones.keySet()) {
                if (!child.equals(parent.getKey()) && parent.getValue().hasChild(child)) {
                    this.parents.put(child, parent.getKey());
                }
            }
        }
        ModelPart hitbox = bb.find("hitbox");
        if (hitbox != null) {
            hitbox.visible = false;
        }
        // which parts this pass draws: the gel bones (and their rotated cubes) only in the GEL pass
        for (Map.Entry<String, ModelPart> e : bb.bones.entrySet()) {
            boolean gel = isGel(e.getKey());
            boolean draw = switch (pass) {
                case OPAQUE -> !gel;
                case GEL -> gel;
                case ALL -> true;
            };
            e.getValue().skipDraw = !draw;
            for (ModelPart cube : rotatedCubes(e.getValue(), e.getKey())) {
                cube.skipDraw = !draw;
            }
        }
    }

    public static boolean isGel(String bone) {
        return bone.equals("gel") || bone.endsWith("_gel");
    }

    private static List<ModelPart> rotatedCubes(ModelPart part, String name) {
        List<ModelPart> out = new ArrayList<>();
        for (int i = 0; part.hasChild(name + "#cube" + i); i++) {
            out.add(part.getChild(name + "#cube" + i));
        }
        return out;
    }

    /** Does the model have translucent parts (a second pass is worth it)? */
    public boolean hasGel() {
        for (String b : this.bb.bones.keySet()) {
            if (isGel(b)) {
                return true;
            }
        }
        return false;
    }

    public static AnimModel load(ResourceManager manager, Spec spec, Pass pass) {
        Identifier file = Prigioni.id("geometry/" + spec.name() + ".bbmodel");
        try {
            return new AnimModel(BbModel.load(manager, file), spec, pass, false);
        } catch (RuntimeException e) {
            Prigioni.LOG.error("The model {} is missing: the creature is drawn as nothing", file);
            com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString(
                    "{\"resolution\":{\"width\":16,\"height\":16},\"elements\":[],\"outliner\":[],\"animations\":[]}").getAsJsonObject();
            return new AnimModel(BbModel.parse(json), spec, pass, true);
        }
    }

    public BbModel.Animation animation(String name) {
        return this.bb.animations.get(name);
    }

    @Override
    public void setupAnim(AnimState s) {
        super.setupAnim(s);
        if (this.empty) {
            return;
        }
        float age = s.ageInTicks / 20.0F;
        if (s.dying >= 0.0F) {
            if (this.death != null) {
                this.death.apply(s.dying / 20.0F, 1.0F);
            }
            return;
        }
        if (s.forced != null) {
            // a whole animation chosen by the renderer (the boss rising out of the ground plays a part of its titan)
            BbModel.Animation f = this.bb.animations.get(s.forced);
            if (f != null) {
                f.apply(s.forcedTime, 1.0F);
                if (this.idle != null) {
                    this.idle.apply(age, 0.25F);
                }
                return;
            }
        }
        BbModel.Animation act = s.action > 0 ? this.actions.get(s.action) : null;
        float base = 1.0F;
        if (act != null && s.actionTicks / 20.0F <= act.length + 0.05F) {
            act.apply(s.actionTicks / 20.0F, 1.0F);
            base = 0.3F;
        }
        float w = Mth.clamp(s.walkAnimationSpeed * 1.8F, 0.0F, 1.0F);
        if (this.idle != null) {
            this.idle.apply(age, base * (1.0F - w * 0.8F));
        }
        if (this.walk != null && w > 0.01F) {
            // one loop of the walk covers `stride` units of walk position (about 4 per block), longer for the big ones
            float t = this.walk.loop ? s.walkAnimationPos / (this.spec.stride() * Math.max(0.2F, s.scale)) * this.walk.length : age;
            this.walk.apply(t, base * w);
        }
        if (this.head != null && act == null) {
            this.head.yRot += Mth.clamp(s.yRot, -60.0F, 60.0F) * Mth.DEG_TO_RAD * this.spec.lookYaw();
            this.head.xRot += Mth.clamp(s.xRot, -40.0F, 40.0F) * Mth.DEG_TO_RAD * this.spec.lookPitch();
        }
        if (this.poser != null) {
            this.poser.accept(this, s);
        }
    }

    /** Applies the pose up to {@code bone} (from the model's origin): false if the model has no such bone. */
    public boolean transformTo(com.mojang.blaze3d.vertex.PoseStack poseStack, String bone) {
        if (this.bb.find(bone) == null) {
            return false;
        }
        java.util.ArrayDeque<ModelPart> chain = new java.util.ArrayDeque<>();
        for (String b = bone; b != null; b = this.parents.get(b)) {
            chain.addFirst(this.bb.find(b));
        }
        this.root().translateAndRotate(poseStack);
        for (ModelPart p : chain) {
            if (p != this.root()) {
                p.translateAndRotate(poseStack);
            }
        }
        return true;
    }
}
