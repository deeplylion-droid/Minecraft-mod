package com.elementi.entity;

import com.elementi.ModDamage;
import com.elementi.ModParticles;
import com.elementi.ModSounds;
import com.elementi.config.Settings;
import com.elementi.game.MatchData;
import com.elementi.net.Fx;
import com.elementi.rule.Bodies;
import com.elementi.rule.Exclusives;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Fire's ball: it burns who it hits, lights what can be lit (the portal too, if it is his) and blows up the gas. */
public class FireballEntity extends ThrowableProjectile {
    /** Blocks per tick, and for how many ticks. */
    public static final double SPEED = 1.35;
    private static final int LIFE = 50;
    private static final double SPLASH = 2.6;

    public FireballEntity(EntityType<? extends FireballEntity> type, Level level) {
        super(type, level);
    }

    public FireballEntity(Level level, ServerPlayer by) {
        super(ModEntities.FIREBALL, by.getX(), by.getEyeY() - 0.25, by.getZ(), level);
        this.setOwner(by);
        this.setDeltaMovement(by.getLookAngle().scale(SPEED));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected double getDefaultGravity() {
        return 0.012;
    }

    @Override
    protected float getAirDrag() {
        return 1.0F;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            for (int i = 0; i < 3; i++) {
                this.level().addParticle(ModParticles.EMBER, this.getX() + this.jitter(), this.getY() + 0.25 + this.jitter(), this.getZ() + this.jitter(), this.jitter() * 0.1,
                        0.02, this.jitter() * 0.1);
            }
            if (this.tickCount % 2 == 0) {
                this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.25, this.getZ(), 0.0, 0.02, 0.0);
            }
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (this.isInWater()) {
            level.sendParticles(ModParticles.STEAM, this.getX(), this.getY() + 0.3, this.getZ(), 14, 0.3, 0.3, 0.3, 0.05);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.STEAM, SoundSource.PLAYERS, 0.8F, 1.2F);
            this.discard();
            return;
        }
        for (GasCloud gas : level.getEntitiesOfClass(GasCloud.class, this.getBoundingBox().inflate(6.0))) {
            if (gas.inside(this.position())) {
                gas.explode(this.getOwner());
                this.burst(level, null);
                return;
            }
        }
        // through the frame of a portal: it lights it
        Vec3 from = new Vec3(this.xo, this.yo, this.zo);
        Vec3 way = this.position().subtract(from);
        for (double t = 0.0; t <= 1.0; t += 0.25) {
            if (this.portal(level, BlockPos.containing(from.add(way.scale(t)).add(0.0, 0.25, 0.0)))) {
                this.burst(level, null);
                return;
            }
        }
        if (this.tickCount > LIFE) {
            this.burst(level, null);
        }
    }

    /** If there is a portal to light at {@code pos}, a flame goes there (and becomes one, if his owner may). */
    private boolean portal(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).isAir() || PortalShape.findEmptyPortalShape(level, pos, Direction.Axis.X).isEmpty()) {
            return false;
        }
        Exclusives.by(this.getOwner(), () -> level.setBlock(pos, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE));
        return true;
    }

    private double jitter() {
        return (this.random.nextDouble() - 0.5) * 0.4;
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && !(e instanceof GasCloud) && !(e instanceof WaveEntity);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level && this.isAlive()) {
            if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK) {
                this.light(level, b);
            }
            this.burst(level, hit instanceof EntityHitResult e ? e.getEntity() : null);
        }
    }

    private void light(ServerLevel level, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TntBlock) {
            TntBlock.prime(level, pos);
            level.removeBlock(pos, false);
            return;
        }
        if (CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state)) {
            level.setBlock(pos, state.setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
            return;
        }
        if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE) || state.is(Blocks.SNOW) || state.is(Blocks.POWDER_SNOW)) {
            level.setBlockAndUpdate(pos, state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState());
            return;
        }
        // the frame of a portal, or what is around it: good enough
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 2, 2))) {
            if (this.portal(level, q.immutable())) {
                return;
            }
        }
        BlockPos at = pos.relative(hit.getDirection());
        if (BaseFireBlock.canBePlacedAt(level, at, this.getDirection())) {
            Exclusives.by(this.getOwner(), () -> level.setBlock(at, BaseFireBlock.getState(level, at), Block.UPDATE_ALL_IMMEDIATE));
        }
    }

    private void burst(ServerLevel level, Entity direct) {
        Settings s = Settings.get();
        Entity owner = this.getOwner();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SPLASH), x -> x != owner && x.isAlive() && !x.isSpectator())) {
            boolean full = e == direct;
            if (!full && e.distanceToSqr(this) > SPLASH * SPLASH) {
                continue;
            }
            if (e instanceof ServerPlayer q && MatchData.get(level.getServer()).member(q.getUUID()) != null) {
                // a friend: it only warms his backside
                q.igniteForSeconds(2.0F);
                if (owner instanceof ServerPlayer p) {
                    Fx.to(q, Fx.FRIEND, 0, 0, p.getGameProfile().name());
                }
                continue;
            }
            ModDamage.hurt(level, e, level.damageSources().source(ModDamage.FIRE, this, owner), s.f("palla_danno") * (full ? 1.0F : 0.45F));
            e.igniteForSeconds(s.f("palla_incendio"));
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.FIRE_HIT, SoundSource.PLAYERS, 1.2F, 0.95F + this.random.nextFloat() * 0.1F);
        Fx.show(level, Fx.FIRE_BURST, null, this.position().add(0, 0.25, 0), this.position(), 1.0);
        this.discard();
    }

    /** Pushed back by a gust of air: it changes owner. */
    public void turn(Entity by) {
        this.setOwner(by);
        Bodies.sound(this, ModSounds.GUST, 0.6F, 1.4F);
    }
}
