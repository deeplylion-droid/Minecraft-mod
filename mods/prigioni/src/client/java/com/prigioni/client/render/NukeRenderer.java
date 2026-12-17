package com.prigioni.client.render;

import com.prigioni.entity.Nuke;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

/** The bomb, nose down, wobbling as it falls. */
public class NukeRenderer extends PropRenderer<Nuke> {
    public NukeRenderer(EntityRendererProvider.Context context) {
        super(context, new AnimModel.Spec("nuke", Map.of()), 0.6F);
        this.setPoser((m, s) -> {
            var bomb = m.bb.find("bomb");
            if (bomb != null) {
                bomb.xRot += Mth.HALF_PI + Mth.sin(s.ageInTicks * 0.7F) * 0.06F;
                bomb.zRot += s.ageInTicks * 0.25F;
            }
        });
    }
}
