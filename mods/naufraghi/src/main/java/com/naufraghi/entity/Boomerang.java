package com.naufraghi.entity;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.block.HangingCoconutBlock;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A thrown boomerang. It flies out where you aim, as far as {@link #RANGE} blocks, turns and comes back
 * on a curve to the left to the hand that threw it: it hits everything on the way (out and back), knocks the
 * coconuts off the palms and brings back the things it touches on the ground or in the water. If it
 * hits the ground or a wall on the way out it bounces and comes back from there; on the way back a wall
 * makes it fall; if nobody catches it, it falls where it ends.
 */
public class Boomerang extends Projectile {
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(Boomerang.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> CARRIED = SynchedEntityData.defineId(Boomerang.class, EntityDataSerializers.ITEM_STACK);
    public static final float DAMAGE = 6.0F;
    /** How far it goes, in blocks. */
    public static final double RANGE = 16.0;
    /** How far to the left the loop bends. */
    public static final double WIDTH = 4.5;
    /** Ticks for the whole loop, out and back. */
    public static final int FLIGHT = 34;
    private static final int MAX_CARRIED = 3;

    private Vec3 origin = Vec3.ZERO;
    private Vec3 forward = new Vec3(0, 0, 1);
    private Vec3 left = new Vec3(1, 0, 0);
    private int flight;
    /** The tick it turns back: half the flight, or sooner if it hits something solid on the way out. */
    private int turnTick = FLIGHT / 2;
    /** Where it turned, if it bounced off a block (otherwise the end of the throw). */
    private Vec3 turnedAt;
    private InteractionHand hand = InteractionHand.MAIN_HAND;
    private final Set<Integer> hitOut = new HashSet<>();
    private final Set<Integer> hitBack = new HashSet<>();
    private final List<ItemStack> carried = new ArrayList<>();
    /** False for a boomerang loaded from the save (its flight is not saved): it just falls. */
    private boolean launched;

    public Boomerang(EntityType<? extends Boomerang> type, Level level) {
        super(type, level);
    }

    public static Boomerang throwFrom(ServerLevel level, Player player, ItemStack stack, InteractionHand hand) {
        Boomerang b = new Boomerang(ModEntities.BOOMERANG, level);
        b.setOwner(player);
        b.entityData.set(ITEM, stack.copyWithCount(1));
        b.hand = hand;
        b.launched = true;
        Vec3 eye = player.getEyePosition();
        float yaw = player.getYRot();
        float pitch = Mth.clamp(player.getXRot(), -35.0F, 35.0F);
        Vec3 f = Vec3.directionFromRotation(pitch, yaw);
        Vec3 flat = new Vec3(f.x, 0, f.z).normalize();
        b.forward = f;
        b.left = new Vec3(flat.z, 0, -flat.x);
        b.origin = eye.add(0, -0.25, 0).add(flat.scale(0.4));
        b.setPos(b.origin);
        b.setYRot(yaw);
        level.addFreshEntity(b);
        return b;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, ItemStack.EMPTY);
        builder.define(CARRIED, ItemStack.EMPTY);
    }

    public ItemStack item() {
        ItemStack s = this.entityData.get(ITEM);
        return s.isEmpty() ? new ItemStack(ModItems.BOOMERANG) : s;
    }

    /** The first thing it is carrying back (drawn on it). */
    public ItemStack carried() {
        return this.entityData.get(CARRIED);
    }

    /**
     * Where it should be after {@code t} ticks of flight: out almost straight along the aim, slowing
     * down (so it hits what you aimed at), then it turns and comes back on a wide curve to the left,
     * speeding up, homing on the thrower's hand wherever they went.
     */
    private Vec3 path(double t) {
        double half = FLIGHT / 2.0;
        Vec3 far = this.turnedAt != null ? this.turnedAt : this.origin.add(this.forward.scale(RANGE));
        if (t <= this.turnTick) {
            double u = Mth.clamp(t / half, 0.0, 1.0);
            double ease = Math.sin(u * Math.PI / 2.0);
            return this.origin.add(this.forward.scale(RANGE * ease)).add(this.left.scale(0.8 * Math.sin(Math.PI * u)))
                    .add(0, 0.4 * Math.sin(Math.PI * u), 0);
        }
        double u = Mth.clamp((t - this.turnTick) / half, 0.0, 1.0);
        double ease = 1.0 - Math.cos(u * Math.PI / 2.0);
        Entity owner = this.getOwner();
        Vec3 hand = owner != null ? owner.getEyePosition().add(0, -0.35, 0) : this.origin;
        return far.add(hand.subtract(far).scale(ease)).add(this.left.scale(WIDTH * Math.sin(Math.PI * u))).add(0, 0.6 * Math.sin(Math.PI * u), 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (this.tickCount % 2 == 0) {
                this.level().addParticle(ParticleTypes.CLOUD, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
            }
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        Entity owner = this.getOwner();
        if (!this.launched || !(owner instanceof Player player) || !owner.isAlive() || owner.level() != level || owner.distanceToSqr(this) > 64 * 64) {
            this.drop(level);
            return;
        }
        this.flight++;
        Vec3 from = this.position();
        Vec3 to = this.path(this.flight);
        // walls stop it; leaves don't (it knocks the coconuts down on its way)
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos bp = hit.getBlockPos();
            BlockState state = level.getBlockState(bp);
            if (state.is(BlockTags.LEAVES) || state.is(ModBlocks.HANGING_COCONUT)) {
                this.knockCoconuts(level, bp);
            } else {
                // a step back from the face it hit
                Vec3 at = hit.getLocation().add(hit.getDirection().getUnitVec3().scale(0.25));
                level.playSound(null, at.x, at.y, at.z, ModSounds.BOOMERANG_CLACK, SoundSource.PLAYERS, 1.0F, 1.0F);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.05);
                if (this.flight <= this.turnTick) {
                    // on the way out: it bounces and comes back from here
                    this.turnedAt = at;
                    this.turnTick = this.flight;
                    to = at;
                } else {
                    this.setPos(at);
                    this.drop(level);
                    return;
                }
            }
        }
        this.setDeltaMovement(to.subtract(from));
        this.setPos(to);
        if (Shark.DEBUG && this.flight % 4 == 0) {
            com.naufraghi.Naufraghi.LOGGER.info("[boomerang] t{} at {} fwd {} left {}", this.flight, to, this.forward, this.left);
        }
        boolean back = this.flight > this.turnTick;
        // everything along the way
        AABB swept = new AABB(from, to).inflate(0.45);
        for (Entity e : level.getEntities(this, swept)) {
            if (e == owner || !e.isAlive()) {
                continue;
            }
            if (e instanceof ItemEntity item && this.carried.size() < MAX_CARRIED && !item.getItem().isEmpty()) {
                this.carried.add(item.getItem().copy());
                if (this.carried.size() == 1) {
                    this.entityData.set(CARRIED, item.getItem().copyWithCount(1));
                }
                item.discard();
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.HOOK_CATCH, SoundSource.PLAYERS, 0.6F, 1.4F);
                continue;
            }
            if (e instanceof LivingEntity living && e.isPickable() && (back ? this.hitBack : this.hitOut).add(e.getId())) {
                DamageSource source = this.damageSources().source(ModDamage.BOOMERANG, this, owner);
                if (Shark.DEBUG) {
                    com.naufraghi.Naufraghi.LOGGER.info("[boomerang] touches {}", living);
                }
                if (living.hurtServer(level, source, DAMAGE)) {
                    Vec3 push = to.subtract(from).normalize().scale(0.5);
                    living.push(push.x, 0.2, push.z);
                    level.playSound(null, living.getX(), living.getY(), living.getZ(), ModSounds.BOOMERANG_HIT, SoundSource.PLAYERS, 1.0F,
                            0.9F + this.random.nextFloat() * 0.2F);
                    ItemStack s = this.entityData.get(ITEM).copy();
                    if (s.isDamageableItem()) {
                        s.setDamageValue(Math.min(s.getMaxDamage() - 1, s.getDamageValue() + 1));
                        this.entityData.set(ITEM, s);
                    }
                }
            }
        }
        // back in the hand?
        if (back && player.getEyePosition().distanceToSqr(this.position()) < 1.7 * 1.7) {
            this.caught(level, player);
            return;
        }
        if (this.flight > this.turnTick + FLIGHT / 2 + 24) {
            this.drop(level);
        }
    }

    private void knockCoconuts(ServerLevel level, BlockPos around) {
        for (BlockPos p : BlockPos.betweenClosed(around.offset(-1, -1, -1), around.offset(1, 1, 1))) {
            BlockState s = level.getBlockState(p);
            if (s.is(ModBlocks.HANGING_COCONUT)) {
                HangingCoconutBlock.drop(level, p.immutable(), s);
            }
        }
    }

    /** Back in the hand (or in the inventory), with whatever it brought back. */
    private void caught(ServerLevel level, Player player) {
        ItemStack stack = this.entityData.get(ITEM).copy();
        if (player.getItemInHand(this.hand).isEmpty()) {
            player.setItemInHand(this.hand, stack);
        } else {
            give(level, player, stack);
        }
        for (ItemStack s : this.carried) {
            give(level, player, s);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BOOMERANG_CATCH, SoundSource.PLAYERS, 1.0F, 1.0F);
        this.discard();
    }

    private static void give(ServerLevel level, Player player, ItemStack stack) {
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            ItemEntity e = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack);
            e.setNoPickUpDelay();
            level.addFreshEntity(e);
        }
    }

    /** It falls to the ground: the boomerang and whatever it carried become items there. */
    private void drop(ServerLevel level) {
        ItemEntity e = new ItemEntity(level, this.getX(), this.getY(), this.getZ(), this.entityData.get(ITEM).copy());
        e.setUnlimitedLifetime();
        e.setDefaultPickUpDelay();
        level.addFreshEntity(e);
        for (ItemStack s : this.carried) {
            level.addFreshEntity(new ItemEntity(level, this.getX(), this.getY(), this.getZ(), s));
        }
        this.discard();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(ITEM, input.read("item", ItemStack.OPTIONAL_CODEC).orElse(new ItemStack(ModItems.BOOMERANG)));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("item", ItemStack.OPTIONAL_CODEC, this.entityData.get(ITEM));
    }
}
