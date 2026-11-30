package com.naufraghi.entity;

import com.naufraghi.item.ModItems;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * A grate of sticks over a stone fire pit, on the beach or on the raft (a campfire can't go on the
 * raft): four pieces of food at a time, cooked with the campfire recipes. Cooked food waits on the
 * grate; left there too long it burns.
 */
public class Grill extends Structure implements ShowsItems {
    /** Food left on the fire this long after it is cooked turns to charcoal. */
    public static final int BURN_AFTER = 1200;
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<ItemStack>[] SLOT = new EntityDataAccessor[]{
            SynchedEntityData.defineId(Grill.class, EntityDataSerializers.ITEM_STACK), SynchedEntityData.defineId(Grill.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(Grill.class, EntityDataSerializers.ITEM_STACK), SynchedEntityData.defineId(Grill.class, EntityDataSerializers.ITEM_STACK)};
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(Grill.class, EntityDataSerializers.INT);
    private final int[] progress = new int[SLOTS];
    private final int[] time = new int[SLOTS];
    private final boolean[] done = new boolean[SLOTS];

    public Grill(EntityType<? extends Grill> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        for (EntityDataAccessor<ItemStack> a : SLOT) {
            builder.define(a, ItemStack.EMPTY);
        }
        builder.define(FUEL, 0);
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.GRILL);
    }

    @Override
    public ItemStack shown(int slot) {
        return this.entityData.get(SLOT[slot]);
    }

    public boolean burning() {
        return this.entityData.get(FUEL) > 0;
    }

    @Override
    public float[] itemPose(int slot, float t) {
        float r = slot % 2 == 0 ? -0.17F : 0.17F;
        float f = slot < 2 ? -0.13F : 0.13F;
        float sizzle = this.burning() && !this.shown(slot).isEmpty() ? (float) Math.sin(t * 1.3F + slot) * 0.006F : 0.0F;
        return new float[]{r, 0.565F + sizzle, f, 90.0F, slot * 37.0F, 0.42F};
    }

    private Optional<RecipeHolder<CampfireCookingRecipe>> recipe(ServerLevel level, ItemStack s) {
        return level.recipeAccess().getRecipeFor(RecipeType.CAMPFIRE_COOKING, new SingleRecipeInput(s), level);
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (WaterFilter.fuelValue(stack) > 0 && (this.recipe(level, stack).isEmpty())) {
            int fuel = this.entityData.get(FUEL);
            if (fuel >= WaterFilter.MAX_FUEL) {
                player.sendOverlayMessage(Component.translatable("naufraghi.filter.fuel_full"));
                return InteractionResult.SUCCESS;
            }
            this.entityData.set(FUEL, Math.min(WaterFilter.MAX_FUEL, fuel + WaterFilter.fuelValue(stack)));
            if (!player.isCreative()) {
                stack.shrink(1);
            }
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
            return InteractionResult.SUCCESS;
        }
        Optional<RecipeHolder<CampfireCookingRecipe>> r = this.recipe(level, stack);
        if (r.isPresent()) {
            for (int i = 0; i < SLOTS; i++) {
                if (this.shown(i).isEmpty()) {
                    this.entityData.set(SLOT[i], stack.copyWithCount(1));
                    this.time[i] = Math.max(100, r.get().value().cookingTime() / 2);
                    this.progress[i] = 0;
                    this.done[i] = false;
                    if (!player.isCreative()) {
                        stack.shrink(1);
                    }
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.2F);
                    if (!this.burning()) {
                        player.sendOverlayMessage(Component.translatable("naufraghi.grill.no_fire"));
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            player.sendOverlayMessage(Component.translatable("naufraghi.grill.full"));
            return InteractionResult.SUCCESS;
        }
        // anything else: take what is cooked (or everything, crouching)
        boolean took = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = this.shown(i);
            if (!s.isEmpty() && (this.done[i] || player.isShiftKeyDown())) {
                player.getInventory().placeItemBackInInventory(s.copy(), net.minecraft.util.Prediction.SERVER_ONLY);
                this.entityData.set(SLOT[i], ItemStack.EMPTY);
                took = true;
            }
        }
        if (took) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.0F);
        } else {
            player.sendOverlayMessage(Component.translatable(this.burning() ? "naufraghi.grill.cooking" : "naufraghi.grill.hint"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        int fuel = this.entityData.get(FUEL);
        if (fuel <= 0) {
            return;
        }
        boolean cooking = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = this.shown(i);
            if (s.isEmpty()) {
                continue;
            }
            cooking = true;
            this.progress[i]++;
            if (!this.done[i] && this.progress[i] >= this.time[i]) {
                SingleRecipeInput in = new SingleRecipeInput(s);
                ItemStack out = this.recipe(level, s).map(h -> h.value().assemble(in)).orElse(s);
                this.entityData.set(SLOT[i], out);
                this.done[i] = true;
                this.progress[i] = 0;
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.8F);
            } else if (this.done[i] && this.progress[i] >= BURN_AFTER && !s.is(net.minecraft.world.item.Items.CHARCOAL)) {
                this.entityData.set(SLOT[i], new ItemStack(net.minecraft.world.item.Items.CHARCOAL));
                level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.7, this.getZ(), 8, 0.2, 0.1, 0.2, 0.02);
            }
        }
        this.entityData.set(FUEL, fuel - (cooking ? 1 : this.tickCount % 3 == 0 ? 1 : 0));
    }

    @Override
    protected void clientTick() {
        if (this.burning() && this.random.nextInt(3) == 0) {
            Vec3 f = this.local((this.random.nextDouble() - 0.5) * 0.4, 0.15, (this.random.nextDouble() - 0.5) * 0.3);
            this.level().addParticle(this.random.nextInt(4) == 0 ? ParticleTypes.SMOKE : ParticleTypes.FLAME, f.x, f.y, f.z, 0.0, 0.015, 0.0);
        }
        if (this.burning() && this.random.nextInt(5) == 0) {
            for (int i = 0; i < SLOTS; i++) {
                if (!this.shown(i).isEmpty()) {
                    float[] p = this.itemPose(i, 0);
                    Vec3 v = this.local(p[0], p[1] + 0.05, p[2]);
                    this.level().addParticle(ParticleTypes.SMOKE, v.x, v.y, v.z, 0.0, 0.03, 0.0);
                }
            }
        }
    }

    @Override
    protected void dropContents(ServerLevel level) {
        for (int i = 0; i < SLOTS; i++) {
            if (!this.shown(i).isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, this.getX(), this.getY() + 0.6, this.getZ(), this.shown(i).copy()));
            }
        }
    }

    /** [burning 0/1] */
    @Override
    public void renderValues(float[] out, float partial) {
        out[0] = this.burning() ? 1.0F : 0.0F;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(FUEL, input.getIntOr("fuel", 0));
        for (int i = 0; i < SLOTS; i++) {
            this.entityData.set(SLOT[i], input.read("slot" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
            this.progress[i] = input.getIntOr("progress" + i, 0);
            this.time[i] = input.getIntOr("time" + i, 300);
            this.done[i] = input.getBooleanOr("done" + i, false);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("fuel", this.entityData.get(FUEL));
        for (int i = 0; i < SLOTS; i++) {
            if (!this.shown(i).isEmpty()) {
                output.store("slot" + i, ItemStack.CODEC, this.shown(i));
            }
            output.putInt("progress" + i, this.progress[i]);
            output.putInt("time" + i, this.time[i]);
            output.putBoolean("done" + i, this.done[i]);
        }
    }
}
