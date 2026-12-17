package com.tsunami.client.fx;

import com.tsunami.ModSounds;
import com.tsunami.client.ClientGame;
import com.tsunami.element.Element;
import com.tsunami.game.Phase;
import com.tsunami.game.WaveMath;
import com.tsunami.game.WaveState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The sounds every client makes by itself, from the wave it already knows: the roar of the tsunami
 * coming (it comes from the front, louder and louder as the front gets closer) and the rumble of the
 * flood (full when you are in it, muffled when it is over the dome or over the floors underground).
 */
public final class WaveSounds {
    private WaveSounds() {
    }

    /** At this distance from the front the roar is at its quietest. */
    private static final float FAR = 260.0F;
    /** The roar is never quieter than this while the wave runs. */
    private static final float MIN_ROAR = 0.12F;
    /** The roar sounds from the front's direction, from at most this far away. */
    private static final float SOURCE_REACH = 12.0F;
    /** Behind the front the roar fades out over these blocks. */
    private static final float BEHIND = 25.0F;
    /** The flood heard through the glass or the ground. */
    private static final float MUFFLED = 0.38F;

    private static Loop roar;
    private static Loop flood;

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || !ClientGame.inOverworld() || mc.gameRenderer == null) {
            stop();
            return;
        }
        WaveState s = ClientGame.wave;
        Phase phase = ClientGame.phase();
        float now = mc.level.getGameTime();
        Vec3 cam = mc.gameRenderer.mainCamera().position();

        // the wave coming
        float roarVolume = 0.0F;
        double rx = cam.x;
        double ry = cam.y;
        double rz = cam.z;
        if (phase == Phase.WAVE && s.hasBunker() && s.waveStart() != 0L) {
            double across = WaveMath.across(s, cam.x, cam.z);
            double ahead = WaveMath.along(s, cam.x, cam.z) - WaveMath.frontAt(s, (float) across, now);
            if (ahead > -BEHIND && WaveMath.envelope((float) across) > 0.0F) {
                roarVolume = Mth.clamp(1.0F - (float) Math.max(0.0, ahead) / FAR, MIN_ROAR, 1.0F);
                if (ahead < 0.0) {
                    roarVolume *= (float) (1.0 + ahead / BEHIND);
                }
                double back = Math.min(Math.max(ahead, 0.0), SOURCE_REACH);
                rx = cam.x - s.dx() * back;
                ry = cam.y + 2.0;
                rz = cam.z - s.dz() * back;
            }
        }
        roar = keep(mc, roar, ModSounds.WAVE_LOOP, roarVolume, 1.0F);
        if (roar != null) {
            roar.at(rx, ry, rz);
        }

        // the flood
        float floodVolume = 0.0F;
        float pitch = 1.0F;
        Element e = ClientGame.element();
        if (e != null && phase.flooded()) {
            float level = WaveMath.level(s, now);
            float under = Submersion.amount(1.0F);
            if (under > 0.0F) {
                floodVolume = under;
            } else if (!Float.isNaN(level) && level > cam.y
                    && (WaveMath.insideDome(s, cam.x, cam.y, cam.z) || WaveMath.underBunker(s, cam.x, cam.y, cam.z))) {
                floodVolume = MUFFLED;
            }
            pitch = switch (e) {
                case ACQUA -> 1.0F;
                case LAVA -> 0.72F;
                case ACIDO -> 1.15F;
                case NATURA -> 0.85F;
                case VUOTO -> 0.6F;
                case TEMPESTA -> 0.9F;
                case SABBIA -> 0.55F;
                case ORO -> 0.68F;
                case GLITCH -> 0.5F + 0.4F * (float) Math.abs(Math.sin(now * 0.37));
            };
        }
        flood = keep(mc, flood, ModSounds.FLOOD_LOOP, floodVolume, pitch);
        if (flood != null) {
            flood.at(cam.x, cam.y, cam.z);
        }
    }

    /** Keeps a loop playing (or fading out) towards this volume. */
    private static Loop keep(Minecraft mc, Loop loop, SoundEvent event, float volume, float pitch) {
        if (loop != null && (loop.isStopped() || !mc.getSoundManager().isActive(loop)) && loop.age > 5) {
            loop = null;
        }
        if (loop == null) {
            if (volume <= 0.0F) {
                return null;
            }
            loop = new Loop(event);
            mc.getSoundManager().play(loop);
        }
        loop.target = volume;
        loop.targetPitch = pitch;
        return loop;
    }

    public static void stop() {
        if (roar != null) {
            roar.target = 0.0F;
            roar = null;
        }
        if (flood != null) {
            flood.target = 0.0F;
            flood = null;
        }
    }

    static final class Loop extends AbstractTickableSoundInstance {
        float target;
        float targetPitch = 1.0F;
        int age;

        Loop(SoundEvent event) {
            super(event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.001F;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        void at(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            this.age++;
            this.volume = Mth.approach(this.volume, this.target, 0.04F);
            this.pitch = Mth.approach(this.pitch, this.targetPitch, 0.02F);
            if (this.target <= 0.0F && this.volume <= 0.002F) {
                this.stop();
            }
        }
    }
}
