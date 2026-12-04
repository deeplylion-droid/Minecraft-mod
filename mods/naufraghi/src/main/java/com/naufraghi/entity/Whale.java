package com.naufraghi.entity;

import com.naufraghi.ModParticles;
import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import com.naufraghi.net.Net;
import com.naufraghi.whale.WhaleMotion;
import com.naufraghi.whale.Whales;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The humpback whale that passes off the islands: it travels along a straight way at the surface,
 * blows, slaps a flipper, lifts its flukes and dives, and breaches. The entity only moves along the
 * sea; how high the body is, its pitch and its roll come from {@link WhaleMotion} and the age of the
 * act, the same on the server and on every client. Up to four players can hold on to its back: sooner
 * or later it dives and throws them into the sky. Nothing hurts it; struck, it leaves.
 */
public class Whale extends Entity {
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(Whale.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ACT_TIME = SynchedEntityData.defineId(Whale.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> CALF = SynchedEntityData.defineId(Whale.class, EntityDataSerializers.BOOLEAN);

    public static final List<Whale> SERVER = new CopyOnWriteArrayList<>();
    public static final List<Whale> CLIENT = new CopyOnWriteArrayList<>();

    /** The water's surface under the sea level (the top water block is not full). */
    public static final double SURFACE = 0.11;
    /** Where the blowhole is, in the whale's own space (blocks: up from the belly, towards the snout). */
    public static final float BLOWHOLE_UP = 2.49F;
    public static final float BLOWHOLE_FORWARD = 2.75F;
    /** The tip of the left flipper when it stands up for the slap (right, up, forward). */
    public static final float FLIPPER_RIGHT = -0.9F;
    public static final float FLIPPER_UP = -2.92F;
    public static final float FLIPPER_FORWARD = 0.11F;
    /** The notch of the flukes through the dive: tick, up from the belly, forward (from the model's clip). */
    private static final float[][] NOTCH = {{0, 1.78F, -8.31F}, {10, 2.66F, -8.22F}, {15, 3.73F, -7.87F}, {20, 4.77F, -7.16F}, {25, 5.36F, -6.39F},
            {30, 5.5F, -5.9F}, {54, 5.5F, -5.9F}, {60, 5.24F, -6.16F}, {62, 4.98F, -6.57F}, {65, 4.39F, -7.24F}, {70, 3.01F, -8.07F}, {75, 1.95F, -8.3F},
            {80, 1.78F, -8.31F}};
    /** The model's flipper comes down on the water at these ticks of the slap. */
    public static final int[] SLAP_HITS = {45, 79};
    /** Who holds on sits along the back: this far up from the belly and towards the snout, one after the other. */
    public static final int SEATS = 4;
    public static final float[] SEAT_UP = {3.0F, 3.12F, 3.09F, 3.0F};
    public static final float[] SEAT_FORWARD = {1.3F, 0.15F, -1.0F, -2.15F};
    /** How near the back you must be to grab it (blocks). */
    public static final double GRAB_REACH = 3.4;
    /** The box that takes arrows and blows: half its length and half its width. */
    private static final double HALF_LENGTH = 4.4;
    private static final double HALF_WIDTH = 1.6;
    /** Entity events. */
    public static final byte EVENT_SONG = 60;
    public static final byte EVENT_GRABBED = 61;

    // ------------------------------------------------------------------ server
    /** How far it has to go, and how far it has gone (blocks). */
    public double total = 220.0;
    public double travelled;
    /** Where along the way it jumps for who is watching (blocks); -1 when done. */
    public double breachAt = -1.0;
    private float heading;
    private boolean headingSet;
    private long nextAct;
    private long nextSong;
    private int deepTicks;
    private boolean leaving;
    private long shakeAt;
    private long lastStep = Long.MIN_VALUE;
    private boolean amber;
    /** A calf swims beside its mother and copies her a moment later. */
    private @Nullable Whale mother;
    private @Nullable Whale calf;
    private int lastHers = -1;
    private long copyAt;
    private long copied = -1L;
    private long nextPlay;
    private boolean throwing;
    /** For the tests and the videos: it does nothing by itself, only what the command tells it. */
    private boolean calm;
    private float boxYaw = Float.NaN;

    // ------------------------------------------------------------------ client
    private int seenAct = -1;
    private float seenAge;
    /** How fast it moves (blocks a tick), smoothed, and where the swim animation is (seconds). */
    public float pace;
    public float swimClock;
    public float swimClockO;

    public Whale(EntityType<? extends Whale> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ACT, WhaleMotion.SWIM);
        builder.define(ACT_TIME, 0L);
        builder.define(CALF, false);
    }

    public int act() {
        return this.entityData.get(ACT);
    }

    public long actTime() {
        return this.entityData.get(ACT_TIME);
    }

    /** How long ago the act began (ticks). */
    public float actAge(float partial) {
        return Math.max(0.0F, (float) (this.level().getGameTime() - this.actTime()) + partial);
    }

    public boolean isCalf() {
        return this.entityData.get(CALF);
    }

    public float scale() {
        return this.isCalf() ? WhaleMotion.CALF : 1.0F;
    }

    public void setAct(int act) {
        if (Shark.DEBUG && !this.level().isClientSide()) {
            com.naufraghi.Naufraghi.LOGGER.info("[whale] {}{} {} -> {} at {} {} {}, {} of {} blocks, {} riding", this.getId(), this.isCalf() ? " (calf)" : "",
                    this.act(), act, String.format(java.util.Locale.ROOT, "%.1f", this.getX()), String.format(java.util.Locale.ROOT, "%.1f", this.getY()),
                    String.format(java.util.Locale.ROOT, "%.1f", this.getZ()), (int) this.travelled, (int) this.total, this.getPassengers().size());
        }
        this.entityData.set(ACT, act);
        this.entityData.set(ACT_TIME, this.level().getGameTime());
    }

    public boolean leaving() {
        return this.leaving;
    }

    public @Nullable Whale calf() {
        return this.calf;
    }

    /** Sets it on its way: from here, that way, this far. */
    public void route(Vec3 from, float yaw, double length, double breachAt) {
        this.heading = yaw;
        this.headingSet = true;
        this.total = length;
        this.travelled = 0.0;
        this.breachAt = breachAt;
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.setPos(from.x, this.restY(), from.z);
        this.setAct(WhaleMotion.DEEP);
        this.deepTicks = 60;
    }

    /** Gives it a calf (which must already be in the world). */
    public void adopt(Whale child) {
        this.calf = child;
        child.mother = this;
        child.entityData.set(CALF, true);
        child.refreshDimensions();
        child.heading = this.heading;
        child.headingSet = true;
        child.setAct(this.act());
        child.followMother(this.level().getGameTime());
    }

    private double restY() {
        return this.level().getSeaLevel() - SURFACE + WhaleMotion.restFeet() * this.scale();
    }

    private Vec3 forward() {
        float a = this.heading * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(a), 0.0, Mth.cos(a));
    }

    /** A point of the body in the world (blocks: right, up from the belly, towards the snout), as the act holds it now. */
    public Vec3 point(double right, double up, double forward, float partial) {
        double[] o = new double[3];
        WhaleMotion.place(this.act(), this.actAge(partial), this.level().getGameTime() + partial, this.getYRot(), this.scale(), right, up, forward, o);
        return new Vec3(this.getX() + o[0], this.getY() + o[1], this.getZ() + o[2]);
    }

    /** The middle of the body from the sea's surface, now (blocks). */
    public float depth() {
        return WhaleMotion.centre(this.act(), this.actAge(0.0F)) * this.scale();
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        List<Whale> list = this.level().isClientSide() ? CLIENT : SERVER;
        if (!list.contains(this)) {
            list.add(this);
        }
        if (this.boxYaw != this.getYRot()) {
            this.boxYaw = this.getYRot();
            this.setBoundingBox(this.makeBoundingBox(this.position()));
        }
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            this.serverStep(level);
        } else {
            this.clientStep();
        }
    }

    /** One tick of its life: from its own tick, or from the keeper of the whales when it is too far to be ticked. */
    public void serverStep(ServerLevel level) {
        long now = level.getGameTime();
        if (this.lastStep == now || this.isRemoved()) {
            return;
        }
        this.lastStep = now;
        if (this.mother != null) {
            if (!this.mother.isAlive()) {
                this.discard();
            }
            // the mother moves it
            return;
        }
        if (!this.headingSet) {
            this.heading = this.getYRot();
            this.headingSet = true;
            this.nextAct = now + 60;
            this.nextSong = now + 40;
        }
        int act = this.act();
        int age = (int) (now - this.actTime());
        boolean ridden = !this.getPassengers().isEmpty();
        float v = WhaleMotion.speed(act, age);
        if (act == WhaleMotion.SWIM && ridden) {
            // a ride!
            v *= 2.4F;
        }
        Vec3 dir = this.forward();
        this.travelled += v;
        this.setYRot(this.heading);
        this.setPos(this.getX() + dir.x * v, this.restY(), this.getZ() + dir.z * v);

        RandomSource r = this.random;
        if (now >= this.nextSong && act != WhaleMotion.BREACH) {
            this.nextSong = now + 320 + r.nextInt(500);
            level.broadcastEntityEvent(this, EVENT_SONG);
        }
        switch (act) {
            case WhaleMotion.DEEP -> {
                if (this.leaving) {
                    if (--this.deepTicks <= 0) {
                        if (this.calf != null) {
                            this.calf.discard();
                        }
                        this.discard();
                        return;
                    }
                } else if (--this.deepTicks <= 0) {
                    this.setAct(WhaleMotion.RISE);
                }
            }
            case WhaleMotion.RISE -> {
                if (age >= WhaleMotion.RISE_TICKS) {
                    this.setAct(WhaleMotion.BLOW);
                    Whales.surfaced(level, this);
                }
            }
            case WhaleMotion.FLUKE -> {
                if (age == 26) {
                    this.shed(level, "naufraghi.whale.dived");
                }
                if (age >= WhaleMotion.FLUKE_TICKS) {
                    this.setAct(WhaleMotion.DEEP);
                    this.deepTicks = this.leaving ? 60 : 180 + r.nextInt(120);
                }
            }
            case WhaleMotion.SLAP -> {
                if (age == 12) {
                    this.shed(level, "naufraghi.whale.slid");
                }
                if (age >= WhaleMotion.SLAP_TICKS) {
                    this.rest(now, r);
                }
            }
            case WhaleMotion.BLOW -> {
                if (age >= WhaleMotion.BLOW_TICKS) {
                    this.rest(now, r);
                }
            }
            case WhaleMotion.BREACH -> {
                if (age == WhaleMotion.BREACH_THROW) {
                    this.throwRiders(level);
                }
                if (age == WhaleMotion.BREACH_CRASH) {
                    this.crash(level);
                }
                if (age >= WhaleMotion.BREACH_TICKS) {
                    this.rest(now, r);
                }
            }
            default -> this.decide(level, now, r, ridden);
        }
        if (this.calf != null) {
            if (this.calf.isAlive()) {
                this.calf.followMother(now);
            } else {
                this.calf = null;
            }
        }
    }

    private void rest(long now, RandomSource r) {
        this.setAct(WhaleMotion.SWIM);
        this.nextAct = now + 110 + r.nextInt(130);
    }

    /** From now on it only swims, until the command tells it what to do (riders are still thrown). */
    public void calm() {
        this.calm = true;
    }

    /** Swimming at the surface: what next? */
    private void decide(ServerLevel level, long now, RandomSource r, boolean ridden) {
        if (ridden && !this.leaving) {
            // somebody on its back: it hurries on, and after a while (or before its way ends) it jumps
            if (this.shakeAt <= 0L) {
                this.shakeAt = now + 150 + r.nextInt(110);
            }
            if (now >= this.shakeAt || this.total - this.travelled < 34.0) {
                this.shakeAt = 0L;
                this.setAct(WhaleMotion.BREACH);
            }
            return;
        }
        this.shakeAt = 0L;
        if (this.leaving || this.travelled >= this.total) {
            this.leaving = true;
            this.setAct(WhaleMotion.FLUKE);
            Whales.left(level, this);
            return;
        }
        if (this.calm) {
            return;
        }
        if (this.breachAt >= 0.0 && this.travelled >= this.breachAt) {
            this.breachAt = -1.0;
            this.setAct(WhaleMotion.BREACH);
            return;
        }
        if (now < this.nextAct) {
            return;
        }
        double left = this.total - this.travelled;
        int n = r.nextInt(100);
        if (n < 46) {
            this.setAct(WhaleMotion.BLOW);
        } else if (n < 68) {
            this.setAct(WhaleMotion.SLAP);
        } else if (n < 82 && left > 40.0) {
            this.setAct(WhaleMotion.BREACH);
        } else if (left > 70.0 && (this.breachAt < 0.0 || this.breachAt - this.travelled > 50.0)) {
            // (never under the sea when it is about to pass in front of who watches)
            this.setAct(WhaleMotion.FLUKE);
        } else {
            this.setAct(WhaleMotion.BLOW);
        }
    }

    /** Leaves now: the flukes up and down it goes. */
    public void leave() {
        this.leaving = true;
        int act = this.act();
        if (act == WhaleMotion.DEEP) {
            this.deepTicks = Math.min(this.deepTicks, 20);
        } else if (act == WhaleMotion.SWIM || act == WhaleMotion.BLOW || act == WhaleMotion.SLAP) {
            this.setAct(WhaleMotion.FLUKE);
        }
    }

    /** Does this now, if it is swimming (from the command and the keeper). */
    public boolean perform(int act) {
        if (this.mother != null) {
            return false;
        }
        int now = this.act();
        if (now != WhaleMotion.SWIM && now != WhaleMotion.BLOW) {
            return false;
        }
        this.setAct(act);
        return true;
    }

    // ------------------------------------------------------------------ the calf

    private void followMother(long now) {
        Whale m = this.mother;
        if (m == null) {
            return;
        }
        this.lastStep = now;
        Vec3 f = m.forward();
        // beside her, a little behind, on her right
        double side = 4.6, back = 3.2;
        double x = m.getX() - f.z * side - f.x * back;
        double z = m.getZ() + f.x * side - f.z * back;
        this.heading = m.heading;
        this.setYRot(m.heading);
        this.setPos(x, this.restY(), z);
        int mine = this.act();
        int hers = m.act();
        int age = (int) (now - this.actTime());
        if (mine != WhaleMotion.SWIM && mine != WhaleMotion.DEEP && age < WhaleMotion.length(mine)) {
            // in the middle of something
            return;
        }
        // what she does, it does a moment later
        if (hers != this.lastHers) {
            this.lastHers = hers;
            this.copyAt = now + 24;
        }
        boolean sheUnder = hers == WhaleMotion.DEEP || hers == WhaleMotion.FLUKE;
        if (mine == WhaleMotion.FLUKE) {
            // its little flukes have gone under
            this.setAct(WhaleMotion.DEEP);
            return;
        }
        if (mine == WhaleMotion.DEEP) {
            if (!sheUnder && now >= this.copyAt) {
                this.setAct(WhaleMotion.RISE);
            }
            return;
        }
        // at the surface
        if (sheUnder) {
            if (now >= this.copyAt) {
                this.setAct(WhaleMotion.FLUKE);
            } else if (mine != WhaleMotion.SWIM) {
                this.setAct(WhaleMotion.SWIM);
            }
            return;
        }
        // (it cannot slap yet: it jumps)
        int want = hers == WhaleMotion.SLAP ? WhaleMotion.BREACH : hers == WhaleMotion.RISE ? WhaleMotion.SWIM : hers;
        if (want != WhaleMotion.SWIM && now >= this.copyAt && this.copied != m.actTime()) {
            // once for each thing she does
            this.copied = m.actTime();
            this.setAct(want);
            this.nextPlay = now + 160 + this.random.nextInt(160);
            return;
        }
        if (mine != WhaleMotion.SWIM) {
            this.setAct(WhaleMotion.SWIM);
            this.nextPlay = Math.max(this.nextPlay, now + 100);
            return;
        }
        if (hers == WhaleMotion.SWIM && now >= this.nextPlay) {
            // it plays by itself
            this.nextPlay = now + 220 + this.random.nextInt(200);
            this.setAct(this.random.nextInt(3) == 0 ? WhaleMotion.BLOW : WhaleMotion.BREACH);
        }
    }

    // ------------------------------------------------------------------ riders

    public boolean canGrab() {
        int act = this.act();
        return this.isAlive() && !this.isCalf() && !this.leaving && (act == WhaleMotion.SWIM || act == WhaleMotion.BLOW)
                && this.getPassengers().size() < SEATS;
    }

    /** How far this point is from the nearest free place on the back. */
    public double backDistance(Vec3 from) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < SEATS; i++) {
            best = Math.min(best, this.point(0.0, SEAT_UP[i], SEAT_FORWARD[i], 0.0F).distanceTo(from));
        }
        return best;
    }

    /** The player grabs the back (asked by their client). */
    public boolean grab(ServerPlayer player) {
        return this.grab(player, false);
    }

    /** The player grabs the back; from anywhere, for the command. */
    public boolean grab(ServerPlayer player, boolean anywhere) {
        if (!this.canGrab() || player.isPassenger() || player.isSpectator()
                || !anywhere && this.backDistance(player.position().add(0.0, 0.6, 0.0)) > GRAB_REACH + 0.8) {
            return false;
        }
        if (!player.startRiding(this, true, true)) {
            return false;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[whale] {} grabbed by {} (seat {})", this.getId(), player.getGameProfile().name(), this.getPassengers().size() - 1);
        }
        level.broadcastEntityEvent(this, EVENT_GRABBED);
        player.sendOverlayMessage(Component.translatable("naufraghi.whale.riding"));
        Whales.grabbed(level, this, player);
        return true;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && this.canGrab();
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        int i = Mth.clamp(this.getPassengers().indexOf(passenger), 0, SEATS - 1);
        Vec3 seat = this.point(0.0, SEAT_UP[i], SEAT_FORWARD[i], 0.0F);
        Vec3 off = passenger.getVehicleAttachmentPoint(this);
        move.accept(passenger, seat.x - off.x, seat.y - off.y, seat.z - off.z);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (this.throwing) {
            // thrown: from where they are
            return passenger.position().add(0.0, 0.3, 0.0);
        }
        Vec3 f = this.forward();
        // in the water beside it
        return new Vec3(this.getX() - f.z * 2.8, this.level().getSeaLevel() - 0.9, this.getZ() + f.x * 2.8);
    }

    /** Whoever holds on lets go (it rolls over, or it dives). */
    private void shed(ServerLevel level, String message) {
        for (Entity e : new ArrayList<>(this.getPassengers())) {
            e.stopRiding();
            if (e instanceof ServerPlayer p) {
                p.sendOverlayMessage(Component.translatable(message));
            }
        }
    }

    /** The breach throws whoever holds on into the sky. */
    private void throwRiders(ServerLevel level) {
        List<Entity> riders = new ArrayList<>(this.getPassengers());
        if (riders.isEmpty()) {
            return;
        }
        Vec3 f = this.forward();
        List<ServerPlayer> thrown = new ArrayList<>();
        int i = 0;
        for (Entity e : riders) {
            this.throwing = true;
            e.stopRiding();
            this.throwing = false;
            double side = (i % 2 == 0 ? 1.0 : -1.0) * (0.12 + this.random.nextFloat() * 0.2);
            e.setDeltaMovement(f.x * 0.5 - f.z * side, 1.25 + this.random.nextFloat() * 0.25, f.z * 0.5 + f.x * side);
            e.needsSync = true;
            e.fallDistance = 0.0;
            if (e instanceof ServerPlayer p) {
                thrown.add(p);
            }
            i++;
        }
        if (Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[whale] {} throws {} riders", this.getId(), riders.size());
        }
        Whales.thrown(level, this, thrown);
    }

    /** The body comes down: a wave that shoves whoever is near, rafts that shake, and sometimes a gift. */
    private void crash(ServerLevel level) {
        Vec3 at = this.position();
        double surface = level.getSeaLevel() - SURFACE;
        float reach = 10.0F * this.scale();
        for (Entity e : level.getEntities(this, new AABB(at.x - reach, surface - 3.0, at.z - reach, at.x + reach, surface + 4.0, at.z + reach))) {
            if (e instanceof Whale || e.isPassenger() || e.isSpectator()) {
                continue;
            }
            double dx = e.getX() - at.x, dz = e.getZ() - at.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > reach) {
                continue;
            }
            if (e instanceof Raft raft) {
                for (ServerPlayer p : level.players()) {
                    if (p.distanceToSqr(raft) < 12.0 * 12.0) {
                        Net.send(p, new Net.RaftShake(raft.getId()));
                    }
                }
                continue;
            }
            if (!(e instanceof LivingEntity) && !(e instanceof ItemEntity) && !(e instanceof Debris)) {
                continue;
            }
            double k = (1.0 - d / reach) * 0.9 * this.scale();
            if (d < 0.01) {
                dx = 1.0;
                dz = 0.0;
                d = 1.0;
            }
            if (e instanceof Debris) {
                e.setPos(e.getX() + dx / d * k * 3.0, e.getY(), e.getZ() + dz / d * k * 3.0);
                continue;
            }
            e.setDeltaMovement(e.getDeltaMovement().add(dx / d * k, 0.25 + k * 0.5, dz / d * k));
            e.needsSync = true;
        }
        if (!this.isCalf() && (!this.amber || this.random.nextInt(3) == 0)) {
            // ambergris, floating where it fell
            this.amber = true;
            if (Shark.DEBUG) {
                com.naufraghi.Naufraghi.LOGGER.info("[whale] {} leaves ambergris at {} {}", this.getId(), (int) at.x, (int) at.z);
            }
            ItemEntity item = new ItemEntity(level, at.x, surface + 0.2, at.z, new ItemStack(ModItems.AMBERGRIS));
            item.setDeltaMovement(0.0, 0.2, 0.0);
            item.setExtendedLifetime();
            level.addFreshEntity(item);
        }
        Whales.breached(level, this);
    }

    // ------------------------------------------------------------------ blows and such

    @Override
    public boolean isPickable() {
        return this.isAlive() && this.depth() > -4.0F;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (this.calf != null) {
                this.calf.discard();
            }
            this.discard();
            return true;
        }
        Whale target = this.mother != null ? this.mother : this;
        if (source.getEntity() instanceof Player p && !target.leaving) {
            target.leave();
            Whales.struck(level, target, p);
        }
        return false;
    }

    @Override
    protected AABB makeBoundingBox(Vec3 pos) {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        double c = Math.abs(Mth.cos(yaw)), s = Math.abs(Mth.sin(yaw));
        float k = this.entityData == null ? 1.0F : this.scale();
        double hx = (s * HALF_LENGTH + c * HALF_WIDTH) * k;
        double hz = (c * HALF_LENGTH + s * HALF_WIDTH) * k;
        return new AABB(pos.x - hx, pos.y, pos.z - hz, pos.x + hx, pos.y + WhaleMotion.HEIGHT * k, pos.z + hz);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CALF.equals(key)) {
            this.setBoundingBox(this.makeBoundingBox(this.position()));
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 320.0 * 320.0;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        super.remove(reason);
        SERVER.remove(this);
        CLIENT.remove(this);
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        CLIENT.remove(this);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(CALF, input.getBooleanOr("calf", false));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putBoolean("calf", this.isCalf());
    }

    // ------------------------------------------------------------------ client: water and voice

    @Override
    public void handleEntityEvent(@EntityEvent.Value byte id) {
        if (id == EVENT_SONG) {
            Vec3 at = this.position();
            this.level().playLocalSound(at.x, this.level().getSeaLevel(), at.z, this.isCalf() ? ModSounds.WHALE_CALF : ModSounds.WHALE_SONG, SoundSource.NEUTRAL,
                    1.0F, 0.96F + this.random.nextFloat() * 0.08F, false);
        } else if (id == EVENT_GRABBED) {
            Vec3 at = this.point(0.0, SEAT_UP[1], 0.0, 0.0F);
            this.water(at, 14, 0.25F, 0.35F, 0.6F);
        } else {
            super.handleEntityEvent(id);
        }
    }

    private void voice(SoundEvent sound, float volume, float pitch) {
        Vec3 at = this.position();
        this.level().playLocalSound(at.x, this.level().getSeaLevel(), at.z, sound, SoundSource.NEUTRAL, volume, pitch, false);
    }

    /** Has the act's age just passed this tick? */
    private boolean passed(float before, float now, float tick) {
        return before < tick && now >= tick;
    }

    private void clientStep() {
        int act = this.act();
        float age = this.actAge(0.0F);
        float before = act == this.seenAct ? this.seenAge : age - 1.0F;
        this.seenAct = act;
        this.seenAge = age;
        double moved = Math.sqrt((this.getX() - this.xo) * (this.getX() - this.xo) + (this.getZ() - this.zo) * (this.getZ() - this.zo));
        this.pace += ((float) moved - this.pace) * 0.2F;
        this.swimClockO = this.swimClock;
        // the tail beats with the way it makes (never quite still)
        this.swimClock += Mth.clamp(this.pace / WhaleMotion.CRUISE_SPEED, 0.45F, 2.6F) / 20.0F;
        float k = this.scale();
        double surface = this.level().getSeaLevel() - SURFACE;
        RandomSource r = this.random;
        boolean calf = this.isCalf();
        switch (act) {
            case WhaleMotion.SWIM -> {
                if (this.tickCount % 3 == 0 && this.pace > 0.02F) {
                    // the wash along its shoulders
                    for (int side = -1; side <= 1; side += 2) {
                        Vec3 p = this.point(side * 1.35, WhaleMotion.HEIGHT * 0.5, 2.6, 0.0F);
                        this.level().addParticle(ModParticles.WHALE_FOAM, true, true, p.x, surface + 0.05, p.z,
                                (r.nextFloat() - 0.5F) * 0.03F, 0.0F, (r.nextFloat() - 0.5F) * 0.03F);
                    }
                }
            }
            case WhaleMotion.BLOW -> {
                if (this.passed(before, age, WhaleMotion.BLOW_SPOUT)) {
                    this.voice(calf ? ModSounds.WHALE_CALF : ModSounds.WHALE_BLOW, calf ? 0.8F : 1.0F, calf ? 1.25F : 0.95F + r.nextFloat() * 0.1F);
                }
                if (age >= WhaleMotion.BLOW_SPOUT && age < WhaleMotion.BLOW_SPOUT + WhaleMotion.BLOW_SPOUT_TICKS) {
                    Vec3 hole = this.point(0.0, BLOWHOLE_UP, BLOWHOLE_FORWARD, 0.0F);
                    float push = 1.0F - (age - WhaleMotion.BLOW_SPOUT) / (WhaleMotion.BLOW_SPOUT_TICKS * 1.4F);
                    for (int i = 0; i < 9; i++) {
                        // a bushy V, as humpbacks blow
                        float side = (r.nextFloat() - 0.5F) * 0.16F;
                        this.level().addParticle(ModParticles.WHALE_MIST, true, true, hole.x, hole.y, hole.z,
                                side * k, (0.36F + r.nextFloat() * 0.2F) * push * Mth.sqrt(k), (r.nextFloat() - 0.5F) * 0.12F * k);
                    }
                    for (int i = 0; i < 5; i++) {
                        this.level().addParticle(ModParticles.WHALE_DROP, true, true, hole.x, hole.y, hole.z,
                                (r.nextFloat() - 0.5F) * 0.14F * k, (0.3F + r.nextFloat() * 0.3F) * push * Mth.sqrt(k), (r.nextFloat() - 0.5F) * 0.14F * k);
                    }
                }
            }
            case WhaleMotion.SLAP -> {
                for (int hit : SLAP_HITS) {
                    if (this.passed(before, age, hit)) {
                        Vec3 tip = this.point(FLIPPER_RIGHT, FLIPPER_UP, FLIPPER_FORWARD, 0.0F);
                        this.water(new Vec3(tip.x, surface, tip.z), 46, 1.3F * k, 0.34F, 0.75F);
                        this.voice(ModSounds.WHALE_SLAP, 1.0F, 0.9F + r.nextFloat() * 0.2F);
                    }
                }
            }
            case WhaleMotion.FLUKE -> {
                if (this.passed(before, age, WhaleMotion.FLUKE_UNDER - 32)) {
                    this.voice(ModSounds.WHALE_FLUKE, 1.0F, calf ? 1.3F : 1.0F);
                }
                if (age > 12 && age < WhaleMotion.FLUKE_UNDER) {
                    // water streaming off the flukes, wherever the tail holds them
                    float[] notch = notch(age);
                    for (int i = 0; i < 3; i++) {
                        Vec3 tail = this.point((r.nextFloat() - 0.5F) * 4.6, notch[0] + r.nextFloat() * 0.5, notch[1] - r.nextFloat() * 0.8, 0.0F);
                        if (tail.y > surface + 0.15) {
                            this.level().addParticle(ModParticles.WHALE_DROP, true, true, tail.x, tail.y, tail.z, 0.0, -0.05, 0.0);
                        }
                    }
                }
                if (this.passed(before, age, 12)) {
                    // they break the surface
                    float[] notch = notch(age);
                    Vec3 tail = this.point(0.0, notch[0], notch[1], 0.0F);
                    this.water(new Vec3(tail.x, surface, tail.z), 24, 1.6F * k, 0.2F, 0.4F);
                }
                if (this.passed(before, age, WhaleMotion.FLUKE_UNDER)) {
                    float[] notch = notch(age);
                    Vec3 tail = this.point(0.0, notch[0], notch[1], 0.0F);
                    this.water(new Vec3(tail.x, surface, tail.z), 30, 1.4F * k, 0.22F, 0.45F);
                }
            }
            case WhaleMotion.RISE -> {
                if (this.passed(before, age, 24)) {
                    Vec3 head = this.point(0.0, WhaleMotion.HEIGHT * 0.5, 3.0, 0.0F);
                    this.water(new Vec3(head.x, surface, head.z), 50, 1.8F * k, 0.3F, 0.6F);
                }
            }
            case WhaleMotion.BREACH -> this.breachWater(before, age, k, surface, r);
            default -> {
            }
        }
    }

    private void breachWater(float before, float age, float k, double surface, RandomSource r) {
        if (this.passed(before, age, WhaleMotion.BREACH_HEAD_OUT)) {
            this.voice(ModSounds.WHALE_BREACH, 1.0F, this.isCalf() ? 1.35F : 1.0F);
        }
        if (age >= WhaleMotion.BREACH_HEAD_OUT - 2 && age < WhaleMotion.BREACH_EXIT + 8) {
            // the sea bursts where it comes out
            Vec3 out = this.point(0.0, WhaleMotion.HEIGHT * 0.5, 1.5, 0.0F);
            this.water(new Vec3(out.x, surface, out.z), 26, 2.0F * k, 0.4F, 0.95F * Mth.sqrt(k));
        }
        if (age >= WhaleMotion.BREACH_EXIT && age < WhaleMotion.BREACH_CRASH) {
            // sheets of water falling off the body in the air
            for (int i = 0; i < 12; i++) {
                Vec3 p = this.point((r.nextFloat() - 0.5F) * 3.0, r.nextFloat() * WhaleMotion.HEIGHT, -WhaleMotion.TAIL * 0.7 + r.nextFloat() * (WhaleMotion.SNOUT
                        + WhaleMotion.TAIL * 0.7), 0.0F);
                if (p.y > surface + 0.2) {
                    this.level().addParticle(ModParticles.WHALE_DROP, true, true, p.x, p.y, p.z, (r.nextFloat() - 0.5F) * 0.08F, -0.02F,
                            (r.nextFloat() - 0.5F) * 0.08F);
                }
            }
        }
        if (this.passed(before, age, WhaleMotion.BREACH_CRASH)) {
            // the whole body on the water
            Vec3 f = this.forward();
            for (int i = 0; i < 9; i++) {
                double along = -6.0 + i * 1.4;
                Vec3 c = this.position().add(f.scale(along * k));
                this.water(new Vec3(c.x, surface, c.z), 38, 2.6F * k, 0.6F, 1.15F * Mth.sqrt(k));
            }
            for (int i = 0; i < 90; i++) {
                double a = r.nextFloat() * Math.PI * 2.0;
                double d = (2.0 + r.nextFloat() * 6.0) * k;
                this.level().addParticle(ModParticles.WHALE_MIST, true, true, this.getX() + Math.cos(a) * d, surface + 0.2 + r.nextFloat() * 1.5 * k,
                        this.getZ() + Math.sin(a) * d, Math.cos(a) * 0.12, 0.05 + r.nextFloat() * 0.1, Math.sin(a) * 0.12);
            }
        }
        if (age > WhaleMotion.BREACH_CRASH && age < WhaleMotion.BREACH_CRASH + 26 && this.tickCount % 2 == 0) {
            // foam on the water where it fell
            for (int i = 0; i < 6; i++) {
                double a = r.nextFloat() * Math.PI * 2.0;
                double d = r.nextFloat() * 6.5 * k;
                this.level().addParticle(ModParticles.WHALE_MIST, true, true, this.getX() + Math.cos(a) * d, surface + 0.1, this.getZ() + Math.sin(a) * d,
                        Math.cos(a) * 0.03, 0.01, Math.sin(a) * 0.03);
            }
        }
    }

    /** Where the notch of the flukes is at this tick of the dive: up from the belly and forward. */
    private static float[] notch(float age) {
        for (int i = 1; i < NOTCH.length; i++) {
            if (age <= NOTCH[i][0]) {
                float t = (age - NOTCH[i - 1][0]) / (NOTCH[i][0] - NOTCH[i - 1][0]);
                return new float[] {Mth.lerp(t, NOTCH[i - 1][1], NOTCH[i][1]), Mth.lerp(t, NOTCH[i - 1][2], NOTCH[i][2])};
            }
        }
        return new float[] {NOTCH[NOTCH.length - 1][1], NOTCH[NOTCH.length - 1][2]};
    }

    /** A burst of water from the sea: drops thrown up and out in a ring, and mist. */
    private void water(Vec3 at, int drops, float radius, float out, float up) {
        RandomSource r = this.random;
        for (int i = 0; i < drops; i++) {
            double a = r.nextFloat() * Math.PI * 2.0;
            double d = Math.sqrt(r.nextFloat()) * radius;
            double speed = out * (0.4 + r.nextFloat() * 0.6);
            this.level().addParticle(ModParticles.WHALE_DROP, true, true, at.x + Math.cos(a) * d, at.y + 0.1, at.z + Math.sin(a) * d,
                    Math.cos(a) * speed, up * (0.45 + r.nextFloat() * 0.55), Math.sin(a) * speed);
        }
        for (int i = 0; i < drops / 5; i++) {
            double a = r.nextFloat() * Math.PI * 2.0;
            double d = Math.sqrt(r.nextFloat()) * radius;
            this.level().addParticle(ModParticles.WHALE_MIST, true, true, at.x + Math.cos(a) * d, at.y + 0.3, at.z + Math.sin(a) * d,
                    Math.cos(a) * out * 0.3, up * 0.25 * r.nextFloat(), Math.sin(a) * out * 0.3);
        }
    }
}
