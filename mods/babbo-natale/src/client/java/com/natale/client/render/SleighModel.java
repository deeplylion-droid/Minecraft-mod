package com.natale.client.render;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.jspecify.annotations.Nullable;

/**
 * The sleigh (sleigh.bbmodel). The pole shows only with reindeer: short for one or two, whole for three
 * or four. The yokes stay hidden: at a full gallop the hooves of the team would pass through them (the
 * traces drawn by {@link SleighRenderer} tie the reindeer to the sleigh instead).
 */
public class SleighModel extends EntityModel<SleighRenderer.State> {
    /** The pole's length with only the first pair (it starts at z -19 px and is 47 px long). */
    public static final float SHORT_POLE = 0.58F;

    private final @Nullable ModelPart pole, yoke1, yoke2;

    public SleighModel(BbModel bb) {
        super(bb.root, RenderTypes::entityCutout);
        this.pole = bb.find("pole");
        this.yoke1 = bb.find("yoke1");
        this.yoke2 = bb.find("yoke2");
    }

    @Override
    public void setupAnim(SleighRenderer.State s) {
        super.setupAnim(s);
        int n = s.reindeer;
        if (this.pole != null) {
            this.pole.visible = n > 0;
            this.pole.zScale = n > 2 ? 1.0F : SHORT_POLE;
        }
        if (this.yoke1 != null) {
            this.yoke1.visible = false;
        }
        if (this.yoke2 != null) {
            this.yoke2.visible = false;
        }
    }
}
