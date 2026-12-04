package com.naufraghi.client.fx;

import com.naufraghi.ModParticles;
import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.net.Net;
import com.naufraghi.server.Storm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The storm on this client. The server says how hard it blows, where to, and when a gust is on; here
 * the wind pushes THIS player (nobody else: every client moves its own, like on the rafts) when it
 * stands under the open sky, harder in the air, hardly at all when crouching; streaks of rain, spray
 * and palm leaves fly across the view, the wind howls, the view shakes in the gusts.
 */
public final class StormFx {
    private StormFx() {
    }

    private static final Identifier VIGNETTE = Naufraghi.id("textures/gui/storm_vignette.png");
    /** Blocks per tick² a full gust adds to a player standing in the open. */
    public static final float PUSH = 0.05F;
    /** The wind pushes only above this (the lulls between the gusts do not move anybody). */
    public static final float THRESHOLD = 0.45F;

    private static float target;
    private static float strength;
    private static float gust;
    private static float exposure;
    private static float angle;
    private static boolean gustFlag;
    private static long lastPacket = Long.MIN_VALUE;
    private static @Nullable StormWindSound sound;
    private static long soundTried = Long.MIN_VALUE;

    public static float strength() {
        return strength;
    }

    public static float gust() {
        return gust;
    }

    public static float exposure() {
        return exposure;
    }

    /** How hard it blows right now, 0-1 (the gusts and the lulls, smoothed). */
    public static float blow() {
        return strength * (Storm.LULL + (1.0F - Storm.LULL) * gust);
    }

    public static void receive(Net.Storm s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (s.strength() < 0.0F) {
            // the far rumble of the morning
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.STORM_WARNING, 1.0F, 1.0F));
            return;
        }
        if (s.gust() && !gustFlag && s.strength() > 0.2F) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.STORM_GUST, 0.9F + mc.level.getRandom().nextFloat() * 0.2F,
                    s.strength() * (0.45F + 0.55F * exposure)));
        }
        target = s.strength();
        angle = s.windAngle();
        gustFlag = s.gust();
        lastPacket = mc.level.getGameTime();
    }

    private static void clear() {
        target = 0.0F;
        strength = 0.0F;
        gust = 0.0F;
        gustFlag = false;
        lastPacket = Long.MIN_VALUE;
        sound = null;
        soundTried = Long.MIN_VALUE;
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        long now = mc.level.getGameTime();
        if (lastPacket == Long.MIN_VALUE || now - lastPacket > 60 || now < lastPacket) {
            // the server has stopped talking about it (another world, another dimension)
            target = 0.0F;
            gustFlag = false;
        }
        strength += (target - strength) * 0.08F;
        if (target <= 0.0F && strength < 0.004F) {
            strength = 0.0F;
        }
        gust += gustFlag ? (1.0F - gust) * 0.14F : -gust * 0.06F;
        if (strength <= 0.0F) {
            gust = 0.0F;
            return;
        }
        LocalPlayer p = mc.player;
        boolean open = mc.level.dimension() == Level.OVERWORLD && mc.level.canSeeSky(BlockPos.containing(p.getX(), p.getEyeY(), p.getZ()));
        exposure += ((open ? 1.0F : 0.0F) - exposure) * 0.12F;
        float blow = blow();
        if ((sound == null || !mc.getSoundManager().isActive(sound)) && now - soundTried > 100) {
            soundTried = now;
            sound = new StormWindSound();
            mc.getSoundManager().play(sound);
        }
        push(p, open, blow);
        particles(mc, p, blow);
        if (open && gust > 0.5F && now % 4 == 0) {
            ScreenFx.shake(0.45F * blow, 8);
        }
    }

    private static void push(LocalPlayer p, boolean open, float blow) {
        if (!open || p.isSpectator() || p.getAbilities().flying || p.isPassenger() || p.isFallFlying()) {
            return;
        }
        float over = (blow - THRESHOLD) / (1.0F - THRESHOLD);
        if (over <= 0.0F) {
            return;
        }
        float k = p.isCrouching() ? 0.12F : p.isInWater() ? 0.4F : p.onGround() ? 1.0F : 0.55F;
        double a = PUSH * over * k;
        p.setDeltaMovement(p.getDeltaMovement().add(Mth.cos(angle) * a, 0.0, Mth.sin(angle) * a));
    }

    private static int count(RandomSource r, float f) {
        int n = (int) f;
        return r.nextFloat() < f - n ? n + 1 : n;
    }

    private static void particles(Minecraft mc, LocalPlayer p, float blow) {
        RandomSource r = p.getRandom();
        double wx = Mth.cos(angle);
        double wz = Mth.sin(angle);
        double speed = 0.9 + blow * 1.1;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        // streaks of rain flying flat: they start upwind so that they cross the view
        for (int i = count(r, blow * 8.0F); i > 0; i--) {
            double x = p.getX() + (r.nextDouble() - 0.5) * 30.0 - wx * 7.0;
            double y = p.getEyeY() + (r.nextDouble() - 0.35) * 10.0;
            double z = p.getZ() + (r.nextDouble() - 0.5) * 30.0 - wz * 7.0;
            if (mc.level.canSeeSky(m.set(x, y, z))) {
                mc.level.addParticle(ModParticles.WIND_STREAK, x, y, z, wx * speed, -0.1 - r.nextDouble() * 0.12, wz * speed);
            }
        }
        // spray, low
        for (int i = count(r, blow * 5.0F); i > 0; i--) {
            double x = p.getX() + (r.nextDouble() - 0.5) * 20.0 - wx * 3.0;
            double y = p.getY() + r.nextDouble() * 2.6;
            double z = p.getZ() + (r.nextDouble() - 0.5) * 20.0 - wz * 3.0;
            if (mc.level.canSeeSky(m.set(x, y, z)) && mc.level.getBlockState(m).isAir()) {
                double s = 0.3 + blow * 0.5;
                mc.level.addParticle(ModParticles.SPRAY, x, y, z, wx * s, 0.03, wz * s);
            }
        }
        // bits of palm
        if (r.nextFloat() < blow * 0.6F) {
            double x = p.getX() + (r.nextDouble() - 0.5) * 26.0 - wx * 6.0;
            double y = p.getY() + 1.0 + r.nextDouble() * 8.0;
            double z = p.getZ() + (r.nextDouble() - 0.5) * 26.0 - wz * 6.0;
            if (mc.level.canSeeSky(m.set(x, y, z))) {
                double s = 0.4 + blow * 0.45;
                mc.level.addParticle(ModParticles.FLYING_LEAF, x, y, z, wx * s, 0.04, wz * s);
            }
        }
    }

    /** The sky closing in: darker at the edges, a little more in the gusts. */
    public static void draw(GuiGraphicsExtractor g) {
        if (strength <= 0.01F) {
            return;
        }
        int a = (int) (255 * Mth.clamp(strength * (0.3F + 0.25F * exposure + 0.12F * gust), 0.0F, 0.8F));
        if (a > 2) {
            g.blit(RenderPipelines.GUI_TEXTURED, VIGNETTE, 0, 0, 0.0F, 0.0F, g.guiWidth(), g.guiHeight(), 256, 256, 256, 256, ARGB.color(a, 255, 255, 255));
        }
    }
}
