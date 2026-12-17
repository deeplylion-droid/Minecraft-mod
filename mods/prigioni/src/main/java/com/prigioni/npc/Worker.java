package com.prigioni.npc;

import com.prigioni.entity.ModEntities;
import com.prigioni.market.Market;
import com.prigioni.util.Talk;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The people who work around the prisons and cannot be hurt: Tonino the market's seller, the bus driver, the
 * pilot, the firemen. Each one has a job (it decides the hat they wear and what they do).
 */
public class Worker extends Npc {
    public enum Job {
        SELLER, DRIVER, PILOT, FIREFIGHTER;

        public static Job of(int i) {
            return i >= 0 && i < values().length ? values()[i] : SELLER;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_JOB = SynchedEntityData.defineId(Worker.class, EntityDataSerializers.INT);

    private @Nullable Vec3 home;
    private int greet;

    public Worker(EntityType<? extends Worker> type, Level level) {
        super(type, level);
        this.setPermanentlyInvulnerable(true);
    }

    public static @Nullable Worker create(ServerLevel level, Job job, Vec3 at) {
        Worker w = ModEntities.WORKER.create(level, EntitySpawnReason.EVENT);
        if (w == null) {
            return null;
        }
        w.setJob(job);
        w.setSkin(switch (job) {
            case SELLER -> "tonino";
            case DRIVER -> "driver";
            case PILOT -> "pilot";
            case FIREFIGHTER -> "firefighter";
        }, false);
        if (job == Job.SELLER) {
            w.setCustomName(net.minecraft.network.chat.Component.translatable("prigioni.market.seller"));
            w.setCustomNameVisible(true);
        }
        w.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(w);
        return w;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_JOB, 0);
    }

    public Job job() {
        return Job.of(this.entityData.get(DATA_JOB));
    }

    public void setJob(Job job) {
        this.entityData.set(DATA_JOB, job.ordinal());
    }

    public void setHome(Vec3 home) {
        this.home = home;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.job() == Job.SELLER) {
            if (this.home != null && this.position().distanceToSqr(this.home) > 1.0) {
                this.walkTo(this.home, 0.7, 100);
            }
            Player near = level.getNearestPlayer(this, 6.0);
            if (near != null) {
                this.getLookControl().setLookAt(near, 30.0F, 30.0F);
                if (--this.greet <= 0) {
                    this.greet = 400 + this.random.nextInt(400);
                    this.restartAction(WAVE);
                    Talk.bubble(level, this, "prigioni.talk.seller", 70, Talk.STYLE_SAY);
                }
            }
        } else if (!this.isPassenger() && this.job() != Job.FIREFIGHTER || this.tickCount > 20 * 300) {
            // a driver or a pilot out of the vehicle (the vehicle is gone)
            this.discard();
        } else if (this.isPassenger() && this.job() == Job.FIREFIGHTER && this.getVehicle() instanceof com.prigioni.vehicle.Vehicle v) {
            this.setAction(v.sprayTarget() != null ? SPRAY : NONE);
            if (v.sprayTarget() != null) {
                this.getLookControl().setLookAt(Vec3.atCenterOf(v.sprayTarget()));
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.job() == Job.SELLER) {
            if (player instanceof ServerPlayer sp) {
                Market.openShop(sp);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getEntity() instanceof Player p && p.isCreative() && p.isShiftKeyDown()) {
            return super.hurtServer(level, source, damage);
        }
        return false;
    }

    @Override
    public boolean isPushable() {
        return this.job() != Job.SELLER && super.isPushable();
    }

    @Override
    public boolean shouldBeSaved() {
        return this.job() == Job.SELLER && super.shouldBeSaved();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("Job", this.job().ordinal());
        if (this.home != null) {
            out.putDouble("HomeX", this.home.x);
            out.putDouble("HomeY", this.home.y);
            out.putDouble("HomeZ", this.home.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        this.setJob(Job.of(in.getIntOr("Job", 0)));
        double x = in.getDoubleOr("HomeX", Double.NaN);
        if (!Double.isNaN(x)) {
            this.home = new Vec3(x, in.getDoubleOr("HomeY", 0.0), in.getDoubleOr("HomeZ", 0.0));
        }
    }
}
