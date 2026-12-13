package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.net.Net;
import com.naufraghi.quest.Chapters;
import com.naufraghi.quest.Drawings;
import com.naufraghi.quest.QuestBook;
import com.naufraghi.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Old Tobia: twenty years on the island, a peg for the leg the shark took, a crab on his shoulder.
 * He comes out of the trees a minute after the first castaways, plants his board near them and
 * lives around it: he talks in bubbles, asks the group for things (see {@code quest/}), throws the
 * rewards, waves, dances, sleeps sitting by the board at night, hits back with his stick if
 * someone insists on hitting him. Nothing can hurt him.
 */
public class Tobia extends PathfinderMob {
    public static final List<Tobia> SERVER = new CopyOnWriteArrayList<>();
    // what the upper body does over the stance
    public static final int NONE = 0;
    public static final int TALK = 1;
    public static final int WAVE = 2;
    public static final int POINT = 3;
    public static final int THROW = 4;
    public static final int ANGRY = 5;
    public static final int NOD = 6;
    public static final int SAD = 7;
    /** Drawing on a sheet on his knees (a pose of the renderer, no clip of its own). */
    public static final int DRAW = 8;
    /** How long a drawing takes him. */
    private static final int DRAW_TICKS = 260;
    // the whole body
    public static final int STAND = 0;
    public static final int SIT = 1;
    public static final int SLEEP = 2;
    public static final int CHEER = 3;
    /** How many little stories he has ({@code naufraghi.tobia.chat.N}). */
    public static final int CHATS = 14;
    /** How many greetings ({@code naufraghi.tobia.greet.N}). */
    public static final int GREETS = 6;

    private static final EntityDataAccessor<Integer> OVERLAY = SynchedEntityData.defineId(Tobia.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> OVERLAY_TIME = SynchedEntityData.defineId(Tobia.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> STANCE = SynchedEntityData.defineId(Tobia.class, EntityDataSerializers.INT);

    private record Line(String key, int ticks, int overlay, List<String> args, boolean chat) {
    }

    /** Something he is about to throw: the arm starts {@code WIND_UP} ticks before the thing leaves the hand. */
    private static final class Toss {
        final UUID to;
        final ItemStack stack;
        final long at;
        boolean wound;

        Toss(UUID to, ItemStack stack, long at) {
            this.to = to;
            this.stack = stack;
            this.at = at;
        }
    }

    private static final int WIND_UP = 8;

    private final Deque<Line> lines = new ArrayDeque<>();
    /** Things to say as soon as somebody is near. */
    private final Deque<Line> announcements = new ArrayDeque<>();
    private final List<Toss> tosses = new ArrayList<>();
    private final Map<UUID, Long> greeted = new HashMap<>();
    private int talkTicks;
    private int overlayTicks;
    private @Nullable UUID listener;
    private int talkTurn;
    private long cheerUntil;
    private int idleTicks = 60;
    private int sitTicks;
    private int awakeTicks;
    private int hits;
    private long lastHit;
    private boolean arriving;
    private boolean plantPending;
    private int boardMissing;
    private @Nullable UUID arrivingTo;
    private int arriveTicks;
    private boolean registered;

    // stories round the fire
    /** One story an evening, from late afternoon to midnight. */
    private static final long STORY_FROM = 11400L;
    private static final long STORY_TO = 18000L;
    /** A fire this close to the board, with somebody this close to it; who drifts further than {@code STORY_STAY} is not listening any more. */
    private static final int STORY_FIRE = 12;
    private static final double STORY_NEAR = 6.5;
    private static final double STORY_STAY = 11.0;
    /** He sits this far from the fire. */
    private static final double STORY_SEAT = 2.3;
    private @Nullable BlockPos storyFire;
    private @Nullable Vec3 storySeat;
    private int storyIndex;
    /** The next line (-1 while he is still on his way to the fire). */
    private int storyLine = -1;
    private int storyWalk;
    private int storyPause;
    private int storyCheck = 100;
    /** Asked for by command: whatever the hour (for a while). */
    private long storyForced = -1;
    /** The drawing asked for by the command (-1: the next one). */
    private int forcedDrawing = -1;

    // client: blends between the stances
    public float sit;
    public float sitO;
    public float sleep;
    public float sleepO;
    public float cheer;
    public float cheerO;
    /** The overlay being played, the one before it (blended out over a few ticks) and when they changed. */
    public int shownOverlay;
    public int prevOverlay;
    public float prevOverlayAge;
    public int overlaySwitch;
    private float shownAge;

    public Tobia(EntityType<? extends Tobia> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.21)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OVERLAY, NONE);
        builder.define(OVERLAY_TIME, 0L);
        builder.define(STANCE, STAND);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    public int overlay() {
        return this.entityData.get(OVERLAY);
    }

    /** Ticks since the overlay began. */
    public float overlayAge(float partial) {
        return Math.max(0.0F, (float) (this.level().getGameTime() - this.entityData.get(OVERLAY_TIME)) + partial);
    }

    public int stance() {
        return this.entityData.get(STANCE);
    }

    private void setOverlay(int overlay) {
        this.entityData.set(OVERLAY, overlay);
        this.entityData.set(OVERLAY_TIME, this.level().getGameTime());
    }

    private void setStance(int stance) {
        if (this.stance() != stance) {
            this.entityData.set(STANCE, stance);
        }
    }

    // ------------------------------------------------------------------ finding him, making him

    public static @Nullable Tobia find(ServerLevel level) {
        for (Tobia t : SERVER) {
            if (t.isAlive() && t.level() == level) {
                return t;
            }
        }
        return null;
    }

    public static @Nullable Tobia spawn(ServerLevel level, Vec3 at, float yaw) {
        Tobia t = ModEntities.TOBIA.create(level, EntitySpawnReason.EVENT);
        if (t == null) {
            return null;
        }
        t.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        t.yBodyRot = yaw;
        t.yHeadRot = yaw;
        level.addFreshEntity(t);
        if (!SERVER.contains(t)) {
            SERVER.add(t);
            t.registered = true;
        }
        return t;
    }

    /** Called every two seconds: he arrives a minute after the first players, and he is there whenever the camp is. */
    public static void ensure(ServerLevel level, QuestBook book, long now) {
        if (find(level) != null) {
            return;
        }
        BlockPos camp = book.camp();
        if (book.arrived && camp != null) {
            // the camp is loaded and he is not there (killed with a command, lost): he walks back in
            Player near = level.getNearestPlayer(camp.getX() + 0.5, camp.getY(), camp.getZ() + 0.5, 56.0, false);
            if (near != null && level.isLoaded(camp)) {
                Vec3 home = homeSpot(level, camp, book.campYaw);
                spawn(level, home, book.campYaw);
            }
            return;
        }
        if (!book.arrived && now - book.firstSeen < Quests.ARRIVE_AFTER) {
            return;
        }
        List<ServerPlayer> players = new ArrayList<>(level.players());
        players.removeIf(p -> p.isSpectator() || !p.isAlive());
        if (players.isEmpty()) {
            return;
        }
        ServerPlayer p = players.get(level.getRandom().nextInt(players.size()));
        Vec3 at = arrivalSpot(level, p, 16, 26);
        if (at == null) {
            return;
        }
        Tobia t = spawn(level, at, 0.0F);
        if (t != null) {
            t.arriving = true;
            t.arrivingTo = p.getUUID();
            book.arrived = true;
            book.setDirty();
        }
    }

    /** Dry land some way from the player, to walk in from. */
    private static @Nullable Vec3 arrivalSpot(ServerLevel level, Player p, int min, int max) {
        for (int i = 0; i < 40; i++) {
            double a = level.getRandom().nextDouble() * Math.PI * 2.0;
            double d = min + level.getRandom().nextDouble() * (max - min);
            Vec3 at = ground(level, p.getX() + Math.cos(a) * d, p.getZ() + Math.sin(a) * d);
            if (at != null && Math.abs(at.y - p.getY()) < 8.0) {
                return at;
            }
        }
        return null;
    }

    /** The ground at x, z if it is dry and one can stand there. */
    public static @Nullable Vec3 ground(ServerLevel level, double x, double z) {
        BlockPos col = BlockPos.containing(x, 0, z);
        if (!level.isLoaded(col)) {
            return null;
        }
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
        BlockPos below = top.below();
        BlockState floor = level.getBlockState(below);
        if (!floor.getFluidState().isEmpty() || !floor.isFaceSturdy(level, below, net.minecraft.core.Direction.UP)
                || !level.getBlockState(top).getCollisionShape(level, top).isEmpty()
                || !level.getBlockState(top.above()).getCollisionShape(level, top.above()).isEmpty()
                || !level.getFluidState(top).isEmpty()) {
            return null;
        }
        return new Vec3(x, top.getY(), z);
    }

    /** Where he sits: a little in front of the board, to its side. */
    private static Vec3 homeSpot(ServerLevel level, BlockPos camp, float yaw) {
        float r = yaw * Mth.DEG_TO_RAD;
        double fx = -Math.sin(r), fz = Math.cos(r);
        double rx = -Math.cos(r), rz = -Math.sin(r);
        double x = camp.getX() + 0.5 + fx * 1.6 - rx * 2.4;
        double z = camp.getZ() + 0.5 + fz * 1.6 - rz * 2.4;
        Vec3 g = ground(level, x, z);
        return g != null ? g : new Vec3(camp.getX() + 0.5 + fx * 1.2, camp.getY(), camp.getZ() + 0.5 + fz * 1.2);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.sitO = this.sit;
            this.sleepO = this.sleep;
            this.cheerO = this.cheer;
            int st = this.stance();
            // a second to sit down (the clip's length), a little less to get up
            this.sit = st == SIT || st == SLEEP ? Math.min(1.0F, this.sit + 0.05F) : Math.max(0.0F, this.sit - 0.07F);
            this.sleep += ((st == SLEEP ? 1.0F : 0.0F) - this.sleep) * 0.1F;
            this.cheer += ((st == CHEER ? 1.0F : 0.0F) - this.cheer) * 0.25F;
            if (this.overlay() != this.shownOverlay || this.overlayAge(0.0F) + 0.5F < this.shownAge) {
                this.prevOverlay = this.shownOverlay;
                this.prevOverlayAge = this.shownAge;
                this.shownOverlay = this.overlay();
                this.overlaySwitch = this.tickCount;
            }
            this.shownAge = this.overlayAge(0.0F);
        } else if (!this.registered) {
            if (!SERVER.contains(this)) {
                SERVER.add(this);
            }
            this.registered = true;
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        super.remove(reason);
        SERVER.remove(this);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        long now = level.getGameTime();
        QuestBook book = QuestBook.get(level.getServer());
        // only one Tobia: the younger one goes
        for (Tobia other : SERVER) {
            if (other != this && other.isAlive() && other.level() == level && other.getId() < this.getId()) {
                this.discard();
                return;
            }
        }
        this.flushTosses(level, now);
        LivingEntity who = this.listenerEntity(level);
        if (this.overlayTicks > 0 && --this.overlayTicks == 0) {
            this.setOverlay(this.talkTicks > 0 ? TALK : NONE);
        }
        // speaking: he stands still and looks at who he talks to
        if (this.talkTicks > 0) {
            this.talkTicks--;
            this.getNavigation().stop();
            if (who != null) {
                this.getLookControl().setLookAt(who, 30.0F, 30.0F);
            }
            if (this.talkTicks == 0 && this.overlay() == TALK) {
                this.setOverlay(NONE);
            }
            return;
        }
        if (!this.lines.isEmpty()) {
            this.speak(level, this.lines.poll());
            return;
        }
        if (now < this.cheerUntil) {
            this.setStance(CHEER);
            this.getNavigation().stop();
            return;
        }
        if (this.stance() == CHEER) {
            this.setStance(STAND);
        }
        if (this.plantPending) {
            this.plantBoard(level, book);
            return;
        }
        BlockPos camp = book.camp();
        if (this.arriving || camp == null) {
            this.arrive(level, book);
            return;
        }
        this.watchBoard(level, book, camp);
        Vec3 home = homeSpot(level, camp, book.campYaw);
        if (this.position().distanceToSqr(home) > 44.0 * 44.0) {
            this.teleportTo(home.x, home.y, home.z);
            this.getNavigation().stop();
        }
        if (now < this.hideUntil && this.hideFrom != null) {
            this.hiding(level, camp, now);
            return;
        }
        Player near = level.getNearestPlayer(this, 12.0);
        if (near != null && !this.announcements.isEmpty()) {
            this.listener = near.getUUID();
            this.lines.add(this.announcements.poll());
            return;
        }
        long time = level.getOverworldClockTime() % 24000L;
        if (this.story(level, book, camp, time, now)) {
            return;
        }
        boolean night = time > 13300L && time < 23300L;
        if ((night || level.isThundering()) && this.awakeTicks <= 0) {
            this.night(level, home, near);
            return;
        }
        if (this.awakeTicks > 0) {
            this.awakeTicks--;
        }
        if (this.stance() != STAND && !(night && this.awakeTicks > 0)) {
            this.setStance(STAND);
            this.sitTicks = 0;
        }
        this.day(level, camp, near, now);
    }

    private @Nullable LivingEntity listenerEntity(ServerLevel level) {
        if (this.listener != null) {
            Player p = level.getPlayerByUUID(this.listener);
            if (p != null && p.isAlive() && p.distanceToSqr(this) < 24.0 * 24.0) {
                return p;
            }
        }
        return level.getNearestPlayer(this, 10.0);
    }

    private void day(ServerLevel level, BlockPos camp, @Nullable Player near, long now) {
        if (near != null && near.distanceToSqr(this) < 8.0 * 8.0) {
            this.getLookControl().setLookAt(near, 20.0F, 30.0F);
            Long last = this.greeted.get(near.getUUID());
            if (near.distanceToSqr(this) < 6.0 * 6.0 && (last == null || now - last > 20 * 60 * 6 || last > now)) {
                this.greeted.put(near.getUUID(), now);
                this.listener = near.getUUID();
                long tod = level.getOverworldClockTime() % 24000L;
                this.sign(com.naufraghi.tobia.Pictos.greet(this.random, tod > 13000L && tod < 23000L), 60, WAVE);
                return;
            }
        }
        if (--this.idleTicks <= 0 && this.getNavigation().isDone()) {
            this.idleTicks = 160 + this.random.nextInt(320);
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double d = 2.0 + this.random.nextDouble() * 5.5;
            Vec3 g = ground(level, camp.getX() + 0.5 + Math.cos(a) * d, camp.getZ() + 0.5 + Math.sin(a) * d);
            if (g != null && Math.abs(g.y - this.getY()) < 3.5) {
                this.getNavigation().moveTo(g.x, g.y, g.z, 0.85);
            }
        }
    }

    /** By night (and in a storm) he goes to his place by the board, sits, and soon sleeps. */
    private void night(ServerLevel level, Vec3 home, @Nullable Player near) {
        double d = this.position().distanceToSqr(home);
        if (d > 1.6 * 1.6 && this.stance() == STAND) {
            if (this.getNavigation().isDone()) {
                this.getNavigation().moveTo(home.x, home.y, home.z, 0.9);
            }
            if (++this.sitTicks > 600) {
                // cannot get there: sit where he is
                this.sitTicks = 0;
                this.getNavigation().stop();
                this.setStance(SIT);
            }
            return;
        }
        this.getNavigation().stop();
        if (this.stance() == STAND) {
            this.setStance(SIT);
            this.sitTicks = 0;
        }
        this.sitTicks++;
        if (this.stance() == SIT) {
            if (near != null && near.distanceToSqr(this) < 5.0 * 5.0) {
                this.getLookControl().setLookAt(near, 15.0F, 30.0F);
            }
            // nobody sleeps through a storm, not even him
            if (this.sitTicks > 400 && !com.naufraghi.server.Storm.raging(level)) {
                this.setStance(SLEEP);
            }
        } else if (this.stance() == SLEEP && this.sitTicks % 64 == 0) {
            this.playSound(ModSounds.TOBIA_SNORE, 0.8F, 0.95F + this.random.nextFloat() * 0.1F);
        }
    }

    // ------------------------------------------------------------------ arriving

    private void arrive(ServerLevel level, QuestBook book) {
        this.setStance(STAND);
        ServerPlayer target = this.arrivingTo != null ? (ServerPlayer) level.getPlayerByUUID(this.arrivingTo) : null;
        if (target == null || !target.isAlive() || target.isSpectator()) {
            target = (ServerPlayer) level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 96.0, e -> !e.isSpectator());
            this.arrivingTo = target != null ? target.getUUID() : null;
        }
        if (target == null) {
            return;
        }
        this.arriving = true;
        double d = this.distanceTo(target);
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (d > 4.5) {
            this.arriveTicks++;
            if (this.getNavigation().isDone() || this.arriveTicks % 20 == 0) {
                this.getNavigation().moveTo(target, 1.15);
            }
            if (!book.met && this.arriveTicks % 110 == 5) {
                this.listener = target.getUUID();
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.TOBIA_HEY, SoundSource.NEUTRAL, 4.0F, 1.0F);
                this.speak(level, new Line(com.naufraghi.tobia.Signs.KEY, 45, WAVE, List.of(com.naufraghi.tobia.Pictos.hail(this.random)), false));
            }
            if (this.arriveTicks > 20 * 50 || d > 56.0) {
                // lost on the way: he turns up closer
                Vec3 at = arrivalSpot(level, target, 6, 10);
                if (at != null) {
                    this.teleportTo(at.x, at.y, at.z);
                    this.arriveTicks = 0;
                }
            }
            return;
        }
        this.getNavigation().stop();
        this.arriving = false;
        this.arriveTicks = 0;
        this.listener = target.getUUID();
        this.greeted.put(target.getUUID(), level.getGameTime());
        if (!book.met) {
            book.met = true;
            book.setDirty();
            // no words: a big wave, a laugh, and he gets to work
            this.sign(com.naufraghi.tobia.Signs.of(com.naufraghi.tobia.Glyphs.HAND, com.naufraghi.tobia.Glyphs.EXCLAIM,
                    com.naufraghi.tobia.Glyphs.EXCLAIM), 70, WAVE);
            this.sign(com.naufraghi.tobia.Signs.of(com.naufraghi.tobia.Glyphs.GROUP, com.naufraghi.tobia.Glyphs.SMILE), 60, NOD);
            this.plantPending = true;
        } else if (book.camp() == null) {
            // the camp moves: the board goes up again here
            this.sign(com.naufraghi.tobia.Pictos.boardHere(), 60, NOD);
            this.plantPending = true;
        }
    }

    /**
     * His board is gone from the camp: if one of the castaways carries it he goes along (the camp is
     * moving), otherwise after half a minute he plants another one.
     */
    private void watchBoard(ServerLevel level, QuestBook book, BlockPos camp) {
        if (this.tickCount % 40 != 7 || !level.isLoaded(camp)) {
            return;
        }
        if (!level.getEntitiesOfClass(Board.class, new AABB(camp).inflate(48.0, 24.0, 48.0)).isEmpty()) {
            this.boardMissing = 0;
            return;
        }
        for (ServerPlayer p : level.players()) {
            if (p.isAlive() && !p.isSpectator() && p.getInventory().contains(stack -> stack.is(com.naufraghi.item.ModItems.BOARD))) {
                this.boardMissing = 0;
                if (p.distanceToSqr(this) > 6.0 * 6.0) {
                    this.arriving = true;
                    this.arrivingTo = p.getUUID();
                }
                return;
            }
        }
        this.boardMissing += 40;
        if (this.boardMissing > 600) {
            this.boardMissing = 0;
            this.sign(com.naufraghi.tobia.Pictos.boardLost(), 70, SAD);
            this.plantPending = true;
        }
    }

    /**
     * Brings him to a player now (the command): he appears among the trees if he is nowhere, and if his
     * board is not around he plants one there, which moves the camp.
     */
    public static @Nullable Tobia summon(ServerLevel level, QuestBook book, ServerPlayer p) {
        Tobia t = find(level);
        if (t == null) {
            Vec3 at = arrivalSpot(level, p, 16, 26);
            if (at == null) {
                at = arrivalSpot(level, p, 5, 12);
            }
            t = spawn(level, at != null ? at : p.position(), 0.0F);
            if (t == null) {
                return null;
            }
            book.arrived = true;
        } else if (t.distanceToSqr(p) > 12.0 * 12.0) {
            Vec3 at = arrivalSpot(level, p, 5, 9);
            if (at != null) {
                t.teleportTo(at.x, at.y, at.z);
                t.getNavigation().stop();
            }
        }
        if (level.getEntitiesOfClass(Board.class, p.getBoundingBox().inflate(48.0, 24.0, 48.0)).isEmpty()) {
            book.setCamp(null, 0.0F);
            t.plantPending = false;
        }
        t.arriving = true;
        t.arrivingTo = p.getUUID();
        t.arriveTicks = 0;
        book.setDirty();
        return t;
    }

    /** He sets his board down beside him, facing the castaways, and from then on that is the camp. */
    private void plantBoard(ServerLevel level, QuestBook book) {
        Player target = this.listenerEntity(level) instanceof Player p ? p : level.getNearestPlayer(this, 32.0);
        Vec3 look = target != null ? target.position().subtract(this.position()) : this.getLookAngle();
        look = new Vec3(look.x, 0, look.z);
        if (look.lengthSqr() < 1.0E-4) {
            look = new Vec3(0, 0, 1);
        }
        look = look.normalize();
        Vec3 side = new Vec3(-look.z, 0, look.x);
        // a board that is already there (set down by the players) will do
        List<Board> boards = level.getEntitiesOfClass(Board.class, this.getBoundingBox().inflate(48.0, 16.0, 48.0));
        if (!boards.isEmpty()) {
            Board b = boards.get(0);
            book.setCamp(b.blockPosition(), b.getYRot());
            this.plantPending = false;
            this.afterBoard(level, book);
            return;
        }
        double[][] tries = {{2.6, -0.6}, {-2.6, -0.6}, {2.8, -2.0}, {-2.8, -2.0}, {0.0, -3.0}, {3.6, 0.6}, {-3.6, 0.6}, {4.0, -3.0}, {-4.0, -3.0}};
        for (double[] t : tries) {
            Vec3 at = ground(level, this.getX() + side.x * t[0] + look.x * t[1], this.getZ() + side.z * t[0] + look.z * t[1]);
            if (at == null || Math.abs(at.y - this.getY()) > 1.6) {
                continue;
            }
            BlockPos p = BlockPos.containing(at);
            if (!level.getBlockState(p.above(2)).isAir() || !level.getEntitiesOfClass(Structure.class, new AABB(p).inflate(1.2, 1.0, 1.2)).isEmpty()) {
                continue;
            }
            // it faces the player: the structure's forward is (-sin yaw, cos yaw)
            Vec3 to = target != null ? target.position().subtract(at) : look.scale(-1.0);
            float yaw = Math.round((float) (Mth.atan2(-to.x, to.z) * Mth.RAD_TO_DEG) / 90.0F) * 90.0F;
            Vec3 centre = new Vec3(p.getX() + 0.5, at.y, p.getZ() + 0.5);
            Entity e = Structures.create("board", level, centre, yaw);
            if (e != null) {
                book.setCamp(p, yaw);
                level.playSound(null, centre.x, centre.y, centre.z, net.minecraft.sounds.SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.2F, 0.7F);
                this.plantPending = false;
                this.afterBoard(level, book);
                return;
            }
        }
        // no room here: wait for the group to move on a little
        if (this.tickCount % 100 == 0 && target != null) {
            this.getNavigation().moveTo(target, 1.0);
        }
    }

    private void afterBoard(ServerLevel level, QuestBook book) {
        Chapters.init();
        Chapters.Chapter c = Chapters.current(book);
        this.sign(com.naufraghi.tobia.Pictos.board(), 80, POINT);
        this.sign(com.naufraghi.tobia.Pictos.ask(c), 110, TALK);
        Quests.sync(level.getServer());
    }

    // ------------------------------------------------------------------ stories round the fire

    /**
     * In the evening, a fire near the board with somebody beside it: he walks there, sits down and draws
     * something on a sheet of paper, now and then looking up at them, then gives it to whoever sits
     * nearest (see {@link Drawings}). True while he is busy with it.
     */
    private boolean story(ServerLevel level, QuestBook book, BlockPos camp, long time, long now) {
        if (this.storyFire == null) {
            if (--this.storyCheck > 0) {
                return false;
            }
            this.storyCheck = 40;
            boolean forced = this.storyForced >= 0 && now - this.storyForced < 1200 && now >= this.storyForced;
            if (!forced && (!book.met || book.storyDay == com.naufraghi.server.Days.day(level) || time < STORY_FROM || time > STORY_TO
                    || level.isThundering() || com.naufraghi.server.Storm.raging(level))) {
                this.storyCheck = 100;
                return false;
            }
            int drawing = forced && this.forcedDrawing >= 0 ? this.forcedDrawing : Drawings.next(book);
            if (drawing < 0) {
                // nothing left to draw for now
                this.storyCheck = 1200;
                return false;
            }
            BlockPos fire = findFire(level, camp);
            if (fire == null || audience(level, fire, STORY_NEAR).isEmpty()) {
                return false;
            }
            this.storyFire = fire;
            this.storyForced = -1;
            this.forcedDrawing = -1;
            this.storyIndex = drawing;
            this.storyLine = -1;
            this.storyWalk = 0;
            this.storySeat = this.seat(level, fire);
            if (this.stance() != STAND) {
                this.setStance(STAND);
            }
            this.sitTicks = 0;
            this.sign(com.naufraghi.tobia.Pictos.fireside(), 70, WAVE);
            if (Shark.DEBUG) {
                com.naufraghi.Naufraghi.LOGGER.info("[tobia] drawing {} at the fire {}", Drawings.IDS[drawing], fire.toShortString());
            }
            return true;
        }
        BlockPos fire = this.storyFire;
        Vec3 centre = Vec3.atBottomCenterOf(fire);
        boolean lit = burning(level, fire);
        if (this.storyLine < 0) {
            // on his way
            if (!lit || ++this.storyWalk > 600) {
                this.endStory(600);
                return false;
            }
            Vec3 seat = this.storySeat;
            if (seat != null && this.position().distanceToSqr(seat) > 1.2 * 1.2 && this.storyWalk < 400) {
                if (this.getNavigation().isDone()) {
                    this.getNavigation().moveTo(seat.x, seat.y, seat.z, 0.95);
                }
                return true;
            }
            if (this.position().distanceToSqr(centre) > 8.0 * 8.0) {
                // he cannot get there tonight
                this.endStory(1200);
                return false;
            }
            this.getNavigation().stop();
            this.setStance(SIT);
            this.turnTo(centre);
            this.storyLine = 0;
            this.storyPause = 24;
            return true;
        }
        // drawing (storyLine counts the ticks he has spent on it)
        this.getNavigation().stop();
        if (this.stance() != SIT) {
            this.setStance(SIT);
        }
        this.sitTicks = 0;
        List<ServerPlayer> listeners = audience(level, fire, STORY_STAY);
        if (listeners.isEmpty() || !lit) {
            // the same drawing, another evening
            if (!listeners.isEmpty() || level.getNearestPlayer(this, 24.0) != null) {
                this.sign(com.naufraghi.tobia.Pictos.drawingStopped(lit), 90, SAD);
            }
            this.endStory(2400);
            return true;
        }
        if (this.storyPause > 0) {
            this.storyPause--;
            this.getLookControl().setLookAt(centre.x, centre.y + 0.4, centre.z, 20.0F, 30.0F);
            return true;
        }
        int t = this.storyLine;
        if (t == 0 || this.overlay() != DRAW) {
            this.setOverlay(DRAW);
        }
        this.overlayTicks = DRAW_TICKS - t + 6;
        if (t < DRAW_TICKS) {
            this.storyLine++;
            ServerPlayer model = listeners.get((t / 70) % listeners.size());
            if (t % 70 >= 52) {
                // a look up at one of them (or at whatever he is drawing)
                this.listener = model.getUUID();
                this.getLookControl().setLookAt(model, 30.0F, 30.0F);
            } else {
                // down at the paper on his knees
                float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
                this.getLookControl().setLookAt(this.getX() - Math.sin(yaw) * 0.7, this.getY() + 0.35, this.getZ() + Math.cos(yaw) * 0.7, 30.0F, 40.0F);
                if (t % 9 == 0) {
                    level.playSound(null, this.getX(), this.getY() + 0.8, this.getZ(), ModSounds.DRAWING, SoundSource.NEUTRAL, 0.7F,
                            0.85F + this.random.nextFloat() * 0.3F);
                }
            }
            if (t % 50 == 25) {
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.LAVA, centre.x, centre.y + 0.5, centre.z, 1, 0.15, 0.1, 0.15, 0.0);
                level.playSound(null, centre.x, centre.y, centre.z, net.minecraft.sounds.SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1.0F,
                        0.8F + this.random.nextFloat() * 0.3F);
            }
            return true;
        }
        this.finishDrawing(level, book, listeners);
        return true;
    }

    /** By command: he draws (the next one, or the one asked for) as soon as there is a fire with somebody beside it, whatever the hour. */
    public void tellStory(int drawing) {
        this.endStory(0);
        this.forcedDrawing = drawing;
        this.storyForced = this.level().getGameTime();
    }

    private void endStory(int again) {
        this.storyFire = null;
        this.storySeat = null;
        this.storyLine = -1;
        this.storyCheck = again;
        if (this.overlay() == DRAW) {
            this.setOverlay(NONE);
        }
    }

    private void finishDrawing(ServerLevel level, QuestBook book, List<ServerPlayer> listeners) {
        int drawing = this.storyIndex;
        ServerPlayer near = listeners.get(0);
        for (ServerPlayer p : listeners) {
            if (p.distanceToSqr(this) < near.distanceToSqr(this)) {
                near = p;
            }
        }
        this.listener = near.getUUID();
        this.setOverlay(NONE);
        ItemStack paper = Drawings.item(level, book, drawing);
        if (!paper.isEmpty()) {
            // a last look, a nod, and the sheet goes to whoever sits nearest
            this.sign(com.naufraghi.tobia.Pictos.drawingDone(), 50, NOD);
            this.throwTo(near, paper, 30);
        }
        Drawings.give(book, drawing);
        book.storyDay = com.naufraghi.server.Days.day(level);
        book.setDirty();
        Quests.sync(level.getServer());
        level.playSound(null, this.getX(), this.getY() + 0.8, this.getZ(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 1.0F, 0.9F);
        if (Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[tobia] drawing {} given to {} ({} of {})", Drawings.IDS[drawing], near.getScoreboardName(),
                    Drawings.givenCount(book), Drawings.count());
        }
        this.endStory(200);
    }

    /** A burning fire near the board: the nearest lit campfire, else a grill with something on it. */
    private static @Nullable BlockPos findFire(ServerLevel level, BlockPos camp) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(camp.offset(-STORY_FIRE, -4, -STORY_FIRE), camp.offset(STORY_FIRE, 5, STORY_FIRE))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)) {
                double d = p.distSqr(camp);
                if (d < bestD) {
                    bestD = d;
                    best = p.immutable();
                }
            }
        }
        if (best != null) {
            return best;
        }
        for (Grill g : level.getEntitiesOfClass(Grill.class, new AABB(camp).inflate(STORY_FIRE, 5.0, STORY_FIRE), Grill::burning)) {
            return g.blockPosition();
        }
        return null;
    }

    private static boolean burning(ServerLevel level, BlockPos fire) {
        BlockState s = level.getBlockState(fire);
        if (s.getBlock() instanceof CampfireBlock) {
            return s.getValue(CampfireBlock.LIT);
        }
        return !level.getEntitiesOfClass(Grill.class, new AABB(fire).inflate(1.5), Grill::burning).isEmpty();
    }

    private static List<ServerPlayer> audience(ServerLevel level, BlockPos fire, double range) {
        List<ServerPlayer> out = new ArrayList<>();
        Vec3 c = Vec3.atBottomCenterOf(fire);
        for (ServerPlayer p : level.players()) {
            if (p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(c) < range * range) {
                out.add(p);
            }
        }
        return out;
    }

    /** A dry place to sit by the fire: on his side of it if he can, else wherever there is room. */
    private @Nullable Vec3 seat(ServerLevel level, BlockPos fire) {
        Vec3 c = Vec3.atBottomCenterOf(fire);
        double base = Math.atan2(this.getZ() - c.z, this.getX() - c.x);
        for (int i = 0; i < 12; i++) {
            double a = base + ((i + 1) / 2) * (i % 2 == 0 ? 1 : -1) * Math.PI / 6.0;
            Vec3 g = ground(level, c.x + Math.cos(a) * STORY_SEAT, c.z + Math.sin(a) * STORY_SEAT);
            if (g != null && Math.abs(g.y - c.y) < 1.6) {
                return g;
            }
        }
        return null;
    }

    private void turnTo(Vec3 at) {
        float yaw = (float) (Mth.atan2(at.z - this.getZ(), at.x - this.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    // ------------------------------------------------------------------ talking

    /** A line in a bubble (queued after the ones he is saying). */
    public void say(String key, int ticks, int overlay, String... args) {
        boolean chat = key.contains(".ask.") || key.contains(".done.") || key.contains(".daily.") || key.contains(".intro.")
                || key.contains(".event.") || key.contains(".ship.") || key.contains(".storm.") || key.equals("naufraghi.tobia.board")
                || key.startsWith("naufraghi.story.");
        this.lines.add(new Line(key, ticks, overlay, List.of(args), chat));
        while (this.lines.size() > 6) {
            this.lines.poll();
        }
    }

    /** A bubble of pictograms (see {@link com.naufraghi.tobia.Signs}), after the ones he is showing. He does not talk. */
    public void sign(String signs, int ticks, int overlay) {
        this.lines.add(new Line(com.naufraghi.tobia.Signs.KEY, ticks, overlay, List.of(signs), false));
        while (this.lines.size() > 6) {
            this.lines.poll();
        }
    }

    /** Pictograms he will show as soon as somebody is near. */
    public void announceSign(String signs, int ticks, int overlay) {
        this.announcements.add(new Line(com.naufraghi.tobia.Signs.KEY, ticks, overlay, List.of(signs), false));
        while (this.announcements.size() > 4) {
            this.announcements.poll();
        }
    }

    /** Something he will say as soon as somebody is within earshot. */
    public void announce(String key, int ticks, String... args) {
        this.announcements.add(new Line(key, ticks, TALK, List.of(args), true));
        while (this.announcements.size() > 4) {
            this.announcements.poll();
        }
    }

    public void listenTo(Player player) {
        this.listener = player.getUUID();
    }

    public int nextTalk() {
        return this.talkTurn++;
    }

    public void cheer(int ticks) {
        this.cheerUntil = this.level().getGameTime() + ticks;
        this.playSound(ModSounds.TOBIA_CHEER, 1.2F, 1.0F);
    }

    // ------------------------------------------------------------------ hiding (the pirates)
    private long hideUntil;
    private @Nullable Vec3 hideFrom;
    private @Nullable Vec3 hideSpot;

    /**
     * Something he does not want to be seen by is out there (his old crew): for a while he keeps away from
     * the shore, crouched in the bushes behind the camp, watching.
     */
    public void hide(Vec3 from, int ticks) {
        this.hideFrom = from;
        this.hideSpot = null;
        this.hideUntil = this.level().getGameTime() + ticks;
    }

    public void stopHiding() {
        this.hideUntil = 0;
        this.hideFrom = null;
    }

    public boolean hidingNow() {
        return this.hideFrom != null && this.level().getGameTime() < this.hideUntil;
    }

    private void hiding(ServerLevel level, BlockPos camp, long now) {
        Vec3 from = this.hideFrom;
        if (from == null) {
            return;
        }
        if (this.hideSpot == null) {
            // inland, away from the ship: the first dry ground he finds
            Vec3 away = new Vec3(camp.getX() + 0.5 - from.x, 0, camp.getZ() + 0.5 - from.z).normalize();
            for (double d = 16.0; d >= 4.0 && this.hideSpot == null; d -= 2.0) {
                for (int k = 0; k < 5 && this.hideSpot == null; k++) {
                    Vec3 dir = away.yRot((float) ((k - 2) * 0.35));
                    Vec3 g = ground(level, camp.getX() + 0.5 + dir.x * d, camp.getZ() + 0.5 + dir.z * d);
                    if (g != null && !level.getFluidState(BlockPos.containing(g)).isSource()) {
                        this.hideSpot = g;
                    }
                }
            }
            if (this.hideSpot == null) {
                this.hideSpot = this.position();
            }
        }
        Vec3 spot = this.hideSpot;
        if (this.position().distanceToSqr(spot) > 1.5 * 1.5) {
            if (this.stance() != STAND) {
                this.setStance(STAND);
            }
            if (this.getNavigation().isDone() || now % 40 == 0) {
                this.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.1);
            }
            return;
        }
        this.getNavigation().stop();
        if (this.stance() != SIT) {
            this.setStance(SIT);
        }
        // he keeps an eye on them
        this.getLookControl().setLookAt(from.x, from.y + 4.0, from.z, 10.0F, 20.0F);
    }

    /** Points at something for a few seconds (the ship!). */
    public void pointAt(Vec3 at, int ticks) {
        this.getLookControl().setLookAt(at.x, at.y, at.z, 60.0F, 30.0F);
        double dx = at.x - this.getX(), dz = at.z - this.getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.setOverlay(POINT);
        this.overlayTicks = ticks;
    }

    /** Somebody blew the conch horn: he answers with his whistle. */
    public void whistleBack(Player player) {
        if (this.stance() == SLEEP) {
            return;
        }
        this.listener = player.getUUID();
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.TOBIA_WHISTLE, SoundSource.NEUTRAL, 5.0F, 1.0F);
        if (!this.speaking()) {
            this.sign(com.naufraghi.tobia.Pictos.horn(), 50, WAVE);
        }
    }

    private void speak(ServerLevel level, Line l) {
        if (this.stance() == SLEEP) {
            this.setStance(SIT);
            this.sitTicks = 0;
        }
        if (Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[tobia] says {} {} at {}", l.key, l.args, this.blockPosition().toShortString());
        }
        Net.sendNear(level, this.position(), 48.0, new Net.Bubble(this.getId(), l.key, l.args, l.ticks, l.chat));
        this.talkTicks = l.ticks + 8;
        int overlay = l.overlay == NONE ? TALK : l.overlay;
        this.setOverlay(overlay);
        this.overlayTicks = overlay == TALK ? 0 : Math.min(l.ticks, overlay == POINT ? l.ticks : 38);
        if (overlay == ANGRY) {
            this.playSound(ModSounds.TOBIA_ANGRY, 1.0F, 1.0F);
        } else if (overlay == SAD) {
            this.playSound(ModSounds.TOBIA_SAD, 1.0F, 1.0F);
        } else if (com.naufraghi.tobia.Signs.KEY.equals(l.key)) {
            // no words: a call, a grunt of approval, now and then a "hmm"
            if (overlay == WAVE || overlay == POINT) {
                this.playSound(ModSounds.TOBIA_HEY, 1.0F, 0.95F + this.random.nextFloat() * 0.1F);
            } else if (overlay == NOD || this.random.nextInt(3) == 0) {
                this.playSound(ModSounds.TOBIA_HMM, 0.9F, 0.92F + this.random.nextFloat() * 0.16F);
            }
        }
    }

    public boolean speaking() {
        return this.talkTicks > 0 || !this.lines.isEmpty();
    }

    // ------------------------------------------------------------------ rewards

    /** He throws this to the player in {@code delay} ticks. */
    public void throwTo(ServerPlayer player, ItemStack stack, int delay) {
        this.tosses.add(new Toss(player.getUUID(), stack.copy(), this.level().getGameTime() + delay));
    }

    private void flushTosses(ServerLevel level, long now) {
        for (Iterator<Toss> it = this.tosses.iterator(); it.hasNext(); ) {
            Toss t = it.next();
            boolean stale = t.at - now >= 400;
            if (now < t.at - WIND_UP && !stale) {
                continue;
            }
            Player p = level.getPlayerByUUID(t.to);
            boolean near = p != null && p.distanceToSqr(this) < 40.0 * 40.0;
            if (!t.wound) {
                // the arm goes back: the thing leaves the hand eight ticks later
                t.wound = true;
                this.setOverlay(THROW);
                this.overlayTicks = 16;
                if (near) {
                    this.getLookControl().setLookAt(p, 60.0F, 30.0F);
                }
            }
            if (now < t.at && !stale) {
                continue;
            }
            it.remove();
            // from the palm of his free hand (the left), where the toss lets go
            float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);
            double lx = Math.cos(yaw), lz = Math.sin(yaw);
            boolean seated = this.stance() != STAND && this.stance() != CHEER;
            Vec3 from = this.position().add(lx * 0.47 + fx * 0.86, seated ? 0.87 : 1.45, lz * 0.47 + fz * 0.86);
            if (!level.getBlockState(BlockPos.containing(from)).getCollisionShape(level, BlockPos.containing(from)).isEmpty()) {
                from = this.position().add(0.0, seated ? 0.9 : 1.35, 0.0);
            }
            Vec3 v = near ? tossVelocity(from, p.position()) : new Vec3(0, 0.25, 0);
            ItemEntity e = new ItemEntity(level, from.x, from.y, from.z, t.stack, v.x, v.y, v.z);
            e.setPickUpDelay(12);
            level.addFreshEntity(e);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), net.minecraft.sounds.SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.7F, 0.8F);
        }
    }

    /**
     * A lob that comes down at the feet. A thrown item falls 0.04 a tick and keeps 98% of its speed each
     * tick in the air; on the sand it keeps 59% a tick and slides a little. How high it goes decides how
     * long it flies, and in that time the distance it covers is the speed times the distance a speed of 1
     * covers: so the speed is the distance over that. (The old fixed throw fell short beyond 7 blocks and
     * never went further than 11: rewards thrown from afar landed on the sand in front of Tobia.)
     */
    static Vec3 tossVelocity(Vec3 from, Vec3 feet) {
        Vec3 d = feet.subtract(from);
        double h = Math.sqrt(d.x * d.x + d.z * d.z);
        if (h < 0.4) {
            return new Vec3(0.0, 0.25, 0.0);
        }
        double vy = 0.3 + Math.min(0.3, h * 0.012) + Math.max(0.0, d.y) * 0.08;
        double y = 0.0, sy = vy, sx = 1.0, reach = 0.0;
        for (int t = 0; t < 200; t++) {
            sy -= 0.04;
            y += sy;
            reach += sx;
            if (sy < 0.0 && y <= d.y) {
                break;
            }
            sx *= 0.98;
            sy *= 0.98;
        }
        // the slide once it lands
        reach += sx * 0.588 / (1.0 - 0.588);
        double speed = (h - 0.4) / reach;
        return new Vec3(d.x / h * speed, vy, d.z / h * speed);
    }

    /** No further than the beard allows (the body turns the rest of the way). */
    @Override
    public int getMaxHeadYRot() {
        return 40;
    }

    // ------------------------------------------------------------------ players

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        if (this.stance() == SLEEP) {
            this.setStance(SIT);
            this.sitTicks = 0;
            this.awakeTicks = 600;
            this.listener = sp.getUUID();
            this.sign(com.naufraghi.tobia.Pictos.woken(), 50, NONE);
            return InteractionResult.SUCCESS;
        }
        this.awakeTicks = Math.max(this.awakeTicks, 300);
        if (!Quests.interact(sp, sp.getItemInHand(hand), this, this.position())) {
            if (this.speaking() && this.lines.size() > 1) {
                return InteractionResult.SUCCESS;
            }
            Quests.talk(sp, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (source.getEntity() instanceof ServerPlayer p) {
            long now = level.getGameTime();
            if (now - this.lastHit > 240 || this.lastHit > now) {
                this.hits = 0;
            }
            if (now - this.lastHit < 8) {
                return false;
            }
            this.lastHit = now;
            this.hits++;
            this.listener = p.getUUID();
            this.awakeTicks = 400;
            if (this.stance() != STAND) {
                this.setStance(STAND);
            }
            this.lines.clear();
            if (this.hits >= 3) {
                this.hits = 0;
                this.sign(com.naufraghi.tobia.Pictos.hit(2), 60, ANGRY);
                // a rap of the stick: half a heart and a good shove
                Vec3 d = p.position().subtract(this.position());
                d = new Vec3(d.x, 0, d.z);
                d = d.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : d.normalize();
                p.hurtServer(level, this.damageSources().mobAttack(this), 1.0F);
                p.push(d.x * 0.55, 0.4, d.z * 0.55);
                p.needsSync = true;
                level.playSound(null, p.getX(), p.getY(), p.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 1.0F, 0.8F);
            } else {
                this.playSound(ModSounds.TOBIA_OUCH, 1.0F, 1.0F);
                this.sign(com.naufraghi.tobia.Pictos.hit(this.hits - 1), 50, this.hits == 2 ? ANGRY : NONE);
            }
        }
        return false;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !(source.getEntity() instanceof Player);
    }

    // ------------------------------------------------------------------ the rest

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageMultiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if ((this.tickCount / 7) % 2 == 0) {
            this.playSound(ModSounds.PEG_STEP, 0.5F, 0.9F + this.random.nextFloat() * 0.2F);
        } else {
            super.playStepSound(pos, state);
        }
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.stance() == SLEEP || this.speaking() ? null : ModSounds.TOBIA_HMM;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 900;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.TOBIA_OUCH;
    }

    @Override
    public boolean isInWater() {
        return super.isInWater();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Arriving", this.arriving);
        output.putBoolean("PlantPending", this.plantPending);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.arriving = input.getBooleanOr("Arriving", false);
        this.plantPending = input.getBooleanOr("PlantPending", false);
    }

    /** Water under the feet (he stays out of it). */
    public static boolean wet(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER);
    }
}
