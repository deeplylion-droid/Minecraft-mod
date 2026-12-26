package ctest;

import net.minecraft.client.Minecraft;

/**
 * Commands of the test mod that are only for one mod: fill it in (it may use the classes of the mod, see build.gradle),
 * and answer true to a command you know. The bench in harness/prod copies the one of the mod (bench/extra/&lt;mod id&gt;.java) over this.
 */
final class Extra {
    private Extra() {
    }

    static boolean run(Minecraft mc, String[] w, String line) {
        return false;
    }
}
