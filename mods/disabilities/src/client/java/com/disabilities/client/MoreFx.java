package com.disabilities.client;

import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Symptoms;
import com.disabilities.net.EpisodeKind;
import com.disabilities.net.Net;
import com.disabilities.server.MoreAilments;
import com.disabilities.sound.ModSounds;
import com.disabilities.util.Noise;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec2;

/**
 * The local player's side of the six conditions of 1.2.0: how sick the motion makes you (measured
 * here and told to the server), the sleepwalker's own legs and head, a panic attack's heartbeat and
 * tunnel, the throbbing of a headache, the sugar that makes the hands shake, the crack of a bone.
 * {@link com.disabilities.client.hud.MoreOverlays} draws what this measures.
 */
public final class MoreFx {
    private MoreFx() {
    }

    // ---------------------------------------------------------------- numbers

    /** Motion sickness: degrees per tick of turning that start to make you sick. */
    private static final float TURN_SICK = 7.0F;
    /** Motion sickness: from this much the camera starts to sway; at 100 you throw up. */
    public static final float QUEASY_SWAY = 35.0F;
    /** Sleepwalking: how fast the sleepwalker turns on their own, in degrees per tick. */
    private static final float WALK_TURN = 2.2F;

    // ---------------------------------------------------------------- state

    private static int ticks;
    private static float queasy;
    private static float queasyO;
    private static int lastSentQueasy = -1;
    private static int sendCooldown;
    private static int vomitCooldown;
    private static float lastYaw = Float.NaN;
    private static int vomitFlash;
    private static int crackFlash;
    private static int faintFlash;
    private static int auraFlash;
    private static float kick;
    private static float kickO;
    private static float shake;
    private static float shakeO;
    private static int beatIn;

    // sleepwalking: where the legs take you
    private static float walkYaw = Float.NaN;
    private static int walkRethink;
    private static boolean wasWalking;

    public static void init() {
    }

    public static void reset() {
        queasy = 0.0F;
        queasyO = 0.0F;
        lastSentQueasy = -1;
        lastYaw = Float.NaN;
        walkYaw = Float.NaN;
        wasWalking = false;
        vomitFlash = 0;
        crackFlash = 0;
        faintFlash = 0;
        auraFlash = 0;
    }

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        ticks++;
        queasyO = queasy;
        kickO = kick;
        kick *= 0.82F;
        shakeO = shake;
        shake *= 0.86F;
        if (vomitFlash > 0) {
            vomitFlash--;
        }
        if (crackFlash > 0) {
            crackFlash--;
        }
        if (faintFlash > 0) {
            faintFlash--;
        }
        if (auraFlash > 0) {
            auraFlash--;
        }
        if (sendCooldown > 0) {
            sendCooldown--;
        }
        if (vomitCooldown > 0) {
            vomitCooldown--;
        }
        long now = player.level().getGameTime();
        Symptoms s = ModData.symptoms(player);

        if (Me.has(Condition.MOTION_SICKNESS)) {
            motion(player);
        } else {
            queasy = 0.0F;
            lastYaw = Float.NaN;
        }
        // a panic attack or a headache: the heart in the ears
        boolean panic = s.panicAttack(now);
        boolean headache = s.headache(now);
        if (panic || headache) {
            if (--beatIn <= 0) {
                beatIn = panic ? 9 : 24;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT, panic ? 1.15F : 0.75F, panic ? 0.9F : 0.5F));
                if (headache) {
                    kick += 0.6F;
                }
            }
        } else {
            beatIn = 0;
        }
        if (panic) {
            shake = Math.max(shake, 0.12F);
        }
        // low sugar: the hands shake
        if (Me.has(Condition.DIABETES)) {
            int band = MoreAilments.band(s.sugar());
            if (band < 0) {
                shake = Math.max(shake, band == -2 ? 0.1F : 0.04F);
            }
        }
        boolean walking = s.sleepwalking(now);
        if (walking && !wasWalking) {
            walkYaw = player.getYRot();
            walkRethink = 30;
        }
        wasWalking = walking;
        if (walking) {
            steer(player);
        }
    }

    // ---------------------------------------------------------------- motion sickness

    /** How sick the motion is making you right now: turning fast, vehicles, flying, falling, swimming. */
    private static void motion(LocalPlayer player) {
        float yaw = player.getYRot();
        float turn = Float.isNaN(lastYaw) ? 0.0F : Math.abs(Mth.wrapDegrees(yaw - lastYaw));
        lastYaw = yaw;
        float add = 0.0F;
        if (turn > TURN_SICK) {
            add += (turn - TURN_SICK) * 0.07F;
        }
        double dx = player.getX() - player.xo;
        double dy = player.getY() - player.yo;
        double dz = player.getZ() - player.zo;
        double speed = Math.sqrt(dx * dx + dz * dz);
        if (player.isPassenger() && speed > 0.04) {
            // boats, minecarts, horses: the worst
            add += 0.3F + (float) speed * 1.2F;
        }
        if (player.isFallFlying()) {
            add += 0.55F;
        }
        if (dy < -0.5 && !player.onGround()) {
            add += 0.35F;
        }
        if (player.isSprinting() && !player.onGround() && !player.isInWater()) {
            add += 0.18F;
        }
        if (player.isInWater() && speed > 0.05) {
            add += 0.14F;
        }
        float decay = player.onGround() && speed < 0.02 && turn < 1.0F ? 0.3F : 0.07F;
        queasy = Mth.clamp(queasy + add - decay, 0.0F, 100.0F);
        int level = Math.round(queasy / 5.0F) * 5;
        if (level != lastSentQueasy && sendCooldown <= 0) {
            lastSentQueasy = level;
            sendCooldown = 10;
            ClientPlayNetworking.send(new Net.Queasy(level));
        }
        if (queasy >= 100.0F && vomitCooldown <= 0) {
            vomitCooldown = 220;
            ClientPlayNetworking.send(Net.Vomit.INSTANCE);
        }
    }

    /** 0-1: how sick you feel (the camera sways, the edges go green). */
    public static float queasy(float partial) {
        return Mth.clamp(Mth.lerp(partial, queasyO, queasy) / 100.0F, 0.0F, 1.0F);
    }

    // ---------------------------------------------------------------- sleepwalking

    /** Asleep on your feet: the legs walk on, the head turns on its own, away from drops, lava and walls. */
    private static void steer(LocalPlayer player) {
        if (Float.isNaN(walkYaw)) {
            walkYaw = player.getYRot();
        }
        if (--walkRethink <= 0) {
            walkRethink = 40 + player.getRandom().nextInt(50);
            walkYaw += (player.getRandom().nextFloat() - 0.5F) * 110.0F;
        }
        if (danger(player, player.getYRot())) {
            // turn away from it: try both sides, the first safe one wins
            float best = Float.NaN;
            for (float a = 45.0F; a <= 180.0F && Float.isNaN(best); a += 45.0F) {
                for (float sign : new float[]{1.0F, -1.0F}) {
                    if (!danger(player, player.getYRot() + sign * a)) {
                        best = player.getYRot() + sign * a;
                        break;
                    }
                }
            }
            walkYaw = Float.isNaN(best) ? player.getYRot() + 180.0F : best;
            walkRethink = 50;
        }
        float diff = Mth.wrapDegrees(walkYaw - player.getYRot());
        float step = Mth.clamp(diff, -WALK_TURN, WALK_TURN);
        // the head nods a little and looks a bit down, like somebody asleep
        float pitchTarget = 12.0F + Mth.sin(ticks * 0.05F) * 4.0F;
        float pitchStep = Mth.clamp((pitchTarget - player.getXRot()) * 0.05F, -1.5F, 1.5F);
        player.turn(step / 0.15F, pitchStep / 0.15F);
    }

    /** Something bad two steps ahead: a drop of more than two blocks, lava, fire, deep water, a wall. */
    private static boolean danger(LocalPlayer player, float yaw) {
        Level level = player.level();
        float rad = yaw * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(rad);
        double fz = Mth.cos(rad);
        for (double d = 0.8; d <= 2.0; d += 0.6) {
            BlockPos feet = BlockPos.containing(player.getX() + fx * d, player.getY() + 0.1, player.getZ() + fz * d);
            BlockState at = level.getBlockState(feet);
            BlockState head = level.getBlockState(feet.above());
            if (!head.getCollisionShape(level, feet.above()).isEmpty()
                    || !at.getCollisionShape(level, feet).isEmpty() && !level.getBlockState(feet.above(2)).getCollisionShape(level, feet.above(2)).isEmpty()) {
                // a wall (one block of step is fine)
                return true;
            }
            if (at.getFluidState().is(FluidTags.LAVA) || at.is(net.minecraft.tags.BlockTags.FIRE) || at.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                    || at.is(net.minecraft.tags.BlockTags.CAMPFIRES) || at.getFluidState().is(FluidTags.WATER)) {
                return true;
            }
            int drop = 0;
            BlockPos below = feet.below();
            while (drop < 3 && level.getBlockState(below).getCollisionShape(level, below).isEmpty()
                    && !level.getBlockState(below).getFluidState().is(FluidTags.WATER)) {
                drop++;
                below = below.below();
            }
            if (drop >= 3 || level.getBlockState(below).getFluidState().is(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }

    /** The keys do nothing while sleepwalking: the legs walk on their own. */
    public static Vec2 sleepwalkInput() {
        return new Vec2(0.0F, 1.0F);
    }

    public static boolean sleepwalking() {
        LocalPlayer player = Me.player();
        return player != null && ModData.sleepwalking(player);
    }

    // ---------------------------------------------------------------- episodes

    public static void onEpisode(EpisodeKind kind, int arg) {
        LocalPlayer player = Me.player();
        if (player == null) {
            return;
        }
        switch (kind) {
            case CRACK -> {
                crackFlash = 14;
                shake = Math.max(shake, 0.5F);
                kick += (arg % 2 == 0 ? 1 : -1) * 7.0F;
                player.turn(0.0, 10.0F / 0.15F);
            }
            case FAINT -> faintFlash = 30;
            case PANIC -> {
                shake = Math.max(shake, 0.35F);
                kick += 4.0F;
            }
            case AURA -> auraFlash = 20;
            case VOMIT -> {
                vomitFlash = 50;
                queasy = 25.0F;
                queasyO = 25.0F;
                lastSentQueasy = 25;
                kick += 3.0F;
                player.turn(0.0, 28.0F / 0.15F);
            }
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------- per frame

    public static float time(float partial) {
        return ticks + partial;
    }

    /** Camera roll in degrees (sea legs, a bone that cracks). */
    public static float roll(float partial) {
        float r = Mth.lerp(partial, kickO, kick);
        float q = queasy(partial);
        if (q > QUEASY_SWAY / 100.0F) {
            float k = (q - QUEASY_SWAY / 100.0F) / (1.0F - QUEASY_SWAY / 100.0F);
            float t = time(partial);
            r += (Mth.sin(t * 0.07F) * 7.0F + Mth.sin(t * 0.19F + 1.3F) * 2.5F) * k;
        }
        if (sleepwalking()) {
            r += Mth.sin(time(partial) * 0.04F) * 2.0F;
        }
        return r;
    }

    /** FOV multiplier: the panic narrows it, the headache throbs, sickness breathes. */
    public static float fov(float partial) {
        LocalPlayer player = Me.player();
        if (player == null) {
            return 1.0F;
        }
        float f = 1.0F;
        long now = player.level().getGameTime();
        Symptoms s = ModData.symptoms(player);
        float t = time(partial);
        if (s.panicAttack(now)) {
            f *= 0.82F + 0.03F * Mth.sin(t * 0.7F);
        } else if (s.panic() >= 50) {
            f *= 1.0F - (s.panic() - 50) / 50.0F * 0.08F;
        }
        if (s.headache(now)) {
            f *= 1.0F - 0.025F * Math.max(0.0F, Mth.lerp(partial, kickO, kick) / 0.6F);
        }
        float q = queasy(partial);
        if (q > 0.6F) {
            f *= 1.0F + (q - 0.6F) * 0.12F * Mth.sin(t * 0.11F);
        }
        return f;
    }

    /** Screen shake 0-1 (panic, a cracked bone, low sugar). */
    public static float shake(float partial) {
        return Mth.lerp(partial, shakeO, shake);
    }

    public static float vomitFlash(float partial) {
        return vomitFlash <= 0 ? 0.0F : (vomitFlash - partial) / 50.0F;
    }

    public static float crackFlash(float partial) {
        return crackFlash <= 0 ? 0.0F : (crackFlash - partial) / 14.0F;
    }

    public static float faintFlash(float partial) {
        return faintFlash <= 0 ? 0.0F : (faintFlash - partial) / 30.0F;
    }

    public static float auraFlash(float partial) {
        return auraFlash <= 0 ? 0.0F : (auraFlash - partial) / 20.0F;
    }

    /** The smooth noise used by the overlays (the aura's flicker). */
    public static float noise(long seed, double x) {
        return Noise.smooth(seed, x);
    }
}
