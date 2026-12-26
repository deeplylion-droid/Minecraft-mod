package com.ondate.client.abyss;

import com.ondate.ModSounds;
import com.ondate.abyss.AbyssPhase;
import com.ondate.client.ClientGame;
import com.ondate.client.Sounds;
import com.ondate.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What one hears in the house: the winch while it goes down, the deep water under everything, the klaxon before the dive, the
 * sea pouring in from the nearest hole; now and then the house creaks, something calls in the dark, the sonar pings.
 */
public final class AbyssSounds {
    private AbyssSounds() {
    }

    private static @Nullable Loop winch;
    private static @Nullable Loop deep;
    private static @Nullable Loop klaxon;
    private static @Nullable Loop leak;
    private static int nextCreak = 200;
    private static int nextCall = 500;
    private static int nextPing = 60;
    private static int lastAir = -1;
    private static int lastCount = -1;

    private record Later(long at, Runnable run) {
    }

    private static final List<Later> LATER = new ArrayList<>();
    /** Client ticks (they go on through a change of world). */
    private static long clock;

    static void later(int ticks, Runnable run) {
        LATER.add(new Later(clock + ticks, run));
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        clock++;
        if (!LATER.isEmpty()) {
            for (Later l : List.copyOf(LATER)) {
                if (clock >= l.at()) {
                    LATER.remove(l);
                    l.run().run();
                }
            }
        }
        LocalPlayer p = mc.player;
        Net.AbyssState s = AbyssClient.state();
        AbyssPhase phase = AbyssClient.phase();
        if (p == null || s == null || !phase.running()) {
            stop();
            return;
        }
        boolean paused = AbyssClient.paused();
        boolean down = AbyssClient.inSea() && phase.deep();
        float depth = AbyssClient.depth(0.0F);
        float deepness = Mth.clamp(depth / 6000.0F, 0.0F, 1.0F);
        winch = loop(winch, ModSounds.ABYSS_DIVE, down && phase == AbyssPhase.DIVE && !paused, 0.62F, 1.02F - 0.14F * deepness, null);
        deep = loop(deep, ModSounds.ABYSS_DEEP, down, 0.22F + 0.38F * deepness, 1.05F - 0.15F * deepness, null);
        klaxon = loop(klaxon, ModSounds.ABYSS_ALARM, phase == AbyssPhase.SIREN && !paused, 0.55F, 1.0F, null);
        AbyssClient.Hole near = null;
        double best = Double.MAX_VALUE;
        for (AbyssClient.Hole h : AbyssClient.HOLES) {
            double d = p.distanceToSqr(Vec3.atCenterOf(h.pos()));
            if (d < best) {
                best = d;
                near = h;
            }
        }
        float pour = Math.min(1.0F, 0.55F + 0.12F * AbyssClient.HOLES.size());
        leak = loop(leak, ModSounds.ABYSS_LEAK, down && near != null, pour, 1.08F - 0.2F * deepness, near == null ? null : Vec3.atCenterOf(near.pos()));
        if (phase == AbyssPhase.BUILD || phase == AbyssPhase.SIREN) {
            count(paused);
        }
        if (!down || paused || !phase.under()) {
            return;
        }
        RandomSource r = p.getRandom();
        if (--nextCreak <= 0) {
            nextCreak = (int) (Mth.lerp(deepness, 420, 150) * (0.6F + 0.8F * r.nextFloat()));
            around(p, ModSounds.ABYSS_CREAK, 6.0, 0.7F, 1.05F - 0.25F * deepness + 0.1F * r.nextFloat());
        }
        if (depth > 400.0F && --nextCall <= 0) {
            nextCall = 500 + r.nextInt(700);
            around(p, ModSounds.ABYSS_FAR, 20.0, 0.5F + 0.2F * deepness, 0.8F + 0.25F * r.nextFloat());
        }
        Net.GameState game = ClientGame.state();
        int monsters = game == null ? 0 : game.left();
        if (--nextPing <= 0) {
            // the sonar of the house: rare when it is quiet, every few seconds with something around
            nextPing = monsters > 0 ? 110 : 260;
            Sounds.ui(ModSounds.ABYSS_SONAR, monsters > 0 ? 1.06F : 1.0F, monsters > 0 ? 0.35F : 0.22F);
        }
        air(p, s);
    }

    /** The beeps when the air is ending, and one's own breath when it is over. */
    private static void air(LocalPlayer p, Net.AbyssState s) {
        int secs = Mth.ceil(AbyssClient.air(0.0F) / 20.0F);
        if (!s.leaking() || secs == lastAir) {
            if (!s.leaking()) {
                lastAir = -1;
            }
            return;
        }
        lastAir = secs;
        if (secs <= 5 || secs <= 15 && secs % 2 == 0 || secs <= 30 && secs % 5 == 0) {
            Sounds.ui(ModSounds.ABYSS_AIR_LOW, secs <= 5 ? 1.15F : 1.0F, 0.5F);
        }
        if (secs <= 10 && secs % 4 == 0 && !ClientGame.is(Net.OUT)) {
            Sounds.ui(ModSounds.ABYSS_GASP, 0.95F + 0.1F * p.getRandom().nextFloat(), 0.9F);
        }
    }

    private static void count(boolean paused) {
        int secs = Mth.ceil(AbyssClient.remaining(0.0F) / 20.0F);
        if (secs != lastCount) {
            if (!paused && secs >= 1 && secs <= 10 && lastCount > secs) {
                Sounds.ui(ModSounds.COUNT, secs <= 3 ? 1.25F : 1.0F, 0.8F);
            }
            lastCount = secs;
        }
    }

    /** Somewhere around the player, not in his ears. */
    private static void around(LocalPlayer p, SoundEvent event, double far, float volume, float pitch) {
        RandomSource r = p.getRandom();
        double a = r.nextDouble() * Math.PI * 2.0;
        double x = Math.cos(a) * far;
        double y = (r.nextDouble() - 0.4) * far * 0.5;
        double z = Math.sin(a) * far;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(event.location(), SoundSource.AMBIENT, volume, pitch, SoundInstance.createUnseededRandom(),
                false, 0, SoundInstance.Attenuation.NONE, x, y, z, true));
    }

    private static @Nullable Loop loop(@Nullable Loop now, SoundEvent event, boolean on, float volume, float pitch, @Nullable Vec3 at) {
        if (!on) {
            if (now != null) {
                now.target = 0.0F;
            }
            return null;
        }
        if (now == null || now.isStopped()) {
            now = new Loop(event);
            now.set(volume, pitch, at);
            Minecraft.getInstance().getSoundManager().play(now);
        }
        now.set(volume, pitch, at);
        return now;
    }

    public static void stop() {
        for (Loop l : new Loop[]{winch, deep, klaxon, leak}) {
            if (l != null) {
                l.target = 0.0F;
            }
        }
        winch = null;
        deep = null;
        klaxon = null;
        leak = null;
        lastAir = -1;
        lastCount = -1;
    }

    /** A sound that goes on as long as it is asked for, fading in and out; in the ears, or at a place. */
    static final class Loop extends AbstractTickableSoundInstance {
        float target;
        private float wanted = 1.0F;

        Loop(SoundEvent event) {
            super(event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.01F;
        }

        void set(float volume, float pitch, @Nullable Vec3 at) {
            this.target = volume;
            this.wanted = pitch;
            if (at == null) {
                this.attenuation = SoundInstance.Attenuation.NONE;
                this.relative = true;
                this.x = 0.0;
                this.y = 0.0;
                this.z = 0.0;
            } else {
                this.attenuation = SoundInstance.Attenuation.LINEAR;
                this.relative = false;
                this.x = at.x;
                this.y = at.y;
                this.z = at.z;
            }
            if (this.volume <= 0.011F) {
                this.pitch = pitch;
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            this.volume = Mth.approach(this.volume, this.target, this.target <= 0.0F ? 0.045F : 0.03F);
            this.pitch = Mth.approach(this.pitch, this.wanted, 0.004F);
            if (this.target <= 0.0F && this.volume <= 0.001F) {
                this.stop();
            }
        }
    }
}
