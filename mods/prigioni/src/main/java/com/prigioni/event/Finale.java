package com.prigioni.event;

import com.prigioni.ModSounds;
import com.prigioni.data.Side;
import com.prigioni.entity.ModEntities;
import com.prigioni.entity.Nuke;
import com.prigioni.net.Sync;
import com.prigioni.npc.Prisoner;
import com.prigioni.prison.Complex;
import com.prigioni.prison.Layout;
import com.prigioni.prison.Places;
import com.prigioni.prison.Prison;
import com.prigioni.prison.PrisonData;
import com.prigioni.prison.Prisons;
import com.prigioni.util.Fx;
import com.prigioni.util.Labels;
import com.prigioni.vehicle.Names;
import com.prigioni.vehicle.Transfers;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The end of the game, at the pyramid (level 6): a plane brings the super criminals of the WGF, each with his
 * name over his glass cell. The director can make a deal with one of them: free, he puts on a jetpack, flies to
 * the rival prison and drops the bomb on it. What is left are ruins (a free shack from the terminal).
 */
public final class Finale {
    private Finale() {
    }

    /** How high the flyer goes and how fast. */
    public static final double FLY_HEIGHT = 34.0;
    public static final double FLY_SPEED = 0.85;
    private static long droppedAt;

    // ------------------------------------------------------------------ the plane

    /** The plane with the super criminals not yet in the pyramid (as many as there are free glass cells). */
    public static boolean plane(MinecraftServer server, Side side, @Nullable ServerPlayer by) {
        Prison p = PrisonData.get(server).prison(side);
        if (p.tier < 6) {
            if (by != null) {
                Prisons.denied(by, "prigioni.plane.need_pyramid");
            }
            return false;
        }
        Set<String> inside = new HashSet<>();
        Complex c = Places.complex(server);
        ServerLevel level = server.overworld();
        if (c != null) {
            for (Prisoner pr : level.getEntitiesOfClass(Prisoner.class, c.area(Complex.ROAD_U0 - 300, 900, -300, 600, 20, 300), e -> e.kind() == Prisoner.Kind.SUPER)) {
                inside.add(pr.nick());
            }
        }
        int free = 0;
        for (UUID u : p.supers) {
            if (u == null) {
                free++;
            }
        }
        List<Prisoner> passengers = new ArrayList<>();
        for (Names.Wgf w : Names.WGF) {
            if (passengers.size() >= Math.min(free, com.prigioni.vehicle.Vehicle.PLANE_PASSENGERS)) {
                break;
            }
            if (inside.contains(w.name())) {
                continue;
            }
            Prisoner pr = ModEntities.PRISONER.create(level, EntitySpawnReason.EVENT);
            if (pr != null) {
                Names.wgf(pr, side, w);
                passengers.add(pr);
            }
        }
        if (passengers.isEmpty()) {
            if (by != null) {
                Prisons.denied(by, "prigioni.plane.nobody");
            }
            return false;
        }
        return Transfers.plane(server, side, passengers, by);
    }

    // ------------------------------------------------------------------ the names over the glass cells

    public static void nameplate(MinecraftServer server, Side side, int cell, String name) {
        Vec3 at = nameSpot(server, side, cell);
        if (at == null) {
            return;
        }
        ServerLevel level = server.overworld();
        Labels.clear(level, new AABB(at, at).inflate(1.0), "super_" + side.id() + "_" + cell);
        Labels.put(level, at, Component.literal(name).withStyle(s -> s.withColor(0xFFD84A).withBold(true)), "super_" + side.id() + "_" + cell, 1.4F,
                0x80000000);
        Labels.put(level, at.add(0.0, -0.35, 0.0), Component.translatable("prigioni.super.subtitle").withStyle(ChatFormatting.RED),
                "super_" + side.id() + "_" + cell, 0.8F, 0x00000000);
    }

    public static void clearNameplate(MinecraftServer server, Side side, int cell) {
        Vec3 at = nameSpot(server, side, cell);
        if (at != null) {
            Labels.clear(server.overworld(), new AABB(at, at).inflate(2.0), "super_" + side.id() + "_" + cell);
        }
    }

    private static @Nullable Vec3 nameSpot(MinecraftServer server, Side side, int cell) {
        Complex c = Places.complex(server);
        Layout l = Places.layout(server, side);
        if (c == null || l == null || cell < 0 || cell >= l.superCells.size()) {
            return null;
        }
        Layout.Cell sc = l.superCells.get(cell);
        BlockPos spot = sc.nameSpot() != null ? sc.nameSpot() : sc.door().above(3);
        return Places.stand(c, side, l, spot).add(0.0, 0.3, 0.0);
    }

    // ------------------------------------------------------------------ the deal and the bomb

    /** The terminal's last button: a super criminal goes free and bombs the rival prison. */
    public static void deal(ServerPlayer sp, Side side) {
        deal(sp.level().getServer(), side, sp);
    }

    /** The deal (from the terminal, or the command with no player): false if it cannot be done now. */
    public static boolean deal(MinecraftServer server, Side side, @Nullable ServerPlayer sp) {
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        Prison rival = data.prison(side.other());
        if (p.tier < 6) {
            deny(sp, "prigioni.nuke.need_pyramid");
            return false;
        }
        if (data.nukeFlyer != null) {
            deny(sp, "prigioni.nuke.already");
            return false;
        }
        if (rival.tier == 0 || rival.building()) {
            deny(sp, "prigioni.nuke.no_target");
            return false;
        }
        ServerLevel level = server.overworld();
        Complex c = Places.complex(server);
        Prisoner flyer = null;
        if (c != null) {
            for (Prisoner pr : level.getEntitiesOfClass(Prisoner.class, c.plot(side).inflate(4.0), e -> e.side() == side && e.kind() == Prisoner.Kind.SUPER
                    && e.isLocked())) {
                flyer = pr;
                break;
            }
        }
        if (flyer == null) {
            deny(sp, "prigioni.nuke.no_super");
            return false;
        }
        int cell = p.superOf(flyer.getUUID());
        p.free(flyer.getUUID());
        clearNameplate(server, side, cell);
        BlockPos door = Places.cellDoor(server, side, cell, true);
        if (door != null) {
            Prisoner.setDoor(level, door, true);
        }
        flyer.setState(Prisoner.State.FLYING);
        flyer.setNoGravity(true);
        flyer.setAction(Prisoner.FLY);
        com.prigioni.Prigioni.LOG.info("{} takes the deal and flies to the {} prison", flyer.nick(), side.other());
        data.nukeFlyer = flyer.getUUID();
        data.nukeFrom = side.ordinal();
        data.nukeTarget = side.other().ordinal();
        data.nukeAt = level.getGameTime();
        data.changed();
        Sync.dirty();
        Fx.banner(server, "prigioni.banner.deal", 0xFFD84A, 90, Fx.SOUND_CHEER, flyer.nick(), side.other().prisonKey());
        level.playSound(null, flyer.getX(), flyer.getY(), flyer.getZ(), ModSounds.CROWD_CHEER, SoundSource.NEUTRAL, 3.0F, 1.0F);
        return true;
    }

    private static void deny(@Nullable ServerPlayer sp, String key) {
        if (sp != null) {
            Prisons.denied(sp, key);
        }
    }

    public static void tick(MinecraftServer server) {
        PrisonData data = PrisonData.get(server);
        if (data.nukeFlyer == null) {
            return;
        }
        ServerLevel level = server.overworld();
        Entity e = level.getEntity(data.nukeFlyer);
        Complex c = Places.complex(server);
        Side target = Side.byOrdinal(data.nukeTarget);
        if (!(e instanceof Prisoner flyer) || c == null || target == null) {
            data.nukeFlyer = null;
            data.changed();
            return;
        }
        long t = level.getGameTime() - data.nukeAt;
        Vec3 aim = Places.centre(c, target);
        double cruise = Math.max(flyer.getY(), aim.y + FLY_HEIGHT);
        flyer.noPhysics = true;
        flyer.setDeltaMovement(Vec3.ZERO);
        Vec3 pos = flyer.position();
        Vec3 next;
        if (droppedAt > 0) {
            // away and up, then gone
            Vec3 away = pos.subtract(aim).multiply(1.0, 0.0, 1.0);
            away = away.lengthSqr() < 1.0E-3 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
            next = pos.add(away.scale(FLY_SPEED)).add(0.0, 0.35, 0.0);
            if (level.getGameTime() - droppedAt > 160 || pos.y > aim.y + 120.0) {
                droppedAt = 0;
                level.sendParticles(ParticleTypes.POOF, pos.x, pos.y, pos.z, 12, 0.4, 0.4, 0.4, 0.02);
                flyer.discard();
                data.nukeFlyer = null;
                data.changed();
                return;
            }
        } else if (t < 50) {
            // straight up out of the pyramid
            next = pos.add(0.0, 0.45, 0.0);
        } else {
            Vec3 flat = new Vec3(aim.x - pos.x, 0.0, aim.z - pos.z);
            double d = flat.length();
            double up = Math.signum(cruise - pos.y) * Math.min(0.4, Math.abs(cruise - pos.y));
            if (d < 1.5) {
                drop(level, flyer, target);
                droppedAt = level.getGameTime();
                next = pos.add(0.0, 0.2, 0.0);
            } else {
                next = pos.add(flat.scale(Math.min(FLY_SPEED, d) / d)).add(0.0, up, 0.0);
            }
            flyer.face(new Vec3(aim.x, pos.y, aim.z));
        }
        flyer.setPos(next.x, next.y, next.z);
        flyer.setAction(Prisoner.FLY);
        level.sendParticles(ParticleTypes.FLAME, next.x, next.y + 0.4, next.z, 3, 0.1, 0.1, 0.1, 0.01);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, next.x, next.y + 0.3, next.z, 1, 0.1, 0.1, 0.1, 0.01);
    }

    private static void drop(ServerLevel level, Prisoner flyer, Side target) {
        Nuke nuke = ModEntities.NUKE.create(level, EntitySpawnReason.EVENT);
        if (nuke == null) {
            return;
        }
        nuke.setTarget(target);
        nuke.snapTo(flyer.getX(), flyer.getY() - 0.8, flyer.getZ(), flyer.getYRot(), 0.0F);
        level.addFreshEntity(nuke);
        for (ServerPlayer p : level.players()) {
            Fx.soundTo(p, ModSounds.NUKE_WHISTLE, SoundSource.HOSTILE, 1.0F, 1.0F);
        }
    }
}
