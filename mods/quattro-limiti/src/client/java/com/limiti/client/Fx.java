package com.limiti.client;

import com.limiti.limit.Limit;
import com.limiti.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the local player's limit does to their screen: the darkness of the blind (a couple of blocks
 * around you), the cane that opens it for a moment, and the echoes: whatever makes a sound (a mob, a
 * footstep, a friend talking in the voice chat) shows its outline for a moment.
 */
public final class Fx {
    private Fx() {
    }

    /** How far a blind player sees, in blocks (the ground around the feet and what is right in front). */
    public static final float BLIND_RADIUS = 4.5F;
    /** Where the darkness starts, as a fraction of how far you see. */
    public static final float BLIND_CLEAR = 0.2F;
    /** How far the cane opens the darkness, in blocks (on top of the radius). */
    public static final float SONAR_RADIUS = 24.0F;
    /** How far a sound can be to show its echo. */
    public static final double ECHO_RANGE = 32.0;
    /** How long an echo stays, in ticks. */
    public static final int ECHO_TICKS = 36;
    /** How long a voice keeps its speaker visible after the last voice packet, in ticks. */
    public static final int VOICE_TICKS = 14;

    private static int sonarAge = -1;
    private static int tapAge = -1;
    /** Entities that just made a sound: ticks left. */
    private static final Map<Integer, Integer> ECHOES = new HashMap<>();
    /** Players heard in the voice chat (filled from the voice chat thread). */
    private static final Map<UUID, Boolean> VOICES = new ConcurrentHashMap<>();
    private static boolean wasDeaf;

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            ECHOES.clear();
            VOICES.clear();
            return;
        }
        if (sonarAge >= 0 && ++sonarAge > 90) {
            sonarAge = -1;
        }
        if (tapAge >= 0 && ++tapAge > 20) {
            tapAge = -1;
        }
        Iterator<Map.Entry<Integer, Integer>> it = ECHOES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Integer> e = it.next();
            if (e.getValue() <= 1) {
                it.remove();
            } else {
                e.setValue(e.getValue() - 1);
            }
        }
        if (!VOICES.isEmpty()) {
            boolean blind = Me.has(Limit.BLIND);
            for (UUID id : VOICES.keySet()) {
                Player speaker = mc.level.getPlayerByUUID(id);
                if (blind && speaker != null && speaker != player) {
                    ECHOES.merge(speaker.getId(), VOICE_TICKS, Math::max);
                }
            }
            VOICES.clear();
        }
        boolean deaf = Me.has(Limit.DEAF);
        if (deaf && !wasDeaf) {
            mc.getSoundManager().stop();
        }
        wasDeaf = deaf;
    }

    /** The white cane was tapped: the darkness opens for a few seconds. */
    public static void sonar() {
        if (Me.has(Limit.BLIND)) {
            sonarAge = 0;
        }
    }

    /** How far the blind player sees right now. */
    public static float blindRadius(float partial) {
        float radius = BLIND_RADIUS;
        if (sonarAge >= 0) {
            float age = sonarAge + partial;
            float open = age < 6 ? age / 6.0F : age < 40 ? 1.0F : Math.max(0.0F, 1.0F - (age - 40) / 50.0F);
            radius += SONAR_RADIUS * open * open;
        }
        if (tapAge >= 0) {
            float age = tapAge + partial;
            float pulse = age < 3 ? age / 3.0F : Math.max(0.0F, 1.0F - (age - 3) / 17.0F);
            radius += 2.5F * pulse;
        }
        return radius;
    }

    public static boolean echoing(Entity entity) {
        return ECHOES.containsKey(entity.getId());
    }

    /** Every sound this client plays: the blind see where it came from. */
    public static void onSound(SoundInstance sound) {
        LocalPlayer player = Me.player();
        if (player == null || sound.isRelative() || !Me.has(Limit.BLIND)) {
            return;
        }
        double x = sound.getX();
        double y = sound.getY();
        double z = sound.getZ();
        double dist = player.distanceToSqr(x, y, z);
        if (dist > ECHO_RANGE * ECHO_RANGE) {
            return;
        }
        if (dist < 9 && sound.getIdentifier().equals(ModSounds.CANE_TAP.location())) {
            tapAge = 0;
            return;
        }
        AABB box = new AABB(x - 1.6, y - 1.6, z - 1.6, x + 1.6, y + 1.6, z + 1.6);
        for (Entity e : player.level().getEntities(player, box, e -> e instanceof LivingEntity)) {
            ECHOES.merge(e.getId(), ECHO_TICKS, Math::max);
        }
    }

    /** The voice chat plays this player's voice (called from the voice chat thread). */
    public static void voiceHeard(UUID speaker) {
        VOICES.put(speaker, Boolean.TRUE);
    }

    public static void reset() {
        sonarAge = -1;
        tapAge = -1;
        ECHOES.clear();
        VOICES.clear();
    }
}
