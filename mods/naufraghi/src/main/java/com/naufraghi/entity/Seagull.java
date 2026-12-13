package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The seagull: circles high over the beach and the raft crying, glides, now and then comes down to
 * stand on the sand or on the raft; takes off when someone comes close or hits it. A thief: it dives on
 * whoever holds food (or on food left on the ground), snatches it and flies off with it.
 */
public class Seagull extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(Seagull.class, EntityDataSerializers.BOOLEAN);
    /** Food it stole (drawn in its beak). */
    private static final EntityDataAccessor<net.minecraft.world.item.ItemStack> CARRIED = SynchedEntityData.defineId(Seagull.class,
            EntityDataSerializers.ITEM_STACK);
    private java.util.@Nullable UUID thief;
    /** The hatching: the baby turtle it has been sent after, and how long it has been at it (or carrying it). */
    private @Nullable Hatchling prey;
    private int preyTicks;
    /** A player this near a hatchling keeps the gulls off it. */
    public static final double GUARD = 3.0;
    /** How fast it dives (blocks a tick), and how long it flies with a hatchling before it is gone for good. */
    public static final double DIVE = 0.5;
    public static final int CARRY_TICKS = 200;
    private int diveTicks;
    /** (2.1) a newcomer waits three to eight minutes before it even thinks of stealing. */
    private int stealCooldown = 3600 + (int) (Math.random() * 6000);
    /** Sent by /naufraghi gabbiano: the next try ignores the thieves' rule. */
    private boolean provoked;
    /** How loud its cries are (2.1: the players could not stand them). */
    private static final float CALL = 0.4F;
    private int eatTimer;
    private Vec3 centre = Vec3.ZERO;
    private double angle;
    private int dir = 1;
    private int timer = 600;
    private @Nullable Vec3 landing;
    private double speed = 0.3;

    // client
    public float flap;
    public float flapO;
    public float glide;

    public Seagull(EntityType<? extends Seagull> type, Level level) {
        super(type, level);
        this.xpReward = 1;
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FLYING_SPEED, 0.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLYING, true);
        builder.define(CARRIED, net.minecraft.world.item.ItemStack.EMPTY);
    }

    public net.minecraft.world.item.ItemStack carried() {
        return this.entityData.get(CARRIED);
    }

    public boolean flying() {
        return this.entityData.get(FLYING);
    }

    private void setFlying(boolean f) {
        this.entityData.set(FLYING, f);
        this.setNoGravity(f);
    }

    @Override
    protected void registerGoals() {
    }

    private double ground(Level level, double x, double z) {
        int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return Math.max(h, level.getSeaLevel());
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        this.timer--;
        Player near = level.getNearestPlayer(this, 40.0);
        if (this.stealCooldown > 0) {
            this.stealCooldown--;
        }
        if (this.huntingSafely(level, near)) {
            return;
        }
        if (this.thieving(level, near)) {
            return;
        }
        if (this.flying()) {
            if (this.centre == Vec3.ZERO || this.tickCount % 200 == 0) {
                this.centre = near != null ? near.position() : this.position();
            }
            Vec3 goal;
            double wantY;
            if (this.landing != null) {
                goal = this.landing;
                wantY = this.landing.y;
                if (this.position().distanceTo(this.landing) < 0.6 || this.onGround()) {
                    this.landing = null;
                    this.setFlying(false);
                    this.timer = 200 + this.random.nextInt(400);
                    this.setDeltaMovement(Vec3.ZERO);
                    return;
                }
            } else {
                this.angle += this.dir * 0.012;
                double r = 14.0 + 6.0 * Math.sin(this.tickCount * 0.01 + this.getId());
                goal = new Vec3(this.centre.x + Math.cos(this.angle) * r, 0, this.centre.z + Math.sin(this.angle) * r);
                wantY = this.ground(level, goal.x, goal.z) + 11.0 + 4.0 * Math.sin(this.tickCount * 0.02 + this.getId());
                if (this.timer <= 0) {
                    this.landing = this.landingSpot(level);
                    this.timer = 400 + this.random.nextInt(800);
                    if (this.random.nextInt(3) == 0) {
                        this.dir = -this.dir;
                    }
                }
            }
            this.fly(goal, wantY);
        } else {
            // on the ground: a few steps now and then; off when someone comes close or time is up
            if (near != null && near.distanceTo(this) < 4.5 || this.timer <= 0 || this.isInWater() && !this.onGround()) {
                this.setFlying(true);
                this.setDeltaMovement(this.getDeltaMovement().add(0, 0.45, 0));
                this.playSound(ModSounds.SEAGULL_FLAP, 0.5F, 1.0F);
                this.timer = 600 + this.random.nextInt(900);
                return;
            }
            if (this.random.nextInt(80) == 0) {
                this.getNavigation().moveTo(this.getX() + this.random.nextGaussian() * 2, this.getY(), this.getZ() + this.random.nextGaussian() * 2, 0.6);
            }
        }
    }

    /**
     * The thief: someone with food in their hand (or food left on the ground) and the gull dives, snatches
     * one piece and flies off with it, crying; a while later it has eaten it. Hit it before and it drops it.
     */
    private boolean thieving(ServerLevel level, @Nullable Player near) {
        net.minecraft.world.item.ItemStack carried = this.carried();
        if (!carried.isEmpty()) {
            if (!this.flying()) {
                this.setFlying(true);
            }
            Vec3 away = near != null ? this.position().subtract(near.position()) : Vec3.directionFromRotation(0, this.getYRot());
            away = new Vec3(away.x, 0, away.z);
            if (away.lengthSqr() < 1.0E-4) {
                away = new Vec3(1, 0, 0);
            }
            Vec3 goal = this.position().add(away.normalize().scale(10.0));
            this.fly(goal, this.ground(level, goal.x, goal.z) + 16.0);
            if (--this.eatTimer <= 0) {
                this.entityData.set(CARRIED, net.minecraft.world.item.ItemStack.EMPTY);
                this.playSound(ModSounds.SEAGULL_CRY, CALL, 1.3F);
                this.stealCooldown = 12000 + this.random.nextInt(6000);
            }
            return true;
        }
        if (this.thief != null) {
            net.minecraft.world.entity.Entity t = level.getEntity(this.thief);
            boolean ok = t != null && t.isAlive() && ++this.diveTicks < 160 && (t instanceof Player p ? food(p) != null
                    : t instanceof net.minecraft.world.entity.item.ItemEntity ie && isFood(ie.getItem()));
            if (!ok) {
                this.thief = null;
                return false;
            }
            Vec3 goal = t instanceof Player ? t.getEyePosition().add(0, -0.55, 0) : t.position().add(0, 0.2, 0);
            if (!this.flying()) {
                this.setFlying(true);
            }
            Vec3 to = goal.subtract(this.position());
            double d = to.length();
            float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 14.0F));
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
            this.setDeltaMovement(to.scale(Math.min(0.55, d) / Math.max(d, 1.0E-4)));
            this.setXRot((float) Mth.clamp(-to.y / Math.max(d, 0.1) * 60.0, -45, 45));
            if (d < 1.3) {
                this.snatch(level, t);
                this.thief = null;
            }
            return true;
        }
        if (this.stealCooldown == 0 && this.tickCount % 100 == 0 && (this.provoked || this.random.nextInt(6) == 0 && Thieves.open(level))
                && level.getGameRules().get(com.naufraghi.server.ModRules.SEAGULL_THIEVES)) {
            for (Player p : level.players()) {
                if (!p.isCreative() && !p.isSpectator() && p.distanceToSqr(this) < 28 * 28 && food(p) != null
                        && (this.provoked || Thieves.mayRob(level, p))) {
                    this.thief = p.getUUID();
                    this.diveTicks = 0;
                    this.playSound(ModSounds.SEAGULL_CRY, CALL, 1.1F);
                    return true;
                }
            }
            for (net.minecraft.world.entity.item.ItemEntity ie : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    this.getBoundingBox().inflate(24.0), ie -> isFood(ie.getItem()) && ie.onGround())) {
                this.thief = ie.getUUID();
                this.diveTicks = 0;
                return true;
            }
            this.stealCooldown = 600;
        }
        return false;
    }

    // ------------------------------------------------------------------ the hatching

    /** Has it something else to do (or in its claws)? */
    public boolean busy() {
        return this.prey != null || this.thief != null || !this.carried().isEmpty() || this.isVehicle();
    }

    /** Is it after this hatchling, or carrying it? */
    public boolean after(Hatchling h) {
        return this.prey == h || h.getVehicle() == this;
    }

    /** Sent after a baby turtle on the sand. */
    public boolean hunt(Hatchling h) {
        if (this.busy() || !this.isAlive()) {
            return false;
        }
        this.prey = h;
        this.preyTicks = 0;
        h.hunter = this;
        this.landing = null;
        if (!this.flying()) {
            this.setFlying(true);
            this.setDeltaMovement(this.getDeltaMovement().add(0, 0.45, 0));
        }
        this.playSound(ModSounds.SEAGULL_CRY, CALL, 0.85F);
        return true;
    }

    private void letGo(Hatchling h) {
        if (h.hunter == this) {
            h.hunter = null;
        }
        if (this.prey == h) {
            this.prey = null;
        }
    }

    /**
     * The hatching: it dives on the baby turtle it was sent after. Somebody standing by the little
     * one and it gives up; else it takes it in its claws and flies off over the sea: hit it in time
     * and it lets go.
     */
    private boolean huntingSafely(ServerLevel level, @Nullable Player near) {
        try {
            return this.hunting(level, near);
        } catch (RuntimeException e) {
            com.naufraghi.Naufraghi.LOGGER.error("A gull's hunt failed", e);
            this.prey = null;
            this.ejectPassengers();
            return false;
        }
    }

    private boolean hunting(ServerLevel level, @Nullable Player near) {
        if (this.getFirstPassenger() instanceof Hatchling h) {
            if (!this.flying()) {
                this.setFlying(true);
            }
            Vec3 away = near != null ? this.position().subtract(near.position()) : Vec3.directionFromRotation(0, this.getYRot());
            away = new Vec3(away.x, 0, away.z);
            if (away.lengthSqr() < 1.0E-4) {
                away = new Vec3(1, 0, 0);
            }
            Vec3 goal = this.position().add(away.normalize().scale(10.0));
            this.fly(goal, this.ground(level, goal.x, goal.z) + 13.0);
            if (++this.preyTicks > CARRY_TICKS) {
                h.stopRiding();
                com.naufraghi.turtle.Hatching.taken(level, h, this);
                h.discard();
                this.letGo(h);
                this.playSound(ModSounds.SEAGULL_CRY, CALL, 1.3F);
                this.stealCooldown = Math.max(this.stealCooldown, 600);
                this.timer = 600 + this.random.nextInt(600);
            }
            return true;
        }
        Hatchling h = this.prey;
        if (h == null) {
            return false;
        }
        if (!h.onLand() || ++this.preyTicks > 260) {
            this.letGo(h);
            return false;
        }
        Vec3 to = h.position().add(0, 0.2, 0).subtract(this.position());
        double d = to.length();
        if (d < 8.0) {
            Player guard = level.getNearestPlayer(h.getX(), h.getY(), h.getZ(), GUARD, e -> !e.isSpectator());
            if (guard != null) {
                // somebody is watching over it: not this one
                this.letGo(h);
                Vec3 v = this.getDeltaMovement();
                this.setDeltaMovement(v.x * 0.5, 0.45, v.z * 0.5);
                this.playSound(ModSounds.SEAGULL_CRY, CALL, 1.4F);
                this.timer = 400 + this.random.nextInt(300);
                com.naufraghi.turtle.Hatching.scared(level, this, guard);
                return false;
            }
        }
        if (!this.flying()) {
            this.setFlying(true);
        }
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 16.0F));
        this.yBodyRot = this.getYRot();
        this.yHeadRot = this.getYRot();
        this.setDeltaMovement(to.scale(Math.min(DIVE, d) / Math.max(d, 1.0E-4)));
        this.setXRot((float) Mth.clamp(-to.y / Math.max(d, 0.1) * 60.0, -45, 45));
        if (d < 0.9) {
            this.prey = null;
            if (h.startRiding(this, true, true)) {
                this.preyTicks = 0;
                this.playSound(ModSounds.SEAGULL_CRY, CALL, 1.2F);
                this.playSound(ModSounds.SEAGULL_FLAP, 0.5F, 1.0F);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, h.getX(), h.getY() + 0.2, h.getZ(), 5, 0.15, 0.1, 0.15, 0.01);
                com.naufraghi.turtle.Hatching.snatched(level, h, this);
            } else {
                this.letGo(h);
            }
        }
        return true;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(net.minecraft.world.entity.Entity passenger, net.minecraft.world.entity.EntityDimensions dimensions, float scale) {
        // in its claws, under the belly
        return new Vec3(0.0, -0.16, 0.0);
    }

    /** For /naufraghi gabbiano: ready to steal right now. */
    public void provoke() {
        this.stealCooldown = 0;
        this.provoked = true;
    }

    private static boolean isFood(net.minecraft.world.item.ItemStack s) {
        return !s.isEmpty() && s.has(net.minecraft.core.component.DataComponents.FOOD);
    }

    /** The food in a player's hands, or null. */
    private static net.minecraft.world.item.@Nullable ItemStack food(Player p) {
        if (isFood(p.getMainHandItem())) {
            return p.getMainHandItem();
        }
        return isFood(p.getOffhandItem()) ? p.getOffhandItem() : null;
    }

    private void snatch(ServerLevel level, net.minecraft.world.entity.Entity t) {
        net.minecraft.world.item.ItemStack taken = net.minecraft.world.item.ItemStack.EMPTY;
        if (t instanceof Player p) {
            net.minecraft.world.item.ItemStack held = food(p);
            if (held != null) {
                taken = held.split(1);
                if (p instanceof net.minecraft.server.level.ServerPlayer sp) {
                    sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("naufraghi.seagull.stole", taken.getHoverName())
                            .withStyle(net.minecraft.ChatFormatting.YELLOW));
                }
            }
        } else if (t instanceof net.minecraft.world.entity.item.ItemEntity ie) {
            taken = ie.getItem().split(1);
            if (ie.getItem().isEmpty()) {
                ie.discard();
            }
        }
        if (!taken.isEmpty()) {
            Thieves.robbed(level, t instanceof Player p ? p : null);
            this.provoked = false;
            this.entityData.set(CARRIED, taken);
            this.eatTimer = 300 + this.random.nextInt(200);
            this.playSound(ModSounds.SEAGULL_CRY, CALL, 1.25F);
            this.playSound(ModSounds.SEAGULL_FLAP, 0.5F, 1.0F);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, this.getX(), this.getY() + 0.3, this.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
        }
    }

    /** It lets go of what it stole. */
    private void dropCarried(ServerLevel level) {
        net.minecraft.world.item.ItemStack c = this.carried();
        if (!c.isEmpty()) {
            this.spawnAtLocation(level, c);
            this.entityData.set(CARRIED, net.minecraft.world.item.ItemStack.EMPTY);
            this.stealCooldown = 1200;
        }
    }

    /** A sand block or a raft near the circle to stand on. */
    private @Nullable Vec3 landingSpot(ServerLevel level) {
        for (Raft r : com.naufraghi.raft.Rafts.near(level, this.getBoundingBox().inflate(32.0))) {
            if (this.random.nextBoolean()) {
                var keys = new java.util.ArrayList<>(r.tiles().keySet());
                int k = keys.get(this.random.nextInt(keys.size()));
                return new Vec3(r.getX() + Raft.kx(k), r.deckY() + 0.05, r.getZ() + Raft.kz(k));
            }
        }
        for (int i = 0; i < 12; i++) {
            double x = this.getX() + this.random.nextGaussian() * 16;
            double z = this.getZ() + this.random.nextGaussian() * 16;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            BlockPos below = BlockPos.containing(x, y - 1, z);
            if (level.getBlockState(below).is(BlockTags.SAND) && !level.getFluidState(below.above()).is(FluidTags.WATER)) {
                return new Vec3(Mth.floor(x) + 0.5, y, Mth.floor(z) + 0.5);
            }
        }
        return null;
    }

    private void fly(Vec3 goal, double wantY) {
        Vec3 to = new Vec3(goal.x - this.getX(), 0, goal.z - this.getZ());
        float yaw = this.getYRot();
        if (to.lengthSqr() > 0.01) {
            float want = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            yaw = Mth.approachDegrees(yaw, want, this.landing != null ? 8.0F : 4.0F);
        }
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        double want = this.landing != null ? Math.min(0.3, 0.06 + to.length() * 0.05) : 0.3;
        this.speed += Mth.clamp(want - this.speed, -0.02, 0.02);
        double dy = Mth.clamp(wantY - this.getY(), -0.15, 0.12);
        Vec3 f = Vec3.directionFromRotation(0, yaw);
        this.setDeltaMovement(f.x * this.speed, dy, f.z * this.speed);
        this.setXRot((float) Mth.clamp(-dy * 120.0, -30, 30));
    }

    @Override
    public void travel(Vec3 input) {
        if (this.flying()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            if (this.horizontalCollision) {
                this.setDeltaMovement(this.getDeltaMovement().add(0, 0.2, 0));
            }
        } else {
            super.travel(input);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.flapO = this.flap;
            Vec3 v = new Vec3(this.getX() - this.xo, this.getY() - this.yo, this.getZ() - this.zo);
            // flap climbing and slowly; glide when fast and level or going down
            boolean gliding = v.y < 0.02 && v.horizontalDistance() > 0.18 && Math.sin(this.tickCount * 0.05 + this.getId()) > -0.3;
            this.glide += ((gliding ? 1.0F : 0.0F) - this.glide) * 0.1F;
            this.flap += this.flying() ? 0.6F * (1.0F - 0.85F * this.glide) : 0.0F;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt) {
            this.dropCarried(level);
            this.thief = null;
            if (this.getFirstPassenger() instanceof Hatchling) {
                // it lets the little turtle go
                this.ejectPassengers();
                this.preyTicks = 0;
                com.naufraghi.turtle.Hatching.dropped(level, this, source.getEntity());
            }
            if (this.prey != null) {
                this.letGo(this.prey);
            }
        }
        if (hurt && !this.flying()) {
            this.setFlying(true);
            this.setDeltaMovement(this.getDeltaMovement().add(0, 0.5, 0));
        }
        if (hurt) {
            this.landing = null;
            this.timer = 900;
        }
        return hurt;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.SEAGULL_CRY;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 1600;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SEAGULL_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.SEAGULL_HURT;
    }

    @Override
    protected float getSoundVolume() {
        return CALL;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return distance > 64.0 * 64.0;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Flying", this.flying());
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        super.readAdditionalSaveData(input);
        // a gull saved while standing comes back standing, not hovering over the sand
        this.setFlying(input.getBooleanOr("Flying", true));
    }
}
