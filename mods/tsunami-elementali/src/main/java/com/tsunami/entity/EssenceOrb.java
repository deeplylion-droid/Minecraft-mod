package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.game.Game;
import com.tsunami.game.TsunamiData;
import com.tsunami.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A glowing drop of essence left by a creature of the tsunamis: it floats a moment, then flies to the
 * nearest player and goes into the team's bank (what the bunker's upgrades are paid with).
 */
public class EssenceOrb extends Entity {
    private static final EntityDataAccessor<Integer> DATA_ELEMENT = SynchedEntityData.defineId(EssenceOrb.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AMOUNT = SynchedEntityData.defineId(EssenceOrb.class, EntityDataSerializers.INT);
    /** It flies to a player within so many blocks. */
    public static final double REACH = 14.0;
    /** It waits so long before flying (so the drop is seen). */
    public static final int WAIT = 14;
    public static final int LIFE = 6000;

    private int age;
    private ServerPlayer chasing;

    public EssenceOrb(EntityType<? extends EssenceOrb> type, Level level) {
        super(type, level);
    }

    /** Drops {@code total} essence of {@code e} as a few orbs that burst out of the point. */
    public static void drop(ServerLevel level, Vec3 at, Element e, int total) {
        while (total > 0) {
            int n = Math.min(total, total >= 10 ? 5 : total >= 4 ? 2 : 1);
            total -= n;
            EssenceOrb orb = new EssenceOrb(ModEntities.ESSENCE_ORB, level);
            orb.setPos(at.x, at.y, at.z);
            orb.entityData.set(DATA_ELEMENT, e.ordinal());
            orb.entityData.set(DATA_AMOUNT, n);
            double a = level.getRandom().nextDouble() * Math.PI * 2;
            double s = 0.12 + level.getRandom().nextDouble() * 0.14;
            orb.setDeltaMovement(Math.cos(a) * s, 0.28 + level.getRandom().nextDouble() * 0.2, Math.sin(a) * s);
            level.addFreshEntity(orb);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ELEMENT, 0);
        builder.define(DATA_AMOUNT, 1);
    }

    public Element element() {
        Element e = Element.byIndex(this.entityData.get(DATA_ELEMENT));
        return e == null ? Element.ACQUA : e;
    }

    public int amount() {
        return this.entityData.get(DATA_AMOUNT);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = this.getDeltaMovement();
        if (this.level() instanceof ServerLevel level) {
            this.age++;
            if (this.age > LIFE) {
                this.discard();
                return;
            }
            if (this.age >= WAIT && (this.chasing == null || this.age % 10 == 0)) {
                ServerPlayer best = null;
                double bestD = REACH * REACH;
                for (ServerPlayer p : level.players()) {
                    if (p.isSpectator() || !p.isAlive()) {
                        continue;
                    }
                    double dd = p.distanceToSqr(this);
                    if (dd < bestD) {
                        bestD = dd;
                        best = p;
                    }
                }
                this.chasing = best;
            }
            if (this.chasing != null && (!this.chasing.isAlive() || this.chasing.level() != level)) {
                this.chasing = null;
            }
            if (this.chasing != null) {
                Vec3 to = this.chasing.position().add(0.0, this.chasing.getBbHeight() * 0.55, 0.0).subtract(this.position());
                double d = to.length();
                if (d < 1.1) {
                    this.collect(level, this.chasing);
                    return;
                }
                // faster and faster, straight through the glass of the dome
                double speed = Math.min(1.2, 0.18 + (this.age - WAIT) * 0.012);
                v = v.scale(0.6).add(to.normalize().scale(speed * 0.4));
                this.noPhysics = true;
            } else {
                this.noPhysics = false;
                v = v.add(0.0, this.isInWater() ? 0.01 : -0.02, 0.0).scale(0.94);
            }
            this.setDeltaMovement(v);
        }
        if (this.noPhysics) {
            this.setPos(this.getX() + v.x, this.getY() + v.y, this.getZ() + v.z);
        } else {
            this.move(MoverType.SELF, v);
            if (this.onGround()) {
                this.setDeltaMovement(v.x * 0.6, 0.12, v.z * 0.6);
            }
        }
    }

    private void collect(ServerLevel level, ServerPlayer p) {
        Element e = this.element();
        TsunamiData d = TsunamiData.get(level.getServer());
        // the essence refinery of floor 4 counts every essence twice
        int n = com.tsunami.bunker.Boosts.essence(d, this.amount());
        d.bank[e.ordinal()] += n;
        d.earned[e.ordinal()] += n;
        d.changed();
        Game.syncTeam(level.getServer());
        Fx.essence(p, e, n);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.ESSENCE, SoundSource.PLAYERS, 0.7F, 0.9F + level.getRandom().nextFloat() * 0.4F);
        p.sendOverlayMessage(Component.translatable("tsunami.essence.got", e.amount(n), d.bank[e.ordinal()]).withStyle(ChatFormatting.WHITE));
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DATA_ELEMENT, input.getIntOr("element", 0));
        this.entityData.set(DATA_AMOUNT, input.getIntOr("amount", 1));
        this.age = input.getIntOr("age", 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("element", this.entityData.get(DATA_ELEMENT));
        output.putInt("amount", this.amount());
        output.putInt("age", this.age);
    }
}
