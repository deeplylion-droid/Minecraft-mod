package com.natale.client.render;

import com.natale.boss.ReindeerShape;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The Giant Reindeer (giant_reindeer.bbmodel). Its animations come from the model: {@code walk} is the gallop in
 * the air (one stride per wing beat of the dragon it replaces), {@code idle} while it is perched, {@code attack1}
 * when it lets a poop go, {@code death}. The perched pose (down on the front knees, head low) is added here with
 * the same angles the server uses for the hit boxes ({@link ReindeerShape}); the bow of the whole body is in the
 * renderer. The glow copy of the model also switches the fairy lights in the antlers on and off.
 */
public class GiantReindeerModel extends EntityModel<GiantReindeerRenderer.State> {
    /** One gallop (the walk animation, 1 s long) per flap of the dragon's wings. */
    private static final float SECONDS_PER_FLAP = 1.0F;
    /** The poop animation starts here: the poop is already flying when the client sees it (the kick is at 0.75 s). */
    public static final float ATTACK_FROM = 0.70F;

    private final boolean glow;
    private final BbModel.Animation idle, walk, attack, death;
    private final @Nullable ModelPart neck, head, jaw, legFr, legFl, lowFr, lowFl;
    private final @Nullable ModelPart[] lights;

    public GiantReindeerModel(BbModel bb, boolean glow) {
        super(bb.root, RenderTypes::entityCutout);
        this.glow = glow;
        this.idle = bb.animation("idle");
        this.walk = bb.animation("walk");
        this.attack = bb.animation("attack1");
        this.death = bb.animation("death");
        this.neck = bb.find("neck");
        this.head = bb.find("head");
        this.jaw = bb.find("jaw");
        this.legFr = bb.find("leg_fr");
        this.legFl = bb.find("leg_fl");
        this.lowFr = bb.find("leg_fr_lo");
        this.lowFl = bb.find("leg_fl_lo");
        String[] names = {"antler_r_lights0", "antler_r_lights1", "antler_r_lights2", "antler_r_tip_lights",
                "antler_l_lights0", "antler_l_lights1", "antler_l_lights2", "antler_l_tip_lights"};
        this.lights = new ModelPart[names.length];
        for (int i = 0; i < names.length; i++) {
            this.lights[i] = bb.find(names[i]);
        }
    }

    /** Blockbench degrees about X (a positive angle turns +Y towards +Z), added to a bone. */
    private static void pitch(@Nullable ModelPart p, float degrees) {
        if (p != null) {
            p.xRot -= degrees * Mth.DEG_TO_RAD;
        }
    }

    @Override
    public void setupAnim(GiantReindeerRenderer.State s) {
        super.setupAnim(s);
        float perch = s.perch;
        if (s.deathTime > 0.0F) {
            this.death.apply(s.deathTime / 20.0F, 1.0F);
        } else {
            float attackWeight = s.attackAge >= 0.0F ? attackWeight(s.attackAge) : 0.0F;
            this.walk.apply(s.flapTime * SECONDS_PER_FLAP, (1.0F - perch) * (1.0F - 0.6F * attackWeight));
            this.idle.apply(s.ageInTicks / 20.0F, perch);
            if (attackWeight > 0.0F) {
                this.attack.apply(ATTACK_FROM + s.attackAge / 20.0F, attackWeight);
            }
        }
        // down on the front knees, head low (the same angles as the server's hit boxes; after a death on the
        // portal it fades out while the death animation takes over)
        pitch(this.neck, ReindeerShape.NECK * perch);
        pitch(this.head, ReindeerShape.HEAD * perch);
        pitch(this.legFr, ReindeerShape.FRONT_LEG * perch);
        pitch(this.legFl, ReindeerShape.FRONT_LEG * perch);
        pitch(this.lowFr, ReindeerShape.FRONT_LOWER * perch);
        pitch(this.lowFl, ReindeerShape.FRONT_LOWER * perch);
        if (s.deathTime <= 0.0F) {
            // the blizzard: head up, mouth wide open
            if (s.breath > 0.0F) {
                pitch(this.head, 14.0F * s.breath);
                pitch(this.jaw, -32.0F * s.breath * (0.9F + 0.1F * Mth.sin(s.ageInTicks * 1.7F)));
            }
        }
        if (this.glow) {
            // the fairy lights: each string has its own rhythm; they all go mad while it dies
            for (int i = 0; i < this.lights.length; i++) {
                ModelPart p = this.lights[i];
                if (p != null) {
                    p.visible = lit(i, s.ageInTicks, s.deathTime > 0.0F);
                }
            }
        }
    }

    /** The attack plays once (ATTACK_FROM to the end of the animation), fading in and out a little. */
    private float attackWeight(float age) {
        float total = (this.attack.length - ATTACK_FROM) * 20.0F;
        if (age > total) {
            return 0.0F;
        }
        return Math.min(1.0F, Math.min(age / 2.0F + 0.5F, (total - age) / 4.0F));
    }

    public float attackTicks() {
        return (this.attack.length - ATTACK_FROM) * 20.0F;
    }

    /** Fairy lights: three strings and a star at each tip, chasing each other; the tips twinkle on their own. */
    private static boolean lit(int i, float age, boolean dying) {
        if (dying) {
            return Mth.sin(age * 2.3F + i * 1.7F) > -0.2F;
        }
        int string = i % 4;
        if (string == 3) {
            // the tips: a slow twinkle, never off for long
            return Mth.sin(age * 0.21F + i) > -0.6F;
        }
        // chasing: one string after the other, every 6 ticks, plus a full flash every few seconds
        int step = Mth.floor(age / 6.0F);
        boolean chase = (step + string) % 3 != 0;
        boolean flash = Mth.floor(age / 6.0F) % 20 < 2;
        return chase || flash;
    }
}
