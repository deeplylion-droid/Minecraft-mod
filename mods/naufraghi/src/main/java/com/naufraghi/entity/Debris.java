package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.item.ModItems;
import com.naufraghi.raft.Sea;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Things adrift on the sea, carried by the current: bundles of palm fronds, planks, a log, rope, rags,
 * a coconut, barrels and crates full of useful things, now and then a bottle with a message. Swim to
 * them or catch them with the grappling hook.
 */
public class Debris extends Entity {
    public enum Kind {
        LEAVES(26), PLANKS(20), ROPE(12), RAGS(12), COCONUT(10), LOG(8), BARREL(8), CRATE(2), BOTTLE(2);

        public final int weight;

        Kind(int weight) {
            this.weight = weight;
        }

        public static Kind random(RandomSource r) {
            int total = 0;
            for (Kind k : values()) {
                total += k.weight;
            }
            int n = r.nextInt(total);
            for (Kind k : values()) {
                n -= k.weight;
                if (n < 0) {
                    return k;
                }
            }
            return LEAVES;
        }
    }

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Debris.class, EntityDataSerializers.INT);
    /** The hook dragging it (entity id), -1 none. */
    private static final EntityDataAccessor<Integer> HOOKED = SynchedEntityData.defineId(Debris.class, EntityDataSerializers.INT);
    private int life;

    public Debris(EntityType<? extends Debris> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, 0);
        builder.define(HOOKED, -1);
    }

    public Kind kind() {
        int k = this.entityData.get(KIND);
        return Kind.values()[Mth.clamp(k, 0, Kind.values().length - 1)];
    }

    public void setKind(Kind k) {
        this.entityData.set(KIND, k.ordinal());
    }

    public void hookTo(HookEntity hook) {
        this.entityData.set(HOOKED, hook == null ? -1 : hook.getId());
    }

    public int hookedTo() {
        return this.entityData.get(HOOKED);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        this.life++;
        int hookId = this.hookedTo();
        if (hookId >= 0) {
            Entity hook = level.getEntity(hookId);
            if (hook instanceof HookEntity h && h.isAlive()) {
                // follow the hook, a little behind it
                Vec3 to = hook.position().subtract(this.position());
                double d = to.length();
                if (d > 0.6) {
                    this.setPos(this.position().add(to.scale((d - 0.6) / d)));
                }
                return;
            }
            this.hookTo(null);
        }
        double surface = Raft.surface(level, this.getX(), this.getY(), this.getZ());
        if (Double.isNaN(surface)) {
            // washed up: stays on the beach for a while
            if (this.life > 2400) {
                this.discard();
            }
            return;
        }
        Vec3 drift = Sea.get(level).current().scale(1.3);
        double bob = Mth.sin((this.tickCount + this.getId() * 7) * 0.08F) * 0.03;
        double y = surface - 0.12 + bob;
        Vec3 next = new Vec3(this.getX() + drift.x, y, this.getZ() + drift.z);
        if (level.noBlockCollision(this, this.getBoundingBox().move(next.subtract(this.position())))) {
            this.setPos(next);
        }
        if (this.life > 6000 || this.tickCount % 100 == 0 && level.getNearestPlayer(this, 128.0) == null) {
            this.discard();
        }
    }

    /** What it gives when collected. */
    public List<ItemStack> loot(RandomSource r) {
        List<ItemStack> out = new ArrayList<>();
        switch (this.kind()) {
            case LEAVES -> out.add(new ItemStack(ModItems.PALM_FROND, 2 + r.nextInt(2)));
            case PLANKS -> out.add(new ItemStack(ModBlocks.PALM_PLANKS.asItem(), 2 + r.nextInt(2)));
            case ROPE -> out.add(r.nextBoolean() ? new ItemStack(ModItems.ROPE) : new ItemStack(ModItems.FIBER, 3));
            case RAGS -> out.add(new ItemStack(ModItems.RAGS, 1 + r.nextInt(2)));
            case COCONUT -> out.add(new ItemStack(ModBlocks.COCONUT.asItem()));
            case LOG -> out.add(new ItemStack(ModBlocks.PALM_LOG.asItem()));
            case BOTTLE -> out.add(new ItemStack(ModItems.MESSAGE_BOTTLE));
            case BARREL -> {
                int rolls = 2 + r.nextInt(3);
                for (int i = 0; i < rolls; i++) {
                    out.add(barrel(r));
                }
            }
            case CRATE -> {
                int rolls = 3 + r.nextInt(3);
                for (int i = 0; i < rolls; i++) {
                    out.add(crate(r));
                }
            }
        }
        return out;
    }

    private static ItemStack pick(RandomSource r, Object... table) {
        int total = 0;
        for (int i = 0; i < table.length; i += 4) {
            total += (int) table[i];
        }
        int n = r.nextInt(total);
        for (int i = 0; i < table.length; i += 4) {
            n -= (int) table[i];
            if (n < 0) {
                int min = (int) table[i + 2];
                int max = (int) table[i + 3];
                return new ItemStack((Item) table[i + 1], min + r.nextInt(max - min + 1));
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack barrel(RandomSource r) {
        return pick(r,
                20, ModBlocks.PALM_PLANKS.asItem(), 2, 4,
                15, ModItems.ROPE, 1, 2,
                15, ModItems.RAGS, 1, 3,
                10, ModItems.FIBER, 2, 4,
                8, ModBlocks.COCONUT.asItem(), 1, 2,
                8, Items.COD, 1, 2,
                4, Items.POTATO, 1, 2,
                4, Items.CARROT, 1, 2,
                4, Items.WHEAT_SEEDS, 2, 4,
                4, Items.MELON_SEEDS, 1, 2,
                3, Items.PUMPKIN_SEEDS, 1, 2,
                3, Items.BEETROOT_SEEDS, 2, 3,
                8, Items.IRON_NUGGET, 2, 5,
                8, Items.GLASS_BOTTLE, 1, 2,
                6, Items.STRING, 1, 3,
                6, Items.COAL, 1, 2,
                4, Items.BREAD, 1, 1,
                3, Items.TORCH, 2, 3,
                3, Items.LEATHER, 1, 1,
                2, ModItems.MESSAGE_BOTTLE, 1, 1,
                1, Items.COMPASS, 1, 1);
    }

    private static ItemStack crate(RandomSource r) {
        return pick(r,
                12, Items.IRON_INGOT, 1, 3,
                12, ModItems.ROPE, 2, 3,
                10, ModItems.RAGS, 2, 4,
                10, ModBlocks.PALM_PLANKS.asItem(), 4, 8,
                4, Items.BUCKET, 1, 1,
                8, Items.GLASS_BOTTLE, 2, 4,
                5, Items.FISHING_ROD, 1, 1,
                6, Items.WHEAT_SEEDS, 3, 6,
                4, Items.GOLD_INGOT, 1, 2,
                2, Items.LANTERN, 1, 1,
                3, Items.SHEARS, 1, 1,
                4, Items.COPPER_INGOT, 2, 4,
                3, ModItems.MESSAGE_BOTTLE, 1, 1,
                2, com.naufraghi.shell.ShellKind.TRITON.item(), 1, 1,
                2, com.naufraghi.shell.ShellKind.MUREX.item(), 1, 1,
                1, com.naufraghi.shell.ShellKind.QUEEN_CONCH.item(), 1, 1,
                3, ModItems.BANANA, 2, 4);
    }

    /** Gives its things to the player and goes. */
    public void collect(ServerLevel level, Player player) {
        for (ItemStack s : this.loot(level.getRandom())) {
            if (!s.isEmpty()) {
                player.getInventory().placeItemBackInInventory(s, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
        Kind k = this.kind();
        if (k == Kind.CRATE && level.getRandom().nextInt(10) < 3) {
            // a captain's chart: a red X on a beach
            ItemStack map = com.naufraghi.item.TreasureMaps.create(level, this.blockPosition());
            if (!map.isEmpty()) {
                player.getInventory().placeItemBackInInventory(map, net.minecraft.util.Prediction.SERVER_ONLY);
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("naufraghi.treasure.map")
                        .withStyle(net.minecraft.ChatFormatting.GOLD));
            }
        }
        if (k == Kind.BARREL || k == Kind.CRATE) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.DEBRIS_OPEN, SoundSource.BLOCKS, 1.0F, 1.0F);
        } else if (k == Kind.BOTTLE) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.BOTTLE_CORK, SoundSource.BLOCKS, 1.0F, 1.0F);
        } else {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.0F);
        }
        level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.2, this.getZ(), 10, 0.3, 0.1, 0.3, 0.1);
        this.discard();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (this.level() instanceof ServerLevel level) {
            this.collect(level, player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player p) {
            this.collect(level, p);
            return true;
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(KIND, input.getIntOr("kind", 0));
        this.life = input.getIntOr("life", 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("kind", this.entityData.get(KIND));
        output.putInt("life", this.life);
    }
}
