package com.letale.entity;

import com.letale.ModSounds;
import com.letale.hazard.Hazards;
import com.letale.item.LeperPieceItem;
import com.letale.leprosy.LeperPart;
import com.letale.leprosy.Leprosy;
import com.letale.util.Fx;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A piece fallen off a leper (or thrown by someone): it bounces and rolls (the eye looks at whoever
 * passes by), whoever walks over it picks it up, a punch kicks it away. Thrown hard it bonks who it
 * hits; thrown at its owner it goes back to its place. After five minutes it is gone.
 */
public class LeperPiece extends Entity {
    private static final EntityDataAccessor<Integer> DATA_PART = SynchedEntityData.defineId(LeperPiece.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DATA_OWNER = SynchedEntityData.defineId(LeperPiece.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_NAME = SynchedEntityData.defineId(LeperPiece.class, EntityDataSerializers.STRING);
    /** Five minutes on the ground. */
    public static final int LIFE = 6000;
    /** Nobody picks it up for this long (who threw it: twice as long). */
    public static final int PICKUP_DELAY = 20;
    /** The leper himself does not pick up a piece that has just fallen for this long. */
    public static final int OWNER_DELAY = 80;
    /** Faster than this, it bonks. */
    public static final double BONK_SPEED = 0.3;

    private @Nullable UUID thrower;
    private int pickupDelay = PICKUP_DELAY;
    /** The client turns it as it rolls. */
    public float roll;
    public float oRoll;

    public LeperPiece(EntityType<? extends LeperPiece> type, Level level) {
        super(type, level);
    }

    public void setup(LeperPart part, Player owner, Vec3 at, Vec3 velocity, @Nullable Entity thrownBy) {
        this.setup(part, owner.getUUID(), owner.getName().getString(), at, velocity, thrownBy);
    }

    public void setup(LeperPart part, UUID owner, String name, Vec3 at, Vec3 velocity, @Nullable Entity thrownBy) {
        this.entityData.set(DATA_PART, part.ordinal());
        this.entityData.set(DATA_OWNER, owner.toString());
        this.entityData.set(DATA_NAME, name);
        this.setPos(at.x, at.y, at.z);
        this.setDeltaMovement(velocity);
        this.setYRot(this.random.nextFloat() * 360.0F);
        this.thrower = thrownBy == null ? null : thrownBy.getUUID();
        this.pickupDelay = thrownBy == null ? PICKUP_DELAY : PICKUP_DELAY * 2;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_PART, 0);
        builder.define(DATA_OWNER, "");
        builder.define(DATA_NAME, "");
    }

    public LeperPart part() {
        return LeperPart.of(this.entityData.get(DATA_PART));
    }

    public @Nullable UUID owner() {
        try {
            String s = this.entityData.get(DATA_OWNER);
            return s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public String ownerName() {
        return this.entityData.get(DATA_NAME);
    }

    public ItemStack item() {
        UUID owner = this.owner();
        return LeperPieceItem.of(this.part(), owner == null ? new UUID(0L, 0L) : owner, this.ownerName());
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 before = this.getDeltaMovement();
        this.applyGravity();
        this.move(MoverType.SELF, this.getDeltaMovement());
        Vec3 after = this.getDeltaMovement();
        double vx = after.x;
        double vy = after.y;
        double vz = after.z;
        if (this.horizontalCollision) {
            // off the walls
            if (Math.abs(vx) < 1.0E-6 && Math.abs(before.x) > 1.0E-3) {
                vx = -before.x * 0.45;
            }
            if (Math.abs(vz) < 1.0E-6 && Math.abs(before.z) > 1.0E-3) {
                vz = -before.z * 0.45;
            }
        }
        if (this.onGround() && this.verticalCollision && before.y < -0.12) {
            // a bounce, smaller each time
            vy = -before.y * 0.45;
            vx *= 0.75;
            vz *= 0.75;
            if (!this.level().isClientSide() && before.y < -0.25) {
                this.playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.5F, 1.3F + this.random.nextFloat() * 0.3F);
            }
        } else if (this.onGround()) {
            vx *= 0.8;
            vz *= 0.8;
        }
        Vec3 v = new Vec3(vx, vy, vz).scale(0.985);
        if (this.isInWater()) {
            v = v.scale(0.8).add(0.0, 0.02, 0.0);
        }
        this.setDeltaMovement(v);
        if (this.level().isClientSide()) {
            this.oRoll = this.roll;
            double speed = v.horizontalDistance();
            if (speed > 0.003) {
                this.roll += (float) (speed * 70.0);
                this.setYRot((float) (Math.atan2(-v.x, v.z) * (180.0 / Math.PI)));
            }
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (this.tickCount > LIFE) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, this.getX(), this.getY() + 0.1, this.getZ(), 4, 0.1, 0.1, 0.1, 0.01);
            this.discard();
            return;
        }
        if (this.pickupDelay > 0) {
            this.pickupDelay--;
        }
        if (v.lengthSqr() > BONK_SPEED * BONK_SPEED && this.thrower != null && this.bonk(level, v)) {
            return;
        }
        if (this.pickupDelay == 0) {
            this.pickup(level);
        }
    }

    private boolean bonk(ServerLevel level, Vec3 v) {
        AABB box = this.getBoundingBox().expandTowards(v).inflate(0.3);
        for (Entity e : level.getEntities(this, box, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
            if (e.getUUID().equals(this.thrower) && this.tickCount < 8) {
                continue;
            }
            ServerPlayer by = this.thrower == null ? null : (level.getPlayerByUUID(this.thrower) instanceof ServerPlayer sp ? sp : null);
            if (e instanceof ServerPlayer target && target.getUUID().equals(this.owner()) && Leprosy.missing(target, this.part())) {
                // thrown at him: it goes back where it was
                Leprosy.reattach(target, this.part(), by);
                this.discard();
                return true;
            }
            level.playSound(null, e.getX(), e.getEyeY(), e.getZ(), ModSounds.PIECE_BONK, SoundSource.PLAYERS, 1.0F, 0.9F + this.random.nextFloat() * 0.3F);
            Fx.send(level, Fx.BONK, null, null, e.getEyePosition(), Vec3.ZERO, 0.0F, 48.0);
            Vec3 push = v.multiply(1, 0, 1).normalize().scale(0.25);
            e.setDeltaMovement(e.getDeltaMovement().add(push.x, 0.12, push.z));
            if (e instanceof ServerPlayer target) {
                target.needsSync = true;
                Component what = this.item().getHoverName();
                if (by != null) {
                    Hazards.note(target, "letale.leper.bonked_by", by.getName(), what);
                    Hazards.note(by, "letale.leper.bonk", target.getName());
                } else {
                    Hazards.note(target, "letale.leper.bonked", what);
                }
            }
            this.setDeltaMovement(v.scale(-0.25));
            this.thrower = null;
            return false;
        }
        return false;
    }

    private void pickup(ServerLevel level) {
        UUID owner = this.owner();
        for (Player p : level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(0.6, 0.3, 0.6),
                p -> p.isAlive() && !p.isSpectator())) {
            // the leper leaves his own piece there a little longer, so that the others see it roll
            if (p.getUUID().equals(owner) && this.thrower == null && this.tickCount < OWNER_DELAY) {
                continue;
            }
            if (this.take(level, p)) {
                return;
            }
        }
    }

    private boolean take(ServerLevel level, Player p) {
        ItemStack stack = this.item();
        Component name = stack.getHoverName();
        if (!p.getInventory().add(stack)) {
            return false;
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.4F);
        if (p instanceof ServerPlayer sp) {
            Hazards.note(sp, "letale.leper.picked", name);
        }
        this.discard();
        return true;
    }

    /** Right click: you pick it up at once. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            this.take(level, player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved() || !(source.getEntity() instanceof Player p)) {
            return false;
        }
        // a kick: it flies away
        Vec3 look = p.getViewVector(1.0F);
        this.setDeltaMovement(look.x * 0.6, 0.3, look.z * 0.6);
        this.thrower = p.getUUID();
        this.playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.7F, 1.2F);
        return true;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isAttackable() {
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        return this.item();
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DATA_PART, input.getIntOr("part", 0));
        this.entityData.set(DATA_OWNER, input.getStringOr("owner", ""));
        this.entityData.set(DATA_NAME, input.getStringOr("name", ""));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("part", this.entityData.get(DATA_PART));
        output.putString("owner", this.entityData.get(DATA_OWNER));
        output.putString("name", this.entityData.get(DATA_NAME));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 48.0 * 48.0;
    }
}
