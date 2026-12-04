package com.naufraghi.client.volley;

import com.naufraghi.entity.VolleyBall;
import com.naufraghi.item.ModItems;
import com.naufraghi.net.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hands on the volley ball: while it flies near you a click is for it, wherever exactly the cross
 * is (nobody aims at a falling ball with a pixel): left hits it where you look, right sets it, crouch
 * + right catches it. A ball on the sand is clicked the usual way.
 */
public final class VolleyClient {
    /** A flying ball is yours to hit this near your eyes whatever you look at; farther (up to the reach), if you look its way. */
    public static final double CLOSE = 1.5;
    public static final double CONE = 0.5;
    private static int wait;
    /** The ball a click would hit right now (entity id, -1 none): the mark under it glows. */
    public static int inReach = -1;

    private VolleyClient() {
    }

    private static @Nullable VolleyBall pick(Minecraft mc, LocalPlayer p) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        VolleyBall best = null;
        double bestScore = -2.0;
        for (VolleyBall b : mc.level.getEntitiesOfClass(VolleyBall.class, p.getBoundingBox().inflate(VolleyBall.REACH + 1.0), e -> e.isAlive() && !e.onGround())) {
            Vec3 to = b.centre().subtract(eye);
            double d = to.length();
            if (d > VolleyBall.REACH - 0.1) {
                continue;
            }
            double facing = d < 1.0E-3 ? 1.0 : to.dot(look) / d;
            if (d > CLOSE && facing < CONE) {
                continue;
            }
            if (facing > bestScore) {
                bestScore = facing;
                best = b;
            }
        }
        return best;
    }

    public static void startTick(Minecraft mc) {
        inReach = -1;
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || p.isSpectator()) {
            return;
        }
        if (wait > 0) {
            wait--;
        }
        VolleyBall ball = pick(mc, p);
        if (ball == null) {
            return;
        }
        inReach = ball.getId();
        if (mc.gui.screen() != null) {
            return;
        }
        boolean serving = p.getMainHandItem().is(ModItems.VOLLEY_BALL);
        int kind = -1;
        while (mc.options.keyAttack.consumeClick()) {
            kind = VolleyBall.HIT;
        }
        if (!serving) {
            while (mc.options.keyUse.consumeClick()) {
                if (kind < 0) {
                    kind = p.isShiftKeyDown() ? VolleyBall.CATCH : VolleyBall.SET;
                }
            }
        }
        if (kind < 0 || wait > 0) {
            return;
        }
        wait = 3;
        p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
        if (ClientPlayNetworking.canSend(Net.Volley.TYPE)) {
            ClientPlayNetworking.send(new Net.Volley(ball.getId(), kind));
        }
    }
}
