package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A giant clam on the sea bed, with a pearl inside. It opens and shuts by itself: it stays open for
 * a few seconds, quivers, snaps shut, waits, opens again. Reaching in (right click) takes a second:
 * done while it is open the diver comes away with the pearl; if it shuts in the meantime it has
 * them by the hand, under water, until somebody beats on the shell (the friends count double) or it
 * lets go by itself. Hitting an open clam makes it snap at once (also on a friend's hand). The
 * pearl grows back after two days.
 */
public class GiantClam extends Entity {
    public static final int OPEN = 0;
    public static final int QUIVER = 1;
    public static final int CLOSED = 2;
    public static final int OPENING = 3;
    public static final int QUIVER_TICKS = 16;
    public static final int CLOSED_TICKS = 64;
    public static final int OPENING_TICKS = 26;
    /** How long the hand is in. */
    public static final int REACH_TICKS = 18;
    /** How long it holds a hand if nobody helps. */
    public static final int TRAP_TICKS = 240;
    /** Blows on the shell that free the hand (the trapped diver's count one, the others' two). */
    public static final int FREE_BLOWS = 6;
    public static final int PEARL_TICKS = 48000;
    /** How wide it opens (degrees). */
    public static final float OPEN_ANGLE = 38.0F;
    /** How far from its middle it holds the diver. */
    public static final double HOLD = 1.15;

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(GiantClam.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> STATE_TIME = SynchedEntityData.defineId(GiantClam.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> PEARL = SynchedEntityData.defineId(GiantClam.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> TRAPPED = SynchedEntityData.defineId(GiantClam.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> REACHING = SynchedEntityData.defineId(GiantClam.class, EntityDataSerializers.INT);

    private int openFor = 90;
    private long pearlAt;
    private @Nullable UUID reacher;
    private long reachStart;
    private @Nullable UUID trapped;
    private long trapStart;
    private int blows;
    private boolean settled;

    public GiantClam(EntityType<? extends GiantClam> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, CLOSED);
        builder.define(STATE_TIME, 0L);
        builder.define(PEARL, true);
        builder.define(TRAPPED, -1);
        builder.define(REACHING, -1);
    }

    public int state() {
        return this.entityData.get(STATE);
    }

    public boolean pearl() {
        return this.entityData.get(PEARL);
    }

    public void setPearl(boolean pearl) {
        this.entityData.set(PEARL, pearl);
    }

    /** The entity id of the diver it holds by the hand (-1 nobody). */
    public int trappedId() {
        return this.entityData.get(TRAPPED);
    }

    /** The entity id of the diver whose hand is going in (-1 nobody). */
    public int reachingId() {
        return this.entityData.get(REACHING);
    }

    /** When this side saw a hand start going in (its own tick count). */
    private int reachSeen;

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (REACHING.equals(key) && this.reachingId() >= 0) {
            this.reachSeen = this.tickCount;
        }
    }

    /** Ticks since the hand started going in, as this side saw it. */
    public float reachAge(float partial) {
        return this.tickCount - this.reachSeen + partial;
    }

    public float stateAge(float partial) {
        return Math.max(0.0F, this.level().getGameTime() - this.entityData.get(STATE_TIME) + partial);
    }

    private void setState(int state) {
        this.entityData.set(STATE, state);
        this.entityData.set(STATE_TIME, this.level().getGameTime());
    }

    /** How open the shell is, 0..1 (the same on the server and on every client). */
    public float open(float partial) {
        float age = this.stateAge(partial);
        switch (this.state()) {
            case OPEN:
                // it breathes a little
                return 1.0F - 0.05F * (0.5F + 0.5F * Mth.sin(age * 0.11F));
            case QUIVER: {
                float k = age / QUIVER_TICKS;
                return 0.95F - 0.1F * k + 0.07F * Mth.sin(age * 2.6F) * k;
            }
            case OPENING: {
                float t = Mth.clamp(age / OPENING_TICKS, 0.0F, 1.0F);
                return t * t * (3.0F - 2.0F * t);
            }
            default: {
                // snap: shut in two ticks, a small bounce; holding a hand it stays ajar and chews
                float shut = Math.max(0.0F, 1.0F - age / 2.0F);
                float bounce = age > 2.0F && age < 8.0F ? 0.06F * Mth.sin((age - 2.0F) / 6.0F * Mth.PI) : 0.0F;
                float hand = this.trappedId() >= 0 ? 0.13F + 0.035F * Mth.sin(age * 0.9F) : 0.0F;
                return Math.max(shut + bounce, hand);
            }
        }
    }

    /** Where it keeps the diver: on a ring round its middle, at its own height. */
    public Vec3 holdSpot(Vec3 diver) {
        double dx = diver.x - this.getX(), dz = diver.z - this.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 1.0E-3) {
            float yaw = this.getYRot() * Mth.DEG_TO_RAD;
            dx = -Mth.sin(yaw);
            dz = Mth.cos(yaw);
            d = 1.0;
        }
        return new Vec3(this.getX() + dx / d * HOLD, this.getY() + 0.05, this.getZ() + dz / d * HOLD);
    }

    // ------------------------------------------------------------------ players

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        int st = this.state();
        if (this.trapped != null) {
            sp.sendOverlayMessage(Component.translatable("naufraghi.clam.busy"));
            return InteractionResult.SUCCESS;
        }
        if (st == CLOSED || st == OPENING && this.stateAge(0.0F) < OPENING_TICKS * 0.6F) {
            sp.sendOverlayMessage(Component.translatable("naufraghi.clam.closed"));
            return InteractionResult.SUCCESS;
        }
        if (!this.pearl()) {
            sp.sendOverlayMessage(Component.translatable("naufraghi.clam.empty"));
            return InteractionResult.SUCCESS;
        }
        if (this.reacher != null) {
            return InteractionResult.SUCCESS;
        }
        this.reacher = sp.getUUID();
        this.reachStart = this.level().getGameTime();
        this.entityData.set(REACHING, sp.getId());
        sp.swing(hand, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
        sp.sendOverlayMessage(Component.translatable("naufraghi.clam.reaching"));
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved() || !(source.getEntity() instanceof Player p) || p.isSpectator()) {
            return false;
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SHULKER_BOX_CLOSE, SoundSource.NEUTRAL, 0.7F, 1.5F + this.random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.7, this.getZ(), 6, 0.4, 0.15, 0.4, 0.02);
        if (this.trapped != null) {
            this.blows += p.getUUID().equals(this.trapped) ? 1 : 2;
            if (Shark.DEBUG) {
                com.naufraghi.Naufraghi.LOGGER.info("[clam] hit by {}: {} blows of {}", p.getName().getString(), this.blows, FREE_BLOWS);
            }
            if (this.blows >= FREE_BLOWS) {
                this.release(level, p);
            }
            return false;
        }
        // startled: it shuts at once, on whatever is inside
        int st = this.state();
        if (st != CLOSED) {
            this.snap(level);
        }
        return false;
    }

    private @Nullable ServerPlayer player(ServerLevel level, @Nullable UUID id) {
        return id != null && level.getPlayerByUUID(id) instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() ? p : null;
    }

    /** It shuts: on the hand that was going in, if there is one. */
    private void snap(ServerLevel level) {
        long now = level.getGameTime();
        this.setState(CLOSED);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.CLAM_SNAP, SoundSource.NEUTRAL, 1.2F, 0.95F + this.random.nextFloat() * 0.1F);
        level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.6, this.getZ(), 26, 0.55, 0.2, 0.55, 0.08);
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, this.getX(), this.getY() + 0.8, this.getZ(), 10, 0.4, 0.2, 0.4, 0.05);
        ServerPlayer hand = this.player(level, this.reacher);
        boolean in = hand != null && now - this.reachStart >= 4 && hand.distanceToSqr(this) < 3.2 * 3.2;
        this.reacher = null;
        this.entityData.set(REACHING, -1);
        if (in) {
            this.trapped = hand.getUUID();
            this.trapStart = now;
            this.blows = 0;
            this.entityData.set(TRAPPED, hand.getId());
            hand.hurtServer(level, this.damageSources().source(ModDamage.CLAM, this), 2.0F);
            hand.sendSystemMessage(Component.translatable("naufraghi.clam.trapped").withStyle(ChatFormatting.RED));
            for (ServerPlayer other : level.players()) {
                if (other != hand && other.distanceToSqr(this) < 64.0 * 64.0) {
                    other.sendSystemMessage(Component.translatable("naufraghi.clam.trapped.other", hand.getDisplayName()).withStyle(ChatFormatting.GOLD));
                }
            }
        }
    }

    private void release(ServerLevel level, @Nullable Player by) {
        ServerPlayer p = this.player(level, this.trapped);
        this.trapped = null;
        this.entityData.set(TRAPPED, -1);
        // shut for a while, empty-handed
        this.setState(CLOSED);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.CLAM_OPEN, SoundSource.NEUTRAL, 0.8F, 1.3F);
        level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.6, this.getZ(), 16, 0.5, 0.2, 0.5, 0.06);
        if (p == null) {
            return;
        }
        if (by == null) {
            p.sendOverlayMessage(Component.translatable("naufraghi.clam.let_go"));
        } else if (by == p) {
            p.sendOverlayMessage(Component.translatable("naufraghi.clam.freed.self").withStyle(ChatFormatting.GREEN));
        } else {
            p.sendOverlayMessage(Component.translatable("naufraghi.clam.freed", by.getDisplayName()).withStyle(ChatFormatting.GREEN));
            if (by instanceof ServerPlayer saviour) {
                saviour.sendOverlayMessage(Component.translatable("naufraghi.clam.freed.by", p.getDisplayName()).withStyle(ChatFormatting.GREEN));
            }
        }
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!this.settled || this.tickCount % 40 == 0) {
            // it sits on the sea bed
            this.settled = true;
            if (!this.onGround()) {
                this.setDeltaMovement(0.0, -0.08, 0.0);
                this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
                this.settled = this.onGround();
            }
        }
        if (this.level() instanceof ServerLevel level) {
            this.serverTick(level);
        } else {
            this.clientTick();
        }
    }

    private void serverTick(ServerLevel level) {
        long now = level.getGameTime();
        long since = this.entityData.get(STATE_TIME);
        if (since > now || since == 0L) {
            // a new world, or just made
            this.setState(CLOSED);
            since = now - this.random.nextInt(CLOSED_TICKS);
            this.entityData.set(STATE_TIME, since);
        }
        long age = now - since;
        if (!this.pearl() && now >= this.pearlAt) {
            this.setPearl(true);
        }
        switch (this.state()) {
            case OPEN -> {
                if (age >= this.openFor) {
                    this.setState(QUIVER);
                }
            }
            case QUIVER -> {
                if (age >= QUIVER_TICKS) {
                    this.snap(level);
                }
            }
            case OPENING -> {
                if (age >= OPENING_TICKS) {
                    this.setState(OPEN);
                    this.openFor = 50 + this.random.nextInt(70);
                }
            }
            default -> {
                if (this.trapped != null) {
                    this.hold(level, now);
                } else if (age >= CLOSED_TICKS) {
                    this.setState(OPENING);
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.CLAM_OPEN, SoundSource.NEUTRAL, 0.9F, 0.9F + this.random.nextFloat() * 0.2F);
                }
            }
        }
        if (this.reacher != null) {
            ServerPlayer p = this.player(level, this.reacher);
            if (p == null || p.distanceToSqr(this) > 3.4 * 3.4) {
                this.reacher = null;
                this.entityData.set(REACHING, -1);
            } else if (now - this.reachStart >= REACH_TICKS && this.state() != CLOSED) {
                this.take(level, p);
            }
        }
    }

    /** The hand comes out with the pearl, and it shuts a moment later. */
    private void take(ServerLevel level, ServerPlayer p) {
        this.reacher = null;
        this.entityData.set(REACHING, -1);
        this.setPearl(false);
        this.pearlAt = level.getGameTime() + PEARL_TICKS;
        ItemStack pearl = new ItemStack(ModItems.PEARL);
        if (p.getMainHandItem().isEmpty()) {
            p.setItemInHand(InteractionHand.MAIN_HAND, pearl);
        } else {
            p.getInventory().placeItemBackInInventory(pearl, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.PEARL_TAKE, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.GLOW, this.getX(), this.getY() + 0.6, this.getZ(), 8, 0.2, 0.15, 0.2, 0.02);
        p.sendOverlayMessage(Component.translatable("naufraghi.clam.pearl").withStyle(ChatFormatting.AQUA));
        this.snap(level);
    }

    private void hold(ServerLevel level, long now) {
        ServerPlayer p = this.player(level, this.trapped);
        if (p == null || p.level() != level || p.distanceToSqr(this) > 12.0 * 12.0) {
            this.trapped = null;
            this.entityData.set(TRAPPED, -1);
            this.setState(CLOSED);
            return;
        }
        long held = now - this.trapStart;
        if (held >= TRAP_TICKS) {
            this.release(level, null);
            return;
        }
        Vec3 spot = this.holdSpot(p.position());
        if (p.position().distanceToSqr(spot) > 1.6 * 1.6) {
            p.teleportTo(spot.x, spot.y, spot.z);
        }
        if (held % 30 == 29) {
            p.hurtServer(level, this.damageSources().source(ModDamage.CLAM, this), 1.0F);
        }
        if (held % 6 == 0) {
            level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.7, this.getZ(), 3, 0.4, 0.1, 0.4, 0.03);
        }
        if (held % 20 == 0) {
            p.sendOverlayMessage(Component.translatable("naufraghi.clam.struggle", this.blows, FREE_BLOWS).withStyle(ChatFormatting.RED));
        }
    }

    private void clientTick() {
        int st = this.state();
        if (st == CLOSED && this.trappedId() < 0) {
            return;
        }
        // breath: a bubble now and then; the pearl glints
        if (this.random.nextInt(st == OPEN ? 14 : 5) == 0) {
            this.level().addParticle(ParticleTypes.BUBBLE, this.getX() + (this.random.nextDouble() - 0.5) * 0.9, this.getY() + 0.55,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.9, 0.0, 0.05, 0.0);
        }
        if (st == OPEN && this.pearl() && this.random.nextInt(18) == 0) {
            this.level().addParticle(ParticleTypes.WAX_OFF, this.getX() + (this.random.nextDouble() - 0.5) * 0.25, this.getY() + 0.5,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.25, 0.0, 0.02, 0.0);
        }
    }

    // ------------------------------------------------------------------ entity

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64.0 * 64.0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putBoolean("Pearl", this.pearl());
        output.putLong("PearlAt", this.pearlAt);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.setPearl(input.getBooleanOr("Pearl", true));
        this.pearlAt = input.getLongOr("PearlAt", 0L);
    }
}
