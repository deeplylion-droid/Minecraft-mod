package com.catena.chain;

import com.catena.ModSounds;
import com.catena.config.Settings;
import com.catena.game.MatchData;
import com.catena.game.Member;
import com.catena.net.Fx;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The yank: one pull of the chain and the other flies to you (unless he holds on, crouching: then you both slide). */
public final class Yank {
    private Yank() {
    }

    private static final Map<UUID, Long> READY = new HashMap<>();

    public static void reset() {
        READY.clear();
    }

    public static void yank(ServerPlayer p) {
        MatchData d = MatchData.get(p.level().getServer());
        Settings s = Settings.get();
        if (!s.yank || !d.chained() || !p.isAlive() || p.isSpectator()) {
            return;
        }
        List<ServerPlayer> mates = Chains.mates(p);
        mates.removeIf(m -> !m.isAlive() || m.level() != p.level());
        long now = p.level().getGameTime();
        if (mates.isEmpty()) {
            Fx.to(p, Fx.NOTHING_TO_PULL, 0, 0, "");
            return;
        }
        if (READY.getOrDefault(p.getUUID(), 0L) > now) {
            return;
        }
        int wait = (int) Math.round(s.yankCooldown * 20.0);
        READY.put(p.getUUID(), now + wait);
        Fx.to(p, Fx.YANK_WAIT, wait, 0, "");
        for (ServerPlayer mate : mates) {
            pull(p, mate, s.yankForce);
        }
        Member m = d.member(p.getUUID());
        if (m != null) {
            m.yanks++;
            d.changed();
        }
        p.swing(net.minecraft.world.InteractionHand.OFF_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
    }

    private static void pull(ServerPlayer p, ServerPlayer mate, double force) {
        Vec3 to = p.position().subtract(mate.position());
        double far = to.length();
        boolean holds = mate.onGround() && mate.isShiftKeyDown();
        if (mate.isPassenger()) {
            mate.stopRiding();
        }
        Vec3 v = velocity(to, force * (holds ? 0.3 : 1.0));
        fling(mate, v);
        if (holds) {
            // he holds on: the one who pulls slides towards him
            fling(p, velocity(to.scale(-1.0), force * 0.55));
            Fx.to(p, Fx.HOLDS, 0, 0, mate.getGameProfile().name());
        }
        Fx.to(mate, Fx.YANKED, holds ? 1 : 0, 0, p.getGameProfile().name());
        Fx.chain(p, Fx.YANK, p.getId(), mate.getId());
        p.level().playSound(null, p.getX(), p.getY() + 1.0, p.getZ(), ModSounds.YANK, SoundSource.PLAYERS, 1.0F, 0.95F + p.getRandom().nextFloat() * 0.15F);
        if (far > 1.5) {
            mate.level().playSound(null, mate.getX(), mate.getY() + 1.0, mate.getZ(), ModSounds.TIGHT, SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    /** Towards {@code to}: fast enough to cover the distance, and high enough to come up from a hole. */
    static Vec3 velocity(Vec3 to, double force) {
        double h = to.horizontalDistance();
        double up = to.y > 0.8 ? Math.sqrt(0.16 * (to.y + 1.4)) * 1.12 : 0.30 + 0.03 * h;
        double out = h < 0.01 ? 0.0 : Mth.clamp(0.28 + 0.15 * h, 0.0, 1.5);
        Vec3 dir = h < 0.01 ? Vec3.ZERO : new Vec3(to.x / h, 0.0, to.z / h);
        return new Vec3(dir.x * out * force, Math.min(1.6, up * Math.min(1.4, force)), dir.z * out * force);
    }

    /** Players are moved by their own client: the push has to be sent. */
    public static void fling(ServerPlayer p, Vec3 v) {
        p.setDeltaMovement(v);
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        p.syncVelocity = true;
        p.resetFallDistance();
    }
}
