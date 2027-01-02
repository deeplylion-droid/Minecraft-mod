package com.ascensore.client.people;

import com.ascensore.people.Persona;
import com.ascensore.people.Tell;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * A person: the player's model, posed by what he is doing (walking, running for his life, limping, looking back, leaning out of a door, banging on the
 * doors of the lift, riding in it, afraid) and by what is wrong with him.
 */
public class PersonModel extends HumanoidModel<PersonaState> {
    public PersonModel(ModelPart root) {
        super(root, RenderTypes::entityTranslucent);
    }

    public static PersonModel create(boolean slim) {
        return new PersonModel(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64).bakeRoot());
    }

    @Override
    public void setupAnim(PersonaState s) {
        super.setupAnim(s);
        float t = s.ageInTicks;
        if (Tell.SCATTI.in(s.tells)) {
            // frames are missing
            t = Mth.floor(t / 5.0F) * 5.0F;
        }
        int a = s.act;
        float step = s.walkAnimationPos * 0.6662F;
        float amount = s.walkAnimationSpeed;
        float sin = Mth.sin(step);
        float cos = Mth.cos(step);
        switch (a) {
            case Persona.RUN -> {
                this.body.xRot = 0.16F;
                this.head.xRot += 0.05F;
                this.rightArm.xRot = -cos * 1.25F * amount - 0.35F;
                this.leftArm.xRot = cos * 1.25F * amount - 0.35F;
                this.rightArm.zRot = 0.12F;
                this.leftArm.zRot = -0.12F;
                this.rightLeg.xRot = cos * 1.35F * amount;
                this.leftLeg.xRot = -cos * 1.35F * amount;
                // the body goes forward at the hips: everything above follows
                this.lean(0.16F);
                this.bounce(-Math.abs(sin) * 1.1F * amount);
            }
            case Persona.LIMP -> {
                // one leg does not bend: he drags it
                this.rightLeg.xRot = Mth.sin(step) * 0.28F * amount + 0.12F;
                this.rightLeg.zRot = 0.14F;
                this.leftLeg.xRot = -cos * 1.0F * amount;
                float dip = (1.0F + Mth.sin(step + 0.8F)) * 0.5F;
                this.body.zRot = 0.10F * dip;
                this.head.zRot = 0.06F * dip;
                this.bounce(dip * 0.9F * amount);
                // a hand on the thigh
                this.rightArm.xRot = -0.35F;
                this.rightArm.zRot = -0.10F;
                this.leftArm.xRot = -cos * 0.5F * amount - 0.15F;
                this.leftArm.zRot = -0.28F;
            }
            case Persona.LOOK_BACK -> {
                this.rightArm.xRot = -0.35F + 0.05F * Mth.sin(t * 0.7F);
                this.leftArm.xRot = -0.35F - 0.05F * Mth.sin(t * 0.7F);
                this.rightArm.zRot = 0.18F;
                this.leftArm.zRot = -0.18F;
                this.rightLeg.xRot = -0.18F;
                this.leftLeg.xRot = 0.22F;
            }
            case Persona.PEEK -> {
                // leaning out, a hand on the frame
                this.rightArm.xRot = -1.35F;
                this.rightArm.yRot = 0.25F;
                this.leftArm.xRot = -0.2F;
                this.body.xRot = 0.08F;
            }
            case Persona.ABOARD -> this.idle(s, t);
            case Persona.AFRAID -> {
                // hands on the head, as small as possible
                float shake = Mth.sin(t * 1.7F + s.seed) * 0.05F;
                this.rightArm.xRot = -2.55F + shake;
                this.leftArm.xRot = -2.55F - shake;
                this.rightArm.yRot = 0.45F;
                this.leftArm.yRot = -0.45F;
                this.rightArm.zRot = 0.0F;
                this.leftArm.zRot = 0.0F;
                this.head.xRot = 0.55F;
                this.head.yRot *= 0.3F;
                this.lean(0.25F);
            }
            case Persona.BANG -> {
                float k = s.actAge * 0.57F;
                this.rightArm.xRot = -2.1F + 0.75F * Math.max(0.0F, Mth.sin(k));
                this.leftArm.xRot = -2.1F + 0.75F * Math.max(0.0F, Mth.sin(k + Mth.PI));
                this.rightArm.yRot = -0.15F;
                this.leftArm.yRot = 0.15F;
                this.head.xRot = -0.05F;
            }
            case Persona.HELD -> {
                // by the head: both hands on the fingers in front of his face, and the legs kick
                float k = s.actAge * 0.62F;
                this.rightArm.xRot = -2.25F + 0.14F * Mth.sin(k * 1.7F);
                this.leftArm.xRot = -2.25F + 0.14F * Mth.sin(k * 1.7F + 2.0F);
                this.rightArm.yRot = -0.30F;
                this.leftArm.yRot = 0.30F;
                this.rightLeg.xRot = 0.85F * Mth.sin(k);
                this.leftLeg.xRot = -0.85F * Mth.sin(k + 0.5F);
                this.head.xRot = 0.0F;
                this.head.yRot = 0.0F;
            }
            case Persona.CHEER -> {
                float k = t * 0.5F + s.seed;
                this.rightArm.xRot = -2.9F + 0.25F * Mth.sin(k);
                this.leftArm.xRot = -2.9F - 0.25F * Mth.sin(k);
                this.rightArm.zRot = 0.3F;
                this.leftArm.zRot = -0.3F;
            }
            case Persona.STAND -> this.idle(s, t);
            default -> {
            }
        }
        this.wrong(s, t, amount);
    }

    /** Standing like people do: each in his own way, breathing. */
    private void idle(PersonaState s, float t) {
        float breath = Mth.sin(t * 0.08F + s.seed) * 0.03F;
        this.rightArm.zRot = 0.05F + breath * 0.5F;
        this.leftArm.zRot = -0.05F - breath * 0.5F;
        this.rightArm.xRot = breath;
        this.leftArm.xRot = -breath;
        switch (Math.floorMod(s.seed, 7)) {
            case 0 -> {
                // arms folded
                this.rightArm.xRot = -0.92F + breath;
                this.rightArm.yRot = -0.62F;
                this.leftArm.xRot = -0.80F + breath;
                this.leftArm.yRot = 0.66F;
            }
            case 1 -> {
                // hands in front
                this.rightArm.xRot = -0.55F;
                this.rightArm.yRot = -0.48F;
                this.leftArm.xRot = -0.55F;
                this.leftArm.yRot = 0.48F;
            }
            case 2 -> {
                // a hand on the other arm
                this.rightArm.xRot = -0.75F;
                this.rightArm.yRot = -0.72F;
            }
            case 3 -> {
                this.rightLeg.xRot = -0.12F;
                this.leftLeg.xRot = 0.05F;
            }
            case 4 -> {
                // hands behind the back
                this.rightArm.xRot = 0.48F;
                this.rightArm.yRot = 0.35F;
                this.leftArm.xRot = 0.48F;
                this.leftArm.yRot = -0.35F;
            }
            default -> {
            }
        }
    }

    /** The upper body goes forward at the hips (radians), head and arms with it. */
    private void lean(float k) {
        float up = 12.0F;
        float z = -Mth.sin(k) * up;
        float y = (1.0F - Mth.cos(k)) * up;
        this.body.xRot = k;
        this.body.z += z;
        this.body.y += y;
        this.head.z += z;
        this.head.y += y;
        float shoulder = up - 2.0F;
        float sz = -Mth.sin(k) * shoulder;
        float sy = (1.0F - Mth.cos(k)) * shoulder;
        this.rightArm.z += sz;
        this.rightArm.y += sy;
        this.leftArm.z += sz;
        this.leftArm.y += sy;
    }

    /** Everything up or down (down = positive, in pixels). */
    private void bounce(float y) {
        this.body.y += y;
        this.head.y += y;
        this.rightArm.y += y;
        this.leftArm.y += y;
        if (y < 0.0F) {
            this.rightLeg.y += y;
            this.leftLeg.y += y;
        }
    }

    /** What gives it away. */
    private void wrong(PersonaState s, float t, float amount) {
        int m = s.tells;
        if (m == 0) {
            return;
        }
        if (Tell.TESTA_STORTA.in(m)) {
            this.head.zRot = 0.52F + 0.03F * Mth.sin(t * 0.11F);
        }
        if (Tell.TESTA_GIRATA.in(m)) {
            this.head.yRot += Mth.PI;
            this.head.xRot = -this.head.xRot;
        }
        if (Tell.RIGIDO.in(m)) {
            this.rightArm.xRot = 0.0F;
            this.leftArm.xRot = 0.0F;
            this.rightArm.zRot = 0.0F;
            this.leftArm.zRot = 0.0F;
            this.rightArm.yRot = 0.0F;
            this.leftArm.yRot = 0.0F;
            this.head.yRot = 0.0F;
            this.head.xRot = 0.0F;
        }
        if (Tell.FLUTTUA.in(m)) {
            this.rightLeg.xRot = 0.06F;
            this.leftLeg.xRot = 0.12F;
        }
        if (Tell.BRACCIO_SU.in(m)) {
            this.rightArm.xRot = -Mth.PI;
            this.rightArm.zRot = 0.0F;
            this.rightArm.yRot = 0.0F;
        }
        if (Tell.TREMA.in(m)) {
            float k = Mth.sin(t * 2.7F + s.seed) * 0.045F;
            this.head.zRot += k;
            this.rightArm.zRot += k;
            this.leftArm.zRot += k;
            this.body.yRot += k * 0.5F;
        }
        if (Tell.FISSA.in(m)) {
            this.head.yRot = Mth.clamp(s.toCameraYaw, -85.0F, 85.0F) * Mth.DEG_TO_RAD;
            this.head.xRot = Mth.clamp(s.toCameraPitch, -40.0F, 40.0F) * Mth.DEG_TO_RAD;
        }
    }
}
