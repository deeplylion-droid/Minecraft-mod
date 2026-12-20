package com.disabilities.client;

import com.disabilities.condition.Condition;
import com.disabilities.net.EpisodeKind;
import com.disabilities.net.Net;
import com.disabilities.sound.ModSounds;
import com.disabilities.util.Noise;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * What the local player's own conditions do to their screen and controls, tick by tick: the blind
 * fog and the cane, camera lurches, tremor, vertigo, tears, tics, a giant's steps and bumps, ears
 * that hurt with noise, the alien hand, a stuck back.
 */
public final class Fx {
    private Fx() {
    }

    // ---------------------------------------------------------------- blindness

    /** How far a blind player sees, in blocks. */
    public static final float BLIND_RADIUS = 3.2F;
    private static int sonarAge = -1;
    private static int tapAge = -1;
    /** Entities that just made a sound: a blind player sees their outline for a moment. */
    private static final Map<Integer, Integer> ECHOES = new HashMap<>();

    // ---------------------------------------------------------------- camera and screen

    private static float kickRoll;
    private static float kickRollO;
    private static float kickFov;
    private static float kickFovO;
    private static int tears;
    private static int blink;
    private static int forgotFlash;
    private static int burnFlash;
    private static int crouchTicks;
    private static float spinLeft;
    private static float fear;
    private static float fearO;
    private static int ticks;
    private static boolean wasDeaf;

    // Parkinson tremor offsets currently added to the aim
    private static float tremorYaw;
    private static float tremorPitch;

    // ---------------------------------------------------------------- the newer conditions

    /** Screen shake (giant's steps and landings, slaps), 0-1. */
    private static float shake;
    private static float shakeO;
    private static int bonkTicks;
    private static int slapFlash;
    private static int spasmFlash;
    /** Alien hand over the eyes: ticks left and total. */
    private static int cover;
    private static int coverTotal;
    /** Hyperacusis: ticks of pain left (sounds muffled, ringing). */
    private static int earPain;
    /** Hyperacusis: how much noise there is around, decays every tick. */
    private static float noise;
    private static float noiseO;
    private static int noiseCooldown;
    private static double stride;
    private static long lastBonkSent;

    /** Hyperacusis: this much noise hurts. */
    public static final float NOISE_PAIN = 3.0F;
    /** Kyphosis: how far up a bent back lets you look, in degrees (negative = up). */
    public static final float KYPHOSIS_PITCH = -25.0F;

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            ECHOES.clear();
            return;
        }
        ticks++;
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
        kickRollO = kickRoll;
        kickRoll *= 0.8F;
        kickFovO = kickFov;
        kickFov *= 0.8F;
        if (tears > 0) {
            tears--;
        }
        if (blink > 0) {
            blink--;
        }
        if (forgotFlash > 0) {
            forgotFlash--;
        }
        if (burnFlash > 0) {
            burnFlash--;
        }
        if (crouchTicks > 0) {
            crouchTicks--;
        }
        if (Math.abs(spinLeft) > 0.5F) {
            float step = Math.copySign(Math.min(Math.abs(spinLeft), 36.0F), spinLeft);
            player.turn(step / 0.15F, 0.0);
            spinLeft -= step;
        } else {
            spinLeft = 0.0F;
        }
        fearO = fear;
        fear += (vertigoTarget(player) - fear) * 0.08F;

        shakeO = shake;
        shake *= 0.82F;
        if (shake < 0.01F) {
            shake = 0.0F;
        }
        if (bonkTicks > 0) {
            bonkTicks--;
        }
        if (slapFlash > 0) {
            slapFlash--;
        }
        if (spasmFlash > 0) {
            spasmFlash--;
        }
        if (cover > 0) {
            cover--;
        }
        if (earPain > 0) {
            earPain--;
        }
        noiseO = noise;
        noise *= 0.9F;
        if (noiseCooldown > 0) {
            noiseCooldown--;
        }
        if (Me.has(Condition.HYPERACUSIS)) {
            if (noise >= NOISE_PAIN && noiseCooldown == 0 && earPain == 0 && !Me.asleep()) {
                noiseCooldown = 200;
                noise = NOISE_PAIN * 0.5F;
                ClientPlayNetworking.send(Net.Noise.INSTANCE);
            }
        } else {
            noise = 0.0F;
        }
        if (Me.has(Condition.GIGANTISM)) {
            giant(player);
        }
        if (Me.has(Condition.KYPHOSIS)) {
            clampPitch(player);
        }

        boolean deaf = Me.has(Condition.DEAF);
        if (deaf && !wasDeaf) {
            mc.getSoundManager().stop();
        }
        wasDeaf = deaf;
    }

    // ---------------------------------------------------------------- blindness

    /** Cane right-click: the fog opens for a few seconds. */
    public static void sonar() {
        if (Me.has(Condition.BLIND)) {
            sonarAge = 0;
        }
    }

    public static float blindRadius(float partial) {
        float radius = BLIND_RADIUS;
        if (sonarAge >= 0) {
            float age = sonarAge + partial;
            float open = age < 6 ? age / 6.0F : age < 40 ? 1.0F : Math.max(0.0F, 1.0F - (age - 40) / 50.0F);
            radius += 22.0F * open * open;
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

    /** Every sound the client plays: the blind see where it came from. */
    public static void onSound(SoundInstance sound) {
        LocalPlayer player = Me.player();
        if (player == null || sound.isRelative() || !Me.has(Condition.BLIND)) {
            return;
        }
        double x = sound.getX();
        double y = sound.getY();
        double z = sound.getZ();
        double dist = player.distanceToSqr(x, y, z);
        if (dist > 28 * 28) {
            return;
        }
        if (dist < 9 && sound.getIdentifier().equals(ModSounds.CANE_TAP.location())) {
            tapAge = 0;
            return;
        }
        AABB box = new AABB(x - 1.6, y - 1.6, z - 1.6, x + 1.6, y + 1.6, z + 1.6);
        for (Entity e : player.level().getEntities(player, box, e -> e instanceof LivingEntity)) {
            ECHOES.put(e.getId(), 36);
        }
    }

    // ---------------------------------------------------------------- episodes from the server

    public static void onEpisode(EpisodeKind kind, int arg) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || kind == null) {
            return;
        }
        java.util.Random random = new java.util.Random(arg * 31L + ticks);
        switch (kind) {
            case SNEEZE -> {
                player.turn(0.0, (14.0F + random.nextFloat() * 10.0F) / 0.15F);
                kickRoll += (random.nextBoolean() ? 1 : -1) * 6.0F;
                kickFov -= 0.12F;
                tears = 90;
            }
            case TIC_HEAD -> {
                float yaw = (random.nextBoolean() ? 1 : -1) * (14.0F + random.nextFloat() * 22.0F);
                float pitch = (random.nextFloat() - 0.6F) * 30.0F;
                player.turn(yaw / 0.15F, pitch / 0.15F);
                kickRoll += Math.signum(yaw) * 4.0F;
            }
            case TIC_JUMP -> {
                if (player.onGround()) {
                    player.jumpFromGround();
                }
            }
            case TIC_SWING -> punch(player);
            case TIC_CROUCH -> crouchTicks = 6;
            case TIC_SPIN -> spinLeft = (random.nextBoolean() ? 1 : -1) * (120.0F + random.nextFloat() * 120.0F);
            case TIC_BLINK -> blink = 5;
            case TIC_HIT -> {
                if (mc.hitResult instanceof EntityHitResult hit && mc.gameMode != null) {
                    mc.gameMode.attack(player, hit.getEntity());
                }
                punch(player);
            }
            case STUMBLE -> {
                kickRoll += arg * 14.0F;
                kickFov += 0.08F;
                player.turn(arg * 12.0F / 0.15F, 8.0F / 0.15F);
            }
            case FORGOT -> forgotFlash = 50;
            case SUNBURN -> {
                burnFlash = 8;
                kickRoll += (random.nextBoolean() ? 1 : -1) * 2.0F;
            }
            case QUAKE -> {
                float k = Mth.clamp(arg / 100.0F, 0.0F, 1.0F);
                shake = Math.max(shake, k);
                kickRoll += (random.nextBoolean() ? 1 : -1) * 3.0F * k;
            }
            case BONK -> {
                bonkTicks = 40;
                shake = Math.max(shake, 0.35F);
                kickRoll += (random.nextBoolean() ? 1 : -1) * 5.0F;
                player.turn(0.0, 12.0F / 0.15F);
            }
            case SPASM -> {
                spasmFlash = 12;
                kickRoll += (random.nextBoolean() ? 1 : -1) * 6.0F;
                player.turn(0.0, 14.0F / 0.15F);
            }
            case SLAP -> {
                slapFlash = 9;
                shake = Math.max(shake, 0.3F);
                kickRoll += arg * 12.0F;
                player.turn(arg * 32.0F / 0.15F, 4.0F / 0.15F);
            }
            case YANK -> {
                kickRoll += arg * 8.0F;
                kickFov += 0.1F;
            }
            case COVER -> {
                cover = arg;
                coverTotal = Math.max(1, arg);
            }
            case EARS -> {
                earPain = 70;
                shake = Math.max(shake, 0.25F);
                mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.TINNITUS, 1.0F, 0.7F));
            }
            case CRACK, FAINT, PANIC, AURA, VOMIT -> MoreFx.onEpisode(kind, arg);
        }
    }

    /** Gigantism: your own heavy steps shake the camera; hitting your head on the ceiling. */
    private static void giant(LocalPlayer player) {
        if (player.onGround() && !player.isInWater() && !player.isPassenger() && !player.isCrouching()) {
            double dx = player.getX() - player.xo;
            double dz = player.getZ() - player.zo;
            stride += Math.sqrt(dx * dx + dz * dz);
            if (stride > 1.9) {
                stride = 0.0;
                shake = Math.max(shake, 0.12F);
            }
        }
        long now = player.level().getGameTime();
        if (player.verticalCollision && !player.verticalCollisionBelow && !player.getAbilities().flying && now - lastBonkSent > 15) {
            lastBonkSent = now;
            ClientPlayNetworking.send(Net.Bonk.INSTANCE);
        }
    }

    /** Kyphosis: a bent back does not let you look up. */
    public static void clampPitch(LocalPlayer player) {
        if (player.getXRot() < KYPHOSIS_PITCH) {
            player.setXRot(KYPHOSIS_PITCH);
            player.xRotO = Math.max(player.xRotO, KYPHOSIS_PITCH);
        }
    }

    /**
     * Hyperacusis: every sound adds to the noise around you, loud ones a lot. The noise fades in a
     * few ticks, so only sounds close together add up. With the falloff (1 - (d/range)^2) and pain at
     * NOISE_PAIN 3, on their own: an explosion or a thunder hurts within about 25 blocks, a bell, a
     * roar or a horn within about 13, a note block or breaking glass never (two or three close
     * together do), and so does a fight (hurt sounds) of five or six blows in a second.
     */
    public static void onNoise(SoundInstance sound) {
        LocalPlayer player = Me.player();
        if (player == null || !Me.has(Condition.HYPERACUSIS) || earPain > 0) {
            return;
        }
        String path = sound.getIdentifier().getPath();
        float weight;
        float range;
        if (BOOM.matcher(path).find()) {
            weight = 5.0F;
            range = 40.0F;
        } else if (LOUD.matcher(path).find()) {
            weight = 3.6F;
            range = 32.0F;
        } else if (SHARP.matcher(path).find()) {
            weight = 2.0F;
            range = 20.0F;
        } else {
            weight = path.contains("hurt") || path.contains("death") ? 0.5F : 0.2F;
            range = 12.0F;
        }
        float dist = sound.isRelative() ? 0.0F : (float) Math.sqrt(player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()));
        if (dist >= range) {
            return;
        }
        float near = dist / range;
        noise += weight * (1.0F - near * near);
    }

    private static final java.util.regex.Pattern BOOM = java.util.regex.Pattern.compile(
            "explode|explosion|thunder|lightning_bolt|sonic_boom|large_blast|wither\\.spawn|ender_dragon\\.death|totem\\.use");
    private static final java.util.regex.Pattern LOUD = java.util.regex.Pattern.compile(
            "bell\\.use|goat_horn|roar|scream|shrieker\\.shriek|wither\\.(shoot|break)|dragon\\.growl|ghast\\.(shoot|scream)|firework_rocket\\.blast"
                    + "|warden\\.emerge|raid|anvil\\.land|elder_guardian\\.curse");
    private static final java.util.regex.Pattern SHARP = java.util.regex.Pattern.compile(
            "note_block|bell\\.resonate|anvil\\.(place|use)|glass\\.break|tnt\\.primed|creeper\\.primed|breeze\\.wind|ghast\\.warn"
                    + "|goat\\.ram_impact|iron_golem\\.attack|piston");

    public static float noise(float partial) {
        return Mth.lerp(partial, noiseO, noise);
    }

    public static boolean earPain() {
        return earPain > 0;
    }

    public static float earPainLevel(float partial) {
        return earPain <= 0 ? 0.0F : Math.min(1.0F, (earPain - partial) / 20.0F);
    }

    public static float shake(float partial) {
        return Math.max(Mth.lerp(partial, shakeO, shake), MoreFx.shake(partial));
    }

    public static float bonk(float partial) {
        return bonkTicks <= 0 ? 0.0F : Math.min(1.0F, (bonkTicks - partial) / 12.0F);
    }

    public static float slapFlash(float partial) {
        return slapFlash <= 0 ? 0.0F : (slapFlash - partial) / 9.0F;
    }

    public static float spasmFlash(float partial) {
        return spasmFlash <= 0 ? 0.0F : (spasmFlash - partial) / 12.0F;
    }

    /** Alien hand over the eyes: 0 = not there, 1 = fully covering. */
    public static float cover(float partial) {
        if (cover <= 0) {
            return 0.0F;
        }
        float left = cover - partial;
        float done = coverTotal - left;
        return Mth.clamp(Math.min(done / 4.0F, left / 6.0F), 0.0F, 1.0F);
    }

    /** A swing of the arm that everybody sees (like a click in the air). */
    private static void punch(LocalPlayer player) {
        player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), false);
        player.connection.send(net.minecraft.network.protocol.game.ServerboundPunchPacket.INSTANCE);
    }

    // ---------------------------------------------------------------- per frame

    public static float time(float partial) {
        return ticks + partial;
    }

    /** Camera roll in degrees: vertigo sway and the lurches. */
    public static float roll(float partial) {
        float t = time(partial);
        float roll = Mth.lerp(partial, kickRollO, kickRoll) + MoreFx.roll(partial);
        if (Me.has(Condition.VERTIGO)) {
            float f = Mth.lerp(partial, fearO, fear);
            roll += Mth.sin(t * 0.045F) * 2.2F + Mth.sin(t * 0.11F + 1.0F) * 1.0F;
            roll += f * (Mth.sin(t * 0.09F) * 14.0F + Mth.sin(t * 0.23F) * 5.0F);
        }
        return roll;
    }

    /** FOV multiplier: the vertigo "dolly zoom" and the lurches. */
    public static float fov(float partial) {
        float f = (1.0F + Mth.lerp(partial, kickFovO, kickFov)) * MoreFx.fov(partial);
        if (Me.has(Condition.VERTIGO)) {
            float fr = Mth.lerp(partial, fearO, fear);
            f *= 1.0F + fr * 0.22F * Mth.sin(time(partial) * 0.06F);
        }
        return f;
    }

    public static float fear(float partial) {
        return Mth.lerp(partial, fearO, fear);
    }

    public static float tears(float partial) {
        return tears <= 0 ? 0.0F : Math.min(1.0F, (tears - partial) / 30.0F);
    }

    public static boolean blinking() {
        return blink > 0;
    }

    public static float forgotFlash(float partial) {
        return forgotFlash <= 0 ? 0.0F : (forgotFlash - partial) / 50.0F;
    }

    public static float burnFlash(float partial) {
        return burnFlash <= 0 ? 0.0F : (burnFlash - partial) / 8.0F;
    }

    public static boolean forcedCrouch() {
        return crouchTicks > 0;
    }

    /** Parkinson: the aim shakes around where you point it (called every frame). */
    public static void tremor(Minecraft mc, float partial) {
        LocalPlayer player = mc.player;
        if (player == null || !Me.has(Condition.PARKINSON) || mc.gui.screen() != null) {
            tremorYaw = 0.0F;
            tremorPitch = 0.0F;
            return;
        }
        double seconds = time(partial) / 20.0;
        long seed = player.getUUID().getLeastSignificantBits();
        float burst = Math.max(0.0F, Noise.smooth(seed + 5, seconds * 0.35)) * 2.2F;
        float amp = 1.0F + burst;
        float yaw = Noise.tremor(seed, seconds * 5.5) * 1.25F * amp;
        float pitch = Noise.tremor(seed + 99, seconds * 5.5) * 0.95F * amp;
        float dy = yaw - tremorYaw;
        float dp = pitch - tremorPitch;
        tremorYaw = yaw;
        tremorPitch = pitch;
        player.turn(dy / 0.15F, dp / 0.15F);
    }

    /** Vertigo: how scared of the drop you are (0-1), from the empty space around your feet. */
    private static float vertigoTarget(LocalPlayer player) {
        if (!Me.has(Condition.VERTIGO) || player.getAbilities().flying) {
            return 0.0F;
        }
        Level level = player.level();
        BlockPos feet = player.blockPosition();
        int worst = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz > 5) {
                    continue;
                }
                int depth = 0;
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(feet.getX() + dx, feet.getY() - 1, feet.getZ() + dz);
                while (depth < 12 && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty()) {
                    depth++;
                    pos.move(0, -1, 0);
                }
                worst = Math.max(worst, depth);
            }
        }
        if (player.onClimbable()) {
            int depth = 0;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(feet.getX(), feet.getY() - 1, feet.getZ());
            while (depth < 12 && !level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)) {
                depth++;
                pos.move(0, -1, 0);
            }
            worst = Math.max(worst, depth);
        }
        if (worst < 4) {
            return 0.0F;
        }
        float f = Mth.clamp((worst - 3) / 6.0F, 0.0F, 1.0F);
        float down = Mth.clamp(player.getXRot() / 60.0F, 0.0F, 1.0F);
        return Math.min(1.0F, f * (0.6F + 0.6F * down));
    }

    public static void reset() {
        sonarAge = -1;
        tapAge = -1;
        ECHOES.clear();
        kickRoll = kickRollO = kickFov = kickFovO = 0.0F;
        tears = blink = forgotFlash = burnFlash = crouchTicks = 0;
        spinLeft = 0.0F;
        fear = fearO = 0.0F;
        tremorYaw = tremorPitch = 0.0F;
        shake = shakeO = 0.0F;
        bonkTicks = slapFlash = spasmFlash = cover = earPain = noiseCooldown = 0;
        noise = noiseO = 0.0F;
        stride = 0.0;
        lastBonkSent = 0;
    }
}
