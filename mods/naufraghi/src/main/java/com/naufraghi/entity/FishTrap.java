package com.naufraghi.entity;

import com.naufraghi.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A cage of sticks tied with rope. In the water (or on the raft, hanging over the side) fish swim in
 * and can't find the way out: up to four. Bait makes them come twice as fast.
 */
public class FishTrap extends Structure implements ShowsItems {
    /** Average ticks for a fish, without bait. */
    public static final int CATCH_TICKS = 2400;
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<ItemStack>[] SLOT = new EntityDataAccessor[]{
            SynchedEntityData.defineId(FishTrap.class, EntityDataSerializers.ITEM_STACK), SynchedEntityData.defineId(FishTrap.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(FishTrap.class, EntityDataSerializers.ITEM_STACK), SynchedEntityData.defineId(FishTrap.class, EntityDataSerializers.ITEM_STACK)};
    private static final EntityDataAccessor<Integer> BAIT = SynchedEntityData.defineId(FishTrap.class, EntityDataSerializers.INT);
    private int timer = CATCH_TICKS;

    public FishTrap(EntityType<? extends FishTrap> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        for (EntityDataAccessor<ItemStack> a : SLOT) {
            builder.define(a, ItemStack.EMPTY);
        }
        builder.define(BAIT, 0);
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.FISH_TRAP);
    }

    @Override
    public ItemStack shown(int slot) {
        return this.entityData.get(SLOT[slot]);
    }

    @Override
    public float[] itemPose(int slot, float t) {
        // the fish swim round in the cage
        double a = t * 0.05 + slot * Math.PI / 2;
        float r = 0.16F;
        float x = (float) Math.cos(a) * r;
        float z = (float) Math.sin(a) * r;
        float yaw = (float) Math.toDegrees(-a) + (float) Math.sin(t * 0.6 + slot) * 15.0F;
        return new float[]{x, 0.22F + slot * 0.06F, z, 0.0F, yaw, 0.5F};
    }

    /** Fish only come if it is in the water or on a raft. */
    public boolean wet() {
        if (this.raft() != null || this.isInWater()) {
            return true;
        }
        return this.level().getFluidState(BlockPos.containing(this.getX(), this.getY() - 0.3, this.getZ())).is(FluidTags.WATER);
    }

    private static boolean bait(ItemStack s) {
        return s.is(ItemTags.FISHES) || s.is(Items.WHEAT_SEEDS) || s.is(Items.BREAD) || s.is(Items.ROTTEN_FLESH) || s.is(ModItems.COCONUT_FLESH)
                || s.is(ModItems.RAW_CRAB);
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (bait(stack) && this.entityData.get(BAIT) < 3) {
            this.entityData.set(BAIT, 3);
            if (!player.isCreative()) {
                stack.shrink(1);
            }
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.BLOCKS, 0.6F, 1.3F);
            player.sendOverlayMessage(Component.translatable("naufraghi.trap.baited"));
            return InteractionResult.SUCCESS;
        }
        boolean took = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = this.shown(i);
            if (!s.isEmpty()) {
                player.getInventory().placeItemBackInInventory(s.copy(), net.minecraft.util.Prediction.SERVER_ONLY);
                this.entityData.set(SLOT[i], ItemStack.EMPTY);
                took = true;
            }
        }
        if (took) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else {
            player.sendOverlayMessage(Component.translatable(!this.wet() ? "naufraghi.trap.dry"
                    : this.entityData.get(BAIT) > 0 ? "naufraghi.trap.waiting_bait" : "naufraghi.trap.waiting"));
        }
        return InteractionResult.SUCCESS;
    }

    private static Item fish(RandomSource r) {
        int n = r.nextInt(100);
        if (n < 48) {
            return Items.COD;
        }
        if (n < 72) {
            return Items.SALMON;
        }
        if (n < 88) {
            return Items.TROPICAL_FISH;
        }
        if (n < 93) {
            return ModItems.RAW_CRAB;
        }
        if (n < 96) {
            // what crawls into a trap on the sea bed
            return (r.nextBoolean() ? com.naufraghi.shell.ShellKind.COWRIE : com.naufraghi.shell.ShellKind.MUSSEL).item();
        }
        return Items.PUFFERFISH;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (!this.wet()) {
            return;
        }
        int bait = this.entityData.get(BAIT);
        this.timer -= bait > 0 ? 2 : 1;
        if (this.timer > 0) {
            return;
        }
        this.timer = CATCH_TICKS / 2 + this.random.nextInt(CATCH_TICKS);
        for (int i = 0; i < SLOTS; i++) {
            if (this.shown(i).isEmpty()) {
                this.entityData.set(SLOT[i], new ItemStack(fish(this.random)));
                if (bait > 0) {
                    this.entityData.set(BAIT, bait - 1);
                }
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FISH_SWIM, SoundSource.BLOCKS, 0.8F, 1.0F);
                level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.5, this.getZ(), 10, 0.3, 0.1, 0.3, 0.1);
                return;
            }
        }
    }

    @Override
    protected void clientTick() {
        if (this.wet() && this.random.nextInt(20) == 0 && !this.shown(0).isEmpty()) {
            Vec3 p = this.local((this.random.nextDouble() - 0.5) * 0.4, 0.5, (this.random.nextDouble() - 0.5) * 0.4);
            this.level().addParticle(ParticleTypes.BUBBLE, p.x, p.y, p.z, 0.0, 0.05, 0.0);
        }
    }

    @Override
    protected void dropContents(ServerLevel level) {
        for (int i = 0; i < SLOTS; i++) {
            if (!this.shown(i).isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, this.getX(), this.getY() + 0.4, this.getZ(), this.shown(i).copy()));
            }
        }
    }

    /** [bait 0/1] */
    @Override
    public void renderValues(float[] out, float partial) {
        out[0] = this.entityData.get(BAIT) > 0 ? 1.0F : 0.0F;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(BAIT, input.getIntOr("bait", 0));
        this.timer = input.getIntOr("timer", CATCH_TICKS);
        for (int i = 0; i < SLOTS; i++) {
            this.entityData.set(SLOT[i], input.read("slot" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("bait", this.entityData.get(BAIT));
        output.putInt("timer", this.timer);
        for (int i = 0; i < SLOTS; i++) {
            if (!this.shown(i).isEmpty()) {
                output.store("slot" + i, ItemStack.CODEC, this.shown(i));
            }
        }
    }
}
