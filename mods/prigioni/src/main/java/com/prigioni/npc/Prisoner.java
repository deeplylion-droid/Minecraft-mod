package com.prigioni.npc;

import com.prigioni.ModSounds;
import com.prigioni.block.CellDoorBlock;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.defense.Turret;
import com.prigioni.prison.Census;
import com.prigioni.prison.Money;
import com.prigioni.prison.Places;
import com.prigioni.prison.Prison;
import com.prigioni.prison.PrisonData;
import com.prigioni.prison.Prisons;
import com.prigioni.prison.Tier;
import com.prigioni.server.ModRules;
import com.prigioni.util.Fx;
import com.prigioni.util.Talk;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A prisoner. Arrives by bus (or by plane), lines up in front of the height chart for the mug shot, is searched
 * by a guard, walks into a free cell (and pays the prison), spends the sentence there going out now and then to
 * the yard and the canteen, then walks out free. Unless he escapes first (the alarm sounds), or riots with the
 * others. A baton stuns him; handcuffs take him back to his cell.
 */
public class Prisoner extends Npc {
    public enum State {
        RIDING, TO_LINEUP, MUGSHOT, SEARCH, TO_CELL, IN_CELL, TO_YARD, EXERCISE, MEAL, ESCAPING, STUNNED, CUFFED, RIOT, RELEASED, OUTSIDE, FLYING;

        static State of(int i) {
            State[] all = values();
            return i >= 0 && i < all.length ? all[i] : IN_CELL;
        }
    }

    public enum Kind {
        NORMAL, BOSS, SUPER
    }

    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(Prisoner.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(Prisoner.class, EntityDataSerializers.INT);

    /** Escapes per minute per prisoner, by level (0..6), before guards, cameras and spoons. */
    public static final float[] ESCAPE_PER_MINUTE = {0.0F, 0.10F, 0.07F, 0.05F, 0.035F, 0.025F, 0.015F};
    /** How far from the prison an escapee is gone for good. */
    public static final double GONE = 40.0;
    public static final double WALK_SPEED = 0.75;
    public static final double RUN_SPEED = 1.35;

    private int cell = -1;
    private boolean superCell;
    private int stateAt;
    private long sentenceEnd;
    private boolean paid;
    private boolean spoon;
    private String nick = "";
    private int lineupSlot;
    private @Nullable Vec3 target;
    private @Nullable BlockPos exercise;
    private int exerciseAction = PUSHUPS;
    private @Nullable UUID escort;
    private State afterStun = State.IN_CELL;
    private int searchWait;

    public Prisoner(EntityType<? extends Prisoner> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, State.IN_CELL.ordinal());
        builder.define(DATA_KIND, Kind.NORMAL.ordinal());
    }

    public State state() {
        return State.of(this.entityData.get(DATA_STATE));
    }

    public Kind kind() {
        int k = this.entityData.get(DATA_KIND);
        return k >= 0 && k < Kind.values().length ? Kind.values()[k] : Kind.NORMAL;
    }

    public void setKind(Kind kind) {
        this.entityData.set(DATA_KIND, kind.ordinal());
    }

    public void setState(State s) {
        if (this.state() != s) {
            this.entityData.set(DATA_STATE, s.ordinal());
        }
        this.stateAt = this.tickCount;
        this.resetWalk();
        this.target = null;
        if (s != State.EXERCISE && s != State.MEAL) {
            this.setAction(NONE);
        }
    }

    private int stateAge() {
        return this.tickCount - this.stateAt;
    }

    public int cell() {
        return this.cell;
    }

    public boolean superCell() {
        return this.superCell;
    }

    public String nick() {
        return this.nick;
    }

    /** The nickname: also the name over the head (always shown for the boss and the super criminals). */
    public void setNick(String nick) {
        this.nick = nick;
        this.setCustomName(nick.isEmpty() ? null : net.minecraft.network.chat.Component.literal(nick));
        this.setCustomNameVisible(this.kind() != Kind.NORMAL);
    }

    public boolean hasSpoon() {
        return this.spoon;
    }

    public void setSpoon(boolean spoon) {
        this.spoon = spoon;
    }

    public void setLineupSlot(int slot) {
        this.lineupSlot = slot;
    }

    /** Given a cell (by the transfer, or after a rebuild): walks to it. */
    public void assign(int cell, boolean superCell) {
        this.cell = cell;
        this.superCell = superCell;
    }

    public void goToCell() {
        this.setState(State.TO_CELL);
    }

    /** Waits outside the prison while it rebuilds itself. */
    public void evacuate(Vec3 spot) {
        this.poofTo(spot);
        this.setState(State.OUTSIDE);
        this.setAction(CUFFED);
    }

    public boolean isLocked() {
        return this.state() == State.IN_CELL;
    }

    public boolean isOut() {
        State s = this.state();
        return s == State.ESCAPING || s == State.RIOT || s == State.STUNNED && (this.afterStun == State.ESCAPING || this.afterStun == State.RIOT);
    }

    public boolean isEscaping() {
        return this.state() == State.ESCAPING || this.state() == State.STUNNED && this.afterStun == State.ESCAPING;
    }

    // ------------------------------------------------------------------ the brain

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        MinecraftServer server = level.getServer();
        if (this.isPassenger() && this.state() != State.RIDING) {
            return;
        }
        switch (this.state()) {
            case RIDING -> {
                if (!this.isPassenger()) {
                    this.setState(State.TO_LINEUP);
                }
            }
            case TO_LINEUP -> this.toLineup(server);
            case MUGSHOT -> this.mugshot(level, server);
            case SEARCH -> this.search(server);
            case TO_CELL -> this.toCell(level, server);
            case IN_CELL -> this.inCell(level, server);
            case TO_YARD -> this.toYard(level, server);
            case EXERCISE -> this.exercise(level, server);
            case MEAL -> this.meal(level, server);
            case ESCAPING -> this.escaping(level, server);
            case STUNNED -> this.stunned(level, server);
            case CUFFED -> this.cuffed(level, server);
            case RIOT -> this.riot(level, server);
            case RELEASED -> this.released(level, server);
            case OUTSIDE, FLYING -> {
            }
        }
    }

    private void toLineup(MinecraftServer server) {
        List<Vec3> spots = Places.lineup(server, this.side());
        if (spots.isEmpty()) {
            this.setState(State.TO_CELL);
            return;
        }
        Vec3 spot = spots.get(Math.floorMod(this.lineupSlot, spots.size()));
        // wait your turn: the next in line goes up when the one before has gone
        if (this.walkTo(spot, WALK_SPEED)) {
            Vec3 wall = Places.mugshot(server, this.side());
            if (wall != null) {
                this.face(wall);
            }
            this.setState(State.MUGSHOT);
            this.setAction(PHOTO);
        }
    }

    private void mugshot(ServerLevel level, MinecraftServer server) {
        Vec3 wall = Places.mugshot(server, this.side());
        if (wall != null) {
            this.getLookControl().setLookAt(wall.x, wall.y + 0.6, wall.z);
        }
        int age = this.stateAge();
        if (age == 12 || age == 30) {
            // the flash comes from the camera opposite the chart: a white burst in front of his face
            Fx.flash(level, this);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.SHUTTER, SoundSource.NEUTRAL, 1.0F, age == 12 ? 1.0F : 1.15F);
            if (age == 12) {
                // turn round for the second photo, profile
                this.faceYaw(this.getYRot() + 90.0F);
            }
        }
        if (age == 14) {
            Fx.label(level, this, this.nick, this.kind() == Kind.BOSS ? 0xFF4040 : this.kind() == Kind.SUPER ? 0xFFD84A : 0xFFFFFF, 70);
        }
        if (age >= 44) {
            this.setAction(NONE);
            if (Census.guards(this.side()) > 0) {
                this.setState(State.SEARCH);
                this.searchWait = 0;
            } else {
                this.setState(State.TO_CELL);
            }
        }
    }

    private void search(MinecraftServer server) {
        // a guard comes (see Guard); if none comes in time the prisoner goes in unsearched
        this.searchWait++;
        this.getNavigation().stop();
        if (this.searchWait > 240) {
            this.setState(State.TO_CELL);
        }
    }

    /** Called by the guard who searched him. */
    public void searched(ServerLevel level, @Nullable Entity guard) {
        if (this.spoon) {
            this.spoon = false;
            Talk.bubble(level, this, "prigioni.talk.spoon_found", 60, 0);
            if (guard != null) {
                Fx.label(level, guard, "@prigioni.search.found", 0xFFAA33, 50);
            }
        } else if (guard != null) {
            Fx.label(level, guard, "@prigioni.search.clean", 0xAAFFAA, 40);
        }
        this.setState(State.TO_CELL);
    }

    public boolean waitingForSearch() {
        return this.state() == State.SEARCH;
    }

    private void toCell(ServerLevel level, MinecraftServer server) {
        PrisonData data = PrisonData.get(server);
        Prison prison = data.prison(this.side());
        if (this.cell < 0 || !this.ownsCell(prison)) {
            // find a free cell (the transfer gave one; after a rebuild it may have moved)
            int free = Prisons.claimCell(server, this.side(), this.getUUID(), this.kind() == Kind.SUPER);
            if (free < 0) {
                // no room: back out (to the bus stop, then away)
                this.setState(State.RELEASED);
                return;
            }
            this.cell = free;
            this.superCell = this.kind() == Kind.SUPER && prison.superOf(this.getUUID()) >= 0;
        }
        Vec3 stand = Places.cellStand(server, this.side(), this.cell, this.superCell);
        BlockPos door = Places.cellDoor(server, this.side(), this.cell, this.superCell);
        if (stand == null) {
            this.discard();
            return;
        }
        if (door != null && this.distanceToSqr(Vec3.atCenterOf(door)) < 64.0) {
            setDoor(level, door, true);
        }
        if (this.walkTo(stand, WALK_SPEED, 200)) {
            if (door != null) {
                setDoor(level, door, false);
            }
            this.lockedIn(level, server);
        }
    }

    private boolean ownsCell(Prison prison) {
        List<UUID> list = this.superCell ? prison.supers : prison.cells;
        return this.cell < list.size() && this.getUUID().equals(list.get(this.cell));
    }

    private void lockedIn(ServerLevel level, MinecraftServer server) {
        this.setState(State.IN_CELL);
        Prison p = PrisonData.get(server).prison(this.side());
        if (!this.paid) {
            this.paid = true;
            com.prigioni.Prigioni.LOG.info("Prisoner {} ({}) locked in cell {} of the {} prison", this.nick(), this.kind(), this.cell, this.side());
            long base = this.kind() == Kind.SUPER ? Tier.SUPER_INCOME : p.tierEnum().income * (this.kind() == Kind.BOSS ? 5L : 1L);
            Money.income(server, this.side(), Money.scaled(server, base), this);
            p.arrivals++;
            int secs = level.getGameRules().get(ModRules.SENTENCE_SECONDS);
            long len = secs * 20L + this.random.nextInt(Math.max(1, secs * 4));
            if (this.kind() == Kind.BOSS) {
                len *= 2;
            }
            this.sentenceEnd = this.kind() == Kind.SUPER ? Long.MAX_VALUE : level.getGameTime() + len;
            if (this.kind() == Kind.BOSS) {
                p.boss = this.getUUID();
            }
            PrisonData.get(server).changed();
        }
        if (this.kind() == Kind.SUPER && this.superCell) {
            com.prigioni.event.Finale.nameplate(server, this.side(), this.cell, this.nick);
        }
    }

    private void inCell(ServerLevel level, MinecraftServer server) {
        Vec3 stand = Places.cellStand(server, this.side(), this.cell, this.superCell);
        if (stand == null) {
            return;
        }
        AABB box = Places.cellBox(server, this.side(), this.cell, this.superCell);
        if (box != null && !box.inflate(0.6).contains(this.position())) {
            // pushed out, or the door was left open and he wandered: back in
            this.walkTo(stand, WALK_SPEED, 100);
            return;
        }
        Prison p = PrisonData.get(server).prison(this.side());
        long now = level.getGameTime();
        if (this.sentenceEnd > 0 && now >= this.sentenceEnd && this.kind() != Kind.SUPER) {
            this.release(level, server);
            return;
        }
        if (p.rioting && this.kind() != Kind.SUPER) {
            this.breakOut(level, server, State.RIOT);
            return;
        }
        RandomSource r = this.random;
        // something to do in the cell: sit, push-ups, sleep at night, look at who passes
        if (this.tickCount % 100 == 0) {
            boolean night = level.isDarkOutside();
            int a = night && r.nextInt(3) > 0 ? SLEEP : switch (r.nextInt(6)) {
                case 0, 1 -> SIT;
                case 2 -> PUSHUPS;
                default -> NONE;
            };
            this.setAction(a);
        }
        if (this.tickCount % 20 == 0 && !p.building()) {
            // the yard, now and then (and the escapes)
            if (r.nextInt(90) == 0 && Places.layout(server, this.side()) != null && Places.layout(server, this.side()).yard != null) {
                this.goOut(level, server, State.TO_YARD);
                return;
            }
            if (level.getGameRules().get(ModRules.ESCAPES) && this.kind() != Kind.SUPER && this.rollEscape(server, p)) {
                this.breakOut(level, server, State.ESCAPING);
            }
        }
    }

    private boolean rollEscape(MinecraftServer server, Prison p) {
        float perMinute = ESCAPE_PER_MINUTE[Math.max(0, Math.min(6, p.tier))];
        if (this.spoon) {
            perMinute *= 2.0F;
        }
        if (this.kind() == Kind.BOSS) {
            perMinute *= 0.3F;
        }
        perMinute /= 1.0F + Census.guards(this.side()) * 0.15F + Census.armed(this.side()) * 0.1F + Census.cameras(this.side()) * 0.05F;
        perMinute /= 1.0F + Census.turrets(this.side()) * 0.2F;
        // an escape alarm in course: the others wait
        if (p.alarmUntil > this.level().getGameTime()) {
            return false;
        }
        // rolled once a second (every 20 ticks): 60 rolls a minute
        return this.random.nextFloat() < perMinute / 60.0F;
    }

    /** Opens the cell (or breaks the door) and goes out for {@code next}. */
    private void goOut(ServerLevel level, MinecraftServer server, State next) {
        BlockPos door = Places.cellDoor(server, this.side(), this.cell, this.superCell);
        if (door != null) {
            setDoor(level, door, true);
        }
        this.setState(next);
        if (next == State.TO_YARD) {
            this.exercise = Prisons.freeEquipment(level, this.side(), this);
            this.target = this.exercise != null ? Vec3.atBottomCenterOf(this.exercise) : this.roomyYardSpot(server);
        }
    }

    /** Breaks out of the cell: an escape (the alarm sounds) or the riot. */
    public void breakOut(ServerLevel level, MinecraftServer server, State next) {
        BlockPos door = Places.cellDoor(server, this.side(), this.cell, this.superCell);
        if (door != null) {
            setDoor(level, door, true);
            level.playSound(null, door, ModSounds.DOOR_BREAK, SoundSource.BLOCKS, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        this.setState(next);
        if (next == State.ESCAPING) {
            com.prigioni.Prigioni.LOG.info("Prisoner {} breaks out of cell {} of the {} prison", this.nick(), this.cell, this.side());
            Prisons.alarm(server, this.side(), this);
            Talk.bubble(level, this, "prigioni.talk.escape", 50, 1);
        } else {
            Talk.bubble(level, this, "prigioni.talk.riot", 60, 1);
        }
    }

    private void toYard(ServerLevel level, MinecraftServer server) {
        if (this.target == null) {
            this.setState(State.TO_CELL);
            return;
        }
        boolean there = this.walkTo(this.target, WALK_SPEED, 160);
        if (!there && this.exercise != null && this.getNavigation().isDone() && this.position().distanceToSqr(this.target) < 1.7 * 1.7) {
            // next to the machine (it is in the way of a path): climb on
            there = true;
        }
        if (there) {
            this.setState(State.EXERCISE);
            if (this.exercise != null) {
                BlockState s = level.getBlockState(this.exercise);
                if (s.is(com.prigioni.block.ModBlocks.BENCH_PRESS)) {
                    this.exerciseAction = BENCH;
                    this.faceYaw(s.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).toYRot());
                } else if (s.is(com.prigioni.block.ModBlocks.TREADMILL)) {
                    this.exerciseAction = RUN;
                    this.faceYaw(s.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).getOpposite().toYRot());
                } else {
                    this.exerciseAction = PUSHUPS;
                }
            } else {
                this.exerciseAction = this.random.nextBoolean() ? PUSHUPS : WAVE;
            }
            this.setAction(this.exerciseAction);
        }
    }

    private void exercise(ServerLevel level, MinecraftServer server) {
        this.getNavigation().stop();
        Prison p = PrisonData.get(server).prison(this.side());
        if (p.rioting) {
            this.setState(State.RIOT);
            return;
        }
        if (this.exercise != null) {
            Vec3 at = Vec3.atBottomCenterOf(this.exercise).add(0.0, this.exerciseAction == BENCH ? 0.45 : this.exerciseAction == RUN ? 0.38 : 0.0, 0.0);
            if (this.position().distanceToSqr(at) > 0.01) {
                this.setPos(at.x, at.y, at.z);
            }
            this.setDeltaMovement(Vec3.ZERO);
        }
        if (this.stateAge() > 500 + this.random.nextInt(4)) {
            this.exercise = null;
            this.setState(State.TO_CELL);
        }
    }

    /** The meal bell: those out in the yard (and a few from the cells) go and eat. */
    public void callToMeal(ServerLevel level, MinecraftServer server) {
        BlockPos canteen = Places.canteen(server, this.side());
        if (canteen == null) {
            return;
        }
        if (this.state() == State.EXERCISE || this.state() == State.TO_YARD || this.state() == State.IN_CELL && this.random.nextInt(3) == 0) {
            if (this.state() == State.IN_CELL) {
                this.goOut(level, server, State.MEAL);
            } else {
                this.setState(State.MEAL);
            }
            this.target = this.roomyNear(Vec3.atBottomCenterOf(canteen), 1.2);
        }
    }

    private void meal(ServerLevel level, MinecraftServer server) {
        if (this.target == null) {
            this.setState(State.TO_CELL);
            return;
        }
        if (this.action() != EAT) {
            if (this.walkTo(this.target, WALK_SPEED, 160)) {
                this.setAction(EAT);
            }
        } else if (this.actionAge() > 120) {
            this.setState(State.TO_CELL);
        }
    }

    private void escaping(ServerLevel level, MinecraftServer server) {
        Vec3 centre = this.prisonCentre(server);
        if (centre != null && this.position().distanceTo(centre) > GONE + 28.0) {
            this.escaped(level, server);
            return;
        }
        if (this.target == null || this.tickCount % 60 == 0 && this.getNavigation().isDone()) {
            this.target = this.escapeTarget(server);
        }
        if (this.target != null && this.walkTo(this.target, RUN_SPEED, 160)) {
            // reached the way out: keep running away
            this.target = this.awayFrom(centre);
        }
        this.setAction(RUN);
    }

    private @Nullable Vec3 prisonCentre(MinecraftServer server) {
        var c = Places.complex(server);
        return c == null ? null : Places.centre(c, this.side());
    }

    private @Nullable Vec3 escapeTarget(MinecraftServer server) {
        if (!Places.inside(server, this.side(), this.position())) {
            return this.awayFrom(this.prisonCentre(server));
        }
        // the nearest way out: an exit of the layout or a hole in the wall
        Vec3 best = null;
        double bd = Double.MAX_VALUE;
        for (Vec3 e : Places.exits(server, this.side())) {
            double d = e.distanceToSqr(this.position());
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        Vec3 hole = Prisons.nearestGap(server, this.side(), this.position());
        if (hole != null && hole.distanceToSqr(this.position()) < bd) {
            best = hole;
        }
        return best;
    }

    private Vec3 awayFrom(@Nullable Vec3 centre) {
        if (centre == null) {
            return this.position().add(this.random.nextGaussian() * 20, 0, this.random.nextGaussian() * 20);
        }
        Vec3 d = this.position().subtract(centre).multiply(1.0, 0.0, 1.0);
        if (d.lengthSqr() < 1.0E-3) {
            d = new Vec3(1.0, 0.0, 0.0);
        }
        d = d.normalize().yRot((this.random.nextFloat() - 0.5F) * 0.8F);
        Vec3 to = this.position().add(d.scale(GONE + 40.0));
        int y = this.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(to.x),
                (int) Math.floor(to.z));
        return new Vec3(to.x, y, to.z);
    }

    private void escaped(ServerLevel level, MinecraftServer server) {
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(this.side());
        p.escapes++;
        p.free(this.getUUID());
        if (this.kind() == Kind.BOSS && this.getUUID().equals(p.boss)) {
            p.boss = null;
        }
        data.changed();
        com.prigioni.Prigioni.LOG.info("Prisoner {} escaped from the {} prison", this.nick(), this.side());
        Prisons.escaped(server, this.side(), this);
        this.discard();
    }

    private void stunned(ServerLevel level, MinecraftServer server) {
        this.getNavigation().stop();
        this.setAction(SLEEP);
        if (!this.isStunned()) {
            this.setAction(NONE);
            if (this.afterStun == State.RIOT) {
                // the riot is over for him: back to the cell on his feet
                this.setState(State.TO_CELL);
            } else {
                this.setState(this.afterStun);
            }
        }
    }

    /** Hit by a baton (or a turret, a taser...): down for a few seconds. */
    public void knockOut(int ticks) {
        if (this.state() == State.STUNNED) {
            this.stun(Math.max(this.stunLeft(), ticks));
            return;
        }
        this.afterStun = this.state() == State.ESCAPING || this.state() == State.RIOT ? this.state() : State.TO_CELL;
        this.stun(ticks);
        this.setState(State.STUNNED);
    }

    /** Cuffed by a director or a guard: walks back to the cell. */
    public void cuff(@Nullable Entity by) {
        this.unstun();
        this.escort = by == null ? null : by.getUUID();
        boolean wasOut = this.state() == State.STUNNED && this.afterStun == State.ESCAPING || this.state() == State.ESCAPING;
        this.setState(State.CUFFED);
        this.setAction(CUFFED);
        if (wasOut && this.level() instanceof ServerLevel sl) {
            Prisons.caught(sl.getServer(), this.side(), this, by);
        }
    }

    private void cuffed(ServerLevel level, MinecraftServer server) {
        this.setAction(CUFFED);
        Vec3 stand = Places.cellStand(server, this.side(), this.cell, this.superCell);
        BlockPos door = Places.cellDoor(server, this.side(), this.cell, this.superCell);
        if (stand == null) {
            this.discard();
            return;
        }
        if (door != null && this.distanceToSqr(Vec3.atCenterOf(door)) < 49.0) {
            setDoor(level, door, true);
        }
        if (this.walkTo(stand, WALK_SPEED, 240)) {
            if (door != null) {
                setDoor(level, door, false);
            }
            this.setState(State.IN_CELL);
        }
    }

    private void riot(ServerLevel level, MinecraftServer server) {
        Prison p = PrisonData.get(server).prison(this.side());
        if (!p.rioting) {
            this.setState(State.TO_CELL);
            return;
        }
        // to the yard, then shout and punch whoever is near (guards, directors)
        if (this.target == null) {
            this.target = this.roomyYardSpot(server);
        }
        LivingEntity foe = this.nearestFoe(level, 5.0);
        if (foe != null) {
            this.walkTo(foe.position(), RUN_SPEED, 0);
            if (this.distanceToSqr(foe) < 3.2 && this.tickCount % 24 == 0) {
                this.restartAction(PUNCH);
                this.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
                foe.hurtServer(level, level.damageSources().mobAttack(this), 2.0F);
            }
        } else if (this.target != null && this.walkTo(this.target, WALK_SPEED, 0)) {
            if (this.tickCount % 60 == 0) {
                this.restartAction(SHOUT);
                if (this.random.nextInt(3) == 0) {
                    Talk.bubble(level, this, "prigioni.talk.riot", 40, 1);
                }
            }
        }
        // after a long riot the boldest try to escape
        if (this.stateAge() > 20 * 120 && this.random.nextInt(600) == 0) {
            this.setState(State.ESCAPING);
            Prisons.alarm(server, this.side(), this);
        }
    }

    private @Nullable LivingEntity nearestFoe(ServerLevel level, double r) {
        LivingEntity best = null;
        double bd = r * r;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(r))) {
            boolean foe = e instanceof Guard g && g.side() == this.side() && !g.armed()
                    || e instanceof Player pl && ModData.directorSide(pl) == this.side() && !pl.isCreative();
            if (foe && e.isAlive()) {
                double d = e.distanceToSqr(this);
                if (d < bd) {
                    bd = d;
                    best = e;
                }
            }
        }
        return best;
    }

    /** The sentence is over: out of the cell, out of the gate, a wave, and away. */
    public void release(ServerLevel level, MinecraftServer server) {
        BlockPos door = Places.cellDoor(server, this.side(), this.cell, this.superCell);
        if (door != null) {
            setDoor(level, door, true);
        }
        PrisonData data = PrisonData.get(server);
        data.prison(this.side()).free(this.getUUID());
        if (this.getUUID().equals(data.prison(this.side()).boss)) {
            data.prison(this.side()).boss = null;
        }
        data.changed();
        Talk.bubble(level, this, "prigioni.talk.free", 60, 0);
        this.setState(State.RELEASED);
        this.target = Places.busStop(server, this.side());
    }

    private void released(ServerLevel level, MinecraftServer server) {
        if (this.stateAge() == 60) {
            BlockPos door = Places.cellDoor(server, this.side(), this.cell, this.superCell);
            if (door != null) {
                setDoor(level, door, false);
            }
        }
        if (this.target == null) {
            this.target = Places.busStop(server, this.side());
            if (this.target == null) {
                this.discard();
                return;
            }
        }
        if (this.walkTo(this.target, WALK_SPEED, 200)) {
            var c = Places.complex(server);
            if (c == null || this.stateAge() > 20 * 40) {
                this.vanish(level);
                return;
            }
            if (this.action() != WAVE) {
                this.setAction(WAVE);
                this.target = c.point(c.u(this.position()) + (this.random.nextBoolean() ? 40 : -40), 1.0, 1.5);
            } else {
                this.vanish(level);
            }
        }
    }

    /** A spot in the yard with room to stand (a few tries: the yard has lamp posts, benches and machines). */
    private @Nullable Vec3 roomyYardSpot(MinecraftServer server) {
        Vec3 last = null;
        for (int i = 0; i < 8; i++) {
            Vec3 at = Places.yardSpot(server, this.side(), this.random);
            if (at == null) {
                return null;
            }
            Vec3 ok = this.safeSpot(at);
            if (ok != null) {
                return ok;
            }
            last = at;
        }
        return last;
    }

    /** A spot around a point (spread like a crowd) with room to stand; the point itself if no other has room. */
    private Vec3 roomyNear(Vec3 centre, double spread) {
        for (int i = 0; i < 8; i++) {
            Vec3 at = centre.add(this.random.nextGaussian() * spread, 0.0, this.random.nextGaussian() * spread);
            if (this.canStand(at)) {
                return at;
            }
        }
        Vec3 ok = this.safeSpot(centre);
        return ok != null ? ok : centre;
    }

    public void vanish(ServerLevel level) {
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        this.discard();
    }

    public static void setDoor(ServerLevel level, BlockPos door, boolean open) {
        BlockState s = level.getBlockState(door);
        if (s.getBlock() instanceof CellDoorBlock d) {
            d.setOpen(null, level, s, door, open);
        } else if (s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock d) {
            d.setOpen(null, level, s, door, open);
        }
    }

    // ------------------------------------------------------------------ damage

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity by = source.getEntity();
        if (by instanceof Player player) {
            if (player.isCreative() && player.isShiftKeyDown()) {
                return super.hurtServer(level, source, damage);
            }
            // players never kill prisoners: a baton knocks them out, a fist only if they are out of their cells
            boolean baton = player.getMainHandItem().getItem() instanceof com.prigioni.item.BatonItem;
            if (baton || this.isOut() && this.random.nextInt(3) == 0) {
                this.knockOut(baton ? 120 : 70);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.BATON, SoundSource.NEUTRAL, 1.0F, 1.0F);
            }
            this.knockback(0.4, player.getX() - this.getX(), player.getZ() - this.getZ(), source, damage);
            this.needsSync = true;
            return false;
        }
        if (by instanceof Guard || by instanceof Turret || by instanceof Bandit) {
            this.knockOut(100);
            return false;
        }
        if (damage >= this.getHealth() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // a prisoner is money: fire, falls and explosions knock him out, they never kill him (/kill and the void do)
            this.setHealth(Math.max(1.0F, this.getHealth()));
            this.knockOut(100);
            this.hurtTime = 10;
            this.hurtDuration = 10;
            this.needsSync = true;
            return false;
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel sl) {
            PrisonData data = PrisonData.get(sl.getServer());
            data.prison(this.side()).free(this.getUUID());
            data.changed();
        }
        super.die(source);
    }

    @Override
    public boolean isPushable() {
        return this.state() != State.EXERCISE && this.state() != State.MUGSHOT && super.isPushable();
    }

    // ------------------------------------------------------------------ save

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("State", this.state().ordinal());
        out.putInt("Kind", this.kind().ordinal());
        out.putInt("Cell", this.cell);
        out.putBoolean("SuperCell", this.superCell);
        out.putLong("SentenceEnd", this.sentenceEnd);
        out.putBoolean("Paid", this.paid);
        out.putBoolean("Spoon", this.spoon);
        out.putString("Nick", this.nick);
        out.putInt("Lineup", this.lineupSlot);
        out.storeNullable("Escort", UUIDUtil.CODEC, this.escort);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        State s = State.of(in.getIntOr("State", State.IN_CELL.ordinal()));
        // what was in course goes on in a simple way after a restart
        if (s == State.RIDING || s == State.STUNNED || s == State.EXERCISE || s == State.MEAL || s == State.TO_YARD) {
            s = State.TO_CELL;
        }
        this.entityData.set(DATA_STATE, s.ordinal());
        int k = in.getIntOr("Kind", 0);
        this.setKind(k >= 0 && k < Kind.values().length ? Kind.values()[k] : Kind.NORMAL);
        this.cell = in.getIntOr("Cell", -1);
        this.superCell = in.getBooleanOr("SuperCell", false);
        this.sentenceEnd = in.getLongOr("SentenceEnd", 0L);
        this.paid = in.getBooleanOr("Paid", false);
        this.spoon = in.getBooleanOr("Spoon", false);
        this.nick = in.getStringOr("Nick", "");
        this.lineupSlot = in.getIntOr("Lineup", 0);
        this.escort = in.read("Escort", UUIDUtil.CODEC).orElse(null);
    }

    /** For the server's census. */
    public boolean belongsTo(Side side) {
        return this.side() == side;
    }

    @SuppressWarnings("unused")
    private static void touch(ServerPlayer p) {
    }
}
