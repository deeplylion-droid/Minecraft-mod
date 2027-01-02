package com.ascensore.client.sound;

import com.ascensore.ModSounds;
import com.ascensore.client.fx.Scare;
import com.ascensore.client.lift.ClientLift;
import com.ascensore.lift.Layout;
import com.ascensore.lift.LiftState;
import com.ascensore.lift.Phase;
import com.ascensore.people.Persona;
import com.ascensore.world.Theme;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** What is heard all the time: the engine while the lift goes, its silly music, the air of each corridor, the heart when something is out there. */
public final class Sounds {
    private Sounds() {
    }

    /** A loop in the ears that fades towards the volume asked for. */
    private static final class Loop extends AbstractTickableSoundInstance {
        private float want;
        private final float speed;

        Loop(String name, SoundSource source, float speed) {
            super(ModSounds.of(name), source, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.001F;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.speed = speed;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            this.volume += Mth.clamp(this.want - this.volume, -this.speed, this.speed);
            if (this.want <= 0.0F && this.volume <= 0.002F) {
                this.stop();
            }
        }

        void end() {
            this.stop();
        }

        void pitch(float p) {
            this.pitch = p;
        }
    }

    private static final Map<String, Loop> LOOPS = new HashMap<>();
    private static int beat;

    public static void ui(String name, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.of(name), pitch, volume));
    }

    private static void loop(String name, float volume, float pitch, float speed) {
        Loop l = LOOPS.get(name);
        if (l != null && l.isStopped()) {
            LOOPS.remove(name);
            l = null;
        }
        if (l == null) {
            if (volume <= 0.0F) {
                return;
            }
            l = new Loop(name, name.startsWith("musichetta") ? SoundSource.RECORDS : SoundSource.AMBIENT, speed);
            LOOPS.put(name, l);
            Minecraft.getInstance().getSoundManager().play(l);
        }
        l.want = volume;
        l.pitch(pitch);
    }

    /** Silence, at once. */
    public static void stopAll() {
        for (Loop l : LOOPS.values()) {
            l.end();
        }
        LOOPS.clear();
    }

    /** Is something that is not a person out there, with the doors open? */
    private static float danger(ClientLevel level) {
        float most = 0.0F;
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof Persona p && !p.kind().isEmpty() && p.revealed() && p.getZ() > -0.5 && p.getZ() < 47.0) {
                most = Math.max(most, 1.0F - (float) Math.max(0.0, p.getZ() - 4.0) / 46.0F);
            }
        }
        return most;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LiftState s = ClientLift.state();
        boolean on = level != null && ClientLift.here() && s.what() != Phase.OFF && !Scare.away();
        if (!on) {
            if (!LOOPS.isEmpty()) {
                stopAll();
            }
            return;
        }
        float speed = ClientLift.speed(0.0F);
        boolean travel = s.what() == Phase.TRAVEL;
        float light = ClientLift.light(0.0F);
        loop("motore", speed * 0.55F, 0.85F + 0.15F * speed, 0.04F);
        boolean low = s.floors() > 2 && (s.floors() - s.floor()) / (float) (s.floors() - 2) > 0.55F;
        boolean music = travel && light > 0.5F;
        loop("musichetta", music && !low ? 0.20F : 0.0F, 1.0F, 0.012F);
        loop("musichetta_rotta", music && low ? 0.20F : 0.0F, 1.0F, 0.012F);
        float open = (float) (ClientLift.gap(0.0F) / (Layout.PANEL - Layout.EDGE));
        String air = Theme.of(s.theme()).air;
        boolean there = s.what() == Phase.FLOOR || s.what() == Phase.SHUT || s.what() == Phase.HALL;
        for (Theme t : Theme.values()) {
            if (!t.air.equals(air) && LOOPS.containsKey(t.air)) {
                loop(t.air, 0.0F, 1.0F, 0.05F);
            }
        }
        loop(air, there ? 0.12F + 0.5F * open : 0.0F, 1.0F, 0.04F);
        // the heart
        float danger = there && open > 0.02F ? danger(level) : 0.0F;
        if (danger > 0.0F) {
            if (--beat <= 0) {
                beat = danger > 0.7F ? 11 : danger > 0.4F ? 14 : 18;
                ui("battito", 1.0F, 0.35F + 0.5F * danger);
            }
        } else {
            beat = 0;
        }
    }
}
