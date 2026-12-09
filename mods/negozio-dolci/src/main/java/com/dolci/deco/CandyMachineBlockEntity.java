package com.dolci.deco;

import com.dolci.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/** When the machine started: the cloud grows for {@link #GROW} ticks. */
public class CandyMachineBlockEntity extends BlockEntity {
    public static final int GROW = 120;
    private static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(1.0F, 0.62F, 0.85F), 0.7F);

    private long startedAt;
    /** Client: the spin of the bowl (degrees) and its speed, so that it speeds up and slows down smoothly. */
    public float spin;
    public float spinO;
    public float speed;

    public CandyMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CANDY_MACHINE.get(), pos, state);
    }

    public long startedAt() {
        return startedAt;
    }

    public void start() {
        if (level != null) {
            startedAt = level.getGameTime();
            changed();
        }
    }

    public void stop() {
        startedAt = 0;
        changed();
    }

    public boolean ready(Level level) {
        return startedAt > 0 && level.getGameTime() - startedAt >= GROW;
    }

    /** 0..1: how big the cloud is. */
    public float growth(float partial) {
        if (level == null || startedAt <= 0) {
            return 0.0F;
        }
        return Math.min(1.0F, (level.getGameTime() - startedAt + partial) / GROW);
    }

    void tick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide && level.random.nextInt(3) == 0) {
            double a = level.random.nextDouble() * Math.PI * 2;
            level.addParticle(PINK, pos.getX() + 0.5 + Math.cos(a) * 0.35, pos.getY() + 0.95, pos.getZ() + 0.5 + Math.sin(a) * 0.35,
                    0, 0.02, 0);
        }
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        startedAt = tag.getLong("Started");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Started", startedAt);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(0.5, 1.0, 0.5);
    }
}
