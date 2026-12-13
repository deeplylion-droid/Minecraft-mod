package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.block.BananaPlantBlock;
import com.naufraghi.block.HangingCoconutBlock;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.item.ModItems;
import com.naufraghi.server.ModRules;
import com.naufraghi.shell.ShellKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The island monkey. Wild, it lives round the palms: it steals what you hold (food first, the straw
 * hat, anything else now and then), runs up the nearest palm and laughs at you from the top; hit it
 * and the whole band pelts you with coconuts; a banana buys back what it took. Fed bananas it
 * becomes a friend: it follows you, rides on your shoulder, shakes the coconuts down, brings little
 * presents, wears a hat, and with a stick it goes and robs your friends for you.
 */
public class Monkey extends PathfinderMob {
    // what it is doing (synced: the client picks the animation from it)
    public static final int IDLE = 0;
    public static final int SIT = 1;
    public static final int SNEAK = 2;
    public static final int FLEE = 3;
    public static final int LAUGH = 4;
    public static final int EAT = 5;
    public static final int ANGRY = 6;
    public static final int SLEEP = 7;
    public static final int PERCH = 8;
    public static final int CLIMB = 9;
    // one-shot gestures
    public static final int ACT_NONE = 0;
    public static final int ACT_THROW = 1;
    public static final int ACT_STEAL = 2;

    /** Navigation speeds: blocks a second are about 43 x (0.3 x modifier) squared. */
    private static final double WALK = 0.72;
    private static final double TROT = 0.9;
    private static final double SNEAK_SPEED = 1.0;
    private static final double RUN = 1.15;
    /** Up and down a trunk (blocks a tick). */
    private static final double CLIMB_SPEED = 0.28;
    private static final int EAT_TICKS = 50;
    private static final int LAUGH_TICKS = 45;
    /** The coconut leaves the hand this long into the throw. */
    private static final int THROW_RELEASE = 7;
    private static final int ANGRY_TICKS = 400;
    /** How far it looks for a palm to run up. */
    private static final int PALM_RANGE = 16;
    /** How loud its calls are (2.1: the players could not stand them: half of what they were). */
    private static final float CALL = 0.45F;
    /** On the shoulder of its owner: to the right, up (standing and crouching), forward. */
    public static final double PERCH_SIDE = 0.37;
    public static final double PERCH_UP = 1.40;
    public static final double PERCH_UP_CROUCH = 1.14;
    public static final double PERCH_FORWARD = -0.03;

    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(Monkey.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> HELD = SynchedEntityData.defineId(Monkey.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> HAT = SynchedEntityData.defineId(Monkey.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> TAME = SynchedEntityData.defineId(Monkey.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(Monkey.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ACT_TIME = SynchedEntityData.defineId(Monkey.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> PERCH_ON = SynchedEntityData.defineId(Monkey.class, EntityDataSerializers.INT);

    private @Nullable UUID owner;
    /** Who it is robbing, running from or angry at. */
    private @Nullable UUID victim;
    private @Nullable UUID fedBy;
    private @Nullable BlockPos home;
    private ItemStack hat = ItemStack.EMPTY;
    private int modeTicks;
    /** A newcomer waits two to five minutes before it even thinks of stealing. */
    private int stealCooldown = 2400 + (int) (Math.random() * 3600);
    /** Made by /naufraghi scimmia: its first theft ignores the thieves' rule. */
    private boolean provoked;
    private int holdTicks;
    private int angryTicks;
    private int throwIn;
    private int releaseIn = -1;
    private int wanderIn;
    private int sitFor;
    private int scanIn;
    private int foodCooldown;
    private int bananas;
    private boolean stay;
    private boolean gifting;
    private long giftAt;
    private long mischiefUntil;
    private @Nullable ItemEntity snack;
    private @Nullable BlockPos plant;
    // the palm: the way up (foot of the trunk first, the frond it sits on last)
    private @Nullable List<Vec3> route;
    private int routeAt;
    private int routeDir;
    private boolean inTree;
    private boolean toTree;
    private int treeTicks;
    private float climbYaw;
    // on the shoulder
    private boolean ownerDown;
    private int lastTap = -100;
    private int shakeIn;

    // client: blends for the animations
    public float sit;
    public float sitO;
    public float sleep;
    public float sleepO;
    public float laugh;
    public float laughO;
    public float eat;
    public float eatO;
    public float climb;
    public float climbO;
    public float hold;
    public float holdO;
    public float air;
    public float airO;

    public Monkey(EntityType<? extends Monkey> type, Level level) {
        super(type, level);
        this.xpReward = 1;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, IDLE);
        builder.define(HELD, ItemStack.EMPTY);
        builder.define(HAT, false);
        builder.define(TAME, false);
        builder.define(ACT, ACT_NONE);
        builder.define(ACT_TIME, 0L);
        builder.define(PERCH_ON, -1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    public int mode() {
        return this.entityData.get(MODE);
    }

    public ItemStack held() {
        return this.entityData.get(HELD);
    }

    public boolean hasHat() {
        return this.entityData.get(HAT);
    }

    public boolean isTame() {
        return this.entityData.get(TAME);
    }

    public int act() {
        return this.entityData.get(ACT);
    }

    /** Ticks since the gesture began. */
    public float actAge(float partial) {
        return Math.max(0.0F, (float) (this.level().getGameTime() - this.entityData.get(ACT_TIME)) + partial);
    }

    /** The id of the player whose shoulder it rides, or -1. */
    public int perchedOn() {
        return this.entityData.get(PERCH_ON);
    }

    public @Nullable UUID ownerId() {
        return this.owner;
    }

    private void setMode(int mode) {
        if (this.mode() != mode) {
            if (Shark.DEBUG && !this.level().isClientSide()) {
                com.naufraghi.Naufraghi.LOGGER.info("[monkey] {} {} -> {} at {} held {} tame {}", this.getId(), this.mode(), mode,
                        this.blockPosition().toShortString(), this.held(), this.isTame());
            }
            this.entityData.set(MODE, mode);
        }
        this.modeTicks = 0;
    }

    private void setHeld(ItemStack stack) {
        this.entityData.set(HELD, stack);
    }

    private void act(int act) {
        this.entityData.set(ACT, act);
        this.entityData.set(ACT_TIME, this.level().getGameTime());
    }

    private static boolean isFood(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.FOOD);
    }

    private @Nullable LivingEntity victim(ServerLevel level) {
        return this.victim != null && level.getEntity(this.victim) instanceof LivingEntity l && l.isAlive() ? l : null;
    }

    private @Nullable ServerPlayer owner(ServerLevel level) {
        return this.owner != null && level.getPlayerByUUID(this.owner) instanceof ServerPlayer p && p.isAlive() ? p : null;
    }

    /** The point on a player's shoulder where it sits. */
    public static Vec3 perchPoint(double x, double y, double z, float bodyYaw, boolean crouching) {
        float a = bodyYaw * Mth.DEG_TO_RAD;
        double rx = -Mth.cos(a);
        double rz = -Mth.sin(a);
        double fx = -Mth.sin(a);
        double fz = Mth.cos(a);
        return new Vec3(x + rx * PERCH_SIDE + fx * PERCH_FORWARD, y + (crouching ? PERCH_UP_CROUCH : PERCH_UP), z + rz * PERCH_SIDE + fz * PERCH_FORWARD);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            int mode = this.mode();
            this.sitO = this.sit;
            this.sleepO = this.sleep;
            this.laughO = this.laugh;
            this.eatO = this.eat;
            this.climbO = this.climb;
            this.holdO = this.hold;
            boolean sitting = mode == SIT || mode == SLEEP || mode == PERCH || mode == EAT;
            this.sit += ((sitting ? 1.0F : 0.0F) - this.sit) * 0.22F;
            this.sleep += ((mode == SLEEP ? 1.0F : 0.0F) - this.sleep) * 0.1F;
            this.laugh += ((mode == LAUGH ? 1.0F : 0.0F) - this.laugh) * 0.3F;
            this.eat += ((mode == EAT ? 1.0F : 0.0F) - this.eat) * 0.3F;
            this.climb += ((mode == CLIMB ? 1.0F : 0.0F) - this.climb) * 0.35F;
            this.hold += ((!this.held().isEmpty() && mode != EAT ? 1.0F : 0.0F) - this.hold) * 0.3F;
            this.airO = this.air;
            boolean flying = !this.onGround() && !this.isInWater() && mode != CLIMB && this.perchedOn() < 0;
            this.air += ((flying ? 1.0F : 0.0F) - this.air) * 0.4F;
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.modeTicks++;
        if (this.stealCooldown > 0) {
            this.stealCooldown--;
        }
        if (this.foodCooldown > 0) {
            this.foodCooldown--;
        }
        if (this.releaseIn >= 0 && --this.releaseIn < 0) {
            this.release(level);
        }
        if (this.home == null) {
            this.home = this.blockPosition();
        }
        if (this.perchedOn() >= 0) {
            this.perchStep(level);
            return;
        }
        if (this.mode() == CLIMB) {
            this.climbStep();
            return;
        }
        if (this.inTree && this.tickCount % 20 == 0 && !level.getBlockState(this.blockPosition().below()).is(ModBlocks.PALM_LEAVES)
                && !level.getBlockState(this.blockPosition()).is(ModBlocks.PALM_LEAVES)) {
            // knocked off, or the palm is gone
            this.inTree = false;
            this.route = null;
        }
        if (this.mode() == EAT) {
            this.eatStep(level);
            return;
        }
        if (this.isTame()) {
            this.tameStep(level);
        } else {
            this.wildStep(level);
        }
    }

    // ------------------------------------------------------------------ wild

    private void wildStep(ServerLevel level) {
        int mode = this.mode();
        LivingEntity v = this.victim(level);
        switch (mode) {
            case ANGRY -> {
                this.angryStep(level, v);
                return;
            }
            case SNEAK -> {
                this.sneakStep(level, v);
                return;
            }
            case FLEE -> {
                this.fleeStep(level, v);
                return;
            }
            case LAUGH -> {
                this.laughStep(level, v);
                return;
            }
            default -> {
            }
        }
        ItemStack held = this.held();
        if (!held.isEmpty()) {
            if (isFood(held)) {
                this.setMode(EAT);
                return;
            }
            // a banana thrown its way buys the loot back
            if (this.tickCount % 20 == 5 && this.bribe(level)) {
                return;
            }
            if (--this.holdTicks <= 0) {
                this.dropLoot(level);
                this.playSound(ModSounds.MONKEY_CHATTER, CALL, 0.9F);
            } else if (!this.inTree && v != null && this.distanceToSqr(v) < 36.0) {
                this.setMode(FLEE);
                return;
            }
        } else if (this.hasHat() && this.tickCount % 20 == 5 && this.bribe(level)) {
            return;
        }
        boolean night = level.isDarkOutside();
        if (night && held.isEmpty()) {
            if (!this.inTree && !this.toTree && this.tickCount % 200 == 7 && this.findPalm(level, null)) {
                this.toTree = true;
                this.treeTicks = 0;
            }
            if (this.toTree) {
                this.approachPalm(level);
                return;
            }
            if (mode != SLEEP) {
                this.getNavigation().stop();
                this.setMode(SLEEP);
            }
            return;
        }
        if (mode == SLEEP) {
            this.setMode(IDLE);
        }
        // thieving
        // (2.1) rarely: one try every few seconds, one in three, and only when no animal has stolen lately
        if (held.isEmpty() && this.stealCooldown == 0 && this.tickCount % 100 == 3 && level.getGameRules().get(ModRules.MONKEYS)
                && (this.provoked || Thieves.open(level))) {
            Player mark = this.provoked || this.random.nextInt(3) == 0 ? this.mark(level, null, 10.0, true) : null;
            if (mark != null) {
                this.victim = mark.getUUID();
                this.toTree = false;
                if (this.inTree) {
                    this.startClimb(-1);
                } else {
                    this.setMode(SNEAK);
                }
                return;
            }
            this.stealCooldown = 600;
        }
        // bananas: thrown on the ground, ripe on the plant
        if (held.isEmpty() && this.snack == null && this.plant == null && --this.scanIn <= 0) {
            this.scanIn = 40;
            this.forage(level);
        }
        if (this.snackStep(level)) {
            return;
        }
        if (this.toTree) {
            this.approachPalm(level);
            return;
        }
        if (this.inTree) {
            // up in the palm: it sits there for a while, then comes down
            if (this.mode() != SIT) {
                this.setMode(SIT);
            }
            if (++this.treeTicks > this.sitFor) {
                this.startClimb(-1);
            }
            return;
        }
        this.wander(level, this.home, 20.0, true);
    }

    /** Goes to a thrown banana or a ripe plant and eats. True while it is busy with that. */
    private boolean snackStep(ServerLevel level) {
        if (this.snack != null) {
            if (!this.snack.isAlive() || this.snack.getItem().isEmpty()) {
                this.snack = null;
            } else {
                if (this.inTree) {
                    this.startClimb(-1);
                    return true;
                }
                if (this.distanceToSqr(this.snack) < 1.7 * 1.7) {
                    ItemStack one = this.snack.getItem().split(1);
                    if (this.snack.getItem().isEmpty()) {
                        this.snack.discard();
                    }
                    this.fedBy = this.snack.getOwner() instanceof Player p ? p.getUUID() : null;
                    if (this.fedBy == null) {
                        this.foodCooldown = 400;
                    }
                    this.snack = null;
                    this.calm();
                    this.setHeld(one);
                    this.setMode(EAT);
                } else if (this.tickCount % 10 == 0) {
                    this.setMode(IDLE);
                    this.getNavigation().moveTo(this.snack, TROT);
                }
                return true;
            }
        }
        if (this.plant != null) {
            BlockState state = level.getBlockState(this.plant);
            if (!state.is(ModBlocks.BANANA_PLANT) || state.getValue(BananaPlantBlock.AGE) < 3) {
                this.plant = null;
            } else {
                if (this.inTree) {
                    this.startClimb(-1);
                    return true;
                }
                Vec3 c = Vec3.atBottomCenterOf(this.plant);
                if (this.position().distanceToSqr(c) < 2.3 * 2.3) {
                    BananaPlantBlock.pick(level, this.plant, state, null);
                    this.plant = null;
                    this.foodCooldown = 900;
                    this.setHeld(new ItemStack(ModItems.BANANA));
                    this.setMode(EAT);
                } else if (this.tickCount % 10 == 0) {
                    this.setMode(IDLE);
                    this.getNavigation().moveTo(c.x, c.y, c.z, WALK);
                }
                return true;
            }
        }
        return false;
    }

    private void forage(ServerLevel level) {
        ItemEntity best = null;
        double bestD = 100.0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(10.0, 12.0, 10.0),
                i -> i.getItem().is(ModItems.BANANA) && i.onGround())) {
            // its own finds only now and then; a banana a player threw, always
            boolean thrown = item.getOwner() instanceof Player;
            if (!thrown && (this.foodCooldown > 0 || this.isTame())) {
                continue;
            }
            double d = item.distanceToSqr(this) * (thrown ? 0.5 : 1.0);
            if (d < bestD) {
                bestD = d;
                best = item;
            }
        }
        if (best != null) {
            this.snack = best;
            return;
        }
        if (this.foodCooldown > 0 || this.isTame() || this.inTree) {
            return;
        }
        BlockPos me = this.blockPosition();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                for (int dy = -2; dy <= 3; dy++) {
                    p.set(me.getX() + dx, me.getY() + dy, me.getZ() + dz);
                    BlockState s = level.getBlockState(p);
                    if (s.is(ModBlocks.BANANA_PLANT) && s.getValue(BananaPlantBlock.AGE) == 3) {
                        this.plant = p.immutable();
                        return;
                    }
                }
            }
        }
    }

    /** A banana a player threw nearby while it holds loot (or wears a stolen hat): it lets everything go and comes for it. */
    private boolean bribe(ServerLevel level) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(12.0, 16.0, 12.0),
                i -> i.getItem().is(ModItems.BANANA) && i.onGround() && i.getOwner() instanceof Player)) {
            this.dropLoot(level);
            this.playSound(ModSounds.MONKEY_CHATTER, CALL, 1.2F);
            this.snack = item;
            this.victim = null;
            return true;
        }
        return false;
    }

    private void wander(ServerLevel level, @Nullable BlockPos centre, double radius, boolean palms) {
        int mode = this.mode();
        if (mode == SIT) {
            if (this.modeTicks > this.sitFor) {
                this.setMode(IDLE);
            }
            return;
        }
        if (mode != IDLE) {
            this.setMode(IDLE);
        }
        if (!this.getNavigation().isDone() || --this.wanderIn > 0) {
            return;
        }
        int pick = this.random.nextInt(4);
        if (pick == 0) {
            this.setMode(SIT);
            this.sitFor = 100 + this.random.nextInt(200);
            this.wanderIn = 20;
            return;
        }
        if (pick == 1 && palms && this.findPalm(level, null)) {
            // up a palm for a rest
            this.toTree = true;
            this.treeTicks = 0;
            this.sitFor = 400 + this.random.nextInt(800);
            return;
        }
        Vec3 to = centre != null && this.blockPosition().distSqr(centre) > radius * radius
                ? LandRandomPos.getPosTowards(this, 10, 5, Vec3.atBottomCenterOf(centre))
                : LandRandomPos.getPos(this, 8, 4);
        if (to != null) {
            this.getNavigation().moveTo(to.x, to.y, to.z, WALK);
        }
        this.wanderIn = 60 + this.random.nextInt(140);
    }

    // ------------------------------------------------------------------ stealing

    /** What it would take from this player: 0 nothing, 1 the main hand, 2 the other hand, 3 the hat. */
    private int loot(Player p, boolean picky) {
        if (isFood(p.getMainHandItem())) {
            return 1;
        }
        if (isFood(p.getOffhandItem())) {
            return 2;
        }
        if (!this.hasHat() && p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.STRAW_HAT)) {
            return 3;
        }
        // anything else: the wild ones only now and then (decided per monkey and per minute, so it does not flicker)
        if (!p.getMainHandItem().isEmpty() && (!picky || Math.floorMod(this.getId() + (int) (this.level().getGameTime() / 1200L), 3) == 0)) {
            return 1;
        }
        return 0;
    }

    private @Nullable Player mark(ServerLevel level, @Nullable UUID except, double range, boolean wild) {
        Player best = null;
        double bestD = range * range;
        long now = level.getGameTime();
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive() || p.getUUID().equals(except) || p.isSleeping()) {
                continue;
            }
            if (wild && !this.provoked && !Thieves.mayRob(level, p)) {
                continue;
            }
            double d = p.distanceToSqr(this);
            if (d < bestD && this.loot(p, wild) != 0) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    private void sneakStep(ServerLevel level, @Nullable LivingEntity v) {
        boolean wild = !this.isTame();
        if (!(v instanceof Player p) || p.isCreative() || p.isSpectator() || this.distanceToSqr(p) > 30.0 * 30.0 || this.modeTicks > 400
                || this.loot(p, false) == 0) {
            this.victim = null;
            this.stealCooldown = 300;
            this.mischiefUntil = 0L;
            this.setMode(IDLE);
            return;
        }
        this.getLookControl().setLookAt(p, 30.0F, 30.0F);
        if (this.distanceToSqr(p) < 1.8 * 1.8) {
            this.steal(level, p);
            return;
        }
        if (this.modeTicks % 8 == 1) {
            this.getNavigation().moveTo(p, wild ? SNEAK_SPEED : RUN);
        }
    }

    private void steal(ServerLevel level, Player p) {
        int what = this.loot(p, false);
        ItemStack taken = ItemStack.EMPTY;
        if (what == 1) {
            taken = p.getMainHandItem().split(1);
        } else if (what == 2) {
            taken = p.getOffhandItem().split(1);
        } else if (what == 3) {
            taken = p.getItemBySlot(EquipmentSlot.HEAD).copy();
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        }
        if (taken.isEmpty()) {
            this.victim = null;
            this.stealCooldown = 300;
            this.setMode(IDLE);
            return;
        }
        this.setHeld(taken);
        this.act(ACT_STEAL);
        this.playSound(ModSounds.MONKEY_SCREECH, CALL, 1.0F + this.random.nextFloat() * 0.15F);
        level.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 1.0, p.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
        ServerPlayer boss = this.owner(level);
        if (p instanceof ServerPlayer sp) {
            Component text = this.isTame() && boss != null
                    ? Component.translatable("naufraghi.monkey.stole_for", boss.getDisplayName(), taken.getHoverName())
                    : Component.translatable("naufraghi.monkey.stole", taken.getHoverName());
            sp.sendSystemMessage(text.copy().withStyle(ChatFormatting.YELLOW), true);
        }
        if (this.isTame() && boss != null) {
            boss.sendSystemMessage(Component.translatable("naufraghi.monkey.stole_from", taken.getHoverName(), p.getDisplayName())
                    .withStyle(ChatFormatting.GREEN), true);
        } else {
            Thieves.robbed(level, p);
        }
        this.provoked = false;
        this.holdTicks = 1200 + this.random.nextInt(600);
        this.stealCooldown = 9600 + this.random.nextInt(7200);
        this.toTree = !this.isTame() && this.findPalm(level, p.position());
        this.treeTicks = 0;
        this.setMode(FLEE);
    }

    private void fleeStep(ServerLevel level, @Nullable LivingEntity v) {
        if (this.toTree) {
            this.approachPalm(level);
            return;
        }
        if (v == null || this.modeTicks > 200 || this.modeTicks > 30 && this.distanceToSqr(v) > 15.0 * 15.0) {
            this.getNavigation().stop();
            this.setMode(LAUGH);
            return;
        }
        if (this.getNavigation().isDone() || this.modeTicks % 20 == 0) {
            Vec3 to = LandRandomPos.getPosAway(this, 14, 6, v.position());
            if (to != null) {
                this.getNavigation().moveTo(to.x, to.y, to.z, RUN);
            }
        }
    }

    private void laughStep(ServerLevel level, @Nullable LivingEntity v) {
        this.getNavigation().stop();
        if (v != null) {
            this.getLookControl().setLookAt(v, 30.0F, 30.0F);
        }
        if (this.modeTicks == 1 && this.random.nextInt(3) == 0) {
            this.playSound(ModSounds.MONKEY_LAUGH, CALL, 1.0F);
        }
        if (this.modeTicks >= LAUGH_TICKS) {
            ItemStack held = this.held();
            if (!this.isTame() && held.is(ModItems.STRAW_HAT) && this.hat.isEmpty()) {
                // the hat goes on its head
                this.hat = held;
                this.setHeld(ItemStack.EMPTY);
                this.entityData.set(HAT, true);
            }
            if (this.inTree) {
                this.treeTicks = 0;
                this.sitFor = 600 + this.random.nextInt(600);
            }
            this.setMode(isFood(this.held()) ? EAT : IDLE);
        }
    }

    private void eatStep(ServerLevel level) {
        this.getNavigation().stop();
        ItemStack held = this.held();
        if (held.isEmpty()) {
            this.setMode(IDLE);
            return;
        }
        if (this.modeTicks % 12 == 4) {
            this.playSound(ModSounds.MONKEY_EAT, 0.4F, 0.95F + this.random.nextFloat() * 0.2F);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(held)), this.getX(), this.getY() + 0.5,
                    this.getZ(), 5, 0.1, 0.08, 0.1, 0.03);
        }
        if (this.modeTicks < EAT_TICKS) {
            return;
        }
        boolean banana = held.is(ModItems.BANANA);
        this.setHeld(ItemStack.EMPTY);
        this.heal(4.0F);
        if (banana) {
            // the peel over its shoulder: a trap wherever it lands
            ItemEntity peel = new ItemEntity(level, this.getX(), this.getY() + 0.5, this.getZ(), new ItemStack(ModItems.BANANA_PEEL));
            float a = this.random.nextFloat() * Mth.TWO_PI;
            peel.setDeltaMovement(Mth.cos(a) * 0.2, 0.3, Mth.sin(a) * 0.2);
            peel.setPickUpDelay(40);
            level.addFreshEntity(peel);
            this.playSound(ModSounds.BANANA_PEEL_DROP, 0.8F, 1.0F);
        }
        UUID by = this.fedBy;
        this.fedBy = null;
        this.setMode(IDLE);
        if (banana && by != null && level.getPlayerByUUID(by) instanceof ServerPlayer p) {
            if (this.isTame()) {
                this.hearts(level, 3);
                return;
            }
            this.bananas++;
            if (this.bananas >= 2 && this.random.nextInt(3) == 0 || this.bananas >= 6) {
                this.tame(level, p);
            } else {
                level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.6, this.getZ(), 7, 0.25, 0.25, 0.25, 0.02);
                p.sendSystemMessage(Component.translatable(this.bananas < 2 ? "naufraghi.monkey.wary" : "naufraghi.monkey.almost")
                        .withStyle(ChatFormatting.GRAY), true);
            }
        }
    }

    // ------------------------------------------------------------------ anger

    public void anger(LivingEntity at) {
        if (at == this || at instanceof Monkey || at instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return;
        }
        this.hopOff();
        this.victim = at.getUUID();
        this.angryTicks = ANGRY_TICKS;
        this.throwIn = 15 + this.random.nextInt(20);
        this.toTree = false;
        this.snack = null;
        this.plant = null;
        if (this.mode() != CLIMB) {
            this.setMode(ANGRY);
        }
    }

    private void calm() {
        if (this.mode() == ANGRY || this.mode() == SNEAK) {
            this.victim = null;
            this.setMode(IDLE);
        }
    }

    private void angryStep(ServerLevel level, @Nullable LivingEntity v) {
        if (v == null || --this.angryTicks <= 0 || this.distanceToSqr(v) > 34.0 * 34.0 || v instanceof Player p && (p.isCreative() || p.isSpectator())) {
            this.victim = null;
            this.setMode(IDLE);
            return;
        }
        double d = Math.sqrt(this.distanceToSqr(v));
        this.getLookControl().setLookAt(v, 60.0F, 40.0F);
        if (this.inTree) {
            this.getNavigation().stop();
        } else if (d < 6.0) {
            if (this.getNavigation().isDone() || this.modeTicks % 15 == 0) {
                Vec3 to = LandRandomPos.getPosAway(this, 10, 5, v.position());
                if (to != null) {
                    this.getNavigation().moveTo(to.x, to.y, to.z, RUN);
                }
            }
        } else if (d > 13.0) {
            if (this.modeTicks % 15 == 0) {
                this.getNavigation().moveTo(v, TROT);
            }
        } else {
            this.getNavigation().stop();
        }
        if (--this.throwIn <= 0 && this.releaseIn < 0 && d > 2.5 && d < 22.0 && this.hasLineOfSight(v)) {
            this.act(ACT_THROW);
            this.releaseIn = THROW_RELEASE;
            this.throwIn = 50 + this.random.nextInt(21);
            this.playSound(ModSounds.MONKEY_SCREECH, CALL, 1.1F + this.random.nextFloat() * 0.2F);
        }
    }

    private void release(ServerLevel level) {
        LivingEntity v = this.victim(level);
        if (v == null || this.mode() != ANGRY) {
            return;
        }
        ThrownCoconut c = new ThrownCoconut(level, this);
        // out of the right hand, where the model's arm lets go
        float a = this.yBodyRot * Mth.DEG_TO_RAD;
        c.setPos(this.getX() - Mth.cos(a) * 0.38 - Mth.sin(a) * 0.52, this.getY() + 0.77, this.getZ() - Mth.sin(a) * 0.38 + Mth.cos(a) * 0.52);
        double dx = v.getX() - c.getX();
        double dz = v.getZ() - c.getZ();
        double h = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
        double dy = v.getY(0.75) - c.getY();
        float speed = 1.15F;
        // the lob that carries that far (gravity 0.03 a tick, a little more for the drag)
        double theta = 0.5 * Math.asin(Math.min(0.95, h * 0.034 / (speed * speed)));
        c.shoot(dx, dy + h * Math.tan(theta), dz, speed, 5.0F);
        level.addFreshEntity(c);
        this.playSound(SoundEvents.SNOWBALL_THROW, 0.8F, 0.6F + this.random.nextFloat() * 0.2F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if ((this.perchedOn() >= 0 || this.mode() == CLIMB) && (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING))) {
            return false;
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) {
            this.dropLoot(level);
            if (this.isAlive() && source.getEntity() instanceof LivingEntity attacker && attacker != this) {
                boolean boss = this.isTame() && attacker.getUUID().equals(this.owner);
                if (!boss) {
                    this.anger(attacker);
                }
                if (!this.isTame()) {
                    // the band takes its side
                    int n = 0;
                    for (Monkey m : level.getEntitiesOfClass(Monkey.class, this.getBoundingBox().inflate(14.0, 12.0, 14.0), m -> m != this && !m.isTame())) {
                        if (n++ < 3) {
                            m.anger(attacker);
                        }
                    }
                } else if (boss) {
                    this.hopOff();
                }
            }
        }
        return hurt;
    }

    /** Lets go of what it holds and of the hat it wears. */
    private void dropLoot(ServerLevel level) {
        ItemStack held = this.held();
        if (!held.isEmpty()) {
            this.setHeld(ItemStack.EMPTY);
            ItemEntity item = this.spawnAtLocation(level, held, 0.4F);
            if (item != null) {
                item.setPickUpDelay(10);
            }
        }
        if (!this.hat.isEmpty()) {
            ItemEntity item = this.spawnAtLocation(level, this.hat, 0.6F);
            if (item != null) {
                item.setPickUpDelay(10);
            }
            this.hat = ItemStack.EMPTY;
            this.entityData.set(HAT, false);
        }
        this.gifting = false;
    }

    /** Throws what it holds to somebody. */
    private void toss(ServerLevel level, Entity to) {
        ItemStack held = this.held();
        if (held.isEmpty()) {
            return;
        }
        this.setHeld(ItemStack.EMPTY);
        ItemEntity item = new ItemEntity(level, this.getX(), this.getY() + 0.5, this.getZ(), held);
        Vec3 d = to.position().subtract(this.position());
        double h = Math.max(0.1, d.horizontalDistance());
        double speed = Math.min(0.32, 0.1 + h * 0.06);
        item.setDeltaMovement(d.x / h * speed, 0.3, d.z / h * speed);
        item.setPickUpDelay(10);
        level.addFreshEntity(item);
        this.act(ACT_THROW);
    }

    private void hearts(ServerLevel level, int n) {
        level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 0.8, this.getZ(), n, 0.3, 0.25, 0.3, 0.0);
    }

    // ------------------------------------------------------------------ palms

    /** Looks for a palm to climb (the nearest; when running, one that is not next to who it runs from). */
    private boolean findPalm(ServerLevel level, @Nullable Vec3 awayFrom) {
        BlockPos me = this.blockPosition();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        List<Vec3> best = null;
        double bestD = Double.MAX_VALUE;
        Set<BlockPos> tried = new HashSet<>();
        for (int dx = -PALM_RANGE; dx <= PALM_RANGE; dx++) {
            for (int dz = -PALM_RANGE; dz <= PALM_RANGE; dz++) {
                int x = me.getX() + dx;
                int z = me.getZ() + dz;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (y < me.getY() - 2 || y > me.getY() + 22 || !level.getBlockState(p.set(x, y, z)).is(ModBlocks.PALM_LOG)) {
                    continue;
                }
                // down to the foot of the trunk, which bends: a bent palm stands in more than one column
                BlockPos foot = footOf(level, new BlockPos(x, y, z));
                if (!tried.add(foot)) {
                    continue;
                }
                double fx = foot.getX() - me.getX();
                double fz = foot.getZ() - me.getZ();
                double d = fx * fx + fz * fz;
                if (d >= bestD || Math.abs(foot.getY() - me.getY()) > 4 || !level.getBlockState(foot.below()).isSolid()) {
                    continue;
                }
                if (awayFrom != null && awayFrom.distanceToSqr(Vec3.atBottomCenterOf(foot)) < 9.0) {
                    continue;
                }
                List<Vec3> way = this.wayUp(level, foot);
                if (way != null) {
                    best = way;
                    bestD = d;
                }
            }
        }
        if (best == null) {
            return false;
        }
        this.route = best;
        return true;
    }

    /** From any ring of a trunk down to its foot, ring by ring (each one at most two blocks aside of the one above). */
    private static BlockPos footOf(ServerLevel level, BlockPos log) {
        BlockPos cur = log;
        for (int i = 0; i < 32; i++) {
            BlockPos next = null;
            double nd = 99.0;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos q = cur.offset(dx, -1, dz);
                    double d = dx * dx + dz * dz;
                    if (d < nd && level.getBlockState(q).is(ModBlocks.PALM_LOG)) {
                        next = q;
                        nd = d;
                    }
                }
            }
            if (next == null) {
                break;
            }
            cur = next;
        }
        return cur;
    }

    /** The trunk ring by ring from the foot, then the frond to sit on. Null if this is no whole palm. */
    private @Nullable List<Vec3> wayUp(ServerLevel level, BlockPos foot) {
        List<BlockPos> trunk = new ArrayList<>();
        trunk.add(foot);
        BlockPos cur = foot;
        for (int i = 0; i < 24; i++) {
            BlockPos next = null;
            double nd = 99.0;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos q = cur.offset(dx, 1, dz);
                    double d = dx * dx + dz * dz;
                    if (d < nd && level.getBlockState(q).is(ModBlocks.PALM_LOG)) {
                        next = q;
                        nd = d;
                    }
                }
            }
            if (next == null) {
                break;
            }
            trunk.add(next);
            cur = next;
        }
        BlockPos top = trunk.get(trunk.size() - 1);
        if (trunk.size() < 4 || !level.getBlockState(top.above()).is(ModBlocks.PALM_LEAVES)) {
            return null;
        }
        // which side of the trunk it climbs: the one it comes from
        double sx = this.getX() - (foot.getX() + 0.5);
        double sz = this.getZ() - (foot.getZ() + 0.5);
        if (Math.abs(sx) >= Math.abs(sz)) {
            sx = sx < 0 ? -1 : 1;
            sz = 0;
        } else {
            sz = sz < 0 ? -1 : 1;
            sx = 0;
        }
        // a frond with room above it
        Vec3 seat = null;
        int[][] dirs = {{(int) sx, (int) sz}, {(int) -sz, (int) sx}, {(int) sz, (int) -sx}, {(int) -sx, (int) -sz}};
        for (int[] d : dirs) {
            BlockPos leaf = top.offset(2 * d[0], 1, 2 * d[1]);
            if (level.getBlockState(leaf).is(ModBlocks.PALM_LEAVES) && level.getBlockState(leaf.above()).isAir() && level.getBlockState(leaf.above(2)).isAir()) {
                seat = new Vec3(leaf.getX() + 0.5, leaf.getY() + 1.0, leaf.getZ() + 0.5);
                break;
            }
        }
        if (seat == null) {
            BlockPos cap = top.above(2);
            if (!level.getBlockState(cap).is(ModBlocks.PALM_LEAVES) || !level.getBlockState(cap.above()).isAir()) {
                return null;
            }
            seat = new Vec3(cap.getX() + 0.5, cap.getY() + 1.0, cap.getZ() + 0.5);
        }
        List<Vec3> way = new ArrayList<>();
        way.add(new Vec3(foot.getX() + 0.5 + sx * 0.85, foot.getY(), foot.getZ() + 0.5 + sz * 0.85));
        for (BlockPos log : trunk) {
            way.add(new Vec3(log.getX() + 0.5 + sx * 0.74, log.getY() + 0.3, log.getZ() + 0.5 + sz * 0.74));
        }
        way.add(new Vec3(top.getX() + 0.5 + sx * 0.74, top.getY() + 1.3, top.getZ() + 0.5 + sz * 0.74));
        way.add(seat);
        this.climbYaw = (float) (Mth.atan2(-sz, -sx) * Mth.RAD_TO_DEG) - 90.0F;
        return way;
    }

    /** Runs to the foot of the palm it chose and starts up. */
    private void approachPalm(ServerLevel level) {
        if (this.route == null || ++this.treeTicks > 240) {
            this.toTree = false;
            this.route = null;
            if (this.mode() == FLEE) {
                this.setMode(LAUGH);
            }
            return;
        }
        Vec3 foot = this.route.get(0);
        double dx = foot.x - this.getX();
        double dz = foot.z - this.getZ();
        if (dx * dx + dz * dz < 1.3 * 1.3 && Math.abs(foot.y - this.getY()) < 2.5) {
            this.toTree = false;
            this.startClimb(1);
            return;
        }
        if (this.treeTicks % 10 == 1) {
            this.getNavigation().moveTo(foot.x, foot.y, foot.z, this.mode() == FLEE ? RUN : WALK);
        }
    }

    /** Up (+1) from the foot or down (-1) from the frond. */
    private void startClimb(int dir) {
        if (this.route == null || this.route.size() < 3) {
            this.inTree = false;
            this.route = null;
            return;
        }
        this.routeDir = dir;
        this.routeAt = dir > 0 ? 1 : this.route.size() - 2;
        this.noPhysics = true;
        this.setNoGravity(true);
        this.getNavigation().stop();
        this.inTree = false;
        this.entityData.set(MODE, CLIMB);
        this.modeTicks = 0;
    }

    private void climbStep() {
        if (this.route == null || this.routeAt < 0 || this.routeAt >= this.route.size()) {
            this.endClimb();
            return;
        }
        this.getNavigation().stop();
        Vec3 to = this.route.get(this.routeAt);
        Vec3 d = to.subtract(this.position());
        double len = d.length();
        if (len <= CLIMB_SPEED) {
            this.setPos(to.x, to.y, to.z);
            this.routeAt += this.routeDir;
            if (this.routeAt < 0 || this.routeAt >= this.route.size()) {
                this.endClimb();
            }
        } else {
            Vec3 n = this.position().add(d.scale(CLIMB_SPEED / len));
            this.setPos(n.x, n.y, n.z);
        }
        this.setDeltaMovement(Vec3.ZERO);
        this.setYRot(this.climbYaw);
        this.yBodyRot = this.climbYaw;
        this.yHeadRot = this.climbYaw;
        this.fallDistance = 0.0;
    }

    private void endClimb() {
        this.noPhysics = false;
        this.setNoGravity(false);
        this.setDeltaMovement(Vec3.ZERO);
        boolean up = this.routeDir > 0 && this.route != null;
        this.inTree = up;
        this.treeTicks = 0;
        if (!up) {
            this.route = null;
        }
        if (this.victim != null && this.angryTicks > 0) {
            this.setMode(ANGRY);
        } else if (up && !this.held().isEmpty()) {
            this.setMode(LAUGH);
        } else if (!up && this.victim != null && this.held().isEmpty() && !this.isTame()) {
            this.setMode(SNEAK);
        } else {
            this.setMode(up ? SIT : IDLE);
        }
    }

    // ------------------------------------------------------------------ tame

    private void tame(ServerLevel level, ServerPlayer p) {
        this.owner = p.getUUID();
        this.entityData.set(TAME, true);
        this.setPersistenceRequired();
        this.victim = null;
        this.stay = false;
        this.giftAt = level.getGameTime() + 2400 + this.random.nextInt(2400);
        this.hearts(level, 7);
        this.playSound(ModSounds.MONKEY_CHATTER, CALL, 1.3F);
        p.sendSystemMessage(Component.translatable("naufraghi.monkey.tamed").withStyle(ChatFormatting.GREEN));
    }

    /** Tamed by command. */
    public void befriend(ServerPlayer p) {
        if (this.level() instanceof ServerLevel level) {
            this.dropLoot(level);
            this.tame(level, p);
            this.setMode(IDLE);
        }
    }

    private void tameStep(ServerLevel level) {
        ServerPlayer boss = this.owner(level);
        int mode = this.mode();
        LivingEntity v = this.victim(level);
        if (mode == ANGRY) {
            this.angryStep(level, v);
            return;
        }
        if (mode == SNEAK) {
            this.sneakStep(level, v);
            return;
        }
        if (mode == FLEE) {
            // bringing the loot home
            if (boss == null || this.modeTicks > 600) {
                this.dropLoot(level);
                this.setMode(IDLE);
            } else if (this.distanceToSqr(boss) < 2.5 * 2.5) {
                this.toss(level, boss);
                this.mischiefUntil = 0L;
                this.victim = boss.getUUID();
                this.setMode(LAUGH);
            } else if (this.modeTicks % 8 == 1) {
                this.getNavigation().moveTo(boss, RUN);
            }
            return;
        }
        if (mode == LAUGH) {
            this.laughStep(level, v);
            return;
        }
        if (this.snackStep(level)) {
            return;
        }
        if (--this.scanIn <= 0 && this.snack == null) {
            this.scanIn = 40;
            this.forage(level);
        }
        if (boss == null) {
            // its owner is away: it waits round here
            this.wander(level, this.home, 8.0, false);
            return;
        }
        // its owner was hurt: coconuts for whoever did it
        LivingEntity foe = boss.getLastHurtByMob();
        if (foe != null && foe.isAlive() && !(foe instanceof Player) && !(foe instanceof Monkey) && boss.tickCount - boss.getLastHurtByMobTimestamp() < 100
                && this.distanceToSqr(foe) < 24.0 * 24.0) {
            this.anger(foe);
            return;
        }
        long now = level.getGameTime();
        // mischief: the nearest other player gets robbed
        if (now < this.mischiefUntil && this.held().isEmpty() && this.tickCount % 10 == 0) {
            Player mark = this.mark(level, boss.getUUID(), 28.0, false);
            if (mark != null) {
                this.victim = mark.getUUID();
                this.setMode(SNEAK);
                return;
            }
        }
        // a little present now and then
        if (this.held().isEmpty() && now >= this.giftAt) {
            if (this.giftAt != 0L && !level.isDarkOutside()) {
                this.setHeld(this.gift());
                this.gifting = true;
            }
            this.giftAt = now + 3600 + this.random.nextInt(3600);
        }
        if (this.gifting && !this.held().isEmpty()) {
            if (this.distanceToSqr(boss) < 2.6 * 2.6 || this.stay) {
                ItemStack present = this.held();
                Component name = present.getHoverName();
                this.toss(level, boss);
                this.gifting = false;
                this.hearts(level, 2);
                this.playSound(ModSounds.MONKEY_CHATTER, CALL, 1.25F);
                boss.sendSystemMessage(Component.translatable("naufraghi.monkey.gift", name).withStyle(ChatFormatting.GREEN), true);
            } else if (this.tickCount % 10 == 0) {
                this.setMode(IDLE);
                this.getNavigation().moveTo(boss, TROT);
            }
            return;
        }
        boolean night = level.isDarkOutside();
        if (this.stay) {
            this.getNavigation().stop();
            this.home = this.blockPosition();
            int want = night ? SLEEP : SIT;
            if (mode != want) {
                this.setMode(want);
            }
            return;
        }
        double d2 = this.distanceToSqr(boss);
        if (d2 > 28.0 * 28.0) {
            this.teleportNear(level, boss);
            return;
        }
        if (d2 > 6.0 * 6.0) {
            if (mode != IDLE) {
                this.setMode(IDLE);
            }
            if (this.tickCount % 8 == 0) {
                this.getNavigation().moveTo(boss, d2 > 12.0 * 12.0 ? 1.3 : TROT);
            }
            return;
        }
        this.home = boss.blockPosition();
        if (night) {
            if (this.getNavigation().isDone() && mode != SLEEP) {
                this.setMode(SLEEP);
            }
            return;
        }
        this.wander(level, this.home, 4.0, false);
    }

    private void teleportNear(ServerLevel level, ServerPlayer boss) {
        for (int i = 0; i < 12; i++) {
            int x = boss.getBlockX() + this.random.nextInt(7) - 3;
            int z = boss.getBlockZ() + this.random.nextInt(7) - 3;
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos p = new BlockPos(x, boss.getBlockY() + dy, z);
                if (level.getBlockState(p.below()).isSolid() && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                        && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() && level.getFluidState(p).isEmpty()) {
                    this.getNavigation().stop();
                    this.teleportTo(x + 0.5, p.getY(), z + 0.5);
                    return;
                }
            }
        }
    }

    private ItemStack gift() {
        int r = this.random.nextInt(100);
        if (r < 30) {
            return new ItemStack(ModItems.BANANA);
        }
        if (r < 55) {
            return new ItemStack(ModBlocks.COCONUT);
        }
        if (r < 75) {
            return new ItemStack(shell(ShellKind.Tier.COMMON));
        }
        if (r < 83) {
            return new ItemStack(ModBlocks.PEBBLES);
        }
        if (r < 90) {
            return new ItemStack(Items.STICK);
        }
        if (r < 98) {
            return new ItemStack(shell(ShellKind.Tier.UNCOMMON));
        }
        return new ItemStack(ModItems.PEARL);
    }

    private net.minecraft.world.item.Item shell(ShellKind.Tier tier) {
        List<ShellKind> of = new ArrayList<>();
        for (ShellKind k : ShellKind.ALL) {
            if (k.tier == tier) {
                of.add(k);
            }
        }
        return of.get(this.random.nextInt(of.size())).item();
    }

    // ------------------------------------------------------------------ on the shoulder

    private void perch(ServerLevel level, ServerPlayer p) {
        this.getNavigation().stop();
        this.entityData.set(PERCH_ON, p.getId());
        this.setNoGravity(true);
        this.ownerDown = p.isShiftKeyDown();
        this.lastTap = -100;
        this.shakeIn = 40;
        this.inTree = false;
        this.route = null;
        this.setMode(PERCH);
        this.hearts(level, 2);
        this.playSound(ModSounds.MONKEY_CHATTER, CALL, 1.3F);
        p.sendSystemMessage(Component.translatable("naufraghi.monkey.perch").withStyle(ChatFormatting.GREEN), true);
    }

    /** Down from the shoulder (does nothing if it is not there). */
    /** A present at the next chance (for the command). */
    public void giftSoon() {
        this.giftAt = 1L;
    }

    public void hopOff() {
        if (this.perchedOn() < 0) {
            return;
        }
        this.entityData.set(PERCH_ON, -1);
        this.setNoGravity(false);
        this.fallDistance = 0.0;
        if (this.mode() == PERCH) {
            this.setMode(IDLE);
        }
    }

    private void perchStep(ServerLevel level) {
        if (!(level.getEntity(this.perchedOn()) instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || p.isSleeping() || p.isUnderWater()
                || !p.getUUID().equals(this.owner) || p.getPose() != Pose.STANDING && p.getPose() != Pose.CROUCHING) {
            this.hopOff();
            return;
        }
        // twice down in a moment: off it goes
        boolean down = p.isShiftKeyDown();
        if (down && !this.ownerDown) {
            if (this.tickCount - this.lastTap < 12) {
                this.hopOff();
                p.sendSystemMessage(Component.translatable("naufraghi.monkey.hop_off").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            this.lastTap = this.tickCount;
        }
        this.ownerDown = down;
        LivingEntity foe = p.getLastHurtByMob();
        if (foe != null && foe.isAlive() && !(foe instanceof Player) && !(foe instanceof Monkey) && p.tickCount - p.getLastHurtByMobTimestamp() < 60) {
            this.anger(foe);
            return;
        }
        this.getNavigation().stop();
        Vec3 at = perchPoint(p.getX(), p.getY(), p.getZ(), p.yBodyRot, p.isCrouching());
        this.setPos(at.x, at.y, at.z);
        this.setDeltaMovement(Vec3.ZERO);
        this.setYRot(p.yBodyRot);
        this.yBodyRot = p.yBodyRot;
        this.yHeadRot = p.getYHeadRot();
        this.fallDistance = 0.0;
        this.home = p.blockPosition();
        // it shakes the coconuts down as they pass under the palms
        if (--this.shakeIn <= 0) {
            this.shakeIn = 40;
            BlockPos me = p.blockPosition();
            BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
            search:
            for (int dy = 2; dy <= 12; dy++) {
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        BlockState s = level.getBlockState(q.set(me.getX() + dx, me.getY() + dy, me.getZ() + dz));
                        if (s.is(ModBlocks.HANGING_COCONUT) && s.getValue(HangingCoconutBlock.AGE) == HangingCoconutBlock.RIPE) {
                            HangingCoconutBlock.drop(level, q.immutable(), s);
                            this.act(ACT_THROW);
                            this.playSound(ModSounds.MONKEY_CHATTER, CALL, 1.15F);
                            this.shakeIn = 160;
                            break search;
                        }
                    }
                }
            }
        }
        long now = level.getGameTime();
        if (now >= this.giftAt) {
            if (this.giftAt != 0L) {
                ItemStack present = this.gift();
                Component name = present.getHoverName();
                ItemEntity item = new ItemEntity(level, p.getX(), p.getY() + 1.6, p.getZ(), present);
                item.setPickUpDelay(10);
                level.addFreshEntity(item);
                this.act(ACT_THROW);
                p.sendSystemMessage(Component.translatable("naufraghi.monkey.gift", name).withStyle(ChatFormatting.GREEN), true);
            }
            this.giftAt = now + 3600 + this.random.nextInt(3600);
        }
    }

    // ------------------------------------------------------------------ hands

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(this.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) {
            return stack.is(ModItems.BANANA) || this.isTame() && hand == InteractionHand.MAIN_HAND ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (stack.is(ModItems.BANANA)) {
            if (this.mode() == EAT || this.mode() == CLIMB) {
                return InteractionResult.CONSUME;
            }
            // a banana for what it took
            if (!this.isTame()) {
                this.dropLoot(level);
            } else if (!this.held().isEmpty()) {
                this.toss(level, player);
            }
            stack.consume(1, player);
            this.snack = null;
            this.plant = null;
            this.toTree = false;
            this.victim = null;
            this.angryTicks = 0;
            this.fedBy = player.getUUID();
            this.getNavigation().stop();
            this.setHeld(new ItemStack(ModItems.BANANA));
            this.setMode(EAT);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (!this.isTame() || !player.getUUID().equals(this.owner) || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (stack.is(Items.STICK)) {
            if (this.mark(level, player.getUUID(), 28.0, false) == null) {
                sp.sendSystemMessage(Component.translatable("naufraghi.monkey.mischief_none").withStyle(ChatFormatting.GRAY), true);
            } else {
                this.stay = false;
                this.mischiefUntil = level.getGameTime() + 1200L;
                this.playSound(ModSounds.MONKEY_LAUGH, CALL, 1.2F);
                sp.sendSystemMessage(Component.translatable("naufraghi.monkey.mischief").withStyle(ChatFormatting.GOLD), true);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        if (stack.is(ModItems.STRAW_HAT) && this.hat.isEmpty()) {
            this.hat = stack.split(1);
            this.entityData.set(HAT, true);
            this.hearts(level, 2);
            this.playSound(ModSounds.MONKEY_CHATTER, CALL, 1.3F);
            sp.sendSystemMessage(Component.translatable("naufraghi.monkey.hat").withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (!stack.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            if (!this.held().isEmpty()) {
                ItemStack held = this.held();
                this.setHeld(ItemStack.EMPTY);
                this.gifting = false;
                player.getInventory().placeItemBackInInventory(held, net.minecraft.util.Prediction.SERVER_ONLY);
            } else if (!this.hat.isEmpty()) {
                ItemStack back = this.hat;
                this.hat = ItemStack.EMPTY;
                this.entityData.set(HAT, false);
                player.getInventory().placeItemBackInInventory(back, net.minecraft.util.Prediction.SERVER_ONLY);
            } else if (this.mode() != CLIMB) {
                this.perch(level, sp);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        this.stay = !this.stay;
        this.getNavigation().stop();
        this.setMode(this.stay ? SIT : IDLE);
        sp.sendSystemMessage(Component.translatable(this.stay ? "naufraghi.monkey.stay" : "naufraghi.monkey.follow").withStyle(ChatFormatting.GREEN), true);
        return InteractionResult.SUCCESS_SERVER;
    }

    // ------------------------------------------------------------------ the rest

    @Override
    public boolean isPushable() {
        return this.perchedOn() < 0 && this.mode() != CLIMB && super.isPushable();
    }

    @Override
    protected void doPush(Entity entity) {
        if (this.perchedOn() < 0 && this.mode() != CLIMB) {
            super.doPush(entity);
        }
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource source) {
        return false;
    }

    @Override
    public int getMaxFallDistance() {
        return 16;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !this.isTame() && this.held().isEmpty() && !this.hasHat();
    }

    @Override
    public boolean requiresCustomPersistence() {
        return super.requiresCustomPersistence() || this.isTame() || !this.held().isEmpty() || this.hasHat();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        this.dropLoot(level);
    }

    /** For /naufraghi scimmia: ready to steal right now. */
    public void provoke() {
        this.stealCooldown = 0;
        this.provoked = true;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        int mode = this.mode();
        return mode == SLEEP || mode == SNEAK ? null : ModSounds.MONKEY_CHATTER;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 1800;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.MONKEY_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.MONKEY_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return CALL;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Owner", UUIDUtil.CODEC, this.owner);
        output.storeNullable("Home", BlockPos.CODEC, this.home);
        if (!this.held().isEmpty()) {
            output.store("Held", ItemStack.CODEC, this.held());
        }
        if (!this.hat.isEmpty()) {
            output.store("Hat", ItemStack.CODEC, this.hat);
        }
        output.putBoolean("Stay", this.stay);
        output.putInt("Bananas", this.bananas);
        output.putInt("HoldTicks", this.holdTicks);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
        this.home = input.read("Home", BlockPos.CODEC).orElse(null);
        this.setHeld(input.read("Held", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        this.hat = input.read("Hat", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        this.stay = input.getBooleanOr("Stay", false);
        this.bananas = input.getIntOr("Bananas", 0);
        this.holdTicks = input.getIntOr("HoldTicks", 600);
        this.entityData.set(TAME, this.owner != null);
        this.entityData.set(HAT, !this.hat.isEmpty());
        // it was saved half way up a palm or on a shoulder: back to the ground rules
        this.entityData.set(PERCH_ON, -1);
        this.entityData.set(MODE, this.stay ? SIT : IDLE);
        this.setNoGravity(false);
        this.noPhysics = false;
    }
}
