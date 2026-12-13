package com.poliziotti.entity;

import com.poliziotti.ModSounds;
import com.poliziotti.util.Fx;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The 1 € police dog: a chicken with a cap. It follows its cop and pecks the crooks on the run (it barely
 * tickles them), and they kick it away. It cannot be hurt.
 */
public class PoliceChicken extends Chicken {
    public static final double CHASE = 14.0;
    private @Nullable UUID owner;
    private boolean staying;
    private @Nullable Crook target;
    private @Nullable Crook sicked;
    private int sickedUntil;
    private int nextPeck;

    public PoliceChicken(EntityType<? extends PoliceChicken> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6.0F));
    }

    public void setUp(Player cop) {
        this.owner = cop.getUUID();
        this.setCustomName(net.minecraft.network.chat.Component.translatable("poliziotti.pet.chicken"));
        this.setPersistenceRequired();
    }

    public boolean ownedBy(Player p) {
        return p.getUUID().equals(this.owner);
    }

    public boolean toggleStay() {
        this.staying = !this.staying;
        return this.staying;
    }

    public boolean isStaying() {
        return this.staying;
    }

    /** Sent after a crook by its cop: chases it for a while even far away. */
    public void sic(Crook crook) {
        this.sicked = crook;
        this.sickedUntil = this.tickCount + 400;
        this.target = crook;
    }

    private @Nullable ServerPlayer owner(ServerLevel level) {
        return this.owner == null ? null : level.getServer().getPlayerList().getPlayer(this.owner);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        ServerPlayer cop = this.owner(level);
        if (this.nextPeck > 0) {
            this.nextPeck--;
        }
        if (this.sicked != null && (this.tickCount > this.sickedUntil || !this.sicked.isAlive() || this.sicked.isCaught())) {
            this.sicked = null;
        }
        if (this.sicked != null) {
            this.target = this.sicked;
        } else if (this.tickCount % 10 == 0) {
            this.target = null;
            double best = CHASE * CHASE;
            for (Crook c : level.getEntitiesOfClass(Crook.class, this.getBoundingBox().inflate(CHASE), c -> c.isOnTheRun() || c.phase() == Crook.Phase.STUNNED)) {
                double d = c.distanceToSqr(this);
                if (d < best && (cop == null || cop.distanceToSqr(c) < 24 * 24)) {
                    best = d;
                    this.target = c;
                }
            }
        }
        if (this.target != null && this.target.isAlive() && !this.target.isCaught()) {
            this.getLookControl().setLookAt(this.target, 30, 30);
            double d = this.distanceTo(this.target);
            if (d > 1.0) {
                this.getNavigation().moveTo(this.target, 1.6);
            }
            if (d < 1.6 && this.nextPeck <= 0) {
                this.peck(level, this.target);
            }
            return;
        }
        if (cop == null || cop.level() != level || this.staying) {
            return;
        }
        double d = this.distanceTo(cop);
        if (d > 32) {
            this.teleportTo(cop.getX(), cop.getY(), cop.getZ());
        } else if (d > 4) {
            this.getNavigation().moveTo(cop, d > 10 ? 1.7 : 1.3);
        } else if (d < 2.5) {
            this.getNavigation().stop();
        }
    }

    private void peck(ServerLevel level, Crook crook) {
        this.nextPeck = 14 + this.random.nextInt(8);
        if (this.onGround()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0, 0.32, 0));
        }
        crook.hurtServer(level, level.damageSources().mobAttack(this), 1.0F);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.CHICKEN_ATTACK, SoundSource.NEUTRAL, 1.0F, 1.0F + this.random.nextFloat() * 0.2F);
        if (!crook.isCaught() && crook.phase() != Crook.Phase.STUNNED && this.random.nextFloat() < 0.3F) {
            // kicked away
            Vec3 away = this.position().subtract(crook.position()).multiply(1, 0, 1).normalize().scale(0.9);
            Fx.push(this, new Vec3(away.x, 0.55, away.z));
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHICKEN_SOUNDS.get(net.minecraft.world.entity.animal.chicken.ChickenSoundVariants.SoundSet.CLASSIC).adultSounds().hurtSound().value(), SoundSource.NEUTRAL, 1.2F, 1.3F);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.FEATHER), this.getX(), this.getY() + 0.4, this.getZ(),
                    10, 0.2, 0.2, 0.2, 0.08);
            Fx.say(crook, "poliziotti.say.pecked", 2, 40, Fx.STYLE_SAY);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, damage);
        }
        return false;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean canBreed() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.storeNullable("Cop", UUIDUtil.CODEC, this.owner);
        out.putBoolean("Staying", this.staying);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        this.owner = in.read("Cop", UUIDUtil.CODEC).orElse(null);
        this.staying = in.getBooleanOr("Staying", false);
    }
}
