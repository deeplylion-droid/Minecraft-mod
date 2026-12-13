package com.poliziotti.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.poliziotti.ModDamage;
import com.poliziotti.ModSounds;
import com.poliziotti.crime.CrimeKind;
import com.poliziotti.crime.Radio;
import com.poliziotti.data.ModData;
import com.poliziotti.item.ModItems;
import com.poliziotti.mixin.VillagerAccess;
import com.poliziotti.role.Tier;
import com.poliziotti.server.Gadgets;
import com.poliziotti.util.Fx;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A villager gone bad. It walks to its target looking like any other villager (disguised), puts on a mask
 * and does the crime, then runs away and hides; it punches back. Players never hurt it: their hits wear down
 * its grit, and at zero it is stunned and can be cuffed. Cuffed, it follows the cop who holds it; in a prison
 * it waits; released, it becomes a normal (and honest) villager again.
 */
public class Crook extends Villager {
    public enum Phase {
        /** Walking to the target, no mask. */
        PROWL,
        /** Doing it, masked. */
        CRIME,
        /** Running away. */
        ESCAPE,
        /** Somewhere quiet: after a while it strikes again. */
        HIDE,
        /** Punching a cop. */
        FIGHT,
        /** Seeing stars: it can be cuffed. */
        STUNNED,
        /** Hands up: it can be cuffed. */
        SURRENDER,
        /** Follows the cop who holds it. */
        CUFFED,
        /** In a prison. */
        JAILED;

        public static Phase byOrdinal(int i) {
            return i >= 0 && i < values().length ? values()[i] : PROWL;
        }
    }

    /** Short movements drawn by the client (with when they started). */
    public enum Action {
        NONE, PUNCH, BAT, LAUGH, KICK, THROW, RUMMAGE, SPRAY, SMASH, GRAB, SCARED, CHEER;

        public static Action byOrdinal(int i) {
            return i >= 0 && i < values().length ? values()[i] : NONE;
        }
    }

    // ------------------------------------------------------------------ numbers
    public static final float MAX_GRIT = 10.0F;
    /** Speed modifiers (on the villager's 0.5): about 2, 5 and 4 blocks a second. */
    public static final double WALK = 0.45;
    public static final double RUN = 0.68;
    public static final double CARRY = 0.6;
    public static final int STUN_TICKS = 100;
    public static final int PIN_TICKS = 70;
    public static final int SURRENDER_TICKS = 90;
    public static final int PUNCH_EVERY = 22;
    public static final int PUNCH_HIT = 5;
    public static final float PUNCH_DAMAGE = 3.0F;
    /** How hard a punch and a bat swing push the cop (blocks a tick, sideways): about 2 and 4.5 blocks. */
    public static final double PUSH_PUNCH = 0.35;
    public static final double PUSH_BAT = 0.75;
    public static final float BAT_DAMAGE = 5.0F;
    /** A cop this close and in sight makes it run. */
    public static final double SEE_COP = 12.0;
    /** No cop this close: it can relax. */
    public static final double SAFE = 36.0;
    public static final int PROWL_TIMEOUT = 2400;
    public static final int HIDE_MIN = 1800;
    public static final int HIDE_MAX = 3600;
    /** String handcuffs give way after this long (unless the crook is in a prison by then). */
    public static final int STRING_MIN = 700;
    public static final int STRING_MAX = 1300;
    /** Out of the cardboard box after this long. */
    public static final int BOX_MIN = 2400;
    public static final int BOX_MAX = 3600;
    public static final int NICKNAMES = 24;

    public static final int CARRY_SACK = 1;
    public static final int CARRY_BAT = 2;
    public static final int CARRY_SPRAY = 4;

    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE_AT = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_AT = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CRIME = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_MASKED = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_CUFFS = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HOLDER = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CARRY = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_GRIT = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_HIT_AT = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_NICK = SynchedEntityData.defineId(Crook.class, EntityDataSerializers.INT);

    /** Something stolen, and where it goes back. */
    public record Loot(ItemStack stack, Optional<UUID> player, Optional<BlockPos> chest, boolean emeralds) {
        public static final Codec<Loot> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStack.CODEC.fieldOf("stack").forGetter(Loot::stack),
                UUIDUtil.CODEC.optionalFieldOf("player").forGetter(Loot::player),
                BlockPos.CODEC.optionalFieldOf("chest").forGetter(Loot::chest),
                Codec.BOOL.optionalFieldOf("emeralds", false).forGetter(Loot::emeralds)).apply(i, Loot::new));
    }

    /** A window it smashed, put back when it is arrested. */
    public record Smashed(BlockPos pos, BlockState state) {
        public static final Codec<Smashed> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Smashed::pos),
                BlockState.CODEC.fieldOf("state").forGetter(Smashed::state)).apply(i, Smashed::new));
    }

    // ------------------------------------------------------------------ server state
    private CrimeKind crime = CrimeKind.BURGLARY;
    private @Nullable BlockPos targetPos;
    private @Nullable UUID targetId;
    private @Nullable Direction wallFace;
    private @Nullable Vec3 hideSpot;
    private @Nullable UUID holder;
    private @Nullable UUID foe;
    private @Nullable UUID victim;
    private @Nullable UUID graffiti;
    private final List<Loot> loot = new ArrayList<>();
    private final List<Smashed> smashed = new ArrayList<>();
    private int phaseTicks;
    private int phaseLength;
    private int nextPunch;
    private int calm;
    private int breakAt;
    private int repathIn;
    private @Nullable Vec3 lastGoal;
    private int stuck;
    private float temper = 0.5F;
    private boolean hasSmoke;
    private boolean wasVillager;
    private boolean pinned;
    private int nextTaunt;

    public Crook(EntityType<? extends Crook> type, Level level) {
        super(type, level);
        this.setCanPickUpLoot(false);
        if (!level.isClientSide()) {
            this.temper = 0.3F + this.random.nextFloat() * 0.6F;
            this.hasSmoke = this.random.nextFloat() < 0.3F;
            this.entityData.set(DATA_NICK, this.random.nextInt(NICKNAMES));
            if (this.random.nextFloat() < 0.3F) {
                this.setCarry(CARRY_BAT, true);
            }
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, Phase.PROWL.ordinal());
        builder.define(DATA_PHASE_AT, 0);
        builder.define(DATA_ACTION, Action.NONE.ordinal());
        builder.define(DATA_ACTION_AT, 0);
        builder.define(DATA_CRIME, 0);
        builder.define(DATA_MASKED, false);
        builder.define(DATA_CUFFS, 0);
        builder.define(DATA_HOLDER, -1);
        builder.define(DATA_CARRY, 0);
        builder.define(DATA_GRIT, MAX_GRIT);
        builder.define(DATA_HIT_AT, -1000);
        builder.define(DATA_NICK, 0);
    }

    // ------------------------------------------------------------------ what the client reads

    public Phase phase() {
        return Phase.byOrdinal(this.entityData.get(DATA_PHASE));
    }

    /** Game time when the phase started. */
    public int phaseAt() {
        return this.entityData.get(DATA_PHASE_AT);
    }

    public Action action() {
        return Action.byOrdinal(this.entityData.get(DATA_ACTION));
    }

    public int actionAt() {
        return this.entityData.get(DATA_ACTION_AT);
    }

    public CrimeKind crime() {
        CrimeKind k = CrimeKind.byOrdinal(this.entityData.get(DATA_CRIME));
        return k == null ? CrimeKind.BURGLARY : k;
    }

    public boolean masked() {
        return this.entityData.get(DATA_MASKED);
    }

    /** 0 none, 1 string, 2 gold. */
    public int cuffs() {
        return this.entityData.get(DATA_CUFFS);
    }

    /** The id of the cop holding the crook (-1: nobody). */
    public int holderId() {
        return this.entityData.get(DATA_HOLDER);
    }

    public boolean carries(int what) {
        return (this.entityData.get(DATA_CARRY) & what) != 0;
    }

    public float grit() {
        return this.entityData.get(DATA_GRIT);
    }

    public int hitAt() {
        return this.entityData.get(DATA_HIT_AT);
    }

    public int nickname() {
        return this.entityData.get(DATA_NICK);
    }

    public Component nicknameText() {
        return Component.translatable("poliziotti.nick." + this.nickname());
    }

    /** Down: it can be cuffed by anybody. */
    public boolean isSubdued() {
        Phase p = this.phase();
        return p == Phase.STUNNED || p == Phase.SURRENDER;
    }

    /** Cuffed or in a prison. */
    public boolean isCaught() {
        Phase p = this.phase();
        return p == Phase.CUFFED || p == Phase.JAILED;
    }

    /** Running, fighting or doing the crime: the dog goes for it. */
    public boolean isOnTheRun() {
        Phase p = this.phase();
        return p == Phase.CRIME || p == Phase.ESCAPE || p == Phase.FIGHT;
    }

    /** Still disguised as a normal villager. */
    public boolean isDisguised() {
        return this.phase() == Phase.PROWL || this.phase() == Phase.HIDE && !this.masked();
    }

    public boolean wasVillager() {
        return this.wasVillager;
    }

    private int now() {
        return (int) this.level().getGameTime();
    }

    // ------------------------------------------------------------------ setting up

    /** A villager becomes a crook (keeps its look, trades and job for later). */
    public static @Nullable Crook fromVillager(ServerLevel level, Villager villager) {
        Crook crook = villager.convertTo(ModEntities.CROOK, ConversionParams.single(villager, true, true), c -> {
            c.setVillagerData(villager.getVillagerData());
            c.setVillagerDataFinalized(true);
            c.setOffers(villager.getOffers().copy());
            c.setVillagerXp(villager.getVillagerXp());
            c.wasVillager = true;
            ((VillagerAccess) villager).poliziotti$releaseAllPois();
        });
        return crook;
    }

    /** Gives it a crime to do. */
    public void plan(CrimeKind kind, @Nullable BlockPos pos, @Nullable UUID entity, @Nullable Direction face) {
        this.crime = kind;
        this.entityData.set(DATA_CRIME, kind.ordinal());
        this.targetPos = pos;
        this.targetId = entity;
        this.wallFace = face;
        this.setPhase(Phase.PROWL);
        this.setMasked(false);
    }

    private void setPhase(Phase p) {
        this.entityData.set(DATA_PHASE, p.ordinal());
        this.entityData.set(DATA_PHASE_AT, this.now());
        this.phaseTicks = 0;
        this.lastGoal = null;
        this.repathIn = 0;
        if (p != Phase.STUNNED) {
            this.pinned = false;
        }
    }

    private void act(Action a) {
        this.entityData.set(DATA_ACTION, a.ordinal());
        this.entityData.set(DATA_ACTION_AT, this.now());
    }

    private int actionAge() {
        return this.now() - this.actionAt();
    }

    private void setMasked(boolean on) {
        this.entityData.set(DATA_MASKED, on);
    }

    private void setCarry(int what, boolean on) {
        int c = this.entityData.get(DATA_CARRY);
        this.entityData.set(DATA_CARRY, on ? c | what : c & ~what);
    }

    private void setGrit(float g) {
        this.entityData.set(DATA_GRIT, Mth.clamp(g, 0.0F, MAX_GRIT));
    }

    // ------------------------------------------------------------------ the brain

    @Override
    protected void customServerAiStep(ServerLevel level) {
        // no villager brain: just ours
        this.phaseTicks++;
        if (this.nextPunch > 0) {
            this.nextPunch--;
        }
        if (this.action() != Action.NONE && this.actionAge() > 40) {
            this.act(Action.NONE);
        }
        // grit comes back slowly
        if (this.grit() < MAX_GRIT && this.now() - this.hitAt() > 100 && this.tickCount % 10 == 0 && !this.isCaught()) {
            this.setGrit(this.grit() + 0.25F);
        }
        try {
            switch (this.phase()) {
                case PROWL -> this.prowl(level);
                case CRIME -> this.doCrime(level);
                case ESCAPE -> this.escape(level);
                case HIDE -> this.hide(level);
                case FIGHT -> this.fight(level);
                case STUNNED -> this.stunned(level);
                case SURRENDER -> this.surrendering(level);
                case CUFFED -> this.cuffed(level);
                case JAILED -> this.jailed(level);
            }
        } catch (RuntimeException e) {
            com.poliziotti.Poliziotti.LOG.error("Crook {} failed in {}", this.getUUID(), this.phase(), e);
            this.setPhase(Phase.HIDE);
        }
    }

    private void goTo(Vec3 at, double speed) {
        if (--this.repathIn <= 0 || this.lastGoal == null || this.lastGoal.distanceToSqr(at) > 2.25) {
            boolean ok = this.getNavigation().moveTo(at.x, at.y, at.z, speed);
            this.stuck = ok ? 0 : this.stuck + 1;
            this.lastGoal = at;
            this.repathIn = 10;
        }
        this.getNavigation().setSpeedModifier(speed);
    }

    private void stop() {
        this.getNavigation().stop();
        this.lastGoal = null;
    }

    /** The nearest cop (any player with a role) within {@code range}, optionally only if it can see him. */
    private @Nullable ServerPlayer nearestCop(ServerLevel level, double range, boolean sight) {
        ServerPlayer best = null;
        double bestD = range * range;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive() || !ModData.isCop(p)) {
                continue;
            }
            double d = p.distanceToSqr(this);
            if (d < bestD && (!sight || this.hasLineOfSight(p))) {
                best = p;
                bestD = d;
            }
        }
        return best;
    }

    private @Nullable Entity byUuid(ServerLevel level, @Nullable UUID id) {
        return id == null ? null : level.getEntity(id);
    }

    // ---- PROWL: walks there like nothing

    private void prowl(ServerLevel level) {
        if (this.phaseTicks > PROWL_TIMEOUT) {
            this.giveUp(level, "too slow");
            return;
        }
        Vec3 spot = this.crimeSpot(level);
        if (spot == null) {
            this.giveUp(level, "the target is gone");
            return;
        }
        double reach = switch (this.crime) {
            case PICKPOCKET, RUSTLING -> 1.7;
            case MUGGING -> 2.0;
            case VANDALISM -> 2.6;
            case GRAFFITI -> 1.3;
            case BURGLARY -> 1.9;
        };
        if (this.position().distanceTo(spot) <= reach || this.crime == CrimeKind.BURGLARY && this.distanceToSqr(Vec3.atCenterOf(this.targetPos)) < 2.6 * 2.6
                && this.phaseTicks > 40 && this.getNavigation().isDone()) {
            this.beginCrime(level);
            return;
        }
        this.goTo(spot, this.crime == CrimeKind.PICKPOCKET && this.position().distanceTo(spot) < 6 ? RUN : WALK);
        if (this.stuck > 6) {
            this.giveUp(level, "no path");
        }
    }

    /** Where it has to stand to do the crime (null: the target is gone). */
    private @Nullable Vec3 crimeSpot(ServerLevel level) {
        switch (this.crime) {
            case BURGLARY -> {
                if (this.targetPos == null || !(level.getBlockEntity(this.targetPos) instanceof Container)) {
                    return null;
                }
                return Vec3.atBottomCenterOf(this.targetPos);
            }
            case VANDALISM -> {
                if (this.targetPos == null || !isGlass(level.getBlockState(this.targetPos))) {
                    return null;
                }
                return Vec3.atBottomCenterOf(this.targetPos);
            }
            case GRAFFITI -> {
                if (this.targetPos == null || this.wallFace == null) {
                    return null;
                }
                BlockPos stand = this.targetPos.relative(this.wallFace);
                return new Vec3(stand.getX() + 0.5 + this.wallFace.getStepX() * 0.2, stand.getY(), stand.getZ() + 0.5 + this.wallFace.getStepZ() * 0.2);
            }
            default -> {
                Entity e = this.byUuid(level, this.targetId);
                if (e == null || !e.isAlive() || e.level() != level || e.distanceToSqr(this) > 96 * 96) {
                    return null;
                }
                if (e instanceof Player p && p.isSpectator()) {
                    return null;
                }
                return e.position();
            }
        }
    }

    public static boolean isGlass(BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.IMPERMEABLE) || state.is(net.minecraft.world.level.block.Blocks.GLASS_PANE)
                || state.getBlock() instanceof net.minecraft.world.level.block.StainedGlassPaneBlock;
    }

    /** It never got there: back to being a villager (or gone, if it was not one). */
    private void giveUp(ServerLevel level, String why) {
        com.poliziotti.Poliziotti.LOG.info("Crook {} gives up the {} at {}: {}", this.nickname(), this.crime.id, this.blockPosition().toShortString(), why);
        if (!this.loot.isEmpty() || this.masked()) {
            this.setPhase(Phase.HIDE);
            return;
        }
        this.redeem(level, null, false);
    }

    // ---- CRIME

    private void beginCrime(ServerLevel level) {
        this.setPhase(Phase.CRIME);
        this.setMasked(true);
        this.stop();
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.LAUGH, SoundSource.HOSTILE, 0.6F, 1.3F);
        switch (this.crime) {
            case BURGLARY -> {
                this.act(Action.RUMMAGE);
                this.openContainer(level, true);
                level.playSound(null, this.targetPos, ModSounds.ALARM, SoundSource.BLOCKS, 1.6F, 1.0F);
            }
            case PICKPOCKET, RUSTLING, MUGGING -> this.act(Action.GRAB);
            case GRAFFITI -> {
                this.act(Action.SPRAY);
                this.setCarry(CARRY_SPRAY, true);
                Graffiti g = Graffiti.spray(level, this.targetPos, this.wallFace, this, 80);
                if (g != null) {
                    this.graffiti = g.getUUID();
                }
            }
            case VANDALISM -> level.playSound(null, this.targetPos, ModSounds.ALARM, SoundSource.BLOCKS, 1.6F, 1.0F);
        }
        Radio.alert(level, this);
        // the villagers around see it and shout
        Villager witness = null;
        double best = 20 * 20;
        for (Villager v : level.getEntitiesOfClass(Villager.class, this.getBoundingBox().inflate(20.0), v -> !(v instanceof Crook) && v.isAlive())) {
            double d = v.distanceToSqr(this);
            if (d < best) {
                best = d;
                witness = v;
            }
        }
        if (this.crime == CrimeKind.MUGGING) {
            Entity t = this.byUuid(level, this.targetId);
            if (t instanceof Villager v) {
                witness = v;
                this.victim = v.getUUID();
                v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 6, false, false));
            }
        }
        if (witness != null) {
            Fx.say(witness, "poliziotti.say.help", 4, 70, Fx.STYLE_HELP);
            witness.playSound(ModSounds.VILLAGER_SCARED, 1.2F, 1.0F);
        }
    }

    private void doCrime(ServerLevel level) {
        int t = this.phaseTicks;
        // a cop catching it in the act
        ServerPlayer cop = this.nearestCop(level, 6.0, true);
        if (cop != null && t > 6 && this.crime != CrimeKind.PICKPOCKET) {
            this.endCrime(level);
            this.react(level, cop, false);
            return;
        }
        Vec3 spot = this.crimeSpot(level);
        if (spot != null) {
            this.getLookControl().setLookAt(spot.x, spot.y + 1.0, spot.z);
        }
        switch (this.crime) {
            case BURGLARY -> {
                if (t == 50) {
                    this.takeFromContainer(level);
                }
                if (t >= 60) {
                    this.endCrime(level);
                    this.flee(level, null);
                }
            }
            case PICKPOCKET -> {
                if (t == 8) {
                    this.pickpocket(level);
                }
                if (t >= 12) {
                    this.endCrime(level);
                    this.flee(level, null);
                }
            }
            case RUSTLING -> {
                if (t == 10 && !this.grabAnimal(level)) {
                    this.endCrime(level);
                    this.flee(level, null);
                    return;
                }
                if (t >= 22) {
                    this.endCrime(level);
                    this.flee(level, null);
                }
            }
            case GRAFFITI -> {
                if (t % 4 == 0 && this.targetPos != null && this.wallFace != null) {
                    Fx.send(level, Fx.SPRAY, this, null, Vec3.atCenterOf(this.targetPos).relative(this.wallFace, 0.55), 1.0F, 48.0);
                }
                if (t % 20 == 0) {
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.SPRAY, SoundSource.HOSTILE, 0.9F, 1.0F);
                }
                if (t >= 80) {
                    this.endCrime(level);
                    this.flee(level, null);
                }
            }
            case VANDALISM -> {
                if (t == 4 || t == 18 || t == 32) {
                    this.act(Action.SMASH);
                }
                if (t == 8 || t == 22 || t == 36) {
                    this.smashOne(level);
                }
                if (t >= 44) {
                    this.endCrime(level);
                    this.flee(level, null);
                }
            }
            case MUGGING -> {
                if (t == 30) {
                    int n = 2 + this.random.nextInt(5);
                    this.addLoot(new Loot(new ItemStack(Items.EMERALD, n), Optional.empty(), Optional.empty(), true));
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.RUMMAGE, SoundSource.HOSTILE, 1.0F, 1.2F);
                }
                if (t >= 40) {
                    this.endCrime(level);
                    this.flee(level, null);
                }
            }
        }
    }

    private void endCrime(ServerLevel level) {
        if (this.crime == CrimeKind.BURGLARY) {
            this.openContainer(level, false);
        }
        this.setCarry(CARRY_SPRAY, false);
        if (this.graffiti != null && level.getEntity(this.graffiti) instanceof Graffiti g) {
            g.stopSpraying();
        }
    }

    private void openContainer(ServerLevel level, boolean open) {
        if (this.targetPos == null) {
            return;
        }
        BlockState state = level.getBlockState(this.targetPos);
        if (state.getBlock() instanceof ChestBlock) {
            level.blockEvent(this.targetPos, state.getBlock(), 1, open ? 1 : 0);
            level.playSound(null, this.targetPos, open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.6F, 1.0F);
        } else if (state.hasProperty(BarrelBlock.OPEN)) {
            level.setBlock(this.targetPos, state.setValue(BarrelBlock.OPEN, open), Block.UPDATE_ALL);
            level.playSound(null, this.targetPos, open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.6F, 1.0F);
        }
    }

    private void takeFromContainer(ServerLevel level) {
        if (this.targetPos == null || !(level.getBlockEntity(this.targetPos) instanceof Container c)) {
            return;
        }
        List<Integer> full = new ArrayList<>();
        for (int i = 0; i < c.getContainerSize(); i++) {
            if (!c.getItem(i).isEmpty()) {
                full.add(i);
            }
        }
        if (full.isEmpty()) {
            Fx.say(this, "poliziotti.say.empty", 2, 60, Fx.STYLE_SAY);
            return;
        }
        java.util.Collections.shuffle(full, new java.util.Random(this.random.nextLong()));
        for (int k = 0; k < Math.min(3, full.size()); k++) {
            ItemStack s = c.removeItemNoUpdate(full.get(k));
            this.addLoot(new Loot(s, Optional.empty(), Optional.of(this.targetPos.immutable()), false));
        }
        c.setChanged();
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.RUMMAGE, SoundSource.HOSTILE, 1.0F, 1.0F);
        Fx.say(this, "poliziotti.say.steal", 3, 50, Fx.STYLE_SAY);
    }

    private void pickpocket(ServerLevel level) {
        if (!(this.byUuid(level, this.targetId) instanceof ServerPlayer p) || p.distanceToSqr(this) > 3.5 * 3.5) {
            return;
        }
        var inv = p.getInventory();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < 36; i++) {
            if (i != inv.getSelectedSlot() && !inv.getItem(i).isEmpty()) {
                slots.add(i);
            }
        }
        if (slots.isEmpty()) {
            Fx.say(this, "poliziotti.say.empty", 2, 60, Fx.STYLE_SAY);
            return;
        }
        int slot = slots.get(this.random.nextInt(slots.size()));
        ItemStack s = inv.removeItemNoUpdate(slot);
        inv.setChanged();
        this.addLoot(new Loot(s, Optional.of(p.getUUID()), Optional.empty(), false));
        p.sendOverlayMessage(Component.translatable("poliziotti.msg.pickpocketed", s.getHoverName()).withStyle(ChatFormatting.RED));
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.RUMMAGE, SoundSource.PLAYERS, 1.0F, 1.4F);
        Fx.say(this, "poliziotti.say.steal", 3, 50, Fx.STYLE_SAY);
    }

    private boolean grabAnimal(ServerLevel level) {
        if (!(this.byUuid(level, this.targetId) instanceof Animal a) || a.distanceToSqr(this) > 3.0 * 3.0 || a.isPassenger() || a.isVehicle()) {
            return false;
        }
        if (!a.startRiding(this, true, false)) {
            return false;
        }
        a.playAmbientSound();
        return true;
    }

    private void smashOne(ServerLevel level) {
        if (this.targetPos == null) {
            return;
        }
        BlockPos best = null;
        double bestD = 9.0;
        for (BlockPos p : BlockPos.betweenClosed(this.targetPos.offset(-2, -1, -2), this.targetPos.offset(2, 2, 2))) {
            if (isGlass(level.getBlockState(p))) {
                double d = p.distToCenterSqr(this.position().add(0, 1, 0));
                if (d < bestD) {
                    bestD = d;
                    best = p.immutable();
                }
            }
        }
        if (best == null) {
            return;
        }
        BlockState state = level.getBlockState(best);
        this.smashed.add(new Smashed(best, state));
        level.levelEvent(2001, best, Block.getId(state));
        level.setBlock(best, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.playSound(null, best, ModSounds.GLASS_SMASH, SoundSource.BLOCKS, 1.4F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    private void addLoot(Loot l) {
        if (l.stack().isEmpty()) {
            return;
        }
        this.loot.add(l);
        this.setCarry(CARRY_SACK, true);
    }

    // ---- ESCAPE

    /** Runs away (from {@code from}, or from the cops around). */
    private void flee(ServerLevel level, @Nullable Entity from) {
        this.setPhase(Phase.ESCAPE);
        this.setMasked(true);
        this.hideSpot = this.pickHideSpot(level, from);
        this.calm = 0;
    }

    private @Nullable Vec3 pickHideSpot(ServerLevel level, @Nullable Entity from) {
        Vec3 best = null;
        double bestScore = -1;
        for (int i = 0; i < 8; i++) {
            Vec3 avoid = from != null ? from.position() : this.position().add(this.random.nextGaussian(), 0, this.random.nextGaussian());
            Vec3 c = LandRandomPos.getPosAway(this, 32, 8, avoid);
            if (c == null) {
                c = DefaultRandomPos.getPos(this, 24, 7);
            }
            if (c == null) {
                continue;
            }
            double score = 1e9;
            for (ServerPlayer p : level.players()) {
                if (ModData.isCop(p)) {
                    score = Math.min(score, p.position().distanceTo(c));
                }
            }
            score += c.distanceTo(this.position()) * 0.3;
            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        return best;
    }

    private void escape(ServerLevel level) {
        ServerPlayer seen = this.nearestCop(level, SEE_COP, true);
        ServerPlayer close = this.nearestCop(level, 2.6, false);
        boolean animal = this.getFirstPassenger() instanceof Animal;
        if (close != null && !animal && this.tickCount % 10 == 0 && this.random.nextFloat() < this.temper * 0.45F && this.phaseTicks > 20) {
            this.startFight(level, close);
            return;
        }
        ServerPlayer near = this.nearestCop(level, 4.5, false);
        if (near != null && this.hasSmoke) {
            this.throwSmoke(level);
        }
        if (seen != null && (this.hideSpot == null || this.hideSpot.distanceToSqr(seen.position()) < this.hideSpot.distanceToSqr(this.position())
                || this.tickCount % 40 == 0)) {
            this.hideSpot = this.pickHideSpot(level, seen);
        }
        if (this.hideSpot == null || this.position().distanceToSqr(this.hideSpot) < 2.0 || this.stuck > 4) {
            this.hideSpot = this.pickHideSpot(level, seen);
            this.stuck = 0;
        }
        if (this.hideSpot != null) {
            this.goTo(this.hideSpot, animal || this.carries(CARRY_SACK) ? CARRY : RUN);
        }
        if (seen != null && --this.nextTaunt <= 0 && this.random.nextFloat() < 0.4F) {
            Fx.say(this, "poliziotti.say.taunt", 8, 50, Fx.STYLE_SAY);
            this.nextTaunt = 120 + this.random.nextInt(120);
        }
        if (this.nearestCop(level, SAFE, false) == null) {
            if (++this.calm > 160) {
                this.setPhase(Phase.HIDE);
                this.phaseLength = HIDE_MIN + this.random.nextInt(HIDE_MAX - HIDE_MIN);
                this.stop();
            }
        } else {
            this.calm = 0;
        }
    }

    private void throwSmoke(ServerLevel level) {
        this.hasSmoke = false;
        this.act(Action.THROW);
        Gadgets.smokeCloud(level, this.position(), this);
        this.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1, false, false));
        Fx.say(this, "poliziotti.say.smoke", 2, 40, Fx.STYLE_SAY);
    }

    // ---- HIDE

    private void hide(ServerLevel level) {
        ServerPlayer seen = this.nearestCop(level, SEE_COP * 0.75, true);
        if (seen != null) {
            this.flee(level, seen);
            return;
        }
        if (this.phaseTicks == 200) {
            this.setMasked(false);
        }
        if (this.phaseTicks > 40 && this.random.nextInt(200) == 0) {
            Vec3 r = DefaultRandomPos.getPos(this, 4, 2);
            if (r != null) {
                this.getNavigation().moveTo(r.x, r.y, r.z, WALK * 0.8);
            }
        }
        if (this.phaseLength > 0 && this.phaseTicks > this.phaseLength) {
            // strikes again
            if (!com.poliziotti.crime.Director.planAgain(level, this)) {
                this.phaseLength = HIDE_MIN;
                this.phaseTicks = 0;
            }
        }
    }

    // ---- FIGHT

    /** Made angry on purpose (laughed at the cardboard badge, then got cheeky): comes to punch. */
    public void provoke(ServerLevel level, LivingEntity cop) {
        if (this.isCaught() || this.phase() == Phase.STUNNED || this.phase() == Phase.SURRENDER || this.phase() == Phase.FIGHT) {
            return;
        }
        if (this.phase() == Phase.CRIME) {
            this.endCrime(level);
        }
        this.startFight(level, cop);
    }

    private void startFight(ServerLevel level, LivingEntity cop) {
        this.foe = cop.getUUID();
        this.setPhase(Phase.FIGHT);
        this.setMasked(true);
        this.phaseLength = 60 + this.random.nextInt(100);
        this.nextPunch = 6;
    }

    private void fight(ServerLevel level) {
        Entity e = this.byUuid(level, this.foe);
        if (!(e instanceof LivingEntity foe) || !foe.isAlive() || foe.distanceToSqr(this) > 9 * 9 || foe instanceof Player p && p.isSpectator()) {
            this.flee(level, e);
            return;
        }
        this.getLookControl().setLookAt(foe, 40.0F, 40.0F);
        double d = this.distanceTo(foe);
        if (d > 1.5) {
            this.goTo(foe.position(), RUN);
        } else {
            this.stop();
        }
        if (d < 2.2 && this.nextPunch <= 0) {
            this.act(this.carries(CARRY_BAT) ? Action.BAT : Action.PUNCH);
            this.nextPunch = PUNCH_EVERY + this.random.nextInt(10);
        }
        Action a = this.action();
        if ((a == Action.PUNCH || a == Action.BAT) && this.actionAge() == PUNCH_HIT && d < 2.6) {
            boolean bat = a == Action.BAT;
            DamageSource src = level.damageSources().source(bat ? ModDamage.BAT : ModDamage.PUNCH, this);
            if (foe.hurtServer(level, src, bat ? BAT_DAMAGE : PUNCH_DAMAGE)) {
                // the push replaces vanilla's knockback instead of adding to it: the two together threw a cop six
                // blocks away with one punch, out of reach (the crook gave up the fight at once)
                Vec3 push = foe.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize().scale(bat ? PUSH_BAT : PUSH_PUNCH);
                Fx.push(foe, new Vec3(push.x, bat ? 0.42 : 0.28, push.z));
                level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), bat ? ModSounds.BAT_HIT : ModSounds.PUNCH, SoundSource.HOSTILE, 1.0F,
                        0.9F + this.random.nextFloat() * 0.2F);
                if (foe instanceof ServerPlayer p) {
                    Fx.to(p, Fx.HURT, bat ? 1.0F : 0.6F);
                    Fx.to(p, Fx.SHAKE, bat ? 1.0F : 0.5F);
                }
            }
        }
        if (this.phaseTicks > this.phaseLength) {
            if (this.random.nextFloat() < 0.4F) {
                this.act(Action.LAUGH);
                Fx.say(this, "poliziotti.say.taunt", 8, 50, Fx.STYLE_SAY);
            }
            this.flee(level, foe);
        }
    }

    // ---- STUNNED / SURRENDER

    private void stunned(ServerLevel level) {
        this.stop();
        if (this.phaseTicks > this.phaseLength) {
            this.setGrit(MAX_GRIT * 0.5F);
            this.flee(level, this.nearestCop(level, 16, false));
        }
    }

    private void surrendering(ServerLevel level) {
        this.stop();
        ServerPlayer cop = this.nearestCop(level, 16, false);
        if (cop != null) {
            this.getLookControl().setLookAt(cop, 30, 30);
        }
        if (this.phaseTicks > this.phaseLength) {
            this.flee(level, cop);
        }
    }

    // ---- CUFFED

    private void cuffed(ServerLevel level) {
        if (this.cuffs() == 1 && this.breakAt > 0 && this.now() >= this.breakAt) {
            this.snapFree(level);
            return;
        }
        ServerPlayer cop = this.holder == null ? null : level.getServer().getPlayerList().getPlayer(this.holder);
        if (cop == null || cop.level() != level || !cop.isAlive() || cop.isSpectator()) {
            if (this.entityData.get(DATA_HOLDER) != -1) {
                this.entityData.set(DATA_HOLDER, -1);
            }
            this.stop();
            return;
        }
        if (this.entityData.get(DATA_HOLDER) != cop.getId()) {
            this.entityData.set(DATA_HOLDER, cop.getId());
        }
        double d = this.distanceTo(cop);
        this.getLookControl().setLookAt(cop, 30, 30);
        if (d > 18) {
            Vec3 behind = cop.position().subtract(cop.getLookAngle().multiply(1, 0, 1).normalize().scale(1.5));
            this.teleportTo(behind.x, cop.getY(), behind.z);
            this.stop();
        } else if (d > 2.6) {
            this.goTo(cop.position(), d > 7 ? RUN + 0.1 : WALK + 0.1);
        } else {
            this.stop();
        }
    }

    private void snapFree(ServerLevel level) {
        this.entityData.set(DATA_CUFFS, 0);
        this.entityData.set(DATA_HOLDER, -1);
        ServerPlayer cop = this.holder == null ? null : level.getServer().getPlayerList().getPlayer(this.holder);
        this.holder = null;
        this.breakAt = 0;
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.STRING_SNAP, SoundSource.HOSTILE, 1.2F, 1.0F);
        Fx.send(level, Fx.SNAP, this, 0.0F);
        this.act(Action.LAUGH);
        Fx.say(this, "poliziotti.say.snap", 3, 60, Fx.STYLE_LAUGH);
        if (cop != null) {
            cop.sendOverlayMessage(Component.translatable("poliziotti.msg.snapped", this.nicknameText()).withStyle(ChatFormatting.RED));
        }
        this.setGrit(MAX_GRIT);
        this.flee(level, cop);
    }

    // ---- JAILED

    private void jailed(ServerLevel level) {
        this.stop();
        if (!(this.getVehicle() instanceof Prison prison)) {
            // the prison is gone: free again
            this.entityData.set(DATA_CUFFS, 0);
            this.entityData.set(DATA_HOLDER, -1);
            this.holder = null;
            this.flee(level, null);
            return;
        }
        if (prison instanceof CardboardPrison box && this.breakAt > 0 && this.now() >= this.breakAt) {
            this.breakAt = 0;
            box.burst(level, this);
            this.stopRiding();
            this.entityData.set(DATA_CUFFS, 0);
            this.entityData.set(DATA_HOLDER, -1);
            this.holder = null;
            this.setGrit(MAX_GRIT);
            this.act(Action.LAUGH);
            Fx.say(this, "poliziotti.say.box", 3, 60, Fx.STYLE_LAUGH);
            this.flee(level, null);
        }
    }

    // ------------------------------------------------------------------ what the cops do to it

    /** A cop (or the dog, or the chicken) hits it: grit goes down, never health. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity by = source.getEntity();
        boolean police = by instanceof Player || by instanceof PoliceDog || by instanceof PoliceChicken;
        if (!police) {
            return super.hurtServer(level, source, damage);
        }
        if (this.phase() == Phase.JAILED) {
            return false;
        }
        if (!super.hurtServer(level, source, 0.0F)) {
            return false;
        }
        this.onHit(level, by, damage);
        return true;
    }

    /**
     * The dog holds it down instead of pushing it away, and one that is already down (stunned, hands up, cuffed, in
     * a prison) does not fly off when it is hit. Without this every bite of the K9 threw the crook a few blocks: in
     * the first test it travelled twenty blocks while "pinned", out of reach of the cuffs.
     */
    @Override
    public void knockback(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect) {
        if (source.getEntity() instanceof PoliceDog || this.phase() == Phase.STUNNED || this.phase() == Phase.SURRENDER || this.isCaught()) {
            return;
        }
        super.knockback(power, xd, zd, source, damage, comesFromEffect);
    }

    private void onHit(ServerLevel level, Entity by, float damage) {
        this.entityData.set(DATA_HIT_AT, this.now());
        if (this.isCaught()) {
            if (this.random.nextInt(3) == 0) {
                Fx.say(this, "poliziotti.say.ouch", 3, 30, Fx.STYLE_SAY);
            }
            return;
        }
        float power;
        if (by instanceof PoliceDog) {
            this.setGrit(this.grit() - 3.0F);
            this.stun(level, PIN_TICKS, true);
            Fx.say(this, "poliziotti.say.pinned", 2, 50, Fx.STYLE_SAY);
            return;
        } else if (by instanceof PoliceChicken) {
            power = 0.6F;
            if (this.random.nextInt(3) == 0) {
                Fx.say(this, "poliziotti.say.pecked", 2, 40, Fx.STYLE_SAY);
            }
        } else {
            power = Gadgets.power(((Player) by).getMainHandItem(), damage);
        }
        this.setGrit(this.grit() - power);
        if (this.grit() <= 0.0F) {
            this.stun(level, STUN_TICKS, false);
            return;
        }
        if (this.phase() == Phase.STUNNED || this.phase() == Phase.SURRENDER) {
            return;
        }
        if (by instanceof Player p) {
            this.react(level, p, true);
        }
    }

    /** A cop got close or hit it: fight or run. */
    private void react(ServerLevel level, LivingEntity cop, boolean hit) {
        if (this.phase() == Phase.CRIME) {
            this.endCrime(level);
        }
        boolean animal = this.getFirstPassenger() instanceof Animal;
        if (!animal && this.random.nextFloat() < (hit ? this.temper : this.temper * 0.5F) && cop.distanceTo(this) < 4.0) {
            if (this.phase() != Phase.FIGHT) {
                this.startFight(level, cop);
            }
        } else if (this.phase() != Phase.ESCAPE) {
            this.flee(level, cop);
        }
    }

    public void stun(ServerLevel level, int ticks, boolean byDog) {
        if (this.isCaught()) {
            return;
        }
        if (this.phase() == Phase.CRIME) {
            this.endCrime(level);
        }
        boolean already = this.phase() == Phase.STUNNED;
        this.setPhase(Phase.STUNNED);
        this.phaseLength = ticks;
        this.pinned = byDog;
        this.setMasked(true);
        this.stop();
        this.act(byDog ? Action.SCARED : Action.NONE);
        this.dropAnimal(level);
        if (!already) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.DIZZY, SoundSource.HOSTILE, 1.0F, 1.0F);
            if (!byDog) {
                Fx.say(this, "poliziotti.say.stunned", 3, 50, Fx.STYLE_SAY);
            }
        }
    }

    public void surrender(ServerLevel level, int ticks) {
        if (this.isCaught() || this.phase() == Phase.STUNNED) {
            return;
        }
        if (this.phase() == Phase.CRIME) {
            this.endCrime(level);
        }
        this.setPhase(Phase.SURRENDER);
        this.phaseLength = ticks;
        this.setMasked(true);
        this.stop();
        this.dropAnimal(level);
        Fx.say(this, "poliziotti.say.surrender", 3, 60, Fx.STYLE_SAY);
    }

    /** Laughs at a cop (the cardboard badge, the whistle). */
    public void laugh(ServerLevel level, @Nullable LivingEntity at) {
        if (this.isCaught() || this.phase() == Phase.STUNNED) {
            return;
        }
        this.act(Action.LAUGH);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.LAUGH, SoundSource.HOSTILE, 1.0F, 0.9F + this.random.nextFloat() * 0.3F);
        if (at != null) {
            this.getLookControl().setLookAt(at, 40, 40);
        }
    }

    /** The water pistol. */
    public void wet(ServerLevel level, Entity by) {
        this.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1, false, false));
        if (this.isCaught()) {
            return;
        }
        this.entityData.set(DATA_HIT_AT, this.now());
        this.setGrit(this.grit() - 0.12F);
        if (this.grit() <= 0.0F) {
            this.stun(level, STUN_TICKS, false);
            Fx.say(this, "poliziotti.say.wet", 2, 50, Fx.STYLE_SAY);
        } else if (this.phase() == Phase.PROWL || this.phase() == Phase.HIDE || this.phase() == Phase.CRIME) {
            this.flee(level, by);
            Fx.say(this, "poliziotti.say.wet", 2, 50, Fx.STYLE_SAY);
        }
    }

    /** Startled (whistle, megaphone): jumps and stops for a moment. */
    public void startle(ServerLevel level) {
        if (this.isCaught() || !this.onGround()) {
            return;
        }
        this.setDeltaMovement(this.getDeltaMovement().add(0, 0.42, 0));
        this.act(Action.SCARED);
    }

    public enum CuffResult {
        DONE, SNAPPED, NOT_SUBDUED, ALREADY
    }

    /** A cop tries the handcuffs. */
    public CuffResult cuff(ServerLevel level, ServerPlayer cop, Tier tier) {
        if (this.isCaught()) {
            return CuffResult.ALREADY;
        }
        boolean down = this.isSubdued() || tier.rich() && this.grit() <= MAX_GRIT * 0.6F;
        if (!down) {
            if (!tier.rich()) {
                this.laugh(level, cop);
                Fx.say(this, "poliziotti.say.dodge", 3, 40, Fx.STYLE_LAUGH);
            }
            return CuffResult.NOT_SUBDUED;
        }
        if (!tier.rich() && this.random.nextInt(3) == 0) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.STRING_SNAP, SoundSource.PLAYERS, 1.2F, 1.0F);
            Fx.send(level, Fx.SNAP, this, 0.0F);
            this.setGrit(MAX_GRIT * 0.5F);
            this.act(Action.LAUGH);
            Fx.say(this, "poliziotti.say.snap", 3, 60, Fx.STYLE_LAUGH);
            this.flee(level, cop);
            return CuffResult.SNAPPED;
        }
        this.dropAnimal(level);
        this.setPhase(Phase.CUFFED);
        this.entityData.set(DATA_CUFFS, tier.rich() ? 2 : 1);
        this.holder = cop.getUUID();
        this.entityData.set(DATA_HOLDER, cop.getId());
        this.breakAt = tier.rich() ? 0 : this.now() + STRING_MIN + this.random.nextInt(STRING_MAX - STRING_MIN);
        boolean hadBat = this.carries(CARRY_BAT);
        this.setCarry(CARRY_BAT | CARRY_SPRAY, false);
        if (hadBat) {
            this.spawnAtLocation(level, new ItemStack(ModItems.BASEBALL_BAT));
        }
        this.giveBack(level, cop);
        this.hasSmoke = false;
        Fx.say(this, tier.rich() ? "poliziotti.say.caught_rich" : "poliziotti.say.caught_poor", 4, 70, Fx.STYLE_SAY);
        return CuffResult.DONE;
    }

    /** The cop holding it lets go, or another cop takes it. */
    public void setHolder(@Nullable ServerPlayer cop) {
        this.holder = cop == null ? null : cop.getUUID();
        this.entityData.set(DATA_HOLDER, cop == null ? -1 : cop.getId());
    }

    public boolean heldBy(Player p) {
        return this.holder != null && this.holder.equals(p.getUUID());
    }

    public @Nullable UUID holder() {
        return this.holder;
    }

    /** Into a prison (already riding it). */
    public void jail(ServerLevel level, Prison prison) {
        this.setPhase(Phase.JAILED);
        this.stop();
        this.breakAt = prison instanceof CardboardPrison ? this.now() + BOX_MIN + this.random.nextInt(BOX_MAX - BOX_MIN) : 0;
        this.setHolder(null);
        Fx.say(this, "poliziotti.say.jailed", 4, 70, Fx.STYLE_SAY);
    }

    /** Everything stolen goes back: things to their owner (or the chest), animals down, windows mended. */
    private void giveBack(ServerLevel level, ServerPlayer cop) {
        for (Loot l : this.loot) {
            ItemStack s = l.stack().copy();
            if (l.emeralds()) {
                Entity v = this.byUuid(level, this.victim);
                if (v instanceof Villager villager && villager.isAlive()) {
                    Fx.say(villager, "poliziotti.say.thanks", 3, 70, Fx.STYLE_SAY);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 1.8, villager.getZ(), 10, 0.4, 0.4, 0.4, 0.0);
                } else {
                    Gadgets.give(cop, s);
                }
                continue;
            }
            if (l.player().isPresent()) {
                ServerPlayer owner = level.getServer().getPlayerList().getPlayer(l.player().get());
                if (owner != null) {
                    owner.sendSystemMessage(Component.translatable("poliziotti.msg.got_back", s.getHoverName(), cop.getDisplayName())
                            .withStyle(ChatFormatting.GREEN));
                    Gadgets.give(owner, s);
                    continue;
                }
            }
            if (l.chest().isPresent() && level.getBlockEntity(l.chest().get()) instanceof Container c) {
                s = HopperBlockEntity.addItem(null, c, s, null);
                c.setChanged();
                if (s.isEmpty()) {
                    continue;
                }
            }
            this.spawnAtLocation(level, s);
        }
        if (!this.loot.isEmpty()) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 0.8F);
        }
        this.loot.clear();
        this.setCarry(CARRY_SACK, false);
        for (Smashed s : this.smashed) {
            if (level.getBlockState(s.pos()).isAir()) {
                level.setBlock(s.pos(), s.state(), Block.UPDATE_ALL);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, s.pos().getX() + 0.5, s.pos().getY() + 0.5, s.pos().getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.0);
            }
        }
        if (!this.smashed.isEmpty()) {
            level.playSound(null, this.smashed.get(0).pos(), SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        this.smashed.clear();
    }

    private void dropAnimal(ServerLevel level) {
        Entity p = this.getFirstPassenger();
        if (p instanceof Animal a) {
            a.stopRiding();
            Vec3 side = this.getLookAngle().multiply(1, 0, 1).normalize().scale(1.2);
            a.teleportTo(this.getX() + side.x, this.getY(), this.getZ() + side.z);
            a.setDeltaMovement(side.x * 0.3, 0.3, side.z * 0.3);
        }
    }

    /** Released from a prison (or giving up): an honest villager again, or gone if it never was one. */
    public void redeem(ServerLevel level, @Nullable Vec3 at, boolean announce) {
        if (this.isPassenger()) {
            this.stopRiding();
        }
        if (at != null) {
            this.teleportTo(at.x, at.y, at.z);
        }
        this.dropAnimal(level);
        if (!this.loot.isEmpty()) {
            for (Loot l : this.loot) {
                this.spawnAtLocation(level, l.stack().copy());
            }
            this.loot.clear();
        }
        if (announce) {
            Fx.send(level, Fx.REDEEMED, this, 0.0F);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
        Villager v = this.convertTo(EntityTypes.VILLAGER, ConversionParams.single(this, false, false), villager -> {
            villager.setVillagerData(this.getVillagerData());
            villager.setVillagerDataFinalized(true);
            villager.setOffers(this.getOffers().copy());
            villager.setVillagerXp(this.getVillagerXp());
            villager.setAttached(ModData.REDEEMED, true);
        });
        if (v != null && announce) {
            Fx.say(v, "poliziotti.say.redeemed", 3, 80, Fx.STYLE_SAY);
        }
    }

    // ------------------------------------------------------------------ villager bits we do not want

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.isEmpty() && Gadgets.isPoliceThing(stack)) {
            return InteractionResult.PASS;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (this.level() instanceof ServerLevel level && player instanceof ServerPlayer sp) {
            if (this.phase() == Phase.CUFFED && stack.isEmpty() && ModData.isCop(sp)) {
                if (this.heldBy(sp) && sp.isShiftKeyDown()) {
                    this.setHolder(null);
                    sp.sendOverlayMessage(Component.translatable("poliziotti.msg.let_go", this.nicknameText()));
                } else if (!this.heldBy(sp)) {
                    this.setHolder(sp);
                    sp.sendOverlayMessage(Component.translatable("poliziotti.msg.took", this.nicknameText()).withStyle(ChatFormatting.GOLD));
                }
            } else if (!this.isCaught()) {
                Fx.say(this, "poliziotti.say.busy", 3, 40, Fx.STYLE_SAY);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void setLastHurtByMob(@Nullable LivingEntity hurtBy) {
        // no gossip: the golems must not go after the cops
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        // the stolen animal, held up above the head
        move.accept(passenger, this.getX(), this.getY() + this.getBbHeight() + 0.25, this.getZ());
        if (passenger instanceof LivingEntity l) {
            l.yBodyRot = this.yBodyRot + 90.0F;
            l.setYHeadRot(this.yBodyRot + 90.0F);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean canBreed() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return !this.isCaught() && super.isPushable();
    }

    @Override
    public boolean shouldShowName() {
        return false;
    }

    @Override
    public void thunderHit(ServerLevel level, net.minecraft.world.entity.LightningBolt bolt) {
        // no witch
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("Phase", this.phase().ordinal());
        out.putInt("Crime", this.crime.ordinal());
        out.putBoolean("Masked", this.masked());
        out.putInt("Cuffs", this.cuffs());
        out.putInt("Carry", this.entityData.get(DATA_CARRY));
        out.putFloat("Grit", this.grit());
        out.putInt("Nick", this.nickname());
        out.putFloat("Temper", this.temper);
        out.putBoolean("Smoke", this.hasSmoke);
        out.putBoolean("WasVillager", this.wasVillager);
        out.putInt("PhaseLength", this.phaseLength);
        out.putInt("BreakIn", this.breakAt > 0 ? Math.max(1, this.breakAt - this.now()) : 0);
        out.storeNullable("Target", BlockPos.CODEC, this.targetPos);
        out.storeNullable("TargetId", UUIDUtil.CODEC, this.targetId);
        out.storeNullable("Face", Direction.CODEC, this.wallFace);
        out.storeNullable("Holder", UUIDUtil.CODEC, this.holder);
        out.storeNullable("Victim", UUIDUtil.CODEC, this.victim);
        out.store("Loot", Loot.CODEC.listOf(), List.copyOf(this.loot));
        out.store("Smashed", Smashed.CODEC.listOf(), List.copyOf(this.smashed));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        Phase p = Phase.byOrdinal(in.getIntOr("Phase", 0));
        this.entityData.set(DATA_PHASE, p.ordinal());
        this.crime = CrimeKind.byOrdinal(in.getIntOr("Crime", 0)) == null ? CrimeKind.BURGLARY : CrimeKind.byOrdinal(in.getIntOr("Crime", 0));
        this.entityData.set(DATA_CRIME, this.crime.ordinal());
        this.entityData.set(DATA_MASKED, in.getBooleanOr("Masked", false));
        this.entityData.set(DATA_CUFFS, in.getIntOr("Cuffs", 0));
        this.entityData.set(DATA_CARRY, in.getIntOr("Carry", 0));
        this.entityData.set(DATA_GRIT, in.getFloatOr("Grit", MAX_GRIT));
        this.entityData.set(DATA_NICK, in.getIntOr("Nick", 0));
        this.temper = in.getFloatOr("Temper", 0.5F);
        this.hasSmoke = in.getBooleanOr("Smoke", false);
        this.wasVillager = in.getBooleanOr("WasVillager", false);
        this.phaseLength = in.getIntOr("PhaseLength", 0);
        int breakIn = in.getIntOr("BreakIn", 0);
        this.breakAt = breakIn > 0 ? (int) this.level().getGameTime() + breakIn : 0;
        this.targetPos = in.read("Target", BlockPos.CODEC).orElse(null);
        this.targetId = in.read("TargetId", UUIDUtil.CODEC).orElse(null);
        this.wallFace = in.read("Face", Direction.CODEC).orElse(null);
        this.holder = in.read("Holder", UUIDUtil.CODEC).orElse(null);
        this.victim = in.read("Victim", UUIDUtil.CODEC).orElse(null);
        this.loot.clear();
        this.loot.addAll(in.read("Loot", Loot.CODEC.listOf()).orElse(List.of()));
        this.smashed.clear();
        this.smashed.addAll(in.read("Smashed", Smashed.CODEC.listOf()).orElse(List.of()));
        if (p == Phase.CRIME) {
            // half way through: just run
            this.entityData.set(DATA_PHASE, Phase.ESCAPE.ordinal());
        }
    }

    /** For the command: what it is doing. */
    public String describe() {
        return this.phase().name().toLowerCase() + " " + this.crime.id + (this.loot.isEmpty() ? "" : " +" + this.loot.size()) + " grit "
                + String.format("%.1f", this.grit());
    }

    /** The command: does a crime right now. */
    public void forceCrime(ServerLevel level) {
        this.beginCrime(level);
    }

    public AABB area(double r) {
        return this.getBoundingBox().inflate(r);
    }

    public static boolean isWall(ServerLevel level, BlockPos pos, Direction face) {
        BlockState s = level.getBlockState(pos);
        return s.isFaceSturdy(level, pos, face) && !s.is(BlockTags.LEAVES) && level.getBlockState(pos.relative(face)).isAir()
                && level.getBlockState(pos.relative(face).below()).isFaceSturdy(level, pos.relative(face).below(), Direction.UP);
    }
}
