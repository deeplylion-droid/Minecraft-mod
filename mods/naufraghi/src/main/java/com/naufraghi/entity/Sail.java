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
import net.minecraft.world.phys.Vec3;

/**
 * A mast with a patched sail. On the raft, raised, it pushes the raft the way it points, as much as
 * the wind allows (with the wind behind it at full speed, against it hardly at all). Right click
 * raises or lowers it; crouch and right click to turn it the way you look.
 */
public class Sail extends Structure {
    private static final EntityDataAccessor<Boolean> RAISED = SynchedEntityData.defineId(Sail.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> HEADING = SynchedEntityData.defineId(Sail.class, EntityDataSerializers.FLOAT);
    /** Client: 0 furled .. 1 open, eased. */
    private float open;
    private float openO;

    public Sail(EntityType<? extends Sail> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RAISED, false);
        builder.define(HEADING, 0.0F);
    }

    public boolean raised() {
        return this.entityData.get(RAISED);
    }

    /** World yaw the sail points the raft to. */
    public float headingYaw() {
        return this.entityData.get(HEADING);
    }

    public Vec3 heading() {
        float yaw = this.headingYaw() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.SAIL);
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (player.isShiftKeyDown()) {
            this.entityData.set(HEADING, player.getYRot());
            level.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(), ModSounds.SAIL_ROTATE, SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("naufraghi.sail.turned"));
        } else {
            boolean up = !this.raised();
            this.entityData.set(RAISED, up);
            level.playSound(null, this.getX(), this.getY() + 1.5, this.getZ(), ModSounds.SAIL_FLAP, SoundSource.BLOCKS, 1.0F, up ? 1.0F : 0.8F);
            player.sendOverlayMessage(Component.translatable(up ? "naufraghi.sail.raised" : "naufraghi.sail.lowered"));
            if (this.raft() == null) {
                player.sendOverlayMessage(Component.translatable("naufraghi.sail.no_raft"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void clientTick() {
        this.openO = this.open;
        this.open += ((this.raised() ? 1.0F : 0.0F) - this.open) * 0.12F;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (this.tickCount == 1 && this.entityData.get(HEADING) == 0.0F) {
            this.entityData.set(HEADING, this.getYRot());
        }
    }

    /** [open 0..1, heading relative to the mast's own yaw (degrees)] */
    @Override
    public void renderValues(float[] out, float partial) {
        out[0] = Mth.lerp(partial, this.openO, this.open);
        out[1] = Mth.wrapDegrees(this.headingYaw() - this.getYRot());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(RAISED, input.getBooleanOr("raised", false));
        this.entityData.set(HEADING, input.getFloatOr("heading", 0.0F));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putBoolean("raised", this.raised());
        output.putFloat("heading", this.headingYaw());
    }
}
