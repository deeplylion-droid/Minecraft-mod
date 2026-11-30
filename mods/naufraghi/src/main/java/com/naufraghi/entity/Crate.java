package com.naufraghi.entity;

import com.naufraghi.item.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A crate of palm planks tied with rope: 27 slots, on the beach or on the raft. The lid lifts while someone looks inside. */
public class Crate extends Structure {
    private static final EntityDataAccessor<Integer> VIEWERS = SynchedEntityData.defineId(Crate.class, EntityDataSerializers.INT);
    private final Inside inside = new Inside();
    private float lid;
    private float lidO;

    public Crate(EntityType<? extends Crate> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VIEWERS, 0);
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.CRATE);
    }

    private final class Inside extends SimpleContainer {
        Inside() {
            super(27);
        }

        @Override
        public boolean stillValid(Player player) {
            return Crate.this.isAlive() && player.distanceToSqr(Crate.this) < 8.0 * 8.0;
        }

        @Override
        public void startOpen(ContainerUser user) {
            int n = Crate.this.entityData.get(VIEWERS);
            Crate.this.entityData.set(VIEWERS, n + 1);
            if (n == 0) {
                Crate.this.level().playSound(null, Crate.this.getX(), Crate.this.getY(), Crate.this.getZ(), SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.8F, 1.1F);
            }
        }

        @Override
        public void stopOpen(ContainerUser user) {
            int n = Math.max(0, Crate.this.entityData.get(VIEWERS) - 1);
            Crate.this.entityData.set(VIEWERS, n);
            if (n == 0) {
                Crate.this.level().playSound(null, Crate.this.getX(), Crate.this.getY(), Crate.this.getZ(), SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.8F, 1.1F);
            }
        }
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (!this.level().isClientSide()) {
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, this.inside), Component.translatable("item.naufraghi.crate")));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void dropContents(ServerLevel level) {
        Containers.dropContents(level, this, this.inside);
    }

    @Override
    protected void clientTick() {
        this.lidO = this.lid;
        boolean open = this.entityData.get(VIEWERS) > 0;
        this.lid += open ? Math.min(0.1F, 1.0F - this.lid) : -Math.min(0.1F, this.lid);
    }

    /** [lid 0..1] */
    @Override
    public void renderValues(float[] out, float partial) {
        float l = this.lidO + (this.lid - this.lidO) * partial;
        out[0] = l * l * (3.0F - 2.0F * l);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.inside.clearContent();
        ContainerHelper.loadAllItems(input, this.inside.getItems());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        ContainerHelper.saveAllItems(output, this.inside.getItems());
    }
}
