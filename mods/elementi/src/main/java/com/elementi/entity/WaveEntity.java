package com.elementi.entity;

import com.elementi.ModDamage;
import com.elementi.ModParticles;
import com.elementi.ModSounds;
import com.elementi.config.Settings;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import com.elementi.element.Exclusive;
import com.elementi.game.MatchData;
import com.elementi.net.Fx;
import com.elementi.power.Water;
import com.elementi.rule.Bodies;
import com.elementi.rule.Exclusives;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Water's wave: a wall of water five blocks wide that runs ahead over the ground (and over lava, that becomes stone),
 * sweeps the monsters away, puts out fires and heals the friends it meets. Server and clients move it the same way.
 */
public class WaveEntity extends Entity {
    /** Blocks per tick. */
    public static final double SPEED = 0.8;
    public static final double HALF_WIDTH = 2.5;
    public static final double HEIGHT = 2.6;
    private static final double PUSH = 1.3;
    private static final double LIFT = 0.45;
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(WaveEntity.class, EntityDataSerializers.INT);

    private @Nullable UUID owner;
    private final Set<Integer> hit = new HashSet<>();

    public WaveEntity(EntityType<? extends WaveEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    /** From where the player stands, the way he looks (on the level). */
    public static void cast(ServerLevel level, ServerPlayer p) {
        WaveEntity wave = new WaveEntity(ModEntities.WAVE, level);
        float yaw = p.getYRot();
        Vec3 dir = Vec3.directionFromRotation(0.0F, yaw);
        Vec3 at = p.position().add(dir.scale(1.3));
        wave.owner = p.getUUID();
        wave.entityData.set(LIFE, Math.max(5, (int) Math.round(Settings.get().n("onda_blocchi") / SPEED)));
        wave.snapTo(at.x, ground(level, at.x, at.z, p.getY()), at.z, yaw, 0.0F);
        level.addFreshEntity(wave);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LIFE, 18);
    }

    public int life() {
        return this.entityData.get(LIFE);
    }

    @Override
    public void tick() {
        super.tick();
        Level level = this.level();
        if (this.tickCount > this.life()) {
            if (!level.isClientSide()) {
                this.discard();
            }
            return;
        }
        Vec3 dir = Vec3.directionFromRotation(0.0F, this.getYRot());
        double nx = this.getX() + dir.x * SPEED;
        double nz = this.getZ() + dir.z * SPEED;
        double want = ground(level, nx, nz, this.getY());
        if (want - this.getY() > 1.3) {
            this.breakUp();
            return;
        }
        this.setPos(nx, Mth.lerp(0.6, this.getY(), want), nz);
        this.setDeltaMovement(dir.scale(SPEED));
        if (level.isClientSide()) {
            this.clientFx(dir);
            return;
        }
        ServerLevel sl = (ServerLevel) level;
        this.sweep(sl, dir);
        int cooled = 0;
        AABB box = this.box().expandTowards(0.0, -0.8, 0.0);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            Vec3 c = Vec3.atCenterOf(p).subtract(this.position());
            if (Math.abs(c.x * dir.z - c.z * dir.x) <= HALF_WIDTH + 0.3 && Water.quench(sl, p)) {
                cooled++;
            }
        }
        if (cooled > 0) {
            if (this.owner != null && sl.getServer().getPlayerList().getPlayer(this.owner) instanceof ServerPlayer p) {
                Exclusives.done(p, Exclusive.WATER);
            }
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.STEAM, SoundSource.BLOCKS, 0.9F, 0.8F + this.random.nextFloat() * 0.3F);
        }
        for (GasCloud gas : sl.getEntitiesOfClass(GasCloud.class, box.inflate(2.0))) {
            gas.setDeltaMovement(dir.scale(0.4));
        }
    }

    private AABB box() {
        Vec3 dir = Vec3.directionFromRotation(0.0F, this.getYRot());
        double hx = Math.abs(dir.z) * HALF_WIDTH + Math.abs(dir.x) * 0.9;
        double hz = Math.abs(dir.x) * HALF_WIDTH + Math.abs(dir.z) * 0.9;
        return new AABB(this.getX() - hx, this.getY() - 0.3, this.getZ() - hz, this.getX() + hx, this.getY() + HEIGHT, this.getZ() + hz);
    }

    private void sweep(ServerLevel level, Vec3 dir) {
        Entity by = this.owner == null ? null : level.getEntity(this.owner);
        MatchData d = MatchData.get(level.getServer());
        Settings s = Settings.get();
        for (Entity e : level.getEntities(this, this.box(), e -> e != by && !(e instanceof WaveEntity) && !(e instanceof GasCloud) && !this.hit.contains(e.getId()))) {
            if (e instanceof FireballEntity ball) {
                ball.discard();
                continue;
            }
            if (e instanceof LivingEntity living && !living.isSpectator() && living.isAlive()) {
                this.hit.add(e.getId());
                living.clearFire();
                double resist = 1.0 - Math.min(0.85, living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                if (living instanceof ServerPlayer q && d.member(q.getUUID()) != null) {
                    // a friend: a good wash, and a little push
                    q.heal(s.f("onda_cura"));
                    level.sendParticles(ParticleTypes.HEART, q.getX(), q.getY() + 2.0, q.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
                    Bodies.sound(q, ModSounds.WATER_HEAL, 0.9F, 1.0F);
                    if (ModData.element(q) == Element.FUOCO) {
                        Bodies.soak(q, 30);
                        if (by instanceof ServerPlayer p) {
                            Fx.to(q, Fx.FRIEND, Element.ACQUA.ordinal(), 0, p.getGameProfile().name());
                        }
                    }
                    resist *= 0.55;
                } else {
                    DamageSource src = this.damageSources().source(ModDamage.WAVE, this, by);
                    boolean fiery = living.isSensitiveToWater() || living.getType().fireImmune();
                    ModDamage.hurt(level, living, src, s.f("onda_danno") * (fiery ? 2.5F : 1.0F));
                }
                living.setDeltaMovement(dir.x * PUSH * resist, LIFT * resist, dir.z * PUSH * resist);
                Bodies.sync(living);
                level.sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 26, 0.4, 0.4, 0.4, 0.3);
            } else if (e instanceof ItemEntity item) {
                this.hit.add(e.getId());
                item.setDeltaMovement(dir.x * 0.7, 0.35, dir.z * 0.7);
                item.clearFire();
            }
        }
    }

    private void breakUp() {
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 1.4, this.getZ(), 90, 1.8, 0.9, 1.8, 0.4);
            sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1.0, this.getZ(), 12, 1.2, 0.5, 1.2, 0.05);
            this.discard();
        }
    }

    private void clientFx(Vec3 dir) {
        Level level = this.level();
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        for (int i = 0; i < 6; i++) {
            double t = (this.random.nextDouble() * 2.0 - 1.0) * HALF_WIDTH;
            double crest = HEIGHT * (1.0 - Math.pow(Math.abs(t) / HALF_WIDTH, 4.0)) * this.grow(0.0F);
            level.addParticle(this.random.nextInt(3) == 0 ? ModParticles.DROP : ParticleTypes.SPLASH, this.getX() + side.x * t + dir.x * 0.4,
                    this.getY() + crest * (0.7 + this.random.nextDouble() * 0.35), this.getZ() + side.z * t + dir.z * 0.4, dir.x * 0.25, 0.08, dir.z * 0.25);
        }
    }

    /** 0..1: it rises in the first ticks and falls in the last ones. */
    public float grow(float partial) {
        float a = this.tickCount + partial;
        return Mth.clamp(Math.min(a / 4.0F, (this.life() + 1 - a) / 5.0F), 0.0F, 1.0F);
    }

    /** The level it runs on near {@code y}: the top of the ground, or a little under the surface of water and lava. */
    public static double ground(Level level, double x, double z, double y) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = Mth.floor(y + 1.5);
        for (int yy = top; yy > top - 6; yy--) {
            p.set(Mth.floor(x), yy, Mth.floor(z));
            BlockState s = level.getBlockState(p);
            if (s.getFluidState().is(FluidTags.WATER) || s.getFluidState().is(FluidTags.LAVA)) {
                return yy + 0.9 - (s.getFluidState().is(FluidTags.WATER) ? 0.45 : 0.0);
            }
            VoxelShape shape = s.getCollisionShape(level, p);
            if (!shape.isEmpty()) {
                return yy + shape.max(Direction.Axis.Y);
            }
        }
        return y - 0.5;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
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
