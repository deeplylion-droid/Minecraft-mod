package com.soldi.entity;

import com.soldi.ModSounds;
import com.soldi.game.Directing;
import com.soldi.net.Fx;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The tax collector: he appears with a puff in front of everybody at the same moment, holds out his hand, shuts
 * the money in his case and goes; who cannot pay gets his stamp. Nobody can touch him and he keeps up with who
 * runs away.
 */
public class Collector extends Entity {
    /** What he is doing: the names of the model's animations. */
    public static final int ASK = 1;
    public static final int TAKE = 2;
    public static final int GREET = 3;
    public static final int STAMP = 4;

    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(Collector.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_WALK = SynchedEntityData.defineId(Collector.class, EntityDataSerializers.BOOLEAN);

    /** The tick he starts to hold out his hand. */
    private static final int ASK_AT = 6;
    /** After the money: shutting the case (or stamping), the goodbye, and gone. */
    private static final int TAKE_TICKS = 24;
    private static final int STAMP_TICKS = 30;
    private static final int GREET_TICKS = 22;
    private static final double DISTANCE = 1.9;

    /** Who visits whom now (server). */
    private static final Map<UUID, Collector> VISITS = new HashMap<>();

    private UUID target;
    private int actionTicks;
    private boolean settled;
    /** Which side of the player he stands on (degrees from where he looks). */
    private float side;
    /** Client: when the action in course began, in its own ticks. */
    public int actionSince;
    /** Client: how far he walked, for the legs. */
    public float walked;
    public float walkedO;

    public Collector(EntityType<? extends Collector> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Sends one to {@code p}. */
    public static void visit(ServerPlayer p) {
        Collector c = new Collector(ModEntities.COLLECTOR, p.level());
        c.target = p.getUUID();
        Vec3 at = c.place(p);
        c.setPos(at);
        c.face(p);
        c.setYBodyRot(c.getYRot());
        p.level().addFreshEntity(c);
        VISITS.put(p.getUUID(), c);
        puff(p.level(), at);
        p.level().playSound(null, at.x, at.y + 1.0, at.z, ModSounds.COLLECTOR_PUFF, SoundSource.NEUTRAL, 0.8F, 1.0F);
    }

    /** He got the money (or found nothing: {@code broke}). */
    public static void paid(ServerPlayer p, boolean broke) {
        Collector c = VISITS.get(p.getUUID());
        if (c == null || c.isRemoved()) {
            return;
        }
        c.settled = true;
        c.act(broke ? STAMP : TAKE);
        Fx.near(p, broke ? Fx.STAMPED : Fx.TAXED, p.getId(), c.getId(), "");
    }

    private static void puff(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.9, at.z, 14, 0.25, 0.5, 0.25, 0.02);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ACTION, 0);
        builder.define(DATA_WALK, false);
    }

    private void act(int action) {
        this.entityData.set(DATA_ACTION, action);
        this.actionTicks = 0;
    }

    public int action() {
        return this.entityData.get(DATA_ACTION);
    }

    public boolean walking() {
        return this.entityData.get(DATA_WALK);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ACTION.equals(accessor)) {
            this.actionSince = this.tickCount;
        }
    }

    // ------------------------------------------------------------------ where he stands

    /** A free place near the player: in front of him if there is room, else at his side or behind. */
    private Vec3 place(ServerPlayer p) {
        for (float a : new float[]{this.side, 0.0F, 35.0F, -35.0F, 70.0F, -70.0F, 110.0F, -110.0F, 180.0F}) {
            Vec3 at = spot(p, a, DISTANCE);
            if (free(p.level(), at)) {
                this.side = a;
                return at;
            }
        }
        this.side = 0.0F;
        return spot(p, 0.0F, 1.0);
    }

    private static Vec3 spot(ServerPlayer p, float side, double distance) {
        float yaw = (p.getYRot() + side) * Mth.DEG_TO_RAD;
        double x = p.getX() - Mth.sin(yaw) * distance;
        double z = p.getZ() + Mth.cos(yaw) * distance;
        // on the ground there, if it is about at his height
        double y = p.getY();
        ServerLevel level = p.level();
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos below = BlockPos.containing(x, p.getY() + dy - 0.05, z);
            var shape = level.getBlockState(below).getCollisionShape(level, below);
            if (!shape.isEmpty()) {
                double top = below.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                if (top <= p.getY() + 1.05) {
                    y = top;
                }
                break;
            }
        }
        return new Vec3(x, y, z);
    }

    private static boolean free(ServerLevel level, Vec3 at) {
        BlockPos feet = BlockPos.containing(at.x, at.y + 0.1, at.z);
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
    }

    private void face(ServerPlayer p) {
        double dx = p.getX() - this.getX();
        double dz = p.getZ() - this.getZ();
        if (dx * dx + dz * dz > 1.0e-4) {
            this.setYRot((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.walkedO = this.walked;
            if (this.walking()) {
                this.walked += 1.0F;
            }
            return;
        }
        ServerPlayer p = this.target == null ? null : level.getServer().getPlayerList().getPlayer(this.target);
        if (p == null || p.level() != level || this.tickCount > 200) {
            this.leave(level);
            return;
        }
        // he keeps his place in front of who runs
        if (!p.isSpectator()) {
            Vec3 want = this.place(p);
            Vec3 way = want.subtract(this.position());
            double d = way.length();
            boolean walk = d > 0.35;
            if (walk) {
                this.setPos(d > 12.0 ? want : this.position().add(way.scale(Math.min(1.0, Math.max(0.45, d * 0.25) / d))));
            }
            this.entityData.set(DATA_WALK, walk);
            this.face(p);
        } else {
            this.entityData.set(DATA_WALK, false);
        }
        this.actionTicks++;
        switch (this.action()) {
            case 0 -> {
                if (this.tickCount >= ASK_AT) {
                    this.act(ASK);
                }
            }
            case ASK -> {
                if (this.tickCount > Directing.VISIT + 20 && !this.settled) {
                    // nobody paid (the match ended...): he just goes
                    this.act(GREET);
                }
            }
            case TAKE -> {
                if (this.actionTicks >= TAKE_TICKS) {
                    this.act(GREET);
                }
            }
            case STAMP -> {
                if (this.actionTicks >= STAMP_TICKS) {
                    this.leave(level);
                }
            }
            default -> {
                if (this.actionTicks >= GREET_TICKS) {
                    this.leave(level);
                }
            }
        }
    }

    private void leave(ServerLevel level) {
        puff(level, this.position());
        level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), ModSounds.COLLECTOR_PUFF, SoundSource.NEUTRAL, 0.6F, 1.2F);
        VISITS.remove(this.target, this);
        this.discard();
    }

    // ------------------------------------------------------------------ nobody touches him

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
