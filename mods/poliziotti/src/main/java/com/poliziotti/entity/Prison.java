package com.poliziotti.entity;

import com.poliziotti.ModSounds;
import com.poliziotti.data.ModData;
import com.poliziotti.util.Fx;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A prison set down by a cop. Walk up holding cuffed crooks and right click: in they go (as many as fit).
 * Crouch with an empty hand and right click: the last one is let out, an honest villager again. Crouch and hit
 * it twice (empty) to take it back.
 */
public abstract class Prison extends Entity {
    private int breakHits;
    private long lastBreakHit;

    protected Prison(EntityType<? extends Prison> type, Level level) {
        super(type, level);
    }

    public abstract int capacity();

    public abstract Item item();

    /** Where the crook number {@code i} stands, in the prison's frame (right, up, forward). */
    protected abstract Vec3 slot(int i);

    /** Plays when a crook goes in. */
    protected void welcome(ServerLevel level, Crook crook) {
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput in) {
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput out) {
    }

    public Vec3 forward() {
        float yaw = this.getYRot() * ((float) Math.PI / 180.0F);
        return new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
    }

    public Vec3 right() {
        float yaw = this.getYRot() * ((float) Math.PI / 180.0F);
        return new Vec3(-Math.cos(yaw), 0.0, -Math.sin(yaw));
    }

    public Vec3 local(double right, double up, double forward) {
        Vec3 f = this.forward();
        Vec3 r = this.right();
        return new Vec3(this.getX() + r.x * right + f.x * forward, this.getY() + up, this.getZ() + r.z * right + f.z * forward);
    }

    public int inmates() {
        return this.getPassengers().size();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Crook && this.getPassengers().size() < this.capacity();
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        int i = this.getPassengers().indexOf(passenger);
        Vec3 s = this.slot(Math.max(0, i));
        Vec3 at = this.local(s.x, s.y, s.z);
        move.accept(passenger, at.x, at.y, at.z);
        if (passenger instanceof Crook c) {
            c.setYBodyRot(this.getYRot());
            c.setYHeadRot(this.getYRot());
            c.setYRot(this.getYRot());
        }
    }

    @Override
    public Vec3 getDismountLocationForPassenger(net.minecraft.world.entity.LivingEntity passenger) {
        return this.exit();
    }

    /** A free spot in front of it. */
    public Vec3 exit() {
        double out = this.getBbWidth() * 0.5 + 0.8;
        return this.local(0, 0, out);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (this.level() instanceof ServerLevel level && player instanceof ServerPlayer cop) {
            this.use(level, cop);
        }
        return InteractionResult.SUCCESS;
    }

    private void use(ServerLevel level, ServerPlayer cop) {
        if (cop.isShiftKeyDown() && cop.getMainHandItem().isEmpty()) {
            List<Entity> in = this.getPassengers();
            if (in.isEmpty()) {
                cop.sendOverlayMessage(Component.translatable("poliziotti.msg.prison_empty"));
                return;
            }
            Crook crook = (Crook) in.get(in.size() - 1);
            crook.redeem(level, this.exit(), true);
            cop.sendSystemMessage(Component.translatable("poliziotti.msg.released", crook.nicknameText()).withStyle(ChatFormatting.GREEN));
            return;
        }
        // in go the crooks this cop holds
        List<Crook> held = new ArrayList<>();
        for (Crook c : level.getEntitiesOfClass(Crook.class, this.getBoundingBox().inflate(14.0), c -> c.phase() == Crook.Phase.CUFFED && c.heldBy(cop))) {
            held.add(c);
        }
        if (held.isEmpty()) {
            cop.sendOverlayMessage(Component.translatable("poliziotti.msg.prison_info", this.inmates(), this.capacity()));
            return;
        }
        int put = 0;
        for (Crook c : held) {
            if (this.getPassengers().size() >= this.capacity()) {
                cop.sendOverlayMessage(Component.translatable("poliziotti.msg.prison_full").withStyle(ChatFormatting.RED));
                break;
            }
            if (c.startRiding(this, true, false)) {
                c.jail(level, this);
                this.welcome(level, c);
                put++;
            }
        }
        if (put > 0) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.CUFF_CLICK, SoundSource.BLOCKS, 1.0F, 0.8F);
            cop.sendSystemMessage(Component.translatable("poliziotti.msg.jailed", put, this.inmates(), this.capacity()).withStyle(ChatFormatting.GOLD));
        }
    }

    // ------------------------------------------------------------------ taking it away

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved() || this.isInvulnerableToBase(source)) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            this.ejectAll(level);
            this.discard();
            return true;
        }
        if (!(source.getEntity() instanceof Player p) || source.getDirectEntity() != p) {
            return false;
        }
        if (!this.getPassengers().isEmpty()) {
            p.sendOverlayMessage(Component.translatable("poliziotti.msg.prison_busy"));
            return false;
        }
        if (!p.isShiftKeyDown()) {
            p.sendOverlayMessage(Component.translatable("poliziotti.msg.prison_hint"));
            return false;
        }
        if (p.getAbilities().instabuild) {
            this.discard();
            return true;
        }
        long now = level.getGameTime();
        if (now - this.lastBreakHit > 30) {
            this.breakHits = 0;
        }
        this.lastBreakHit = now;
        if (++this.breakHits >= 2) {
            this.spawnAtLocation(level, new ItemStack(this.item()));
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 1.0F, 0.8F);
            this.discard();
        } else {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARMOR_STAND_HIT, SoundSource.BLOCKS, 1.0F, 0.9F);
        }
        return true;
    }

    private void ejectAll(ServerLevel level) {
        for (Entity e : List.copyOf(this.getPassengers())) {
            e.stopRiding();
            e.teleportTo(this.exit().x, this.exit().y, this.exit().z);
        }
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return new ItemStack(this.item());
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return !(other instanceof Crook);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.onGround() || this.getDeltaMovement().lengthSqr() > 1.0E-6) {
            this.applyGravity();
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.5, 0.98, 0.5));
        }
        if (this.level() instanceof ServerLevel level) {
            this.serverTick(level);
        }
    }

    protected void serverTick(ServerLevel level) {
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    /** The number of crooks every cop of a level has in prison (for the command). */
    public static int count(ServerLevel level) {
        int n = 0;
        for (Prison p : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Prison.class), p -> true)) {
            n += p.inmates();
        }
        return n;
    }

    /** Effects shared by the prisons. */
    protected static void flash(ServerLevel level, Crook crook) {
        Fx.send(level, Fx.FLASH, crook, null, crook.position().add(0, 1.4, 0), 1.0F, 48.0);
        level.playSound(null, crook.getX(), crook.getY(), crook.getZ(), ModSounds.CAMERA_FLASH, SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
