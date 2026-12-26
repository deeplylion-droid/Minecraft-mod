package com.ondate.client;

import com.ondate.ModSounds;
import com.ondate.game.Phase;
import com.ondate.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The sounds of the game on this client: the siren that wails at the bunker while a wave is coming (the deep
 * one for the maximum alert), the beeps of the last ten seconds, and the stings of the big moments (heard the
 * same by everybody, wherever they are).
 */
public final class Sounds {
    private Sounds() {
    }

    private static @Nullable Siren siren;
    private static int lastBeep = -1;

    /** Every client tick. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Net.GameState s = ClientGame.state();
        if (mc.level == null || s == null || ClientGame.is(Net.ABYSS)) {
            // (the dive has its own sounds)
            stop();
            return;
        }
        Phase phase = ClientGame.phase();
        boolean wail = phase == Phase.ALARM && !ClientGame.paused() && s.remaining() > 0;
        if (wail) {
            boolean max = s.alarm() >= 2;
            if (siren == null || siren.isStopped() || siren.max != max) {
                if (siren != null) {
                    siren.fade();
                }
                siren = new Siren(max ? ModSounds.RED_ALERT : ModSounds.SIREN, max);
                mc.getSoundManager().play(siren);
            }
            BlockPos c = ClientGame.centre();
            siren.place(c, ClientGame.is(Net.HERE));
        } else if (siren != null) {
            siren.fade();
            siren = null;
        }
        // the last ten seconds of the building and of the pause
        if ((phase == Phase.PREPARING || phase == Phase.PAUSE) && !ClientGame.paused()) {
            int secs = Mth.ceil(ClientGame.remaining(0.0F) / 20.0F);
            if (secs != lastBeep) {
                if (secs >= 1 && secs <= 10 && lastBeep > secs) {
                    ui(ModSounds.COUNT, secs <= 3 ? 1.25F : 1.0F, 0.8F);
                }
                lastBeep = secs;
            }
        } else {
            lastBeep = -1;
        }
    }

    public static void phaseChanged(Phase old, Phase now, Net.GameState s) {
        if (!ClientGame.is(Net.ABYSS) && old == Phase.PREPARING && now != Phase.PREPARING && now.running()) {
            ui(ModSounds.COUNT_END, 1.0F, 1.0F);
        }
    }

    public static void ui(SoundEvent event, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    public static void stop() {
        if (siren != null) {
            siren.fade();
            siren = null;
        }
        lastBeep = -1;
    }

    /** The siren: at the bunker (heard from far away), or in the ears of who is in another dimension. */
    static final class Siren extends AbstractTickableSoundInstance {
        final boolean max;
        private boolean fading;

        Siren(SoundEvent event, boolean max) {
            super(event, SoundSource.MASTER, SoundInstance.createUnseededRandom());
            this.max = max;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.01F;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
        }

        void place(BlockPos c, boolean here) {
            if (here) {
                this.x = c.getX() + 0.5;
                this.y = c.getY() + 6.0;
                this.z = c.getZ() + 0.5;
                this.attenuation = SoundInstance.Attenuation.LINEAR;
                this.relative = false;
            } else {
                this.x = 0.0;
                this.y = 0.0;
                this.z = 0.0;
                this.attenuation = SoundInstance.Attenuation.NONE;
                this.relative = true;
            }
        }

        void fade() {
            this.fading = true;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float target = this.fading ? 0.0F : 1.6F;
            this.volume = Mth.approach(this.volume, target, this.fading ? 0.08F : 0.15F);
            if (this.fading && this.volume <= 0.01F) {
                this.stop();
            }
        }
    }
}
