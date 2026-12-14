package com.tsunami.client.fx;

import com.tsunami.client.ClientGame;
import com.tsunami.element.Element;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Is the camera inside the element? Then the fog closes in, in the element's colour (water lets you see
 * some way, lava almost nothing), and the screen is tinted. Eased in and out over a few ticks.
 */
public final class Submersion {
    private Submersion() {
    }

    private static float amount;
    private static float amountO;
    private static Element element = Element.ACQUA;

    public static void tick(Minecraft mc) {
        amountO = amount;
        boolean under = false;
        if (mc.level != null && mc.gameRenderer != null) {
            Camera camera = mc.gameRenderer.mainCamera();
            Vec3 p = camera.position();
            Element e = ClientGame.element();
            if (e != null && ClientGame.submerged(p.x, p.y, p.z, mc.level.getGameTime())) {
                under = true;
                element = e;
            }
        }
        amount = Mth.approach(amount, under ? 1.0F : 0.0F, under ? 0.25F : 0.12F);
    }

    public static float amount(float partial) {
        return Mth.lerp(partial, amountO, amount);
    }

    public static Element element() {
        return element;
    }

    public static void reset() {
        amount = 0.0F;
        amountO = 0.0F;
    }
}
