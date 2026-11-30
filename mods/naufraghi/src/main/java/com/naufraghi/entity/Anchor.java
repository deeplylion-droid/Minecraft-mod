package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A stone lashed to a coil of rope: dropped in the sea it holds the raft where it is. */
public class Anchor extends Structure {
    private static final EntityDataAccessor<Boolean> DOWN = SynchedEntityData.defineId(Anchor.class, EntityDataSerializers.BOOLEAN);
    private float drop;
    private float dropO;

    public Anchor(EntityType<? extends Anchor> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DOWN, false);
    }

    public boolean down() {
        return this.entityData.get(DOWN);
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.ANCHOR);
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        boolean d = !this.down();
        this.entityData.set(DOWN, d);
        ServerLevel level = (ServerLevel) this.level();
        level.playSound(null, this.getX(), this.getY(), this.getZ(), d ? ModSounds.ANCHOR_DROP : ModSounds.ANCHOR_RAISE, SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable(d ? "naufraghi.anchor.down" : "naufraghi.anchor.up"));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void clientTick() {
        this.dropO = this.drop;
        this.drop += ((this.down() ? 1.0F : 0.0F) - this.drop) * 0.08F;
    }

    /** [how far the stone has gone down 0..1] */
    @Override
    public void renderValues(float[] out, float partial) {
        out[0] = Mth.lerp(partial, this.dropO, this.drop);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DOWN, input.getBooleanOr("down", false));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putBoolean("down", this.down());
    }
}
