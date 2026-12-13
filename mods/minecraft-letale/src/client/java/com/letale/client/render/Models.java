package com.letale.client.render;

import com.letale.Letale;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** The Blockbench models of the mod, read the first time they are drawn. */
public final class Models {
    private Models() {
    }

    private static @Nullable BbModel nuke;
    private static @Nullable BbModel sac;
    private static @Nullable BbModel afflictions;
    private static boolean failed;

    private static @Nullable BbModel load(String name) {
        try {
            return BbModel.load(Minecraft.getInstance().getResourceManager(), Letale.id("geometry/" + name + ".bbmodel"));
        } catch (RuntimeException e) {
            if (!failed) {
                Letale.LOG.error("Cannot read the model {}", name, e);
                failed = true;
            }
            return null;
        }
    }

    public static @Nullable BbModel nuke() {
        if (nuke == null) {
            nuke = load("nuke_pack");
        }
        return nuke;
    }

    public static @Nullable BbModel sac() {
        if (sac == null) {
            sac = load("egg_sac");
        }
        return sac;
    }

    public static @Nullable BbModel afflictions() {
        if (afflictions == null) {
            afflictions = load("afflictions");
        }
        return afflictions;
    }
}
