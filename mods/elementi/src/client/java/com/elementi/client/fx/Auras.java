package com.elementi.client.fx;

import com.elementi.ModParticles;
import com.elementi.client.ClientGame;
import com.elementi.client.render.ElementVisual;
import com.elementi.data.Look;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/** The little things that every element leaves in the air around him (not in front of one's own eyes). */
public final class Auras {
    private Auras() {
    }

    public static void reset() {
        ElementVisual.reset();
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (!ClientGame.playing()) {
            return;
        }
        for (Player p : level.players()) {
            Element e = ModData.element(p);
            if (e == null || p.isSpectator() || p.isInvisible()) {
                continue;
            }
            ElementVisual.swing(p);
            if (p == mc.player && mc.options.getCameraType().isFirstPerson() || p.distanceToSqr(mc.gameRenderer.mainCamera().position()) > 48.0 * 48.0) {
                continue;
            }
            aura(level, p, e, ModData.look(p));
        }
    }

    private static void aura(ClientLevel level, Player p, Element e, Look look) {
        RandomSource r = level.getRandom();
        double top = p.getY() + p.getBbHeight();
        double speed = p.getX() - p.xo != 0.0 || p.getZ() - p.zo != 0.0 ? Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) : 0.0;
        switch (e) {
            case FUOCO -> {
                if (look.pain()) {
                    if (r.nextInt(2) == 0) {
                        spot(level, ModParticles.STEAM, p, r, top - 0.2, 0.3, 0.03);
                    }
                } else {
                    if (r.nextInt(3) == 0) {
                        spot(level, ModParticles.EMBER, p, r, top + 0.15, 0.22, 0.05);
                    }
                    if (speed > 0.1 && p.onGround() && r.nextInt(3) == 0) {
                        spot(level, ModParticles.EMBER, p, r, p.getY() + 0.05, 0.25, 0.02);
                    }
                }
            }
            case ACQUA -> {
                if (look.pain() ? r.nextInt(3) == 0 : r.nextInt(5) == 0) {
                    spot(level, look.pain() ? ModParticles.STEAM : ModParticles.DROP, p, r, p.getY() + 0.5 + r.nextDouble() * 1.2, 0.35, 0.0);
                }
            }
            case TERRA -> {
                if (speed > 0.1 && p.onGround() && r.nextInt(3) == 0) {
                    spot(level, ModParticles.CLOD, p, r, p.getY() + 0.1, 0.25, 0.12);
                } else if (r.nextInt(30) == 0) {
                    spot(level, ModParticles.CLOD, p, r, top + 0.1, 0.25, 0.03);
                }
            }
            case ARIA -> {
                if (!p.onGround() ? r.nextInt(2) == 0 : speed > 0.1 ? r.nextInt(4) == 0 : r.nextInt(12) == 0) {
                    spot(level, ModParticles.PUFF, p, r, p.getY() + 0.1 + r.nextDouble() * 0.5, 0.35, 0.0);
                }
            }
            case FULMINE -> {
                if (look.charged() ? r.nextInt(2) == 0 : r.nextInt(9) == 0) {
                    spot(level, ModParticles.SPARK, p, r, p.getY() + 0.2 + r.nextDouble() * 1.7, 0.45, 0.02);
                }
            }
            case PUZZA -> {
                if (r.nextInt(5) == 0) {
                    spot(level, ModParticles.GAS, p, r, p.getY() + 0.7, 0.3, 0.01);
                }
                if (r.nextInt(16) == 0) {
                    level.addParticle(ModParticles.FLY, p.getX(), p.getY() + 0.8 + r.nextDouble() * 1.1, p.getZ(), 0.0, 0.0, 0.0);
                }
            }
        }
    }

    private static void spot(ClientLevel level, SimpleParticleType what, Player p, RandomSource r, double y, double wide, double up) {
        level.addParticle(what, p.getX() + (r.nextDouble() - 0.5) * 2.0 * wide, y, p.getZ() + (r.nextDouble() - 0.5) * 2.0 * wide, (r.nextDouble() - 0.5) * 0.02, up,
                (r.nextDouble() - 0.5) * 0.02);
    }
}
