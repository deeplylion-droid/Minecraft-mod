package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The signal pyre: a heap of wood that grows in three stages as the castaways feed it (right click
 * with wood, fronds, sticks... or just throw them on it). Lit with the fire drill (or a torch) it
 * burns for minutes with flames and a column of smoke that a passing ship can see; it eats its fuel
 * (twice as fast in the rain) and leaves a heap of ash that can be built up again.
 */
public class SignalPyre extends Structure {
    public static final List<SignalPyre> SERVER = new CopyOnWriteArrayList<>();
    public static final int FULL = 100;
    /** Ticks a full pyre burns. */
    public static final int BURN_TICKS = 20 * 60 * 4;
    /** Ticks of fire drill it takes one castaway alone to light it (dry weather). */
    public static final int DRILL_TICKS = 110;
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(SignalPyre.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BURNING = SynchedEntityData.defineId(SignalPyre.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BURNT = SynchedEntityData.defineId(SignalPyre.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> IGNITE = SynchedEntityData.defineId(SignalPyre.class, EntityDataSerializers.FLOAT);
    private float burnDebt;
    private long lastDrill;
    private @Nullable BlockPos light;
    private boolean registered;
    // client
    private int clientAge;

    public SignalPyre(EntityType<? extends SignalPyre> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FUEL, 0);
        builder.define(BURNING, false);
        builder.define(BURNT, false);
        builder.define(IGNITE, 0.0F);
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.PYRE);
    }

    public int fuel() {
        return this.entityData.get(FUEL);
    }

    public boolean burning() {
        return this.entityData.get(BURNING);
    }

    public boolean burnt() {
        return this.entityData.get(BURNT);
    }

    public float ignite() {
        return this.entityData.get(IGNITE);
    }

    /** 0 the base, 1 half built, 2 the full tower. */
    public int stage() {
        int f = this.fuel();
        return f >= 67 ? 2 : f >= 34 ? 1 : 0;
    }

    /** How tall the heap is now (blocks). */
    public double height() {
        return this.burnt() ? 0.5 : switch (this.stage()) {
            case 0 -> 0.65;
            case 1 -> 1.75;
            default -> 3.4;
        };
    }

    /** How well a ship can see it: 0 not burning, up to 1 for the full tower. */
    public float signal() {
        return this.burning() ? (this.stage() + 1) / 3.0F : 0.0F;
    }

    /** What a thing is worth as fuel (0 = it does not burn). */
    public static int fuelValue(ItemStack stack) {
        if (stack.is(ModItems.BOUND_LOGS)) {
            return 11;
        }
        if (stack.is(ItemTags.LOGS) || stack.is(ModBlocks.DRIFTWOOD.asItem())) {
            return 5;
        }
        if (stack.is(ModItems.COCONUT_OIL)) {
            return 8;
        }
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) {
            return 6;
        }
        if (stack.is(ModBlocks.THATCH.asItem())) {
            return 3;
        }
        if (stack.is(ItemTags.PLANKS) || stack.is(ModItems.PALM_FROND) || stack.is(ModItems.DECK_PLANKS)) {
            return 2;
        }
        if (stack.is(Items.STICK) || stack.is(ModItems.COCONUT_SHELL) || stack.is(ModItems.FIBER) || stack.is(ModItems.ROPE)
                || stack.is(ItemTags.WOODEN_SLABS) || stack.is(ModBlocks.BEACH_GRASS.asItem()) || stack.is(ModItems.RAGS)) {
            return 1;
        }
        return 0;
    }

    private static boolean lighter(ItemStack stack) {
        return stack.is(Items.TORCH) || stack.is(ModBlocks.TIKI_TORCH.asItem()) || stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE)
                || stack.is(Items.LAVA_BUCKET) || stack.is(Items.SOUL_TORCH);
    }

    // ------------------------------------------------------------------ players

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (stack.is(ModItems.FIRE_DRILL)) {
            // the drill does it (hold right click)
            return InteractionResult.PASS;
        }
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (lighter(stack)) {
            if (this.burning()) {
                return InteractionResult.SUCCESS;
            }
            if (this.fuel() < 5) {
                player.sendOverlayMessage(Component.translatable("naufraghi.pyre.empty"));
                return InteractionResult.SUCCESS;
            }
            this.light(level);
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.WATER_BUCKET) && this.burning()) {
            this.extinguish(level);
            return InteractionResult.SUCCESS;
        }
        int value = fuelValue(stack);
        if (value > 0) {
            if (this.fuel() >= FULL) {
                player.sendOverlayMessage(Component.translatable("naufraghi.pyre.full").withStyle(ChatFormatting.GOLD));
                return InteractionResult.SUCCESS;
            }
            // crouching: the whole stack
            int n = player.isShiftKeyDown() ? Math.min(stack.getCount(), Mth.ceil((FULL - this.fuel()) / (float) value)) : 1;
            this.addFuel(level, value * n);
            if (!player.isCreative()) {
                stack.shrink(n);
            }
            player.sendOverlayMessage(this.status());
            return InteractionResult.SUCCESS;
        }
        player.sendOverlayMessage(this.status());
        return InteractionResult.SUCCESS;
    }

    private Component status() {
        if (this.burning()) {
            return Component.translatable("naufraghi.pyre.burning", this.fuel()).withStyle(ChatFormatting.GOLD);
        }
        return Component.translatable(this.fuel() >= FULL ? "naufraghi.pyre.ready" : "naufraghi.pyre.status", this.fuel())
                .withStyle(this.fuel() >= 67 ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
    }

    public void addFuel(ServerLevel level, int amount) {
        int before = this.stage();
        this.entityData.set(FUEL, Math.min(FULL, this.fuel() + amount));
        if (this.burnt()) {
            this.entityData.set(BURNT, false);
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.PYRE_ADD, SoundSource.BLOCKS, 0.9F, 0.9F + this.random.nextFloat() * 0.2F);
        if (this.stage() != before) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.2F, 0.7F);
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + this.height() * 0.5, this.getZ(), 16, 0.7, this.height() * 0.3, 0.7, 0.02);
        }
    }

    /** A castaway is working the fire drill on it (called every tick of the drill). */
    public void drill(ServerLevel level, Player player) {
        if (this.burning()) {
            return;
        }
        if (this.fuel() < 5) {
            if (level.getGameTime() % 20 == 0) {
                player.sendOverlayMessage(Component.translatable("naufraghi.pyre.empty"));
            }
            return;
        }
        boolean rain = level.isRainingAt(this.blockPosition().above(3));
        float step = 1.0F / DRILL_TICKS * (rain ? 0.35F : 1.0F);
        this.lastDrill = level.getGameTime();
        float ignite = this.ignite() + step;
        if (level.getGameTime() % 4 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.35, this.getZ(), 1 + (int) (ignite * 4), 0.35, 0.1, 0.35, 0.01);
        }
        if (ignite >= 1.0F) {
            this.light(level);
        } else {
            this.entityData.set(IGNITE, ignite);
        }
    }

    public void light(ServerLevel level) {
        this.entityData.set(IGNITE, 0.0F);
        this.entityData.set(BURNING, true);
        this.entityData.set(BURNT, false);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.PYRE_IGNITE, SoundSource.BLOCKS, 2.0F, 1.0F);
        level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.5, this.getZ(), 40, 0.6, 0.5, 0.6, 0.04);
        level.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 0.5, this.getZ(), 8, 0.5, 0.3, 0.5, 0.0);
    }

    public void extinguish(ServerLevel level) {
        this.entityData.set(BURNING, false);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.8F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.8, this.getZ(), 30, 0.7, 0.6, 0.7, 0.02);
        this.clearLight(level);
    }

    @Override
    public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (this.burning() && source.getEntity() instanceof Player p && p.isShiftKeyDown()) {
            p.sendOverlayMessage(Component.translatable("naufraghi.pyre.hot"));
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void takeAway(ServerLevel level, boolean creative) {
        this.clearLight(level);
        super.takeAway(level, creative);
    }

    // ------------------------------------------------------------------ tick

    @Override
    protected void serverTick(ServerLevel level) {
        if (!this.registered) {
            if (!SERVER.contains(this)) {
                SERVER.add(this);
            }
            this.registered = true;
        }
        long now = level.getGameTime();
        // wood thrown on the heap
        if (this.tickCount % 5 == 0 && this.fuel() < FULL) {
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(0.35, 0.6, 0.35))) {
                ItemStack s = item.getItem();
                int value = fuelValue(s);
                if (value <= 0 || !item.isAlive() || item.getAge() < 6) {
                    continue;
                }
                int n = Math.min(s.getCount(), Mth.ceil((FULL - this.fuel()) / (float) value));
                if (n <= 0) {
                    break;
                }
                this.addFuel(level, value * n);
                s.shrink(n);
                if (s.isEmpty()) {
                    item.discard();
                } else {
                    item.setItem(s);
                }
            }
        }
        if (this.ignite() > 0.0F && now - this.lastDrill > 12 && this.tickCount % 2 == 0) {
            this.entityData.set(IGNITE, Math.max(0.0F, this.ignite() - 0.01F));
        }
        if (!this.burning()) {
            if (this.light != null) {
                this.clearLight(level);
            }
            return;
        }
        // it eats its fuel
        boolean rain = level.isRainingAt(this.blockPosition().above(Mth.ceil(this.height()) + 1));
        this.burnDebt += (float) FULL / BURN_TICKS * (rain ? 2.0F : 1.0F);
        if (this.burnDebt >= 1.0F) {
            this.burnDebt -= 1.0F;
            int fuel = this.fuel() - 1;
            this.entityData.set(FUEL, Math.max(0, fuel));
            if (fuel <= 0) {
                this.entityData.set(BURNING, false);
                this.entityData.set(BURNT, true);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.6F);
                this.clearLight(level);
                return;
            }
        }
        if (this.tickCount % 10 == 0) {
            // light, and who walks into it burns
            BlockPos want = BlockPos.containing(this.getX(), this.getY() + Math.min(2.0, this.height() * 0.6) + 0.5, this.getZ());
            if (!want.equals(this.light)) {
                this.clearLight(level);
                if (level.getBlockState(want).isAir()) {
                    level.setBlock(want, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
                    this.light = want;
                }
            }
            AABB fire = new AABB(this.getX() - 0.8, this.getY(), this.getZ() - 0.8, this.getX() + 0.8, this.getY() + this.height(), this.getZ() + 0.8);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, fire)) {
                if (!e.fireImmune()) {
                    e.igniteForSeconds(4.0F);
                    e.hurtServer(level, this.damageSources().inFire(), 1.0F);
                }
            }
        }
        if (this.tickCount % 80 == 0) {
            level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), ModSounds.PYRE_BURN, SoundSource.BLOCKS, 1.6F + this.stage() * 0.5F, 1.0F);
        }
    }

    private void clearLight(ServerLevel level) {
        if (this.light != null) {
            BlockState s = level.getBlockState(this.light);
            if (s.is(Blocks.LIGHT)) {
                level.setBlock(this.light, Blocks.AIR.defaultBlockState(), 3);
            }
            this.light = null;
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (this.level() instanceof ServerLevel level && reason.shouldDestroy()) {
            this.clearLight(level);
        }
        super.remove(reason);
        SERVER.remove(this);
    }

    @Override
    protected void clientTick() {
        this.clientAge++;
        if (!this.burning()) {
            if (this.ignite() > 0.05F && this.clientAge % 3 == 0) {
                this.level().addParticle(ParticleTypes.SMOKE, this.getX() + (this.random.nextDouble() - 0.5) * 0.6, this.getY() + 0.4,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 0.6, 0.0, 0.03 + this.ignite() * 0.04, 0.0);
            }
            return;
        }
        double h = this.height();
        int stage = this.stage();
        // the column of smoke, seen from far away
        if (this.clientAge % (stage == 2 ? 2 : 4) == 0) {
            this.level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, this.getX() + (this.random.nextDouble() - 0.5) * 0.8,
                    this.getY() + h + 0.6 + this.random.nextDouble(), this.getZ() + (this.random.nextDouble() - 0.5) * 0.8, 0.0, 0.07 + stage * 0.012, 0.0);
        }
        for (int i = 0; i < 1 + stage; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double r = this.random.nextDouble() * 0.7;
            this.level().addParticle(this.random.nextInt(4) == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, this.getX() + Math.cos(a) * r,
                    this.getY() + 0.3 + this.random.nextDouble() * h * 0.8, this.getZ() + Math.sin(a) * r, 0.0, 0.02 + this.random.nextDouble() * 0.05, 0.0);
        }
        if (this.clientAge % 6 == 0) {
            this.level().addParticle(ParticleTypes.LARGE_SMOKE, this.getX() + (this.random.nextDouble() - 0.5) * 0.9, this.getY() + h,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 0.9, 0.0, 0.06, 0.0);
        }
    }

    @Override
    public void renderValues(float[] out, float partial) {
        out[0] = this.stage();
        out[1] = this.burning() ? 1.0F : 0.0F;
        out[2] = this.fuel() / (float) FULL;
        out[3] = this.ignite();
        out[4] = this.burnt() ? 1.0F : 0.0F;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160.0 * 160.0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Fuel", this.fuel());
        output.putBoolean("Burning", this.burning());
        output.putBoolean("Burnt", this.burnt());
        if (this.light != null) {
            output.putLong("Light", this.light.asLong());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(FUEL, input.getIntOr("Fuel", 0));
        this.entityData.set(BURNING, input.getBooleanOr("Burning", false));
        this.entityData.set(BURNT, input.getBooleanOr("Burnt", false));
        long l = input.getLongOr("Light", Long.MIN_VALUE);
        this.light = l == Long.MIN_VALUE ? null : BlockPos.of(l);
    }
}
