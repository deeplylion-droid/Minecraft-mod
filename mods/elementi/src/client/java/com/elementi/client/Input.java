package com.elementi.client;

import com.elementi.ModSounds;
import com.elementi.client.hud.ElementHud;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import com.elementi.element.Power;
import com.elementi.net.Net;
import com.elementi.rule.Rules;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** The keys, and what an element changes in how his own player moves: air jumps twice and glides, earth sinks. */
public final class Input {
    private Input() {
    }

    /** Air's second jump. */
    private static final double JUMP = 0.58;
    private static final double GLIDE = -0.13;
    /** Earth's weight in the water, per tick. */
    private static final double SINK = 0.04;

    private static boolean jumpBefore;
    private static boolean jumped;
    private static int inAir;

    public static void reset() {
        jumpBefore = false;
        jumped = false;
        inAir = 0;
    }

    public static void tick(Minecraft mc, KeyMapping key) {
        LocalPlayer p = mc.player;
        while (key.consumeClick()) {
            if (p != null && mc.gui.screen() == null) {
                use(p, p.isShiftKeyDown());
            }
        }
        if (p == null || mc.level == null || mc.isPaused() || p.isSpectator() || !p.isAlive()) {
            jumpBefore = false;
            return;
        }
        boolean jump = p.input.keyPresses.jump();
        inAir = p.onGround() ? 0 : inAir + 1;
        if (Rules.is(p, Element.ARIA) && !p.getAbilities().flying && !p.isPassenger() && !p.isFallFlying() && !p.isInWater() && !p.isInLava()) {
            air(p, jump);
        } else {
            jumped = false;
        }
        if (Rules.pays(p, Element.TERRA) && p.isInWater() && !p.getAbilities().flying && !p.isPassenger()) {
            p.setDeltaMovement(p.getDeltaMovement().add(0.0, -SINK, 0.0));
        }
        jumpBefore = jump;
    }

    private static void air(LocalPlayer p, boolean jump) {
        if (p.onGround() || p.onClimbable()) {
            jumped = false;
            return;
        }
        Vec3 v = p.getDeltaMovement();
        if (jump && !jumpBefore && !jumped && inAir > 2) {
            jumped = true;
            Vec3 look = Vec3.directionFromRotation(0.0F, p.getYRot());
            double push = p.input.keyPresses.forward() ? 0.16 : 0.0;
            p.setDeltaMovement(v.x + look.x * push, Math.max(v.y, JUMP), v.z + look.z * push);
            p.resetFallDistance();
            ClientPlayNetworking.send(Net.AirJump.INSTANCE);
        } else if (jump && v.y < GLIDE) {
            p.setDeltaMovement(v.x * 1.01, GLIDE, v.z * 1.01);
        }
    }

    private static void use(LocalPlayer p, boolean second) {
        Element e = ClientGame.mine();
        if (e == null || ClientGame.paused() || !ClientPlayNetworking.canSend(Net.Use.TYPE)) {
            return;
        }
        if (!ClientGame.on(Power.of(e, second))) {
            return;
        }
        var g = ModData.gauge(p);
        long now = p.level().getGameTime();
        if (now < g.ready(second) && g.ready(second) - now <= g.total(second)) {
            ElementHud.notYet(second);
            Sounds.ui(ModSounds.CANNOT, 1.5F, 0.25F);
            return;
        }
        ClientPlayNetworking.send(new Net.Use(second));
    }
}
