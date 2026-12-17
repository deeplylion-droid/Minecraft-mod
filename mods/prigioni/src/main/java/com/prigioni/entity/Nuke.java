package com.prigioni.entity;

import com.prigioni.ModDamage;
import com.prigioni.ModSounds;
import com.prigioni.data.Side;
import com.prigioni.npc.Prisoner;
import com.prigioni.prison.Prisons;
import com.prigioni.util.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The bomb: falls whistling, and where it lands a prison becomes ruins. */
public class Nuke extends Entity {
    public static final double RADIUS = 46.0;
    public static final float MAX_DAMAGE = 36.0F;
    private int target = -1;

    public Nuke(EntityType<? extends Nuke> type, Level level) {
        super(type, level);
    }

    public void setTarget(Side side) {
        this.target = side.ordinal();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            return;
        }
        Vec3 v = this.getDeltaMovement();
        v = new Vec3(v.x * 0.98, Math.max(-2.2, v.y - 0.05), v.z * 0.98);
        this.setDeltaMovement(v);
        this.move(MoverType.SELF, v);
        if (this.onGround() || this.horizontalCollision || this.tickCount > 400) {
            this.explode((ServerLevel) this.level());
        }
    }

    private void explode(ServerLevel level) {
        Vec3 at = this.position();
        com.prigioni.Prigioni.LOG.info("The bomb falls at {}", BlockPos.containing(at).toShortString());
        Fx.send(level, Fx.NUKE, null, null, at, 1.0F, 800.0);
        for (ServerPlayer p : level.players()) {
            double d = p.position().distanceTo(at);
            // everybody hears it (once each: a packet of its own, near the player, so far ones hear it too), the near ones feel it
            Vec3 from = d < 40.0 ? at : p.position().add(at.subtract(p.position()).normalize().scale(30.0));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.NUKE_BOOM), SoundSource.HOSTILE,
                    from.x, from.y, from.z, 4.0F, 1.0F, level.getRandom().nextLong()));
            if (d < 220.0) {
                Fx.to(p, Fx.SHAKE, (float) Math.max(0.2, 1.0 - d / 220.0) * 3.0F);
            }
        }
        DamageSource src = ModDamage.source(level, ModDamage.NUKE, this, null);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(RADIUS))) {
            if (e instanceof Prisoner pr && pr.state() == Prisoner.State.FLYING) {
                continue;
            }
            double d = e.position().distanceTo(at);
            if (d > RADIUS) {
                continue;
            }
            float k = (float) (1.0 - d / RADIUS);
            e.hurtServer(level, src, MAX_DAMAGE * k);
            Vec3 push = e.position().subtract(at).normalize().scale(2.2 * k);
            e.push(push.x, 0.6 * k + 0.2, push.z);
            e.needsSync = true;
        }
        Side side = Side.byOrdinal(this.target);
        if (side != null) {
            Prisons.ruin(level.getServer(), side);
            Fx.banner(level.getServer(), "prigioni.banner.nuked", 0xFF6020, 120, Fx.SOUND_NONE, side.prisonKey());
        }
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
