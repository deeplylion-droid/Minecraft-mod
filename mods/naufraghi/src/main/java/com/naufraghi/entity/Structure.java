package com.naufraghi.entity;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Something built from a pile and set down on the ground or on the raft: the water filter, the rain
 * catcher, the sail, the anchor, the crate, the grill, the fish trap. It faces whoever built it; right
 * click uses it; crouch and hit it twice to take it back as an item. On a raft it rides along with it.
 */
public abstract class Structure extends Entity {
    /** The raft it stands on (entity id, -1 none) and where on it (blocks, from the raft's origin). */
    private static final EntityDataAccessor<Integer> RAFT = SynchedEntityData.defineId(Structure.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> OFFSET = SynchedEntityData.defineId(Structure.class, EntityDataSerializers.VECTOR3);
    /** Two crouched hits take a structure back: this is how long the second one may take (ticks). */
    private static final int BREAK_WINDOW = 30;
    private int breakHits;
    private long lastBreakHit;

    protected Structure(EntityType<? extends Structure> type, Level level) {
        super(type, level);
    }

    /** The item that sets it down (and that it gives back). */
    public abstract ItemStack item();

    /** Right click (both sides; the client only for the swing). */
    protected abstract InteractionResult use(Player player, InteractionHand hand, ItemStack stack);

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RAFT, -1);
        builder.define(OFFSET, new Vector3f());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        return this.use(player, hand, player.getItemInHand(hand));
    }

    /** Which way it faces. */
    public Vec3 forward() {
        float yaw = this.getYRot() * ((float) Math.PI / 180.0F);
        return new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
    }

    /** A point in its own frame: blocks to its right, up, forward. */
    public Vec3 local(double right, double up, double forward) {
        float yaw = this.getYRot() * ((float) Math.PI / 180.0F);
        Vec3 f = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        Vec3 r = new Vec3(-Math.cos(yaw), 0.0, -Math.sin(yaw));
        return new Vec3(this.getX() + r.x * right + f.x * forward, this.getY() + up, this.getZ() + r.z * right + f.z * forward);
    }

    /** How big it is drawn right after being built (it pops into shape). */
    public float popScale(float partial) {
        float t = (this.tickCount + partial) / 8.0F;
        if (t >= 1.0F) {
            return 1.0F;
        }
        // overshoot a little, then settle
        return (float) (1.0 + Math.sin(t * Math.PI) * 0.18 - (1.0 - t) * 0.6);
    }

    // ------------------------------------------------------------------ riding a raft

    public void attachTo(@Nullable Raft raft) {
        if (raft == null) {
            this.entityData.set(RAFT, -1);
            return;
        }
        this.entityData.set(RAFT, raft.getId());
        this.entityData.set(OFFSET, new Vector3f((float) (this.getX() - raft.getX()), (float) (this.getY() - raft.getY()), (float) (this.getZ() - raft.getZ())));
    }

    public @Nullable Raft raft() {
        int id = this.entityData.get(RAFT);
        return id >= 0 && this.level().getEntity(id) instanceof Raft r && r.isAlive() ? r : null;
    }

    public Vector3fc raftOffset() {
        return this.entityData.get(OFFSET);
    }

    // ------------------------------------------------------------------ taking it back

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved() || this.isInvulnerableToBase(source)) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            this.takeAway(level, false);
            return true;
        }
        if (!(source.getEntity() instanceof Player p) || source.getDirectEntity() != p) {
            return false;
        }
        if (!p.isShiftKeyDown()) {
            p.sendOverlayMessage(Component.translatable("naufraghi.structure.break_hint"));
            return false;
        }
        if (p.getAbilities().instabuild) {
            this.takeAway(level, true);
            return true;
        }
        long now = level.getGameTime();
        if (now - this.lastBreakHit > BREAK_WINDOW) {
            this.breakHits = 0;
        }
        this.lastBreakHit = now;
        if (++this.breakHits >= 2) {
            this.takeAway(level, false);
        } else {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARMOR_STAND_HIT, SoundSource.BLOCKS, 1.0F, 0.9F);
        }
        return true;
    }

    /** Gives back the item (and whatever it holds), with a puff of wood chips. */
    public void takeAway(ServerLevel level, boolean creative) {
        if (!creative) {
            this.spawnAtLocation(level, this.item());
        }
        this.dropContents(level);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_PLANKS.defaultBlockState()), this.getX(),
                this.getY() + this.getBbHeight() * 0.5, this.getZ(), 20, this.getBbWidth() * 0.3, this.getBbHeight() * 0.3, this.getBbWidth() * 0.3,
                0.05);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0F, 0.9F);
        this.discard();
    }

    /** Things kept inside (the crate's items) are dropped when it is taken away. */
    protected void dropContents(ServerLevel level) {
    }

    @Override
    public ItemStack getPickResult() {
        return this.item();
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        Raft raft = this.raft();
        if (raft != null) {
            Vector3fc o = this.raftOffset();
            this.setPos(raft.getX() + o.x(), raft.getY() + o.y(), raft.getZ() + o.z());
            this.setDeltaMovement(Vec3.ZERO);
        } else {
            if (!this.level().isClientSide() && this.entityData.get(RAFT) >= 0) {
                this.entityData.set(RAFT, -1); // the raft is gone: fall
            }
            if (!this.onGround() || this.getDeltaMovement().lengthSqr() > 1.0E-6) {
                this.applyGravity();
                this.move(MoverType.SELF, this.getDeltaMovement());
                double drag = this.isInWater() ? 0.6 : 0.98;
                this.setDeltaMovement(this.getDeltaMovement().multiply(0.5, drag, 0.5));
            }
        }
        if (this.level() instanceof ServerLevel level) {
            this.serverTick(level);
        } else {
            this.clientTick();
        }
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    protected void serverTick(ServerLevel level) {
    }

    protected void clientTick() {
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    /** Values for the renderer (levels, angles...), meaning per kind. */
    public void renderValues(float[] out, float partial) {
    }
}
