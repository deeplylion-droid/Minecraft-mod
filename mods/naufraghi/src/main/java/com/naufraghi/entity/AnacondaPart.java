package com.naufraghi.entity;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A piece of the anaconda's body you can hit (like the ender dragon's parts): not in the world by
 * itself, found through its anaconda (see LevelMixin), every blow goes to the anaconda.
 */
public class AnacondaPart extends Entity {
    public final Anaconda parent;
    public final int index;
    private EntityDimensions size;

    public AnacondaPart(Anaconda parent, int index, float size) {
        super(parent.getType(), parent.level());
        this.parent = parent;
        this.index = index;
        this.size = EntityDimensions.scalable(size, size * 0.85F);
        this.refreshDimensions();
    }

    /** Thicker where the body is thicker (and where something is inside it). */
    public void resize(float size) {
        if (Math.abs(size - this.size.width()) > 0.04F) {
            this.size = EntityDimensions.scalable(size, size * 0.85F);
            this.refreshDimensions();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean isPickable() {
        return this.parent.isAlive();
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return this.parent.getPickResult();
    }

    @Override
    public final boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return !this.isInvulnerableToBase(source) && this.parent.hurtFromPart(level, this, source, damage);
    }

    @Override
    public boolean is(Entity other) {
        return this == other || this.parent == other;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
        throw new UnsupportedOperationException();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
