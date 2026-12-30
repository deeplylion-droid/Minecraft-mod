package com.vincoli.client;

import com.vincoli.rule.Gates;
import com.vincoli.vincolo.Vincolo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** The keys that do not work: who has concrete shoes and presses jump is told why. */
final class Input {
    private Input() {
    }

    private static boolean jumped;

    static void reset() {
        jumped = false;
    }

    static void tick(Minecraft mc) {
        LocalPlayer me = mc.player;
        if (me == null) {
            jumped = false;
            return;
        }
        boolean jump = me.input.keyPresses.jump();
        if (jump && !jumped && me.onGround() && !me.isInWater() && !me.isPassenger() && ClientGame.on(Vincolo.NIENTE_SALTO)) {
            Gates.cannot(me, Gates.OTHER + Vincolo.NIENTE_SALTO.ordinal());
        }
        jumped = jump;
    }
}
