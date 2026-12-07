package com.natale.entity;

import com.natale.item.ModItems;
import com.natale.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A reindeer: tamed and ridden like a horse (carrots, apples, wheat and above all candies), faster on snow
 * and ice, it jumps higher. One in eight has a glowing red nose. Leashed reindeer can be harnessed to the
 * sleigh (see Sleigh).
 */
public class Reindeer extends AbstractHorse {
    private static final EntityDataAccessor<Boolean> DATA_RED_NOSE = SynchedEntityData.defineId(Reindeer.class, EntityDataSerializers.BOOLEAN);
    /** Speed multiplier on snow and ice. */
    public static final float SNOW_BOOST = 1.4F;

    /** Ticks to the next lump of magic fertilizer (like a chicken's eggs). */
    private int poopTime;

    public Reindeer(EntityType<? extends Reindeer> type, Level level) {
        super(type, level);
        this.poopTime = this.random.nextInt(6000) + 6000;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level() instanceof ServerLevel level && this.isAlive() && !this.isBaby() && --this.poopTime <= 0) {
            this.playSound(com.natale.sound.ModSounds.POOP_SPLAT, 0.6F, 1.6F);
            this.spawnAtLocation(level, new ItemStack(ModItems.REINDEER_POOP));
            this.poopTime = this.random.nextInt(6000) + 6000;
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createBaseHorseAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.255)
                .add(Attributes.JUMP_STRENGTH, 0.9)
                .add(Attributes.SAFE_FALL_DISTANCE, 10.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_RED_NOSE, false);
    }

    public boolean redNose() {
        return this.entityData.get(DATA_RED_NOSE);
    }

    public void setRedNose(boolean red) {
        this.entityData.set(DATA_RED_NOSE, red);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data) {
        this.setRedNose(level.getRandom().nextInt(8) == 0);
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    @Override
    protected void randomizeAttributes(RandomSource random) {
        // a little variety, like horses (but never slow)
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.24 + random.nextDouble() * 0.04);
        this.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(0.85 + random.nextDouble() * 0.1);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.CARROT) || stack.is(Items.GOLDEN_CARROT) || stack.is(Items.APPLE) || stack.is(Items.WHEAT)
                || stack.is(ModItems.CANDY) || stack.is(Items.SWEET_BERRIES);
    }

    @Override
    protected boolean handleEating(Player player, ItemStack stack) {
        if (stack.is(ModItems.CANDY) || stack.is(Items.SWEET_BERRIES)) {
            boolean used = false;
            if (this.getHealth() < this.getMaxHealth()) {
                this.heal(2.0F);
                used = true;
            }
            if (!this.level().isClientSide() && !this.isTamed() && this.getTemper() < this.getMaxTemper()) {
                // reindeer love candies: much quicker to tame
                this.modifyTemper(stack.is(ModItems.CANDY) ? 12 : 5);
                used = true;
            }
            if (this.isBaby() && !this.isAgeLocked()) {
                this.ageUp(40);
                used = true;
            }
            if (used) {
                this.playSound(SoundEvents.HORSE_EAT, 0.8F, 1.1F);
                this.gameEvent(net.minecraft.world.level.gameevent.GameEvent.EAT);
            }
            return used;
        }
        return super.handleEating(player, stack);
    }

    /** True on snow, powder snow and ice (the reindeer runs faster there). */
    public boolean onSnow() {
        BlockPos below = this.getBlockPosBelowThatAffectsMyMovement();
        BlockState state = this.level().getBlockState(below);
        BlockState at = this.level().getBlockState(this.blockPosition());
        return state.is(BlockTags.SNOW) || state.is(BlockTags.ICE) || at.is(Blocks.SNOW) || at.is(Blocks.POWDER_SNOW);
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        float speed = super.getRiddenSpeed(controller);
        return this.onSnow() ? speed * SNOW_BOOST : speed;
    }

    @Override
    public float getSpeed() {
        float speed = super.getSpeed();
        return !this.isVehicle() && this.onSnow() ? speed * 1.15F : speed;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.REINDEER_AMBIENT;
    }

    @Override
    protected SoundEvent getAngrySound() {
        return ModSounds.REINDEER_AMBIENT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.REINDEER_DEATH;
    }

    @Override
    protected @Nullable SoundEvent getEatingSound() {
        return SoundEvents.HORSE_EAT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.REINDEER_HURT;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        Reindeer baby = ModEntities.REINDEER.create(level, EntitySpawnReason.BREEDING);
        if (baby != null && partner instanceof Reindeer other) {
            baby.setRedNose(this.random.nextInt(4) == 0 || (this.redNose() && other.redNose()));
            this.setOffspringAttributes(partner, baby);
        }
        return baby;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("RedNose", this.redNose());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setRedNose(input.getBooleanOr("RedNose", false));
    }
}
