package com.tsunami.entity;

import com.tsunami.bunker.Bunker;
import com.tsunami.game.Phase;
import com.tsunami.game.TsunamiData;
import com.tsunami.game.WaveMath;
import com.tsunami.game.WaveState;
import com.tsunami.server.ModRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A piece of the town torn away by a tsunami: it rides the wave, floats on the flood, and when the flood
 * goes away it lands somewhere (sometimes it stays there as a block). Not saved: a server stopped in the
 * middle of a flood simply loses it.
 */
public class Debris extends Entity {
    private static final EntityDataAccessor<BlockState> STATE = SynchedEntityData.defineId(Debris.class, EntityDataSerializers.BLOCK_STATE);
    /** At most so many at once (the oldest land first). */
    public static final int MOST = 110;
    /** The debris flying now (to keep their number down). */
    private static final java.util.Set<Debris> LIVE = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private float lateral;
    private float behind;
    private float phase;
    private long wave;

    public Debris(EntityType<? extends Debris> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void spawn(ServerLevel level, TsunamiData d, BlockPos pos, BlockState state) {
        LIVE.removeIf(Entity::isRemoved);
        if (LIVE.size() >= MOST) {
            return;
        }
        Debris e = new Debris(ModEntities.DEBRIS, level);
        e.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        e.entityData.set(STATE, state);
        WaveState s = com.tsunami.game.Game.state(d);
        e.lateral = (float) WaveMath.across(s, pos.getX() + 0.5, pos.getZ() + 0.5);
        e.behind = 1.0F + level.getRandom().nextFloat() * 9.0F;
        e.phase = level.getRandom().nextFloat() * Mth.TWO_PI;
        e.wave = d.waveStart;
        level.addFreshEntity(e);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, Blocks.OAK_PLANKS.defaultBlockState());
    }

    public BlockState state() {
        return this.entityData.get(STATE);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        LIVE.add(this);
        TsunamiData d = TsunamiData.get(level.getServer());
        long now = level.getGameTime();
        if (d.waveStart != this.wave || !d.phase.flooded()) {
            this.land(level, d);
            return;
        }
        WaveState s = com.tsunami.game.Game.state(d);
        float bob = Mth.sin(now * 0.12F + this.phase) * 0.25F;
        double x = this.getX();
        double z = this.getZ();
        double y = this.getY();
        float front = WaveMath.frontAt(s, this.lateral, now);
        double atBunker = WaveMath.along(s, d.cx + 0.5, d.cz + 0.5);
        if (d.phase == Phase.WAVE && front < atBunker + WaveMath.ZONE * 0.7) {
            // carried by the wall of the wave
            double k = front - this.behind;
            x = s.ox() + s.dx() * k - s.dz() * this.lateral;
            z = s.oz() + s.dz() * k + s.dx() * this.lateral;
            float top = WaveMath.surfaceAt(s, x, z, now);
            y = Float.isNaN(top) ? y : top - 0.9 + bob;
        } else {
            // floating on the flood, slowly round the bunker
            double rx = x - (d.cx + 0.5);
            double rz = z - (d.cz + 0.5);
            double dist = Math.max(1.0, Math.sqrt(rx * rx + rz * rz));
            x += s.dx() * 0.015 + (-rz / dist) * 0.02;
            z += s.dz() * 0.015 + (rx / dist) * 0.02;
            float lv = WaveMath.level(s, now);
            if (Float.isNaN(lv)) {
                this.land(level, d);
                return;
            }
            y = lv - 0.55 + bob;
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
            if (y < ground + 0.1) {
                this.setPos(x, ground, z);
                this.land(level, d);
                return;
            }
        }
        if (WaveMath.fromBunker(s, x, z) > WaveMath.ZONE) {
            this.discard();
            return;
        }
        this.setPos(x, y, z);
    }

    /** The flood is gone: down it comes. */
    private void land(ServerLevel level, TsunamiData d) {
        BlockPos at = BlockPos.containing(this.getX(), this.getY(), this.getZ());
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
        BlockPos p = new BlockPos(at.getX(), ground, at.getZ());
        BlockState st = this.state();
        boolean keep = ModRules.on(level.getServer(), ModRules.DESTRUCTION) && level.getRandom().nextFloat() < 0.4F && level.getBlockState(p).isAir()
                && !Bunker.protects(d, p) && st.isCollisionShapeFullBlock(level, p);
        if (keep) {
            level.setBlock(p, st, Block.UPDATE_ALL);
        } else {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), this.getX(), this.getY() + 0.5, this.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
        }
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
