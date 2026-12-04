package com.naufraghi.client.whale;

import com.naufraghi.entity.Whale;
import com.naufraghi.net.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

/**
 * Hands on the whale: whoever swims (or paddles) up to its back sees the hint, and a right click
 * grabs it, wherever exactly the cross is: a back awash is no easy thing to aim at.
 */
public final class WhaleClient {
    private static int wait;
    private static int hinted;
    /** The whale a click would grab right now (entity id, -1 none). */
    public static int inReach = -1;

    private WhaleClient() {
    }

    public static void startTick(Minecraft mc) {
        inReach = -1;
        LocalPlayer p = mc.player;
        if (wait > 0) {
            wait--;
        }
        if (hinted > 0) {
            hinted--;
        }
        if (p == null || mc.level == null || p.isSpectator() || p.isPassenger() || Whale.CLIENT.isEmpty()) {
            return;
        }
        Vec3 chest = p.position().add(0.0, 0.6, 0.0);
        Whale near = null;
        for (Whale w : Whale.CLIENT) {
            if (w.level() == mc.level && w.canGrab() && w.distanceToSqr(p) < 16.0 * 16.0 && w.backDistance(chest) <= Whale.GRAB_REACH) {
                near = w;
                break;
            }
        }
        if (near == null) {
            return;
        }
        inReach = near.getId();
        if (mc.gui.screen() != null) {
            return;
        }
        if (hinted <= 0) {
            hinted = 30;
            mc.gui.hud.setOverlayMessage(Component.translatable("naufraghi.whale.hint", mc.options.keyUse.getTranslatedKeyMessage()), false);
        }
        boolean click = false;
        while (mc.options.keyUse.consumeClick()) {
            click = true;
        }
        if (!click || wait > 0) {
            return;
        }
        wait = 10;
        p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
        if (ClientPlayNetworking.canSend(Net.WhaleRide.TYPE)) {
            ClientPlayNetworking.send(new Net.WhaleRide(near.getId()));
        }
    }
}
