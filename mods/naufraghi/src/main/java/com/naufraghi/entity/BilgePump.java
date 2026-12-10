package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import com.naufraghi.tobia.Glyphs;
import com.naufraghi.tobia.Signs;
import com.naufraghi.wreck.Wreck;
import com.naufraghi.wreck.WreckData;
import com.naufraghi.wreck.WreckLayout;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The wreck's hand bilge pump, bolted to the main deck with its spout over the side. Its handle is
 * missing (it is in a stuck locker in the engine room); fitted, every stroke (right click, or hold it)
 * throws a gush of water over the side. While the bow is holed the sea pours it back in; patched,
 * the water inside the hull goes down a layer every {@link Wreck#STROKES_PER_LAYER} strokes. Hard work:
 * the castaways take turns.
 */
public class BilgePump extends Entity {
    private static final EntityDataAccessor<Boolean> HANDLE = SynchedEntityData.defineId(BilgePump.class, EntityDataSerializers.BOOLEAN);
    /** Game time of the last stroke (low bits), for the lever's animation on the clients. */
    private static final EntityDataAccessor<Integer> STROKE = SynchedEntityData.defineId(BilgePump.class, EntityDataSerializers.INT);

    /** The spout's mouth in front of the pump's origin (blocks), and its height. */
    public static final double SPOUT_FORWARD = 0.5;
    public static final double SPOUT_UP = 1.05;

    private long lastStroke;

    public BilgePump(EntityType<? extends BilgePump> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HANDLE, false);
        builder.define(STROKE, -1000);
    }

    public boolean handle() {
        return this.entityData.get(HANDLE);
    }

    /** Ticks since the last stroke (partial included), on either side. */
    public float sinceStroke(float partial) {
        int at = this.entityData.get(STROKE);
        return (int) this.level().getGameTime() - at + partial;
    }

    public Vec3 spout() {
        Vec3 look = Vec3.directionFromRotation(0.0F, this.getYRot());
        return this.position().add(look.x * SPOUT_FORWARD, SPOUT_UP, look.z * SPOUT_FORWARD);
    }

    /**
     * The pump of the wreck the world has now. A wreck put again by command ({@code /place structure
     * naufraghi:relitto}) takes the place of the old one: the old one's pump stays where it was, useless.
     */
    private boolean current(ServerLevel level) {
        Wreck.View v = Wreck.view(level);
        return v.placed() && v.centre(WreckLayout.PUMP[0]).distanceToSqr(this.position()) < 2.25;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level && this.tickCount % 100 == 1 && this.current(level)) {
            boolean fitted = WreckData.get(level.getServer()).handleFitted;
            if (fitted != this.handle()) {
                this.entityData.set(HANDLE, fitted);
            }
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (!(this.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack held = sp.getItemInHand(hand);
        if (!this.current(level)) {
            // the pump of an old wreck: rusted solid
            sp.sendOverlayMessage(Signs.component(Signs.of(Glyphs.CROSS)));
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.6F, 0.7F);
            return InteractionResult.SUCCESS;
        }
        if (!this.handle()) {
            if (held.is(ModItems.PUMP_HANDLE)) {
                held.consume(1, sp);
                this.entityData.set(HANDLE, true);
                Wreck.fitHandle(level);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.PUMP_FIT, SoundSource.BLOCKS, 1.0F, 1.0F);
            } else {
                sp.sendOverlayMessage(Signs.component(Signs.of(ModItems.PUMP_HANDLE, Glyphs.QUESTION)));
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.6F, 1.4F);
            }
            return InteractionResult.SUCCESS;
        }
        long now = level.getGameTime();
        if (now - this.lastStroke < Wreck.STROKE_TICKS && now >= this.lastStroke) {
            return InteractionResult.SUCCESS;
        }
        this.lastStroke = now;
        this.entityData.set(STROKE, (int) now);
        int r = Wreck.stroke(level, sp);
        level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), ModSounds.PUMP_STROKE, SoundSource.BLOCKS, 0.9F,
                0.85F + level.getRandom().nextFloat() * 0.3F);
        if (r == 0) {
            // nothing left to pump: it sucks air
            return InteractionResult.SUCCESS;
        }
        Vec3 s = this.spout();
        Vec3 out = Vec3.directionFromRotation(0.0F, this.getYRot());
        level.playSound(null, s.x, s.y, s.z, ModSounds.PUMP_GUSH, SoundSource.BLOCKS, 0.9F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.SPLASH, s.x + out.x * 0.3, s.y, s.z + out.z * 0.3, 14, 0.12, 0.05, 0.12, 0.25);
        for (int i = 0; i < 6; i++) {
            double k = 0.3 + i * 0.25;
            level.sendParticles(ParticleTypes.FALLING_WATER, s.x + out.x * k, s.y - i * 0.18, s.z + out.z * k, 2, 0.06, 0.05, 0.06, 0.0);
        }
        WreckData d = WreckData.get(level.getServer());
        if (r == 1) {
            if (level.getRandom().nextInt(5) == 0) {
                sp.sendOverlayMessage(Signs.component(Signs.of(Glyphs.CRACK, Glyphs.ARROW_RIGHT, ModItems.HULL_PATCH, Glyphs.QUESTION)));
            }
        } else {
            int done = d.drained * Wreck.STROKES_PER_LAYER + d.strokes;
            int total = Wreck.LAYERS * Wreck.STROKES_PER_LAYER;
            int pct = d.drained >= Wreck.LAYERS ? 100 : Mth.floor(100.0F * done / total);
            sp.sendOverlayMessage(Signs.component(Signs.of(Glyphs.DROP, Glyphs.ARROW_DOWN, " " + pct + "%")));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player p && p.isCreative() && p.isShiftKeyDown()) {
            this.discard();
            return true;
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.METAL_HIT, SoundSource.BLOCKS, 0.7F, 0.8F);
        return false;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return true;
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
        output.putBoolean("Handle", this.handle());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(HANDLE, input.getBooleanOr("Handle", false));
    }
}
