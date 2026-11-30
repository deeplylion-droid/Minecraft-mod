package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Jellyfish: they come up at night, glowing pink, blue or amber in the dark sea, pulsing slowly near the
 * surface. Touching one stings (2 damage and poison). Scoop one up in a glass bottle and it becomes a
 * lantern.
 */
public class Jellyfish extends WaterAnimal {
    private static final EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(Jellyfish.class, EntityDataSerializers.INT);
    public static final float STING = 2.0F;
    private final Map<Integer, Long> stung = new HashMap<>();
    private Vec3 heading = Vec3.ZERO;
    private int nextPulse;
    private Vec3 home = Vec3.ZERO;

    public Jellyfish(EntityType<? extends Jellyfish> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.MOVEMENT_SPEED, 0.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COLOUR, 0);
    }

    /** 0 pink, 1 blue, 2 amber. */
    public int colour() {
        return this.entityData.get(COLOUR);
    }

    public void setColour(int c) {
        this.entityData.set(COLOUR, Math.floorMod(c, 3));
    }

    /** 0..1: how contracted the bell is (a quick squeeze, a slow release); the same on every client. */
    public float pulse(float partial) {
        float t = ((this.tickCount + this.getId() * 7) % 44 + partial) / 44.0F;
        return t < 0.18F ? Mth.sin(t / 0.18F * Mth.HALF_PI) : 1.0F - (t - 0.18F) / 0.82F;
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.home == Vec3.ZERO) {
            this.home = this.position();
        }
        if (!this.isInWater()) {
            return;
        }
        if (--this.nextPulse <= 0) {
            this.nextPulse = 40 + this.random.nextInt(10);
            if (this.heading == Vec3.ZERO || this.random.nextInt(4) == 0 || this.position().distanceTo(this.home) > 14.0) {
                Vec3 back = this.home.subtract(this.position());
                double a = this.random.nextDouble() * Math.PI * 2;
                Vec3 r = new Vec3(Math.cos(a), 0, Math.sin(a));
                this.heading = this.position().distanceTo(this.home) > 10.0 ? new Vec3(back.x, 0, back.z).normalize() : r;
            }
            double surface = this.surface(level);
            double depth = Double.isNaN(surface) ? 3.0 : surface - this.getY();
            double up = depth > 4.0 ? 0.09 : depth < 1.2 ? -0.02 : 0.05;
            this.setDeltaMovement(this.getDeltaMovement().add(this.heading.x * 0.06, up, this.heading.z * 0.06));
        }
        // stings whatever touches it (not fish, not other jellyfish)
        if (this.tickCount % 4 == 0) {
            long now = level.getGameTime();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.25),
                    e -> e.isAlive() && !(e instanceof WaterAnimal) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
                Long last = this.stung.get(e.getId());
                if (last != null && now - last < 30) {
                    continue;
                }
                this.stung.put(e.getId(), now);
                if (e.hurtServer(level, this.damageSources().source(ModDamage.JELLYFISH, this), STING)) {
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0), this);
                    level.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.JELLYFISH_STING, SoundSource.HOSTILE, 1.0F,
                            0.9F + this.random.nextFloat() * 0.2F);
                }
            }
        }
    }

    private double surface(ServerLevel level) {
        BlockPos p = this.blockPosition();
        for (int i = 0; i < 8; i++) {
            if (!level.getFluidState(p.above(i)).is(FluidTags.WATER)) {
                return p.getY() + i;
            }
        }
        return Double.NaN;
    }

    @Override
    public void travel(Vec3 input) {
        if (this.isInWater()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            // the water slows it down, it sinks a little between pulses
            this.setDeltaMovement(this.getDeltaMovement().scale(0.93).add(0, -0.003, 0));
        } else {
            super.travel(input);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (com.naufraghi.entity.Shark.DEBUG && !this.level().isClientSide()) {
            com.naufraghi.Naufraghi.LOGGER.info("[jellyfish] interact with {}", stack);
        }
        if (!stack.is(Items.GLASS_BOTTLE)) {
            return super.mobInteract(player, hand);
        }
        if (this.level() instanceof ServerLevel sl) {
            stack.consume(1, player);
            ItemStack lantern = new ItemStack(ModBlocks.JELLYFISH_LANTERN.asItem());
            player.getInventory().placeItemBackInInventory(lantern, net.minecraft.util.Prediction.SERVER_ONLY);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.JELLYFISH_SQUISH, SoundSource.NEUTRAL, 0.8F, 1.2F);
            this.discard();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return distance > 48 * 48 || this.level().isBrightOutside() && distance > 24 * 24;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.JELLYFISH_SQUISH;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.JELLYFISH_SQUISH;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Colour", this.colour());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setColour(input.getIntOr("Colour", 0));
    }
}
