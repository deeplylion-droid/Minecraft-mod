package com.prigioni.client.sound;

import com.prigioni.ModSounds;
import com.prigioni.client.ClientState;
import com.prigioni.data.Side;
import com.prigioni.net.Sync;
import com.prigioni.npc.Npc;
import com.prigioni.npc.Prisoner;
import com.prigioni.prison.Complex;
import com.prigioni.prison.Places;
import com.prigioni.server.Protection;
import com.prigioni.vehicle.Vehicle;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The sounds that last (each client plays them by itself, from what it already knows, so they never overlap): the
 * engines of the vehicles and the fire truck's siren and water, the super criminal's jetpack, and over each prison
 * the alarm, the riot and the mafia's raid while they go on. The recordings are seamless loops.
 */
public final class Loops {
    private Loops() {
    }

    /** Vehicles and flyers are heard within this many blocks. */
    public static final double RANGE = 96.0;
    /** The loud loops (sirens) play a little lower, so the shots still stand out. */
    public static final float SIREN = 0.7F;

    private static final Map<String, Loop> PLAYING = new HashMap<>();

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            stopAll();
            return;
        }
        Set<String> wanted = new HashSet<>();
        Vec3 me = mc.player.position();
        AABB around = new AABB(me, me).inflate(RANGE);
        for (Entity e : level.getEntities((Entity) null, around, x -> x instanceof Vehicle || x instanceof Prisoner)) {
            if (e instanceof Vehicle v) {
                Vehicle.Kind k = v.kind();
                SoundEvent engine = switch (k) {
                    case PLANE -> ModSounds.PLANE_ENGINE;
                    case BUS -> ModSounds.BUS_ENGINE;
                    case FIRE_TRUCK -> ModSounds.FIRE_SIREN;
                    default -> ModSounds.VAN_ENGINE;
                };
                float volume = k == Vehicle.Kind.FIRE_TRUCK ? SIREN : k == Vehicle.Kind.PLANE ? 1.0F : 0.8F;
                // a little higher when it moves
                double speed = v.getDeltaMovement().horizontalDistance() + Math.abs(v.getX() - v.xo) + Math.abs(v.getZ() - v.zo);
                float pitch = k == Vehicle.Kind.FIRE_TRUCK ? 1.0F : 0.9F + (float) Mth.clamp(speed * 0.5, 0.0, 0.25);
                keep(mc, "v" + v.getId(), engine, v, volume, pitch, wanted);
                if (k == Vehicle.Kind.FIRE_TRUCK && v.sprayTarget() != null) {
                    keep(mc, "w" + v.getId(), ModSounds.WATER_SPRAY, v, 0.9F, 1.0F, wanted);
                }
            } else if (e instanceof Prisoner p && p.action() == Npc.FLY) {
                keep(mc, "j" + p.getId(), ModSounds.JETPACK, p, 0.8F, 1.0F, wanted);
            }
        }
        // the phone ringing (until you answer)
        if (mc.gui.screen() instanceof com.prigioni.client.screen.CallScreen call && call.ringing()) {
            keep(mc, "ring", ModSounds.PHONE_RING, mc.player, 0.8F, 1.0F, wanted);
        }
        // the prisons: alarm, riot, raid, from the middle of the yard
        Complex c = Protection.ClientComplex.get();
        if (c != null && ClientState.built()) {
            for (Side side : Side.ALL) {
                Vec3 at = Places.centre(c, side).add(0.0, 8.0, 0.0);
                if (at.distanceToSqr(me) > 160.0 * 160.0) {
                    continue;
                }
                if (ClientState.flag(side, Sync.RIOT)) {
                    keep(mc, "riot" + side.ordinal(), ModSounds.RIOT, at, 1.0F, 1.0F, wanted);
                }
                if (ClientState.flag(side, Sync.RAID)) {
                    keep(mc, "raid" + side.ordinal(), ModSounds.RAID_ALARM, at, SIREN, 1.0F, wanted);
                } else if (ClientState.flag(side, Sync.ALARM)) {
                    keep(mc, "alarm" + side.ordinal(), ModSounds.ALARM, at, SIREN, 1.0F, wanted);
                }
            }
        }
        for (Iterator<Map.Entry<String, Loop>> it = PLAYING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Loop> en = it.next();
            Loop l = en.getValue();
            if (!wanted.contains(en.getKey())) {
                l.target = 0.0F;
            }
            if (l.isStopped() || l.age > 5 && !mc.getSoundManager().isActive(l)) {
                it.remove();
            }
        }
    }

    private static void keep(Minecraft mc, String key, SoundEvent sound, Object where, float volume, float pitch, Set<String> wanted) {
        wanted.add(key);
        Loop l = PLAYING.get(key);
        if (l == null || l.isStopped()) {
            l = new Loop(sound);
            PLAYING.put(key, l);
            mc.getSoundManager().play(l);
        }
        l.target = volume;
        l.targetPitch = pitch;
        if (where instanceof Entity e) {
            l.follow = e;
        } else if (where instanceof Vec3 v) {
            l.follow = null;
            l.at(v.x, v.y, v.z);
        }
    }

    public static void stopAll() {
        for (Loop l : PLAYING.values()) {
            l.target = 0.0F;
        }
        PLAYING.clear();
    }

    static final class Loop extends AbstractTickableSoundInstance {
        float target;
        float targetPitch = 1.0F;
        int age;
        Entity follow;

        Loop(SoundEvent event) {
            super(event, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.001F;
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
            if (this.follow != null) {
                if (this.follow.isRemoved()) {
                    this.target = 0.0F;
                } else {
                    this.at(this.follow.getX(), this.follow.getY() + this.follow.getBbHeight() * 0.5, this.follow.getZ());
                }
            }
            this.volume = Mth.approach(this.volume, this.target, 0.05F);
            this.pitch = Mth.approach(this.pitch, this.targetPitch, 0.02F);
            if (this.target <= 0.0F && this.volume <= 0.002F) {
                this.stop();
            }
        }
    }
}
