package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Where a castaway died: a driftwood cross with the name on a plank, that keeps what they carried
 * (at sea a barrel floats with the cross stuck on it). The dead take everything back with a click,
 * each thing in its place; the others can read who lies there, and empty it crouching. Emptied, the
 * cross on land stays as a memory (crouch and hit it twice to take it away); the barrel sinks.
 */
public class Grave extends Entity {
    /** Slot for slot the dead player's inventory. */
    public static final int SLOTS = 54;
    /** How far under the water line a floating barrel's origin sits (the model's water line is at y = 0). */
    public static final double FLOAT_DEPTH = 0.0;

    private static final EntityDataAccessor<String> NAME = SynchedEntityData.defineId(Grave.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DAY = SynchedEntityData.defineId(Grave.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Component> CAUSE = SynchedEntityData.defineId(Grave.class, EntityDataSerializers.COMPONENT);
    private static final EntityDataAccessor<Boolean> HAT = SynchedEntityData.defineId(Grave.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> AFLOAT = SynchedEntityData.defineId(Grave.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> EMPTY = SynchedEntityData.defineId(Grave.class, EntityDataSerializers.BOOLEAN);

    private @Nullable UUID owner;
    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private int blows;
    private long lastBlow;
    private int sinking = -1;

    public Grave(EntityType<? extends Grave> type, Level level) {
        super(type, level);
        this.blocksBuilding = false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(NAME, "");
        builder.define(DAY, 1);
        builder.define(CAUSE, Component.empty());
        builder.define(HAT, false);
        builder.define(AFLOAT, false);
        builder.define(EMPTY, true);
    }

    public String ownerName() {
        return this.entityData.get(NAME);
    }

    public int day() {
        return this.entityData.get(DAY);
    }

    public Component cause() {
        return this.entityData.get(CAUSE);
    }

    public boolean hat() {
        return this.entityData.get(HAT);
    }

    public boolean afloat() {
        return this.entityData.get(AFLOAT);
    }

    public boolean emptied() {
        return this.entityData.get(EMPTY);
    }

    public @Nullable UUID owner() {
        return this.owner;
    }

    /** Fills a new grave (server): who, what they carried slot for slot, the day, how they died. */
    public void bury(ServerPlayer dead, NonNullList<ItemStack> carried, long day, Component cause, boolean hat) {
        this.owner = dead.getUUID();
        this.entityData.set(NAME, dead.getGameProfile().name());
        this.entityData.set(DAY, (int) Math.min(Integer.MAX_VALUE, day));
        this.entityData.set(CAUSE, cause);
        this.entityData.set(HAT, hat);
        boolean any = false;
        for (int i = 0; i < SLOTS && i < carried.size(); i++) {
            this.items.set(i, carried.get(i));
            any |= !carried.get(i).isEmpty();
        }
        this.entityData.set(EMPTY, !any);
        this.setCustomName(Component.translatable("naufraghi.grave.name", this.ownerName(), this.day()));
    }

    public int count() {
        int n = 0;
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) {
                n++;
            }
        }
        return n;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer sp) || !(this.level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        boolean mine = sp.getUUID().equals(this.owner);
        if (this.emptied() || !mine && !sp.isShiftKeyDown()) {
            // who lies here
            sp.sendSystemMessage(Component.translatable("naufraghi.grave.epitaph", this.ownerName(), this.day()).withStyle(ChatFormatting.GRAY));
            sp.sendSystemMessage(this.cause().copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            sp.sendSystemMessage(this.emptied() ? Component.translatable("naufraghi.grave.empty")
                    : Component.translatable("naufraghi.grave.items", this.count(), this.ownerName()), true);
            return InteractionResult.SUCCESS;
        }
        Inventory inv = sp.getInventory();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = this.items.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            this.items.set(i, ItemStack.EMPTY);
            if (mine && i < inv.getContainerSize() && inv.getItem(i).isEmpty()) {
                // each thing back where it was (the clothes on, the tools in their slots)
                inv.setItem(i, stack);
            } else {
                inv.placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
        this.entityData.set(EMPTY, true);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.GRAVE_TAKE, SoundSource.PLAYERS, 1.0F, 1.0F);
        if (mine) {
            sp.sendSystemMessage(Component.translatable("naufraghi.grave.taken"), true);
        } else {
            sp.sendSystemMessage(Component.translatable("naufraghi.grave.looted.self", this.ownerName()), true);
            level.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("naufraghi.grave.looted", sp.getDisplayName(), this.ownerName()).withStyle(ChatFormatting.GOLD), false);
        }
        if (this.afloat()) {
            // the empty barrel fills with water and goes down
            this.sinking = 0;
        } else {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.2, this.getZ(),
                    16, 0.25, 0.1, 0.25, 0.02);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved() || !(source.getEntity() instanceof ServerPlayer p) || p.isSpectator()) {
            return false;
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.8F, 0.8F);
        if (!p.isShiftKeyDown()) {
            return false;
        }
        if (!this.emptied()) {
            p.sendSystemMessage(Component.translatable("naufraghi.grave.remove.full"), true);
            return false;
        }
        long now = level.getGameTime();
        this.blows = now - this.lastBlow < 40 ? this.blows + 1 : 1;
        this.lastBlow = now;
        if (this.blows >= 2) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0F, 0.9F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_PLANKS.defaultBlockState()), this.getX(), this.getY() + 0.7, this.getZ(),
                    18, 0.15, 0.4, 0.15, 0.03);
            this.spawnAtLocation(level, new ItemStack(Items.STICK, 2));
            this.discard();
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (this.sinking >= 0) {
            this.sinking++;
            this.setPos(this.getX(), this.getY() - 0.025 - this.sinking * 0.002, this.getZ());
            if (this.sinking % 3 == 0) {
                level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, this.getX(), this.getY() + 0.4, this.getZ(), 4, 0.25, 0.1, 0.25, 0.02);
            }
            if (this.sinking > 50) {
                this.discard();
            }
            return;
        }
        BlockPos feet = BlockPos.containing(this.getX(), this.getY() + FLOAT_DEPTH + 0.02, this.getZ());
        boolean wet = level.getFluidState(feet).is(FluidTags.WATER);
        if (wet) {
            // up to the surface, and there it stays (it does not drift: its owner must find it again)
            BlockPos.MutableBlockPos m = feet.mutable();
            while (m.getY() < level.getMaxY() && level.getFluidState(m.above()).is(FluidTags.WATER)) {
                m.move(0, 1, 0);
            }
            double surface = m.getY() + level.getFluidState(m).getHeight(level, m);
            double to = surface - FLOAT_DEPTH - this.getY();
            this.setDeltaMovement(0.0, Mth.clamp(to * 0.25, -0.12, 0.16), 0.0);
            this.move(MoverType.SELF, this.getDeltaMovement());
            if (!this.afloat()) {
                this.entityData.set(AFLOAT, true);
            }
        } else {
            if (this.afloat() && level.getFluidState(feet.below()).is(FluidTags.WATER)) {
                // bobbing at the surface: still afloat
                return;
            }
            if (this.afloat()) {
                this.entityData.set(AFLOAT, false);
            }
            if (!this.onGround() || this.tickCount % 20 == 0) {
                this.setDeltaMovement(0.0, Math.max(-0.9, this.getDeltaMovement().y - 0.06), 0.0);
                this.move(MoverType.SELF, this.getDeltaMovement());
                if (this.onGround()) {
                    this.setDeltaMovement(Vec3.ZERO);
                }
            }
        }
    }

    /** Dug up by something else (a command): what it held falls out. */
    @Override
    public void remove(RemovalReason reason) {
        if (reason == RemovalReason.KILLED && this.level() instanceof ServerLevel level) {
            for (ItemStack stack : this.items) {
                if (!stack.isEmpty()) {
                    ItemEntity e = this.spawnAtLocation(level, stack);
                    if (e != null) {
                        e.setUnlimitedLifetime();
                    }
                }
            }
            this.items.clear();
        }
        super.remove(reason);
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved() && this.sinking < 0;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        ContainerHelper.saveAllItems(output, this.items);
        output.storeNullable("Owner", UUIDUtil.CODEC, this.owner);
        output.putString("OwnerName", this.ownerName());
        output.putInt("Day", this.day());
        output.store("Cause", ComponentSerialization.CODEC, this.cause());
        output.putBoolean("Hat", this.hat());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        ContainerHelper.loadAllItems(input, this.items);
        this.owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
        this.entityData.set(NAME, input.getStringOr("OwnerName", ""));
        this.entityData.set(DAY, input.getIntOr("Day", 1));
        this.entityData.set(CAUSE, input.read("Cause", ComponentSerialization.CODEC).orElse(Component.empty()));
        this.entityData.set(HAT, input.getBooleanOr("Hat", false));
        this.entityData.set(EMPTY, this.count() == 0);
        this.setCustomName(Component.translatable("naufraghi.grave.name", this.ownerName(), this.day()));
    }
}
