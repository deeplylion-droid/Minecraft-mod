package com.elementi.entity;

import com.elementi.ModDamage;
import com.elementi.ModParticles;
import com.elementi.ModSounds;
import com.elementi.config.Settings;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import com.elementi.game.MatchData;
import com.elementi.net.Fx;
import com.elementi.rule.Bodies;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What gas leaves behind: it hurts the monsters, makes the friends retch, and with a flame it blows up. */
public class GasCloud extends Entity {
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(GasCloud.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(GasCloud.class, EntityDataSerializers.INT);

    private @Nullable UUID owner;
    /** Ticks before a flame can set it off (whoever made it gets out first). */
    private int fuse = 12;
    /** Another cloud blew up next to this one. */
    private boolean burnSoon;

    public GasCloud(EntityType<? extends GasCloud> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    public static GasCloud make(ServerLevel level, ServerPlayer by, Vec3 at, double radius, int ticks, Vec3 drift) {
        GasCloud gas = new GasCloud(ModEntities.GAS, level);
        gas.owner = by.getUUID();
        gas.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        gas.entityData.set(RADIUS, (float) radius);
        gas.entityData.set(LIFE, ticks);
        gas.setDeltaMovement(drift);
        level.addFreshEntity(gas);
        return gas;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RADIUS, 3.0F);
        builder.define(LIFE, 160);
    }

    /** It opens in half a second and thins out in the last second and a half. */
    public float radius() {
        float r = this.entityData.get(RADIUS);
        return r * Mth.clamp(0.4F + this.tickCount / 16.0F, 0.0F, 1.0F);
    }

    public float thickness() {
        return Mth.clamp((this.entityData.get(LIFE) - this.tickCount) / 30.0F, 0.0F, 1.0F);
    }

    public Vec3 centre() {
        return this.position().add(0.0, Math.min(1.1, this.radius() * 0.45), 0.0);
    }

    public boolean inside(Vec3 p) {
        Vec3 c = p.subtract(this.centre());
        double r = this.radius();
        return c.x * c.x + c.z * c.z < r * r && Math.abs(c.y) < Math.max(1.6, r * 0.75);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = this.getDeltaMovement();
        if (v.lengthSqr() > 1.0E-5) {
            Vec3 next = this.position().add(v);
            if (this.level().getBlockState(BlockPos.containing(next.add(0, 0.5, 0))).isSuffocating(this.level(), BlockPos.containing(next.add(0, 0.5, 0)))) {
                this.setDeltaMovement(Vec3.ZERO);
            } else {
                this.setPos(next);
                this.setDeltaMovement(v.scale(0.985));
            }
        }
        if (this.level().isClientSide()) {
            this.clientFx();
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (this.tickCount > this.entityData.get(LIFE)) {
            this.discard();
            return;
        }
        if (this.fuse > 0) {
            this.fuse--;
        } else if (this.tickCount % 4 == 0) {
            Entity flame = this.flame(level);
            if (flame != null || this.burnSoon || this.burning(level)) {
                this.explode(flame);
                return;
            }
        }
        if (this.tickCount % 10 == 0) {
            this.affect(level);
        }
    }

    private AABB box() {
        double r = this.radius();
        Vec3 c = this.centre();
        double h = Math.max(1.6, r * 0.75);
        return new AABB(c.x - r, c.y - h, c.z - r, c.x + r, c.y + h, c.z + r);
    }

    /** Somebody on fire in the middle of it; fire himself is enough. */
    private @Nullable Entity flame(ServerLevel level) {
        for (Entity e : level.getEntities(this, this.box(), x -> x.isAlive() && !x.isSpectator())) {
            if ((e.isOnFire() || e instanceof ServerPlayer p && ModData.element(p) == Element.FUOCO && MatchData.get(level.getServer()).playing()) && this.inside(e.position().add(0, e.getBbHeight() * 0.5, 0))) {
                return e;
            }
        }
        return null;
    }

    private boolean burning(ServerLevel level) {
        int r = Mth.ceil(this.radius());
        BlockPos c = BlockPos.containing(this.centre());
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -1, -r), c.offset(r, 1, r))) {
            BlockState s = level.getBlockState(p);
            if ((s.is(BlockTags.FIRE) || s.getFluidState().is(FluidTags.LAVA) || CampfireBlock.isLitCampfire(s)) && this.inside(Vec3.atCenterOf(p))) {
                return true;
            }
        }
        return false;
    }

    private void affect(ServerLevel level) {
        Entity by = this.owner == null ? null : level.getEntity(this.owner);
        MatchData d = MatchData.get(level.getServer());
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.box(), x -> x != by && x.isAlive() && !x.isSpectator())) {
            if (!this.inside(e.position().add(0, e.getBbHeight() * 0.5, 0))) {
                continue;
            }
            if (e instanceof ServerPlayer q && d.member(q.getUUID()) != null) {
                if (ModData.element(q) != Element.PUZZA) {
                    Bodies.stink(q, by, 80);
                }
                continue;
            }
            if (this.tickCount % 20 == 0) {
                ModDamage.hurt(level, e, level.damageSources().source(ModDamage.GAS, this, by), Settings.get().f("nube_danno"));
            }
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1, false, false, true));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0, false, false, true));
        }
    }

    /** A flame: boom (no hole in the ground). */
    public void explode(@Nullable Entity by) {
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) {
            return;
        }
        double r = this.radius() + 1.5;
        Vec3 c = this.centre();
        Entity who = by instanceof ServerPlayer ? by : this.owner == null ? null : level.getEntity(this.owner);
        float damage = Settings.get().f("nube_esplosione") * (0.5F + 0.5F * this.thickness());
        MatchData d = MatchData.get(level.getServer());
        DamageSource src = level.damageSources().source(ModDamage.GAS_BOOM, this, who);
        this.discard();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r), x -> x.isAlive() && !x.isSpectator())) {
            Vec3 away = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(c);
            double far = away.length();
            if (far > r) {
                continue;
            }
            boolean friend = e instanceof ServerPlayer q && d.member(q.getUUID()) != null;
            float part = (float) (1.0 - 0.5 * far / r);
            // the friends fly, but they live to tell it
            ModDamage.hurt(level, e, src, friend ? Math.min(3.0F, damage * 0.2F) * part : damage * part);
            Vec3 push = (far < 0.1 ? new Vec3(0, 1, 0) : away.normalize()).scale(friend ? 0.9 : 0.8).add(0, friend ? 0.65 : 0.35, 0);
            e.setDeltaMovement(push);
            Bodies.sync(e);
            if (friend) {
                Bodies.safe(e, 100);
            } else {
                e.igniteForSeconds(4.0F);
            }
        }
        level.playSound(null, c.x, c.y, c.z, ModSounds.GAS_BOOM, SoundSource.PLAYERS, 2.0F, 1.0F);
        Fx.show(level, Fx.GAS_BOOM, null, c, c, r);
        for (GasCloud other : level.getEntitiesOfClass(GasCloud.class, new AABB(c, c).inflate(r + 3.0))) {
            if (other != this && !other.isRemoved() && other.centre().distanceTo(c) < r + other.radius()) {
                other.fuse = 5;
                other.burnSoon = true;
            }
        }
    }

    private void clientFx() {
        float r = this.radius();
        float thick = this.thickness();
        int n = Math.round(r * r * 0.42F * thick) + 1;
        for (int i = 0; i < n; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double q = Math.sqrt(this.random.nextDouble()) * r;
            this.level().addParticle(ModParticles.GAS, this.getX() + Math.cos(a) * q, this.getY() + 0.1 + this.random.nextDouble() * Math.max(1.2, r * 0.6), this.getZ() + Math.sin(a) * q,
                    (this.random.nextDouble() - 0.5) * 0.02, 0.006, (this.random.nextDouble() - 0.5) * 0.02);
        }
        if (this.random.nextInt(4) == 0) {
            this.level().addParticle(ModParticles.FLY, this.getX() + (this.random.nextDouble() - 0.5) * r * 1.4, this.getY() + 0.5 + this.random.nextDouble() * 1.2,
                    this.getZ() + (this.random.nextDouble() - 0.5) * r * 1.4, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
