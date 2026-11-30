package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import com.naufraghi.survival.IslandInteractions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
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
 * The water filter: pour sea water in the coconut pot, feed the fire under it; the steam is caught by
 * the leaf hood, runs down the cane through sand and charcoal and drips into the cup as fresh water.
 * Now and then the pot leaves a pinch of salt.
 */
public class WaterFilter extends Structure {
    public static final int MAX_SEA = 4;
    public static final int MAX_FRESH = 3;
    /** Ticks to boil one portion of sea water into fresh water. */
    public static final int BOIL_TICKS = 360;
    public static final int MAX_FUEL = 6000;

    private static final EntityDataAccessor<Integer> SEA = SynchedEntityData.defineId(WaterFilter.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FRESH = SynchedEntityData.defineId(WaterFilter.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(WaterFilter.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PROGRESS = SynchedEntityData.defineId(WaterFilter.class, EntityDataSerializers.INT);

    public WaterFilter(EntityType<? extends WaterFilter> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SEA, 0);
        builder.define(FRESH, 0);
        builder.define(FUEL, 0);
        builder.define(PROGRESS, 0);
    }

    public int sea() {
        return this.entityData.get(SEA);
    }

    public int fresh() {
        return this.entityData.get(FRESH);
    }

    public boolean burning() {
        return this.entityData.get(FUEL) > 0;
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.WATER_FILTER);
    }

    /** How long an item burns under the pot (ticks), 0 if it doesn't. */
    public static int fuelValue(ItemStack s) {
        if (s.is(Items.COAL) || s.is(Items.CHARCOAL)) {
            return 1600;
        }
        if (s.is(ItemTags.LOGS_THAT_BURN) || s.is(com.naufraghi.block.ModBlocks.DRIFTWOOD.asItem())) {
            return 900;
        }
        if (s.is(ItemTags.PLANKS)) {
            return 300;
        }
        if (s.is(Items.STICK) || s.is(ModItems.COCONUT_SHELL) || s.is(ModItems.FIBER) || s.is(Items.BAMBOO)) {
            return 100;
        }
        if (s.is(ModItems.PALM_FROND) || s.is(Items.DRIED_KELP)) {
            return 60;
        }
        return 0;
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ServerLevel level = (ServerLevel) this.level();
        // sea water in
        if (stack.is(ModItems.SALT_WATER_BOTTLE) || stack.is(Items.WATER_BUCKET)) {
            int add = stack.is(Items.WATER_BUCKET) ? 3 : 1;
            if (this.sea() >= MAX_SEA) {
                player.sendOverlayMessage(Component.translatable("naufraghi.filter.full"));
                return InteractionResult.SUCCESS;
            }
            this.entityData.set(SEA, Math.min(MAX_SEA, this.sea() + add));
            IslandInteractions.give(player, hand, stack, new ItemStack(stack.is(Items.WATER_BUCKET) ? Items.BUCKET : Items.GLASS_BOTTLE));
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.FILTER_POUR, SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }
        // fresh water out
        if (stack.is(Items.GLASS_BOTTLE) || stack.is(ModItems.COCONUT_SHELL)) {
            if (this.fresh() <= 0) {
                if (stack.is(ModItems.COCONUT_SHELL) && this.fuelValue(stack) > 0 && player.isShiftKeyDown()) {
                    return this.feed(player, hand, stack, level);
                }
                player.sendOverlayMessage(Component.translatable("naufraghi.filter.empty"));
                return InteractionResult.SUCCESS;
            }
            this.entityData.set(FRESH, this.fresh() - 1);
            ItemStack out = stack.is(Items.GLASS_BOTTLE) ? PotionContents.createItemStack(Items.POTION, Potions.WATER)
                    : new ItemStack(ModItems.SHELL_OF_WATER);
            IslandInteractions.give(player, hand, stack, out);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }
        if (fuelValue(stack) > 0) {
            return this.feed(player, hand, stack, level);
        }
        // empty hand: how it is going
        player.sendOverlayMessage(Component.translatable("naufraghi.filter.status", this.sea(), MAX_SEA, this.fresh(), MAX_FRESH,
                Component.translatable(this.burning() ? "naufraghi.filter.fire_on" : "naufraghi.filter.fire_off")));
        return InteractionResult.SUCCESS;
    }

    private InteractionResult feed(Player player, InteractionHand hand, ItemStack stack, ServerLevel level) {
        int fuel = this.entityData.get(FUEL);
        if (fuel >= MAX_FUEL) {
            player.sendOverlayMessage(Component.translatable("naufraghi.filter.fuel_full"));
            return InteractionResult.SUCCESS;
        }
        this.entityData.set(FUEL, Math.min(MAX_FUEL, fuel + fuelValue(stack)));
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        int fuel = this.entityData.get(FUEL);
        boolean working = fuel > 0 && this.sea() > 0 && this.fresh() < MAX_FRESH;
        if (fuel > 0 && (working || this.tickCount % 3 == 0)) {
            // the fire burns faster while it boils water, slowly otherwise (embers)
            this.entityData.set(FUEL, fuel - 1);
        }
        if (working) {
            int p = this.entityData.get(PROGRESS) + 1;
            if (p >= BOIL_TICKS) {
                p = 0;
                this.entityData.set(SEA, this.sea() - 1);
                this.entityData.set(FRESH, this.fresh() + 1);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.FILTER_DRIP, SoundSource.BLOCKS, 0.8F, 1.2F);
                if (this.random.nextInt(3) == 0) {
                    Vec3 c = this.local(0, 0.6, 0);
                    ItemEntity salt = new ItemEntity(level, c.x, c.y, c.z, new ItemStack(ModItems.SALT));
                    salt.setDeltaMovement(this.random.nextGaussian() * 0.05, 0.2, this.random.nextGaussian() * 0.05);
                    level.addFreshEntity(salt);
                }
            }
            this.entityData.set(PROGRESS, p);
            if (this.tickCount % 80 == 0) {
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.FILTER_BUBBLE, SoundSource.BLOCKS, 0.6F, 1.0F);
            }
        }
    }

    @Override
    protected void clientTick() {
        boolean burning = this.burning();
        if (burning && this.random.nextInt(3) == 0) {
            Vec3 f = this.local((this.random.nextDouble() - 0.5) * 0.4, 0.12, (this.random.nextDouble() - 0.5) * 0.4);
            this.level().addParticle(this.random.nextInt(4) == 0 ? ParticleTypes.SMOKE : ParticleTypes.FLAME, f.x, f.y, f.z, 0.0, 0.015, 0.0);
        }
        if (burning && this.sea() > 0) {
            if (this.random.nextInt(4) == 0) {
                // steam from the pot up into the hood
                Vec3 p = this.local((this.random.nextDouble() - 0.5) * 0.4, 0.62, (this.random.nextDouble() - 0.5) * 0.4);
                this.level().addParticle(ParticleTypes.CLOUD, p.x, p.y, p.z, 0.0, 0.03, 0.0);
            }
            if (this.fresh() < MAX_FRESH && this.tickCount % 12 == 0) {
                // a drop from the bottom of the filter into the cup
                Vec3 d = this.local(-0.97, 0.26, 0.0);
                this.level().addParticle(ParticleTypes.DRIPPING_WATER, d.x, d.y, d.z, 0.0, 0.0, 0.0);
            }
        }
    }

    /** [sea 0..1, fresh 0..1, burning 0/1, boil progress 0..1] */
    @Override
    public void renderValues(float[] out, float partial) {
        out[0] = this.sea() / (float) MAX_SEA;
        out[1] = this.fresh() / (float) MAX_FRESH;
        out[2] = this.burning() ? 1.0F : 0.0F;
        out[3] = this.entityData.get(PROGRESS) / (float) BOIL_TICKS;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(SEA, input.getIntOr("sea", 0));
        this.entityData.set(FRESH, input.getIntOr("fresh", 0));
        this.entityData.set(FUEL, input.getIntOr("fuel", 0));
        this.entityData.set(PROGRESS, input.getIntOr("progress", 0));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("sea", this.sea());
        output.putInt("fresh", this.fresh());
        output.putInt("fuel", this.entityData.get(FUEL));
        output.putInt("progress", this.entityData.get(PROGRESS));
    }
}
