package com.prigioni.util;

import com.prigioni.ModParticles;
import com.prigioni.ModSounds;
import com.prigioni.net.Net;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Server side: effects to show (client.fx draws the special ones). Only to clients that have the mod. */
public final class Fx {
    private Fx() {
    }

    /** A shot: a tracer from {@code entity}'s gun to x y z ({@code value}: 0 rifle, 1 turret, 2 bandit's pistol). */
    public static final int TRACER = 1;
    /** The fire truck's water: from {@code entity} (the truck's nozzle) to x y z. */
    public static final int WATER = 2;
    /** To one player: the screen shakes ({@code value} = strength). */
    public static final int SHAKE = 3;
    /** The bomb goes off at x y z: flash, shock wave, mushroom cloud ({@code value} = size). */
    public static final int NUKE = 4;
    /** A camera flash at x y z (the mug shot). */
    public static final int FLASH = 5;
    /** To one player: a red flash (hit). */
    public static final int HURT = 6;
    /** A laser beam lights up between x y z and {@code entity}... (value = length); unused by now. */
    public static final int ZAP = 7;
    /** A new level is ready: a ring of light and confetti at x y z ({@code value} = radius). */
    public static final int UPGRADE = 8;
    /** The extinguisher's jet from {@code entity}'s hand to x y z. */
    public static final int FOAM = 9;

    /** To everybody within {@code range} blocks of {@code at}. */
    public static void send(ServerLevel level, int kind, @Nullable Entity entity, @Nullable Entity other, Vec3 at, float value, double range) {
        Net.Fx fx = new Net.Fx(kind, entity == null ? -1 : entity.getId(), other == null ? -1 : other.getId(), (float) at.x, (float) at.y,
                (float) at.z, value);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(at) <= range * range && ServerPlayNetworking.canSend(p, Net.Fx.TYPE)) {
                ServerPlayNetworking.send(p, fx);
            }
        }
    }

    /** To one player only. */
    public static void to(ServerPlayer player, int kind, float value) {
        if (ServerPlayNetworking.canSend(player, Net.Fx.TYPE)) {
            ServerPlayNetworking.send(player, new Net.Fx(kind, player.getId(), -1, (float) player.getX(), (float) player.getY(),
                    (float) player.getZ(), value));
        }
    }

    // ------------------------------------------------------------------ small things made of vanilla particles

    /** The prison rebuilding itself: sparks where a block lands, the building noise now and then. */
    public static void buildTick(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.02);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0.3, 0.3, 0.3, 0.01);
        if (level.getRandom().nextInt(6) == 0) {
            level.playSound(null, pos, ModSounds.BUILD, SoundSource.BLOCKS, 0.9F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
    }

    /** "+ € 1.500" rising from {@code at}, and banknotes falling. */
    public static void money(Entity at, long euros) {
        if (!(at.level() instanceof ServerLevel level)) {
            return;
        }
        popup(level, at.position().add(0.0, at.getBbHeight() + 0.6, 0.0), (euros >= 0 ? "+" : "") + com.prigioni.prison.Money.format(euros),
                euros >= 0 ? 0x55FF55 : 0xFF5555, 50);
        level.sendParticles(ModParticles.BANKNOTE, at.getX(), at.getY() + at.getBbHeight() + 0.4, at.getZ(),
                (int) Math.min(14, 3 + Math.log10(Math.max(10, Math.abs(euros))) * 2), 0.4, 0.2, 0.4, 0.02);
    }

    /** Stunned: stars and a thud. */
    public static void stun(ServerLevel level, Entity e) {
        level.sendParticles(ModParticles.STUN_STAR, e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(), 5, 0.3, 0.1, 0.3, 0.02);
        level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight() * 0.8, e.getZ(), 8, 0.3, 0.2, 0.3, 0.2);
    }

    /** The mug shot's flash in front of {@code e}'s face. */
    public static void flash(ServerLevel level, Entity e) {
        Vec3 look = Vec3.directionFromRotation(0.0F, e.getYRot());
        Vec3 at = e.getEyePosition().add(look.scale(0.9));
        level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, -1), at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        send(level, FLASH, e, null, at, 1.0F, 48.0);
    }

    /** A short floating text above an entity: {@code text} starting with "@" is a translation key. */
    public static void label(ServerLevel level, Entity e, String text, int colour, int ticks) {
        if (text == null || text.isEmpty()) {
            return;
        }
        popup(level, e.position().add(0.0, e.getBbHeight() + 0.75, 0.0), text, colour, ticks);
    }

    public static void popup(ServerLevel level, Vec3 at, String text, int colour, int ticks) {
        Net.Popup p = new Net.Popup(at.x, at.y, at.z, text, colour, ticks);
        for (ServerPlayer pl : level.players()) {
            if (pl.distanceToSqr(at) <= 64.0 * 64.0 && ServerPlayNetworking.canSend(pl, Net.Popup.TYPE)) {
                ServerPlayNetworking.send(pl, p);
            }
        }
    }

    /** Sparks of electricity (fence, lasers). */
    public static void sparks(ServerLevel level, Vec3 at, int n) {
        level.sendParticles(ModParticles.SPARK, at.x, at.y, at.z, n, 0.25, 0.25, 0.25, 0.08);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, n, 0.25, 0.25, 0.25, 0.3);
    }

    /** A big banner in the middle of the screen: to everybody ({@code key}: translation key with args). */
    public static void banner(MinecraftServer server, String key, int colour, int ticks, int sound, String... args) {
        Net.Banner b = new Net.Banner(key, List.of(args), colour, ticks, sound);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, Net.Banner.TYPE)) {
                ServerPlayNetworking.send(p, b);
            }
        }
    }

    /** The same, to one player. */
    public static void bannerTo(ServerPlayer p, String key, int colour, int ticks, int sound, String... args) {
        if (ServerPlayNetworking.canSend(p, Net.Banner.TYPE)) {
            ServerPlayNetworking.send(p, new Net.Banner(key, List.of(args), colour, ticks, sound));
        }
    }

    /** A sound for one player only, as if it came from where they stand (a loop over players with level.playSound
     *  would make everyone hear it once per player). */
    public static void soundTo(ServerPlayer p, net.minecraft.sounds.SoundEvent sound, net.minecraft.sounds.SoundSource source, float volume,
            float pitch) {
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), source, p.getX(), p.getY(), p.getZ(), volume, pitch,
                p.getRandom().nextLong()));
    }

    /** Banner sounds (played by the client with the banner). */
    public static final int SOUND_NONE = 0;
    public static final int SOUND_ALARM = 1;
    public static final int SOUND_RIOT = 2;
    public static final int SOUND_UPGRADE = 3;
    public static final int SOUND_CASH = 4;
    public static final int SOUND_RAID = 5;
    public static final int SOUND_FIRE = 6;
    public static final int SOUND_CHEER = 7;
    public static final int SOUND_ERROR = 8;
    public static final int SOUND_BELL = 9;
}
