package com.natale.entity;

import com.natale.item.ModItems;
import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Santa's sleigh: five seats (the first to climb in drives), up to four harnessed reindeer in front (bring
 * them on a lead and right click the sleigh), and Stardust to fly (right click with it: 30 seconds of flight
 * each). Driving: forward and back, left and right to turn, jump to climb, sprint to dive. Without fuel it
 * glides down gently; without reindeer it only slides downhill.
 *
 * <p>Like a boat, the sleigh is moved by the client of whoever drives it (the server only keeps fuel,
 * reindeer and seats).
 */
public class Sleigh extends VehicleEntity {
    public static final int MAX_REINDEER = 4;
    public static final int SEATS = 5;
    public static final int FUEL_PER_DUST = 600;
    public static final int MAX_FUEL = 20 * 60 * 10;
    /** Seats: (side, height, forward) in blocks from the sleigh's feet. */
    private static final float[][] SEAT = {{0.42F, 0.62F, 0.32F}, {-0.42F, 0.62F, 0.32F}, {0.5F, 0.86F, -0.62F}, {0.0F, 0.86F, -0.62F}, {-0.5F, 0.86F, -0.62F}};

    /** The client sets this: the driving player's keys as Input flags (1 forward, 2 back, 4 left, 8 right, 16 jump, 64 sprint). */
    public static ToIntFunction<Player> INPUT = p -> 0;

    private static final EntityDataAccessor<Integer> DATA_REINDEER = SynchedEntityData.defineId(Sleigh.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RED_NOSES = SynchedEntityData.defineId(Sleigh.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FUEL = SynchedEntityData.defineId(Sleigh.class, EntityDataSerializers.INT);

    private final List<String> names = new ArrayList<>();
    private float turn;
    private boolean flying;
    private int bellTicks;
    /** For the renderer (client only): how far the reindeer legs have galloped, and how hard. */
    public float gallop;
    public float gallopO;
    public float gallopAmount;
    public float gallopAmountO;
    /** For the renderer (client only): nose up when climbing, leaning into the turns (degrees). */
    public float pitch;
    public float pitchO;
    public float bank;
    public float bankO;

    public Sleigh(EntityType<? extends Sleigh> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_REINDEER, 0);
        builder.define(DATA_RED_NOSES, 0);
        builder.define(DATA_FUEL, 0);
    }

    public int reindeer() {
        return this.entityData.get(DATA_REINDEER);
    }

    public boolean redNose(int i) {
        return (this.entityData.get(DATA_RED_NOSES) & (1 << i)) != 0;
    }

    public int fuel() {
        return this.entityData.get(DATA_FUEL);
    }

    public boolean flying() {
        return !this.onGround() && this.reindeer() > 0 && this.isVehicle();
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.06;
    }

    @Override
    public float maxUpStep() {
        return 1.05F;
    }

    @Override
    public boolean isFlyingVehicle() {
        return true;
    }

    @Override
    protected Item getDropItem() {
        return ModItems.SLEIGH;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ------------------------------------------------------------------ seats

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < SEATS;
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return this.getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        int i = Math.max(0, Math.min(SEATS - 1, this.getPassengers().indexOf(passenger)));
        float[] s = SEAT[i];
        return new Vec3(s[0], s[1], s[2]).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        super.positionRider(passenger, moveFunction);
        if (passenger.isLocalInstanceAuthoritative()) {
            passenger.setYRot(passenger.getYRot() + this.turn);
            passenger.setYHeadRot(passenger.getYHeadRot() + this.turn);
        }
        this.clamp(passenger);
    }

    private float clamp(Entity passenger) {
        passenger.setYBodyRot(this.getYRot());
        float delta = Mth.wrapDegrees(passenger.getYRot() - this.getYRot());
        float clamped = Mth.clamp(delta, -110.0F, 110.0F);
        passenger.setYRot(passenger.getYRot() + clamped - delta);
        return clamped - delta;
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        passenger.yRotO += this.clamp(passenger);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 side = new Vec3(this.getPassengers().indexOf(passenger) % 2 == 0 ? 1.6 : -1.6, 0.0, 0.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
        Vec3 at = this.position().add(side);
        BlockPos pos = BlockPos.containing(at.x, this.getY() + 0.5, at.z);
        if (this.level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(Vec3.atBottomCenterOf(pos)))) {
            return Vec3.atBottomCenterOf(pos);
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    // ------------------------------------------------------------------ clicks

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(ModItems.STARDUST)) {
            if (!this.level().isClientSide()) {
                if (this.fuel() + FUEL_PER_DUST > MAX_FUEL) {
                    player.sendOverlayMessage(Component.translatable("natale.sleigh.full").withStyle(ChatFormatting.GOLD));
                    return InteractionResult.SUCCESS;
                }
                int dust = player.isSecondaryUseActive() ? Math.min(stack.getCount(), (MAX_FUEL - this.fuel()) / FUEL_PER_DUST) : 1;
                this.entityData.set(DATA_FUEL, this.fuel() + dust * FUEL_PER_DUST);
                stack.consume(dust, player);
                this.playSound(ModSounds.SACK_DING, 0.8F, 1.4F);
                Fx.send((ServerLevel) this.level(), Fx.SLEIGH_BOOST, this, null, this.position().add(0, 0.8, 0), 0.0F, 48.0);
                player.sendOverlayMessage(Component.translatable("natale.sleigh.fuel", this.fuel() / 20).withStyle(ChatFormatting.YELLOW));
            }
            return InteractionResult.SUCCESS;
        }
        if (!this.level().isClientSide()) {
            List<Leashable> leashed = Leashable.leashableLeashedTo(player);
            int added = 0;
            for (Leashable l : leashed) {
                if (l instanceof Reindeer r && this.reindeer() < MAX_REINDEER && r.distanceTo(this) < 12.0F && !r.isBaby()) {
                    this.harness(r);
                    added++;
                }
            }
            if (added > 0) {
                this.playSound(ModSounds.SLEIGH_BELLS, 1.0F, 1.0F);
                player.sendOverlayMessage(Component.translatable("natale.sleigh.harnessed", this.reindeer(), MAX_REINDEER).withStyle(ChatFormatting.GREEN));
                return InteractionResult.SUCCESS;
            }
            if (!leashed.isEmpty() && this.reindeer() >= MAX_REINDEER) {
                player.sendOverlayMessage(Component.translatable("natale.sleigh.no_room").withStyle(ChatFormatting.GOLD));
                return InteractionResult.SUCCESS;
            }
        }
        if (player.isSecondaryUseActive()) {
            if (stack.isEmpty() && this.reindeer() > 0 && !this.isVehicle()) {
                if (!this.level().isClientSide()) {
                    this.unharness(player);
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide()) {
            return player.startRiding(this) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    private void harness(Reindeer r) {
        int i = this.reindeer();
        this.names.add(r.hasCustomName() ? r.getCustomName().getString() : "");
        if (r.redNose()) {
            this.entityData.set(DATA_RED_NOSES, this.entityData.get(DATA_RED_NOSES) | (1 << i));
        }
        this.entityData.set(DATA_REINDEER, i + 1);
        r.dropLeash();
        r.discard();
    }

    private void unharness(Player player) {
        ServerLevel level = (ServerLevel) this.level();
        int n = this.reindeer();
        for (int i = 0; i < n; i++) {
            Reindeer r = ModEntities.REINDEER.create(level, EntitySpawnReason.TRIGGERED);
            if (r == null) {
                continue;
            }
            Vec3 at = this.position().add(new Vec3((i % 2 == 0 ? 0.7 : -0.7), 0.0, 2.2 + 1.6 * (i / 2)).yRot(-this.getYRot() * Mth.DEG_TO_RAD));
            r.snapTo(at.x, this.getY() + 0.2, at.z, this.getYRot(), 0.0F);
            r.setRedNose(this.redNose(i));
            r.tameWithName(player);
            String name = i < this.names.size() ? this.names.get(i) : "";
            if (!name.isEmpty()) {
                r.setCustomName(Component.literal(name));
            }
            r.setLeashedTo(player, true);
            level.addFreshEntity(r);
        }
        this.names.clear();
        this.entityData.set(DATA_REINDEER, 0);
        this.entityData.set(DATA_RED_NOSES, 0);
        this.playSound(ModSounds.SLEIGH_BELLS, 0.7F, 0.8F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // passengers' own swings never break it from inside
        if (source.getEntity() != null && this.hasPassenger(source.getEntity())) {
            return false;
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected void destroy(ServerLevel level, DamageSource source) {
        super.destroy(level, source);
        // the reindeer run free (they are not lost)
        int n = this.reindeer();
        for (int i = 0; i < n; i++) {
            Reindeer r = ModEntities.REINDEER.create(level, EntitySpawnReason.TRIGGERED);
            if (r != null) {
                r.snapTo(this.getX() + (i - 1.5), this.getY() + 0.2, this.getZ(), this.getYRot(), 0.0F);
                r.setRedNose(this.redNose(i));
                level.addFreshEntity(r);
            }
        }
        this.entityData.set(DATA_REINDEER, 0);
    }

    // ------------------------------------------------------------------ movement

    @Override
    public void tick() {
        if (this.getHurtTime() > 0) {
            this.setHurtTime(this.getHurtTime() - 1);
        }
        if (this.getDamage() > 0.0F) {
            this.setDamage(this.getDamage() - 1.0F);
        }
        super.tick();
        if (this.isLocalInstanceAuthoritative()) {
            if (this.level().isClientSide() && this.getControllingPassenger() instanceof Player p) {
                this.drive(INPUT.applyAsInt(p));
            } else {
                this.coast();
            }
            this.move(MoverType.SELF, this.getDeltaMovement());
            if (this.onGround()) {
                this.flying = false;
            }
        } else {
            this.setDeltaMovement(Vec3.ZERO);
            this.turn = 0.0F;
        }
        this.applyEffectsFromBlocks();

        double speed = this.position().subtract(this.xo, this.yo, this.zo).horizontalDistance();
        this.gallopO = this.gallop;
        this.gallop += (float) Math.min(speed, 1.2) * 2.4F + (this.flying() ? 0.25F : 0.0F);
        if (this.level().isClientSide()) {
            this.gallopAmountO = this.gallopAmount;
            this.pitchO = this.pitch;
            this.bankO = this.bank;
            boolean air = this.flying();
            float amount = air ? 1.0F : (float) Math.min(1.0, speed * 4.0);
            this.gallopAmount += (amount - this.gallopAmount) * 0.2F;
            float yaw = Mth.wrapDegrees(this.getYRot() - this.yRotO);
            float bank = Mth.clamp(yaw * (air ? 4.5F : 1.5F), air ? -28.0F : -6.0F, air ? 28.0F : 6.0F);
            float pitch = air ? (float) Mth.clamp((this.getY() - this.yo) * 55.0, -24.0, 24.0) : 0.0F;
            this.bank += (bank - this.bank) * 0.25F;
            this.pitch += (pitch - this.pitch) * 0.2F;
        }

        if (this.level() instanceof ServerLevel level) {
            if (this.flying() && this.fuel() > 0 && this.getControllingPassenger() != null) {
                this.entityData.set(DATA_FUEL, this.fuel() - 1);
                if (this.fuel() == 200 && this.getControllingPassenger() instanceof Player p) {
                    p.sendOverlayMessage(Component.translatable("natale.sleigh.low").withStyle(ChatFormatting.RED));
                }
            }
            if (this.reindeer() > 0 && speed > 0.05 && --this.bellTicks <= 0) {
                this.bellTicks = 40;
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.SLEIGH_BELLS, SoundSource.NEUTRAL, 0.6F + (float) speed * 0.4F, 1.0F);
            }
        } else if (this.flying() && this.fuel() > 0 && this.reindeer() > 0) {
            // a trail of stardust behind the reindeer
            Vec3 back = new Vec3(0.0, 0.3, -1.4).yRot(-this.getYRot() * Mth.DEG_TO_RAD).add(this.position());
            for (int i = 0; i < 2; i++) {
                this.level().addParticle(ParticleTypes.END_ROD, back.x + (this.random.nextDouble() - 0.5) * 1.2, back.y + this.random.nextDouble() * 0.4,
                        back.z + (this.random.nextDouble() - 0.5) * 1.2, 0.0, -0.02, 0.0);
            }
            if (this.tickCount % 2 == 0) {
                Vec3 front = new Vec3(0.0, 0.5, 3.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD).add(this.position());
                this.level().addParticle(ParticleTypes.FIREWORK, front.x + (this.random.nextDouble() - 0.5), front.y, front.z + (this.random.nextDouble() - 0.5), 0.0, -0.05, 0.0);
            }
        }
    }

    /** Maximum speed in blocks a tick, on the ground and in the air, with {@code n} reindeer. */
    public static double groundSpeed(int n) {
        return n == 0 ? 0.0 : 0.30 + 0.06 * n;
    }

    public static double airSpeed(int n) {
        return n == 0 ? 0.0 : 0.55 + 0.12 * n;
    }

    private boolean slippery() {
        BlockState below = this.level().getBlockState(this.getBlockPosBelowThatAffectsMyMovement());
        return below.is(BlockTags.SNOW) || below.is(BlockTags.ICE) || this.level().getBlockState(this.blockPosition()).is(BlockTags.SNOW);
    }

    /** No driver: gravity and friction only. */
    private void coast() {
        Vec3 v = this.getDeltaMovement();
        double friction = this.onGround() ? (this.slippery() ? 0.96 : 0.8) : 0.98;
        this.setDeltaMovement(v.x * friction, v.y - this.getGravity(), v.z * friction);
        this.turn = 0.0F;
    }

    private void drive(int keys) {
        boolean forward = (keys & 1) != 0;
        boolean back = (keys & 2) != 0;
        boolean left = (keys & 4) != 0;
        boolean right = (keys & 8) != 0;
        boolean up = (keys & 16) != 0;
        boolean down = (keys & 64) != 0;
        int n = this.reindeer();
        boolean fuel = this.fuel() > 0 && n > 0;
        Vec3 v = this.getDeltaMovement();

        // turning: quicker when slow, never a spin on the spot without reindeer
        float rate = n == 0 ? 1.5F : this.flying ? 3.6F : 4.2F;
        this.turn = this.turn * 0.6F + ((right ? 1.0F : 0.0F) - (left ? 1.0F : 0.0F)) * rate * 0.4F;
        this.setYRot(this.getYRot() + this.turn);

        Vec3 dir = new Vec3(0.0, 0.0, 1.0).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
        double along = v.x * dir.x + v.z * dir.z;
        double max = this.flying ? airSpeed(n) : groundSpeed(n);
        double target = forward ? max : back ? (along > 0.05 ? 0.0 : -0.12 * Math.min(n, 1)) : along * (this.flying ? 0.985 : this.onGround() ? (this.slippery() ? 0.97 : 0.85) : 0.98);
        double accel = forward ? (this.flying ? 0.035 : 0.03) + 0.006 * n : back ? 0.04 : 1.0;
        double newAlong = along + Mth.clamp(target - along, -accel, accel);
        // the sideways part dies quickly (runners on snow, reindeer in the air)
        double sideX = v.x - dir.x * along;
        double sideZ = v.z - dir.z * along;
        double grip = this.onGround() ? 0.4 : 0.75;
        double vx = dir.x * newAlong + sideX * grip;
        double vz = dir.z * newAlong + sideZ * grip;

        double vy = v.y;
        if (up && fuel) {
            this.flying = true;
            vy = Math.min(0.5, Math.max(vy, 0.0) + 0.06);
        } else if (this.flying && fuel) {
            vy = down ? Math.max(-0.6, vy - 0.06) : vy * 0.8;
        } else if (this.flying) {
            // out of stardust: the reindeer glide down
            vy = Math.max(-0.2, vy - 0.02);
        } else {
            vy -= this.getGravity();
        }
        this.setDeltaMovement(vx, vy, vz);
    }

    // ------------------------------------------------------------------ save

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DATA_REINDEER, Mth.clamp(input.getIntOr("Reindeer", 0), 0, MAX_REINDEER));
        this.entityData.set(DATA_RED_NOSES, input.getIntOr("RedNoses", 0));
        this.entityData.set(DATA_FUEL, input.getIntOr("Fuel", 0));
        this.names.clear();
        for (int i = 0; i < this.reindeer(); i++) {
            this.names.add(input.getStringOr("Name" + i, ""));
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Reindeer", this.reindeer());
        output.putInt("RedNoses", this.entityData.get(DATA_RED_NOSES));
        output.putInt("Fuel", this.fuel());
        for (int i = 0; i < this.names.size(); i++) {
            output.putString("Name" + i, this.names.get(i));
        }
    }
}
