package com.dolci.npc;

import com.dolci.registry.ModSounds;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The rival's market stall, opened right in front of the shop by the director's remote: it unfolds by itself
 * (poles, counter, striped awning, the sign with the shop's name), and the rival shouts from behind the
 * counter. Six punches and it collapses (and the rival runs off); the remote can also pack it away.
 */
public class RivalStall extends Entity {
    /** How long it takes to unfold and to fold (ticks). */
    public static final int OPEN_TICKS = 50;
    public static final int CLOSE_TICKS = 24;
    public static final int MAX_HITS = 6;

    private static final EntityDataAccessor<Long> DATA_OPEN = SynchedEntityData.defineId(RivalStall.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DATA_CLOSE = SynchedEntityData.defineId(RivalStall.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DATA_HIT = SynchedEntityData.defineId(RivalStall.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte> DATA_HITS = SynchedEntityData.defineId(RivalStall.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> DATA_NAME = SynchedEntityData.defineId(RivalStall.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_BROKEN = SynchedEntityData.defineId(RivalStall.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID vendor;

    public RivalStall(EntityType<? extends RivalStall> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_OPEN, 0L);
        entityData.define(DATA_CLOSE, 0L);
        entityData.define(DATA_HIT, -100L);
        entityData.define(DATA_HITS, (byte) 0);
        entityData.define(DATA_NAME, "DOLCI DI GIGI");
        entityData.define(DATA_BROKEN, false);
    }

    public void setup(String shopName, float yaw) {
        entityData.set(DATA_NAME, shopName.length() > 24 ? shopName.substring(0, 24) : shopName);
        entityData.set(DATA_OPEN, level().getGameTime());
        setYRot(yaw);
        yRotO = yaw;
    }

    public void setVendor(@Nullable UUID vendor) {
        this.vendor = vendor;
    }

    public @Nullable UUID vendor() {
        return vendor;
    }

    public String shopName() {
        return entityData.get(DATA_NAME);
    }

    public long openTime() {
        return entityData.get(DATA_OPEN);
    }

    public long closeTime() {
        return entityData.get(DATA_CLOSE);
    }

    public long hitTime() {
        return entityData.get(DATA_HIT);
    }

    public int hits() {
        return entityData.get(DATA_HITS);
    }

    public boolean broken() {
        return entityData.get(DATA_BROKEN);
    }

    public boolean closing() {
        return closeTime() != 0L;
    }

    /** 0 = folded, 1 = open, at this moment (also on the client, with the partial tick). */
    public float openness(float partial) {
        float now = level().getGameTime() + partial;
        if (closing()) {
            return Mth.clamp(1.0F - (now - closeTime()) / CLOSE_TICKS, 0.0F, 1.0F);
        }
        return Mth.clamp((now - openTime()) / OPEN_TICKS, 0.0F, 1.0F);
    }

    /** The point behind the counter where the rival stands. */
    public Vec3 vendorSpot() {
        float rad = getYRot() * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(rad), 0, Mth.cos(rad));
        return position().subtract(forward.scale(0.75));
    }

    /** Packs it up (the remote's "everybody away", or the rewind). */
    public void close() {
        if (!closing()) {
            entityData.set(DATA_CLOSE, level().getGameTime());
            playSound(SoundEvents.WOODEN_TRAPDOOR_CLOSE, 1.0F, 0.7F);
        }
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) {
            return;
        }
        long now = level().getGameTime();
        long age = now - openTime();
        if (age == 2 || age == 18 || age == 34) {
            playSound(SoundEvents.WOODEN_TRAPDOOR_OPEN, 1.0F, 0.8F + age * 0.01F);
        }
        if (age == OPEN_TICKS - 4) {
            playSound(ModSounds.RIVAL_JINGLE.get(), 2.0F, 1.0F);
            ((ServerLevel) level()).sendParticles(com.dolci.registry.ModParticles.CONFETTI.get(), getX(), getY() + 2.4, getZ(),
                    40, 1.2, 0.3, 1.2, 0.12);
        }
        if (closing() && now - closeTime() >= CLOSE_TICKS) {
            vanish();
        }
    }

    public void vanish() {
        if (level() instanceof ServerLevel level && !isRemoved()) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.0, getZ(), 30, 1.0, 0.8, 1.0, 0.03);
            playSound(ModSounds.POOF.get(), 1.0F, 0.8F);
        }
        discard();
    }

    @Override
    public boolean isPickable() {
        return !isRemoved() && !closing();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (attacker instanceof Player player && !level().isClientSide) {
            punch(player);
        }
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) {
            return false;
        }
        if (!level().isClientSide && source.getEntity() instanceof Player player) {
            punch(player);
        }
        return true;
    }

    private void punch(Player player) {
        long now = level().getGameTime();
        if (closing() || now - hitTime() < 6 || openness(0) < 1.0F) {
            return;
        }
        entityData.set(DATA_HIT, now);
        int hits = hits() + 1;
        entityData.set(DATA_HITS, (byte) hits);
        ServerLevel level = (ServerLevel) level();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()),
                getX(), getY() + 1.0, getZ(), 12, 0.8, 0.4, 0.8, 0.05);
        playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.6F, 1.2F);
        Customer rival = rival();
        if (hits >= MAX_HITS) {
            entityData.set(DATA_BROKEN, true);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PINK_WOOL.defaultBlockState()),
                    getX(), getY() + 2.0, getZ(), 40, 1.2, 0.5, 1.2, 0.1);
            playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.0F, 1.0F);
            close();
            if (rival != null) {
                Talk.say(rival, "Il mio banco! Ve la farò pagare!", 80, BubbleStyle.SHOUT);
                rival.setState(Customer.State.LEAVE);
            }
        } else if (rival != null && hits % 2 == 1) {
            Talk.say(rival, hits == 1 ? "Ehi! Giù le mani dal mio banco!" : "Smettila! Chiamo i vigili!", 60, BubbleStyle.SHOUT);
        }
    }

    private @Nullable Customer rival() {
        if (vendor != null && level() instanceof ServerLevel level && level.getEntity(vendor) instanceof Customer c && c.isAlive()) {
            return c;
        }
        return null;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(DATA_NAME, tag.getString("Shop"));
        entityData.set(DATA_HITS, tag.getByte("Hits"));
        entityData.set(DATA_OPEN, level().getGameTime() - OPEN_TICKS);
        vendor = tag.hasUUID("Vendor") ? tag.getUUID("Vendor") : null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Shop", shopName());
        tag.putByte("Hits", (byte) hits());
        if (vendor != null) {
            tag.putUUID("Vendor", vendor);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }
}
