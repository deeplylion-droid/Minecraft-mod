package com.prigioni.vehicle;

import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.entity.ModEntities;
import com.prigioni.net.Sync;
import com.prigioni.npc.Bandit;
import com.prigioni.npc.Prisoner;
import com.prigioni.npc.Worker;
import com.prigioni.prison.Complex;
import com.prigioni.prison.Layout;
import com.prigioni.prison.Places;
import com.prigioni.prison.Prison;
import com.prigioni.prison.PrisonData;
import com.prigioni.prison.Prisons;
import com.prigioni.util.Fx;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Who comes to the prisons and how: the bus with the new prisoners (called by phone), the black van of the
 * boss and of the bandits, the plane of the super criminals (level 6, on the runway), the fire engine.
 */
public final class Transfers {
    private Transfers() {
    }

    /** At most this many prisoners in a bus. */
    public static final int BUS_SEATS = 10;

    public static @Nullable Vehicle coming(MinecraftServer server, Side side, Vehicle.Kind kind) {
        Complex c = Places.complex(server);
        if (c == null) {
            return null;
        }
        for (Vehicle v : server.overworld().getEntitiesOfClass(Vehicle.class, c.area(Complex.ROAD_U0 - 200, Complex.ROAD_U1 - Complex.ROAD_U0 + 400,
                Complex.ROAD_FROM - 200, Complex.PLOT_D + 200, 10, 200), e -> e.side() == side && e.kind() == kind)) {
            return v;
        }
        return null;
    }

    /** Seconds before the next bus (or plane) stops at the prison; -1 if none is coming. */
    public static int eta(MinecraftServer server, Side side) {
        Vehicle v = coming(server, side, Vehicle.Kind.BUS);
        if (v == null) {
            v = coming(server, side, Vehicle.Kind.PLANE);
        }
        return v == null ? -1 : v.eta();
    }

    /** The road in front of the complex, from the far end to a stop at u, and on to the other end. */
    /**
     * The way in along the road: from far away (or from the farthest point where the world is running, since in
     * chunks nobody is near a vehicle would stand still and never arrive) to the stop.
     */
    private static List<Vec3> roadIn(ServerLevel level, Complex c, double stopU, double lane) {
        List<Vec3> in = new ArrayList<>();
        double startU = Complex.ROAD_U1 + 60;
        while (startU > stopU + 34.0 && !level.isPositionEntityTicking(BlockPos.containing(c.point(startU, 1.0, lane)))) {
            startU -= 6.0;
        }
        in.add(c.point(startU, 1.0, lane));
        if (startU > stopU + 30.0) {
            in.add(c.point(stopU + 30.0, 1.0, lane));
        }
        in.add(c.point(stopU, 1.0, lane));
        return in;
    }

    private static List<Vec3> roadOut(Complex c, double lane) {
        List<Vec3> out = new ArrayList<>();
        out.add(c.point(Complex.ROAD_U0 - 60, 1.0, lane));
        return out;
    }

    // ------------------------------------------------------------------ the bus

    /** A bus with {@code count} new prisoners (the director called it by phone). */
    public static boolean bus(MinecraftServer server, Side side, int count, @Nullable ServerPlayer by) {
        Complex c = Places.complex(server);
        Prison p = PrisonData.get(server).prison(side);
        if (c == null || p.tier == 0 || p.building()) {
            deny(by, "prigioni.bus.no_prison");
            return false;
        }
        if (coming(server, side, Vehicle.Kind.BUS) != null) {
            deny(by, "prigioni.bus.already");
            return false;
        }
        int room = p.freeCells() - waitingFor(server, side);
        int n = Math.min(Math.min(count, BUS_SEATS), room);
        if (n <= 0) {
            deny(by, "prigioni.bus.full");
            return false;
        }
        ServerLevel level = server.overworld();
        Vec3 stop = Places.busStop(server, side);
        if (stop == null) {
            return false;
        }
        Vehicle bus = ModEntities.VEHICLE.create(level, EntitySpawnReason.EVENT);
        if (bus == null) {
            return false;
        }
        // the door (on the right, kind.door forward of the middle) stops at the bus stop
        double stopU = c.u(stop) + Vehicle.Kind.BUS.door;
        bus.setup(Vehicle.Kind.BUS, side, roadIn(server.overworld(), c, stopU, Complex.LANE_V), roadOut(c, Complex.LANE_V));
        level.addFreshEntity(bus);
        bus.hold(level);
        Worker driver = Worker.create(level, Worker.Job.DRIVER, bus.position());
        if (driver != null) {
            driver.startRiding(bus, true, false);
        }
        RandomSource r = level.getRandom();
        for (int i = 0; i < n; i++) {
            Prisoner pr = ModEntities.PRISONER.create(level, EntitySpawnReason.EVENT);
            if (pr == null) {
                continue;
            }
            Names.dress(pr, side, r);
            pr.snapTo(bus.getX(), bus.getY(), bus.getZ(), 0.0F, 0.0F);
            pr.setState(Prisoner.State.RIDING);
            pr.setAction(Prisoner.SIT);
            level.addFreshEntity(pr);
            pr.startRiding(bus, true, false);
        }
        p.busCount = n;
        p.busCalled = level.getGameTime();
        PrisonData.get(server).changed();
        Sync.dirty();
        if (by != null) {
            by.sendOverlayMessage(Component.translatable("prigioni.bus.coming", n, bus.eta()).withStyle(ChatFormatting.GREEN));
        }
        return true;
    }

    /** Prisoners on their way in (in a bus or walking to the line-up) without a cell yet. */
    private static int waitingFor(MinecraftServer server, Side side) {
        Complex c = Places.complex(server);
        if (c == null) {
            return 0;
        }
        int n = 0;
        for (Prisoner pr : server.overworld().getEntitiesOfClass(Prisoner.class, c.area(Complex.ROAD_U0 - 200, Complex.ROAD_U1 - Complex.ROAD_U0 + 400,
                Complex.ROAD_FROM - 10, Complex.PLOT_D + 10, 10, 60), e -> e.side() == side && e.cell() < 0)) {
            if (pr.state() == Prisoner.State.RIDING || pr.state() == Prisoner.State.TO_LINEUP || pr.state() == Prisoner.State.MUGSHOT
                    || pr.state() == Prisoner.State.SEARCH) {
                n++;
            }
        }
        return n;
    }

    /** Somebody got off at the stop: prisoners go to the line-up, bandits to their raid. */
    public static void gotOff(ServerLevel level, Vehicle v, Entity who, int index) {
        if (who instanceof Prisoner pr) {
            pr.setLineupSlot(index);
            pr.setState(Prisoner.State.TO_LINEUP);
            pr.setAction(Prisoner.NONE);
        } else if (who instanceof Bandit b) {
            b.landed();
        }
        if (v.kind() == Vehicle.Kind.BUS && who instanceof Prisoner) {
            Side side = v.side();
            if (side != null) {
                Prison p = PrisonData.get(level.getServer()).prison(side);
                p.busCount = Math.max(0, p.busCount - 1);
                Sync.dirty();
            }
        }
    }

    // ------------------------------------------------------------------ the van

    /** The black van brings a boss (accepted offer) or a gang of bandits (a raid). */
    public static boolean van(MinecraftServer server, Side side, List<? extends Entity> people) {
        Complex c = Places.complex(server);
        if (c == null) {
            return false;
        }
        ServerLevel level = server.overworld();
        Vec3 stop = Places.busStop(server, side);
        Vec3 gate = Places.gate(server, side);
        Vec3 at = gate != null ? gate : stop;
        if (at == null) {
            return false;
        }
        Vehicle van = ModEntities.VEHICLE.create(level, EntitySpawnReason.EVENT);
        if (van == null) {
            return false;
        }
        double stopU = c.u(at) + Vehicle.Kind.VAN.door;
        van.setup(Vehicle.Kind.VAN, side, roadIn(server.overworld(), c, stopU, Complex.LANE_V), roadOut(c, Complex.LANE_V));
        level.addFreshEntity(van);
        van.hold(level);
        Worker driver = Worker.create(level, Worker.Job.DRIVER, van.position());
        if (driver != null) {
            driver.setSkin("bandit_1", false);
            driver.startRiding(van, true, false);
        }
        for (Entity e : people) {
            e.snapTo(van.getX(), van.getY(), van.getZ(), 0.0F, 0.0F);
            level.addFreshEntity(e);
            e.startRiding(van, true, false);
        }
        level.playSound(null, at.x, at.y, at.z, ModSounds.VAN_ENGINE, SoundSource.NEUTRAL, 2.0F, 0.8F);
        return true;
    }

    // ------------------------------------------------------------------ the plane

    /** The plane of the super criminals lands on the pyramid's runway. */
    public static boolean plane(MinecraftServer server, Side side, List<Prisoner> passengers, @Nullable ServerPlayer by) {
        Complex c = Places.complex(server);
        Layout l = Places.layout(server, side);
        if (c == null || l == null || l.runway == null) {
            deny(by, "prigioni.plane.no_runway");
            return false;
        }
        if (coming(server, side, Vehicle.Kind.PLANE) != null) {
            deny(by, "prigioni.plane.already");
            return false;
        }
        ServerLevel level = server.overworld();
        Vec3 start = Places.stand(c, side, l, l.runway.start());
        Vec3 stop = Places.stand(c, side, l, l.runway.stop());
        Vec3 end = Places.stand(c, side, l, l.runway.end());
        Vec3 dir = end.subtract(start).multiply(1.0, 0.0, 1.0).normalize();
        List<Vec3> in = new ArrayList<>();
        // from far away in the sky, or closer if the world is not running there (it would hang in the air)
        double far = 260.0;
        while (far > 100.0 && !level.isPositionEntityTicking(BlockPos.containing(start.subtract(dir.scale(far))))) {
            far -= 10.0;
        }
        in.add(start.subtract(dir.scale(far)).add(0.0, 22.0 + (far - 90.0) * 48.0 / 170.0, 0.0));
        in.add(start.subtract(dir.scale(90.0)).add(0.0, 22.0, 0.0));
        in.add(start.subtract(dir.scale(20.0)).add(0.0, 3.0, 0.0));
        in.add(start);
        // the ramp (behind the middle) ends near the stop point
        in.add(stop.subtract(dir.scale(Vehicle.Kind.PLANE.door)));
        List<Vec3> out = new ArrayList<>();
        out.add(end);
        out.add(end.add(dir.scale(80.0)).add(0.0, 30.0, 0.0));
        out.add(end.add(dir.scale(300.0)).add(0.0, 90.0, 0.0));
        Vehicle plane = ModEntities.VEHICLE.create(level, EntitySpawnReason.EVENT);
        if (plane == null) {
            return false;
        }
        plane.setup(Vehicle.Kind.PLANE, side, in, out);
        level.addFreshEntity(plane);
        plane.hold(level);
        Worker pilot = Worker.create(level, Worker.Job.PILOT, plane.position());
        if (pilot != null) {
            pilot.startRiding(plane, true, false);
        }
        for (Prisoner pr : passengers) {
            pr.snapTo(plane.getX(), plane.getY(), plane.getZ(), 0.0F, 0.0F);
            pr.setState(Prisoner.State.RIDING);
            pr.setAction(Prisoner.SIT);
            level.addFreshEntity(pr);
            pr.startRiding(plane, true, false);
        }
        Fx.banner(server, "prigioni.banner.plane", 0xFFD84A, 80, Fx.SOUND_CHEER, side.prisonKey());
        return true;
    }

    // ------------------------------------------------------------------ the fire engine

    public static boolean fireTruck(MinecraftServer server, Side side, @Nullable ServerPlayer by) {
        Complex c = Places.complex(server);
        if (c == null) {
            return false;
        }
        if (coming(server, side, Vehicle.Kind.FIRE_TRUCK) != null) {
            deny(by, "prigioni.fire.already");
            return false;
        }
        ServerLevel level = server.overworld();
        Vehicle truck = ModEntities.VEHICLE.create(level, EntitySpawnReason.EVENT);
        if (truck == null) {
            return false;
        }
        double u = Complex.plotU(side) + Complex.PLOT_W / 2.0;
        truck.setup(Vehicle.Kind.FIRE_TRUCK, side, roadIn(server.overworld(), c, u, Complex.LANE_V), roadOut(c, Complex.LANE_V));
        level.addFreshEntity(truck);
        truck.hold(level);
        for (int i = 0; i < 2; i++) {
            Worker f = Worker.create(level, Worker.Job.FIREFIGHTER, truck.position());
            if (f != null) {
                f.startRiding(truck, true, false);
            }
        }
        if (by != null) {
            by.sendOverlayMessage(Component.translatable("prigioni.fire.coming").withStyle(ChatFormatting.GREEN));
        }
        return true;
    }

    private static void deny(@Nullable ServerPlayer by, String key) {
        if (by != null) {
            Prisons.denied(by, key);
        }
    }

    @SuppressWarnings("unused")
    private static BlockPos unused(ServerPlayer p) {
        return p.blockPosition();
    }

    /** For the commands: the side a player is director of. */
    public static @Nullable Side sideOf(ServerPlayer p) {
        return ModData.directorSide(p);
    }
}
