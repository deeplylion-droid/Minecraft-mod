package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import com.naufraghi.survival.IslandInteractions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Palm leaves on a frame of sticks, funnelling the rain into a coconut bowl: fresh water without a
 * fire, but only when it rains (and a little dew at dawn).
 */
public class RainCatcher extends Structure {
    public static final int MAX = 4;
    /** Ticks of rain for one portion of water. */
    public static final int RAIN_TICKS = 300;
    private static final EntityDataAccessor<Integer> WATER = SynchedEntityData.defineId(RainCatcher.class, EntityDataSerializers.INT);
    private int progress;

    public RainCatcher(EntityType<? extends RainCatcher> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WATER, 0);
    }

    public int water() {
        return this.entityData.get(WATER);
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.RAIN_CATCHER);
    }

    private boolean raining() {
        return this.level().isRainingAt(BlockPos.containing(this.getX(), this.getY() + 1.6, this.getZ()));
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (stack.is(Items.GLASS_BOTTLE) || stack.is(ModItems.COCONUT_SHELL) || stack.is(Items.BUCKET)) {
            int need = stack.is(Items.BUCKET) ? 3 : 1;
            if (this.water() < need) {
                player.sendOverlayMessage(Component.translatable(this.raining() ? "naufraghi.rain.filling" : "naufraghi.rain.empty"));
                return InteractionResult.SUCCESS;
            }
            this.entityData.set(WATER, this.water() - need);
            ItemStack out = stack.is(Items.GLASS_BOTTLE) ? PotionContents.createItemStack(Items.POTION, Potions.WATER)
                    : stack.is(Items.BUCKET) ? new ItemStack(Items.WATER_BUCKET) : new ItemStack(ModItems.SHELL_OF_WATER);
            IslandInteractions.give(player, hand, stack, out);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }
        player.sendOverlayMessage(Component.translatable("naufraghi.rain.status", this.water(), MAX,
                Component.translatable(this.raining() ? "naufraghi.rain.raining" : "naufraghi.rain.dry")));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (this.water() >= MAX) {
            return;
        }
        if (this.raining()) {
            this.progress += level.isThundering() ? 2 : 1;
        } else {
            long day = level.getOverworldClockTime() % 24000L;
            // dew in the first hour of the morning
            if (day >= 23000L || day < 300L) {
                this.progress += this.tickCount % 6 == 0 ? 1 : 0;
            }
        }
        if (this.progress >= RAIN_TICKS) {
            this.progress = 0;
            this.entityData.set(WATER, this.water() + 1);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.RAIN_DRIP, SoundSource.BLOCKS, 0.8F, 1.1F);
        }
    }

    @Override
    protected void clientTick() {
        if (this.raining() && this.random.nextInt(3) == 0) {
            Vec3 p = this.local((this.random.nextDouble() - 0.5) * 0.15, 0.62, (this.random.nextDouble() - 0.5) * 0.15);
            this.level().addParticle(ParticleTypes.DRIPPING_WATER, p.x, p.y, p.z, 0, 0, 0);
        }
    }

    /** [water 0..1, raining 0/1] */
    @Override
    public void renderValues(float[] out, float partial) {
        out[0] = this.water() / (float) MAX;
        out[1] = this.raining() ? 1.0F : 0.0F;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(WATER, input.getIntOr("water", 0));
        this.progress = input.getIntOr("progress", 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("water", this.water());
        output.putInt("progress", this.progress);
    }
}
