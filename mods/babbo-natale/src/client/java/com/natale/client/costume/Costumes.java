package com.natale.client.costume;

import com.natale.Natale;
import com.natale.client.render.BbModel;
import com.natale.role.Role;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.Nullable;

/**
 * The costume pieces, loaded once from the Blockbench models (santa.bbmodel, elf.bbmodel and
 * elf_hands.bbmodel) every time the entity renderers are made again (resource reload).
 *
 * <p>Drawing is deferred and the models are shared by every player: each piece is a little Model whose
 * moving bones get their turn from the array submitted with it (four numbers per bone: x, y, z turns
 * added to the bone's rest pose, and how much its height grows or shrinks).
 */
public final class Costumes {
    private Costumes() {
    }

    static final Identifier SANTA_TEXTURE = Natale.id("textures/entity/santa.png");
    private static final Map<Role, RenderType> TYPES = new EnumMap<>(Role.class);

    static {
        for (Role role : Role.values()) {
            Identifier texture = role.isSanta() ? SANTA_TEXTURE : Natale.id("textures/entity/elf_" + role.id() + ".png");
            // culled: the costume's cubes are drawn from outside only (no inner faces ever show)
            TYPES.put(role, RenderTypes.entityCutoutCull(texture));
        }
    }

    static RenderType type(Role role) {
        return TYPES.get(role);
    }

    static final float[] NONE = new float[0];

    /** One piece of costume as a model of its own (see the class comment). */
    static final class Piece extends Model<float[]> {
        private final @Nullable ModelPart[] bones;

        Piece(ModelPart root, @Nullable ModelPart... bones) {
            super(root, RenderTypes::entityCutoutCull);
            this.bones = bones;
        }

        @Override
        public void setupAnim(float[] turns) {
            this.resetPose();
            for (int i = 0; i < this.bones.length && 4 * i + 3 < turns.length; i++) {
                ModelPart b = this.bones[i];
                if (b != null) {
                    b.xRot += turns[4 * i];
                    b.yRot += turns[4 * i + 1];
                    b.zRot += turns[4 * i + 2];
                    b.yScale += turns[4 * i + 3];
                }
            }
        }
    }

    // Santa
    static @Nullable Piece santaHat, santaBeard, santaChestBeard, santaCoat, santaSack;
    static @Nullable Piece santaSleeveRight, santaSleeveLeft, santaSleeveRightSlim, santaSleeveLeftSlim, santaLegRight, santaLegLeft;
    // elves
    static @Nullable Piece elfHat, elfTunic, elfSleeveRight, elfSleeveLeft, elfSleeveRightSlim, elfSleeveLeftSlim, elfLegRight, elfLegLeft;
    /** Santa's handprint on the back quarters of an elf's skirt (elf_marks.bbmodel, its own texture). */
    static @Nullable Piece elfMarks;
    static final Identifier HANDPRINT = Natale.id("textures/entity/handprint.png");
    /** The elves' bare hands below the cuffs, drawn with the player's own skin. */
    static @Nullable Piece handRight, handLeft, handRightSlim, handLeftSlim;

    private static @Nullable ResourceManager loadedFrom;

    /** Called by every costume layer when it is made; loads the models once per resource manager. */
    static void load(ResourceManager manager) {
        if (manager == loadedFrom && santaHat != null) {
            return;
        }
        loadedFrom = manager;
        BbModel s = BbModel.load(manager, Natale.id("geometry/santa.bbmodel"));
        santaHat = piece(s, "santa_hat", s.find("hat_1"), s.find("hat_2"), s.find("hat_3"), s.find("pompom"));
        santaBeard = piece(s, "santa_beard");
        santaChestBeard = piece(s, "santa_chest_beard", s.find("beard_plate"));
        santaCoat = piece(s, "santa_coat", s.find("skirt_fr"), s.find("skirt_br"), s.find("skirt_fl"), s.find("skirt_bl"));
        santaSack = piece(s, "santa_sack", s.find("sack"));
        santaSleeveRight = piece(s, "santa_sleeve_right");
        santaSleeveLeft = piece(s, "santa_sleeve_left");
        santaSleeveRightSlim = piece(s, "santa_sleeve_right_slim");
        santaSleeveLeftSlim = piece(s, "santa_sleeve_left_slim");
        santaLegRight = piece(s, "santa_leg_right");
        santaLegLeft = piece(s, "santa_leg_left");

        BbModel e = BbModel.load(manager, Natale.id("geometry/elf.bbmodel"));
        elfHat = piece(e, "elf_hat", e.find("hat_1"), e.find("hat_2"), e.find("hat_3"), e.find("hat_4"), e.find("hat_bell"));
        elfTunic = piece(e, "elf_tunic", e.find("skirt_fr"), e.find("skirt_br"), e.find("skirt_fl"), e.find("skirt_bl"));
        elfSleeveRight = piece(e, "elf_sleeve_right");
        elfSleeveLeft = piece(e, "elf_sleeve_left");
        elfSleeveRightSlim = piece(e, "elf_sleeve_right_slim");
        elfSleeveLeftSlim = piece(e, "elf_sleeve_left_slim");
        elfLegRight = piece(e, "elf_leg_right");
        elfLegLeft = piece(e, "elf_leg_left");

        BbModel m = BbModel.load(manager, Natale.id("geometry/elf_marks.bbmodel"));
        elfMarks = piece(m, "elf_marks", m.find("skirt_fr"), m.find("skirt_br"), m.find("skirt_fl"), m.find("skirt_bl"));

        BbModel h = BbModel.load(manager, Natale.id("geometry/elf_hands.bbmodel"));
        handRight = piece(h, "elf_hand_right");
        handLeft = piece(h, "elf_hand_left");
        handRightSlim = piece(h, "elf_hand_right_slim");
        handLeftSlim = piece(h, "elf_hand_left_slim");
    }

    /** A piece drawn from the vanilla part's pivot (the bone's own offset is already there). */
    private static @Nullable Piece piece(BbModel bb, String name, @Nullable ModelPart... bones) {
        ModelPart p = bb.find(name);
        if (p == null) {
            Natale.LOG.warn("Costume piece {} is missing", name);
            return null;
        }
        p.setInitialPose(PartPose.ZERO);
        p.resetPose();
        return new Piece(p, bones);
    }
}
