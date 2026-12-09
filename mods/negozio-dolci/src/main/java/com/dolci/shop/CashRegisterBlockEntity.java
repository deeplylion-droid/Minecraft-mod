package com.dolci.shop;

import com.dolci.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The money in the register, and when the drawer last opened (for the animation). */
public class CashRegisterBlockEntity extends BlockEntity {
    /** How long the drawer stays out (ticks). */
    public static final int DRAWER_TICKS = 40;

    private long total;
    private long openedAt = -1000;
    /** Client only: the number the little sign shows right now (it rolls towards the total). */
    public double shown = -1;

    public CashRegisterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CASH_REGISTER.get(), pos, state);
    }

    public long total() {
        return total;
    }

    public long openedAt() {
        return openedAt;
    }

    public void add(long amount) {
        total = Math.max(0, total + amount);
        open();
    }

    public void take() {
        total = 0;
        open();
    }

    public void open() {
        if (level != null) {
            openedAt = level.getGameTime();
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            Shop.add(level, worldPosition);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        total = tag.getLong("Total");
        if (tag.contains("Opened")) {
            openedAt = tag.getLong("Opened");
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Total", total);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = saveWithoutMetadata();
        tag.putLong("Opened", openedAt);
        return tag;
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
