package com.soldi.client.fx;

import com.soldi.ModParticles;
import com.soldi.ModSounds;
import com.soldi.client.particle.MoneyParticle;
import com.soldi.net.Fx;
import com.soldi.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Money that is seen in the world: handed over, taken by the collector, bursting out of who goes broke. */
public final class MoneyFx {
    private MoneyFx() {
    }

    public static void event(Net.Event e) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        switch (e.kind()) {
            case Fx.TAXED -> between(level, level.getEntity(e.a()), level.getEntity(e.b()), 7);
            case Fx.HANDED -> {
                Entity from = level.getEntity(e.a());
                between(level, from, level.getEntity(e.b()), 2);
                if (from != null) {
                    level.playLocalSound(from.getX(), from.getY() + 1.0, from.getZ(), ModSounds.NOTE, SoundSource.PLAYERS, 0.8F, 1.0F, false);
                }
            }
            case Fx.STAMPED -> {
                Entity who = level.getEntity(e.a());
                if (who != null) {
                    level.playLocalSound(who.getX(), who.getY() + 1.0, who.getZ(), ModSounds.STAMP, SoundSource.PLAYERS, 1.0F, 1.0F, false);
                }
            }
            case Fx.BROKE_HERE -> {
                Entity who = level.getEntity(e.a());
                if (who != null) {
                    burst(level, who);
                }
            }
            case Fx.RAIN_NOTE -> {
                String[] p = e.text().split("\\|");
                try {
                    double x = Double.parseDouble(p[0]);
                    double y = Double.parseDouble(p[1]);
                    double z = Double.parseDouble(p[2]);
                    RandomSource r = level.getRandom();
                    for (int i = 0; i < 5; i++) {
                        level.addParticle(ModParticles.NOTE, x + (r.nextDouble() - 0.5) * 2.5, y + r.nextDouble(), z + (r.nextDouble() - 0.5) * 2.5, 0.0, -0.02, 0.0);
                    }
                } catch (RuntimeException ignored) {
                }
            }
            default -> {
            }
        }
    }

    /** Some notes and coins that fly from one to the other. */
    private static void between(ClientLevel level, Entity from, Entity to, int n) {
        if (from == null || to == null) {
            return;
        }
        Vec3 start = from.position().add(0.0, from.getBbHeight() * 0.6, 0.0);
        // in first person the money leaves from in front of the eyes, not from inside them
        if (from == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            Vec3 look = from.getLookAngle();
            start = from.getEyePosition().add(look.scale(0.9)).add(0.0, -0.45, 0.0);
        }
        for (int i = 0; i < n; i++) {
            MoneyParticle.fly(start, () -> to.position().add(0.0, to.getBbHeight() * 0.55, 0.0), 13 + i % 3, i * 2, i % 3 == 2);
        }
    }

    /** Everything he had left flies out of his pockets. */
    private static void burst(ClientLevel level, Entity who) {
        RandomSource r = level.getRandom();
        boolean me = who == Minecraft.getInstance().getCameraEntity();
        for (int i = 0; i < (me ? 14 : 34); i++) {
            float a = r.nextFloat() * Mth.TWO_PI;
            double s = 0.08 + r.nextDouble() * 0.22;
            double off = me ? 1.4 : 0.3;
            level.addParticle(i % 4 == 0 ? ModParticles.COIN : ModParticles.NOTE, who.getX() + Mth.cos(a) * off, who.getY() + 0.8 + r.nextDouble() * 0.6,
                    who.getZ() + Mth.sin(a) * off, Mth.cos(a) * s, 0.2 + r.nextDouble() * 0.25, Mth.sin(a) * s);
        }
    }
}
