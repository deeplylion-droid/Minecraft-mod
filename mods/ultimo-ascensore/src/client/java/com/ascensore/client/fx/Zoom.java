package com.ascensore.client.fx;

import com.ascensore.Ascensore;
import com.ascensore.client.lift.ClientLift;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Hold the key to look at a face from far away. */
public final class Zoom {
    private Zoom() {
    }

    private static KeyMapping key;
    private static float now = 1.0F;
    private static float before = 1.0F;

    public static void init() {
        key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ascensore.zoom", InputConstants.Type.KEYBOARD, InputConstants.KEY_C, KeyMapping.Category.register(Ascensore.id("tasti"))));
    }

    public static void tick() {
        before = now;
        float want = on() ? 0.24F : 1.0F;
        now += (want - now) * 0.55F;
    }

    public static boolean on() {
        return key != null && key.isDown() && ClientLift.here() && Minecraft.getInstance().gui.screen() == null && !Scare.away();
    }

    public static float factor(float partial) {
        return Mth.lerp(partial, before, now);
    }
}
