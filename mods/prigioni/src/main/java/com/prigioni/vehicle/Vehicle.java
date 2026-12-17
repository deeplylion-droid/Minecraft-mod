package com.prigioni.vehicle;

import com.prigioni.ModSounds;
import com.prigioni.data.Side;
import com.prigioni.event.Fires;
import com.prigioni.npc.Npc;
import com.prigioni.prison.Census;
import com.prigioni.util.Fx;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The vehicles of the complex: the prison bus, the boss's black van, the cargo plane of the super criminals and
 * the fire engine. They follow a route of points (the road, the runway), stop where they have to, do their job
 * (people get off, water on the fire) and leave. Not saved: a vehicle cut by a restart is simply gone.
 */
public class Vehicle extends Entity {
    public enum Kind {
        // door and exit: where the models put them (bus: beside the open door; van: in front of the sliding door;
        // plane: at the foot of the ramp; fire truck: behind the rear step)
        BUS(0.42, 11.4, 3.5, 4.6875, 2.375),
        VAN(0.45, 6.3, 2.6, -0.6875, 1.875),
        PLANE(0.9, 10.5, 12.0, -6.25, 0.0),
        FIRE_TRUCK(0.42, 9.6, 3.0, -5.375, 0.5625);

        /** Cruise speed (blocks a tick). */
        public final double speed;
        public final double length;
        public final double width;
        /** Where people get off: this far forward of the middle (the door on the right side; the plane's ramp behind). */
        public final double door;
        /** ...and this far to the right of the middle. */
        public final double exitRight;

        Kind(double speed, double length, double width, double door, double exitRight) {
            this.speed = speed;
            this.length = length;
            this.width = width;
            this.door = door;
            this.exitRight = exitRight;
        }

        public static Kind of(int i) {
            return i >= 0 && i < values().length ? values()[i] : BUS;
        }
    }

    public enum Phase {
        ARRIVING, STOPPED, LEAVING
    }

    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DOOR = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_SPRAY = SynchedEntityData.defineId(Vehicle.class,
            EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Float> DATA_PITCH = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.FLOAT);

    private final List<Vec3> path = new ArrayList<>();
    private final List<Vec3> leave = new ArrayList<>();
    private int next;
    private Phase phase = Phase.ARRIVING;
    private int phaseAge;
    private double speed;
    private int side = -1;
    private int unloaded;
    private int noFire;
    private @Nullable BlockPos fireTarget;
    private int sprayAge;
    private int putOut;
    /** When the last passenger got off (phase age): the vehicle waits a little before it closes and goes. */
    private int lastOff = -1;
    /** Where the plane touches the runway (it lands from above along its route). */
    private double groundY = Double.NaN;
    /** Client: how far it has rolled (wheels and propellers turn with it), and the door's opening. */
    public float rolled;
    public float rolledO;
    public float doorOpen;
    public float doorOpenO;
    /** Client: the fire truck's ladder, 0 lying on the cab .. 1 raised to spray; and where the turntable looks. */
    public float ladder;
    public float ladderO;
    public float turntable;
    public float turntableO;

    /** Each vehicle keeps the chunks around it running, so it never stops halfway where nobody plays. */
    private static net.minecraft.server.level.@Nullable TicketType ticket;
    private static final int TICKET_RADIUS = 3;
    private net.minecraft.world.level.@Nullable ChunkPos held;

    public static void initTicket() {
        ticket = net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.TICKET_TYPE, com.prigioni.Prigioni.id("vehicle"),
                new net.minecraft.server.level.TicketType(0L, net.minecraft.server.level.TicketType.FLAG_LOADING
                        | net.minecraft.server.level.TicketType.FLAG_SIMULATION));
    }

    /** Moves this vehicle's ticket to its chunk (call it when it is added, the world may not run there yet). */
    public void hold(ServerLevel level) {
        net.minecraft.world.level.ChunkPos now = this.chunkPosition();
        if (ticket == null || now.equals(this.held)) {
            return;
        }
        if (this.held != null) {
            level.getChunkSource().removeTicketWithRadius(ticket, this.held, TICKET_RADIUS);
        }
        level.getChunkSource().addTicketWithRadius(ticket, now, TICKET_RADIUS);
        this.held = now;
    }

    @Override
    public void onRemoval(Entity.RemovalReason reason) {
        if (ticket != null && this.held != null && this.level() instanceof ServerLevel level) {
            level.getChunkSource().removeTicketWithRadius(ticket, this.held, TICKET_RADIUS);
            this.held = null;
        }
        super.onRemoval(reason);
    }

    public Vehicle(EntityType<? extends Vehicle> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, 0);
        builder.define(DATA_DOOR, false);
        builder.define(DATA_SPRAY, Optional.empty());
        builder.define(DATA_PITCH, 0.0F);
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    public Kind kind() {
        return Kind.of(this.entityData.get(DATA_KIND));
    }

    public boolean doorOpen() {
        return this.entityData.get(DATA_DOOR);
    }

    public @Nullable BlockPos sprayTarget() {
        return this.entityData.get(DATA_SPRAY).orElse(null);
    }

    public float bodyPitch() {
        return this.entityData.get(DATA_PITCH);
    }

    public @Nullable Side side() {
        return Side.byOrdinal(this.side);
    }

    public Phase phase() {
        return this.phase;
    }

    /** Sets everything up on the server: the route in, where it stops (the last point), the route out. */
    public void setup(Kind kind, Side side, List<Vec3> in, List<Vec3> out) {
        this.entityData.set(DATA_KIND, kind.ordinal());
        this.side = side.ordinal();
        this.path.clear();
        this.path.addAll(in);
        this.leave.clear();
        this.leave.addAll(out);
        this.next = 1;
        this.speed = kind.speed;
        Vec3 start = in.get(0);
        this.setPos(start.x, start.y, start.z);
        if (in.size() > 1) {
            Vec3 d = in.get(1).subtract(start);
            this.setYRot((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F);
        }
        if (kind == Kind.PLANE && in.size() >= 3) {
            this.groundY = in.get(in.size() - 1).y;
        }
    }

    /** Seconds until it stops (-1 when stopped or leaving). */
    public int eta() {
        if (this.phase != Phase.ARRIVING) {
            return -1;
        }
        double d = 0.0;
        Vec3 at = this.position();
        for (int i = this.next; i < this.path.size(); i++) {
            d += at.distanceTo(this.path.get(i));
            at = this.path.get(i);
        }
        return (int) Math.ceil(d / Math.max(0.05, this.kind().speed) / 20.0);
    }

    // ------------------------------------------------------------------ every tick

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.rolledO = this.rolled;
            this.rolled += (float) this.position().subtract(this.xo, this.yo, this.zo).horizontalDistance();
            this.doorOpenO = this.doorOpen;
            this.doorOpen = Mth.approach(this.doorOpen, this.doorOpen() ? 1.0F : 0.0F, 0.08F);
            this.ladderO = this.ladder;
            this.turntableO = this.turntable;
            BlockPos fire = this.sprayTarget();
            this.ladder = Mth.approach(this.ladder, fire != null ? 1.0F : 0.0F, 0.04F);
            float want = 0.0F;
            if (fire != null) {
                double dx = fire.getX() + 0.5 - this.getX();
                double dz = fire.getZ() + 0.5 - this.getZ();
                want = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F - this.getYRot());
            }
            // the turntable turns at most 6 degrees a tick, the short way
            this.turntable += Mth.clamp(Mth.wrapDegrees(want - this.turntable), -6.0F, 6.0F);
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        this.hold(level);
        this.phaseAge++;
        if (this.tickCount > 20 * 300 || this.path.isEmpty()) {
            this.gone();
            return;
        }
        switch (this.phase) {
            case ARRIVING -> {
                if (this.drive(this.path, true)) {
                    this.setPhase(Phase.STOPPED);
                    this.arrived(level);
                }
            }
            case STOPPED -> this.stopped(level);
            case LEAVING -> {
                // gone at the end of the way out, or where the world stops running (it would stand there forever)
                if (this.drive(this.leave, false) || this.next < this.leave.size() && !level.isPositionEntityTicking(BlockPos.containing(
                        this.position().add(this.leave.get(this.next).subtract(this.position()).normalize().scale(8.0))))) {
                    this.gone();
                }
            }
        }
        // the engine and the siren are loops every client plays by itself (client.sound.Loops)
    }

    private void setPhase(Phase p) {
        com.prigioni.Prigioni.LOG.info("Vehicle {} {} at {}", this.kind(), p, this.blockPosition().toShortString());
        this.phase = p;
        this.phaseAge = 0;
        if (p == Phase.LEAVING) {
            this.next = 0;
        }
    }

    /** One step along a route: slows down for the last points of the way in. True at the end. */
    private boolean drive(List<Vec3> route, boolean braking) {
        if (this.next >= route.size()) {
            return true;
        }
        Vec3 target = route.get(this.next);
        Vec3 here = this.position();
        double left = here.distanceTo(target);
        for (int i = this.next + 1; i < route.size(); i++) {
            left += route.get(i - 1).distanceTo(route.get(i));
        }
        double v = this.kind().speed;
        if (braking && left < 14.0) {
            v = Math.max(0.06, v * left / 14.0);
        }
        if (!braking && this.phaseAge < 30) {
            v *= 0.2 + 0.8 * this.phaseAge / 30.0;
        }
        this.speed = v;
        Vec3 d = target.subtract(here);
        double len = d.length();
        Vec3 to;
        if (len <= v) {
            to = target;
            this.next++;
        } else {
            to = here.add(d.scale(v / len));
        }
        Vec3 flat = to.subtract(here);
        if (flat.horizontalDistanceSqr() > 1.0E-4) {
            float yaw = (float) (Mth.atan2(flat.z, flat.x) * Mth.RAD_TO_DEG) - 90.0F;
            this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, this.kind() == Kind.PLANE ? 2.0F : 6.0F));
        }
        if (this.kind() == Kind.PLANE) {
            float pitch = (float) -(Mth.atan2(flat.y, Math.max(1.0E-3, flat.horizontalDistance())) * Mth.RAD_TO_DEG);
            this.entityData.set(DATA_PITCH, Mth.approach(this.bodyPitch(), Mth.clamp(pitch, -14.0F, 14.0F), 0.6F));
        }
        this.setPos(to.x, to.y, to.z);
        return this.next >= route.size();
    }

    private void arrived(ServerLevel level) {
        switch (this.kind()) {
            case BUS, VAN -> {
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.BUS_HORN, SoundSource.NEUTRAL, 2.0F,
                        this.kind() == Kind.VAN ? 0.8F : 1.0F);
            }
            case PLANE -> level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.PLANE_TOUCHDOWN, SoundSource.NEUTRAL, 3.0F, 1.0F);
            default -> {
            }
        }
    }

    private void stopped(ServerLevel level) {
        Kind k = this.kind();
        this.entityData.set(DATA_PITCH, Mth.approach(this.bodyPitch(), 0.0F, 0.5F));
        if (k == Kind.FIRE_TRUCK) {
            this.fight(level);
            return;
        }
        if (this.phaseAge == 8) {
            this.entityData.set(DATA_DOOR, true);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), k == Kind.VAN ? ModSounds.VAN_DOOR : ModSounds.BUS_DOOR, SoundSource.NEUTRAL,
                    1.2F, 1.0F);
        }
        int first = k == Kind.PLANE ? 40 : 24;
        if (this.phaseAge >= first && (this.phaseAge - first) % 12 == 0) {
            Entity who = this.nextOff();
            if (who != null) {
                this.lastOff = this.phaseAge;
                who.stopRiding();
                Vec3 exit = this.exit();
                who.teleportTo(exit.x, exit.y, exit.z);
                Transfers.gotOff(level, this, who, this.unloaded++);
            } else if (this.doorOpen()) {
                // everybody is off: a little wait (on the plane's ramp they walk away), then the door closes
                if (this.phaseAge > this.lastOff + (k == Kind.PLANE ? 70 : 24)) {
                    this.entityData.set(DATA_DOOR, false);
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), k == Kind.VAN ? ModSounds.VAN_DOOR : ModSounds.BUS_DOOR,
                            SoundSource.NEUTRAL, 1.0F, 0.9F);
                }
            } else if (this.phaseAge > first + 40) {
                this.setPhase(Phase.LEAVING);
            }
        }
    }

    /** The passengers who get off (not the driver). */
    private @Nullable Entity nextOff() {
        for (Entity e : this.getPassengers()) {
            if (!(e instanceof Npc n) || !n.skin().equals("driver") && !n.skin().equals("pilot")) {
                return e;
            }
        }
        return null;
    }

    /** The fire engine: ticks for the ladder to rise, to turn to a new fire, and of water on each fire before it goes out. */
    private static final int LADDER_UP = 30;
    private static final int AIM_TICKS = 10;
    private static final int SPRAY_EACH = 26;
    /** After the last fire: the ladder comes down (about 25 ticks), then it drives away. */
    private static final int PACK_UP = 60;

    /**
     * The fire engine at work: the ladder rises and turns to the nearest fire, the water hits it for a moment and puts it
     * out (and what burns right next to it), then the next one; when nothing burns any more the ladder comes down.
     */
    private void fight(ServerLevel level) {
        Side s = this.side();
        if (s == null) {
            this.setPhase(Phase.LEAVING);
            return;
        }
        List<BlockPos> fires = Census.fireList(s);
        if (this.phaseAge == 2) {
            com.prigioni.Prigioni.LOG.info("The fire truck finds {} fires in the {} prison", fires.size(), s);
        }
        if (this.fireTarget != null && !level.getBlockState(this.fireTarget).is(net.minecraft.tags.BlockTags.FIRE)) {
            this.fireTarget = null;
        }
        if (this.fireTarget == null) {
            double bd = Double.MAX_VALUE;
            for (BlockPos f : fires) {
                double d = f.distSqr(this.blockPosition());
                if (d < bd && level.getBlockState(f).is(net.minecraft.tags.BlockTags.FIRE)) {
                    bd = d;
                    this.fireTarget = f.immutable();
                }
            }
            this.sprayAge = 0;
        }
        if (this.fireTarget == null) {
            this.entityData.set(DATA_SPRAY, Optional.empty());
            if (++this.noFire > PACK_UP) {
                com.prigioni.Prigioni.LOG.info("The fire truck put out {} fires in the {} prison", this.putOut, s);
                this.setPhase(Phase.LEAVING);
            }
            return;
        }
        this.noFire = 0;
        this.entityData.set(DATA_SPRAY, Optional.of(this.fireTarget));
        if (this.phaseAge < LADDER_UP) {
            return;
        }
        this.sprayAge++;
        if (this.sprayAge < AIM_TICKS) {
            return;
        }
        if (this.sprayAge % 3 == 0) {
            Fx.send(level, Fx.WATER, this, null, Vec3.atCenterOf(this.fireTarget), 1.0F, 128.0);
        }
        if (this.sprayAge >= AIM_TICKS + SPRAY_EACH) {
            this.putOut += Fires.putOut(level, Vec3.atCenterOf(this.fireTarget), 1.8);
            this.fireTarget = null;
        }
    }

    // ------------------------------------------------------------------ geometry

    /** The vehicle's own frame turned into the world: right, up, forward (blocks). */
    public Vec3 local(double right, double up, double forward) {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw);
        double fz = Mth.cos(yaw);
        // right of forward = forward turned 90 degrees clockwise (seen from above)
        double rx = -fz;
        double rz = fx;
        return this.position().add(rx * right + fx * forward, up, rz * right + fz * forward);
    }

    /** Where people step off. */
    public Vec3 exit() {
        Kind k = this.kind();
        return this.local(k.exitRight, 0.0, k.door);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < 12;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        int[] turn = new int[1];
        Vec3 seat = this.seat(passenger, turn);
        move.accept(passenger, seat.x, seat.y, seat.z);
        if (passenger instanceof Npc n) {
            float yaw = this.getYRot() + turn[0];
            n.setYRot(yaw);
            n.yBodyRot = yaw;
            n.yBodyRotO = yaw;
            n.yHeadRot = yaw;
        }
    }

    /** The plane's troop seats, by the walls (bb pixels x, z; x > 0 = the right wall, facing the aisle). */
    private static final int[][] PLANE_SEATS = {{15, -26}, {-15, -16}, {15, -6}, {-15, 4}, {15, 14}, {-15, 24}, {15, 34}, {-15, 44}};
    /** How many the plane carries besides the pilot: the troop seats and the co-pilot's. */
    public static final int PLANE_PASSENGERS = PLANE_SEATS.length + 1;

    /** A point of the model (Blockbench pixels: +x = the right side, y up, -z = the front) in the world. */
    private Vec3 model(double x, double y, double z) {
        return this.local(x / 16.0, y / 16.0, -z / 16.0);
    }

    private static boolean drives(Entity who) {
        return who instanceof Npc n && (n.skin().equals("driver") || n.skin().equals("pilot"));
    }

    /**
     * Where {@code who} sits (the feet of the riding pose, as the models were made for), and how much he is turned
     * from the vehicle's heading ({@code turn[0]}, degrees). The driver (or the pilot) in his seat, the others in
     * order of boarding.
     */
    private Vec3 seat(Entity who, int[] turn) {
        Kind k = this.kind();
        turn[0] = 0;
        int j = 0;
        for (Entity e : this.getPassengers()) {
            if (e == who) {
                break;
            }
            if (!drives(e)) {
                j++;
            }
        }
        boolean driver = drives(who);
        return switch (k) {
            case BUS -> driver ? this.model(-13, 24, -66) : this.model(j % 2 == 0 ? -13 : 13, 24, -40 + 22 * Math.min(4, j / 2));
            case VAN -> {
                if (driver) {
                    yield this.model(-9, 4.5, -6);
                }
                int s = Math.min(2, j);
                yield s == 0 ? this.model(9, 4.5, -6) : this.model(s == 1 ? -9 : 9, 4.5, 16);
            }
            case PLANE -> {
                if (driver) {
                    yield this.model(-10, 14, -44);
                }
                if (j >= PLANE_SEATS.length) {
                    yield this.model(10, 14, -44);
                }
                int[] st = PLANE_SEATS[j];
                // the right wall faces left (the aisle), the left wall faces right
                turn[0] = st[0] > 0 ? -90 : 90;
                yield this.model(st[0], 14, st[1]);
            }
            case FIRE_TRUCK -> this.model(j % 2 == 0 ? -9 : 9, 15, 73);
        };
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 320.0 * 320.0;
    }

    private void gone() {
        com.prigioni.Prigioni.LOG.info("Vehicle {} gone at {} after {} s", this.kind(), this.blockPosition().toShortString(), this.tickCount / 20);
        for (Entity e : List.copyOf(this.getPassengers())) {
            e.stopRiding();
            e.discard();
        }
        if (this.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 10, 1.0, 0.5, 1.0, 0.02);
        }
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
