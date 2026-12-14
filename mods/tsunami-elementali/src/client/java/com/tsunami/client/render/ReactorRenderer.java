package com.tsunami.client.render;

import com.tsunami.entity.Reactor;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/** The elemental reactor of the deepest floor: its core turns and pulses, the three rings spin round it. */
public class ReactorRenderer extends PropRenderer<Reactor> {
    public ReactorRenderer(EntityRendererProvider.Context context) {
        super(context, new AnimModel.Spec("reattore", Map.of()), 1.6F);
        this.setPoser((m, s) -> {
            float t = s.ageInTicks;
            var core = m.bb.find("core");
            if (core != null) {
                core.yRot += t * 0.05F;
                float pulse = 1.0F + 0.06F * Mth.sin(t * 0.25F);
                core.xScale *= pulse;
                core.yScale *= pulse;
                core.zScale *= pulse;
            }
            String[] rings = {"ring_1", "ring_2", "ring_3"};
            for (int i = 0; i < rings.length; i++) {
                var r = m.bb.find(rings[i]);
                if (r != null) {
                    float speed = (i % 2 == 0 ? 1.0F : -1.0F) * (0.03F + 0.015F * i);
                    r.yRot += t * speed;
                }
            }
        });
    }
}
