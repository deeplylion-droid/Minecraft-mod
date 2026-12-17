package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.power.Zones;
import com.tsunami.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Golem ancestrale, the boss of nature: root spikes that run along the ground, a roar that throws back and
 * weakens, an earthquake, and a hand that grabs a player and throws them away. Fire hurts it more.
 */
public class AncientGolem extends ElementalBoss {
    public static final int ROOTS = SPECIAL;
    public static final int ROAR = SPECIAL + 1;
    public static final int STOMP = SPECIAL + 2;
    public static final int GRAB = SPECIAL + 3;
    /** The hand closes at this tick of the grab. */
    public static final int GRAB_CLOSE = 12;

    private LivingEntity held;

    public AncientGolem(EntityType<? extends AncientGolem> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 570.0)
                .add(Attributes.ATTACK_DAMAGE, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.FOLLOW_RANGE, 80.0);
    }

    @Override
    public Element element() {
        return Element.NATURA;
    }

    @Override
    public float baseHealth() {
        return 570.0F;
    }

    @Override
    public int duration(int action) {
        return switch (action) {
            case ATTACK -> 32;
            case ARRIVE -> ARRIVE_TICKS;
            case ROOTS -> 32;
            case ROAR -> 40;
            case STOMP -> 28;
            case GRAB -> 24;
            default -> 0;
        };
    }

    @Override
    protected int attackHit() {
        return 13;
    }

    @Override
    public int deathTicks() {
        return 72;
    }

    @Override
    protected int deathThud() {
        // it falls on its back like a tree: the impact at 2.6 s
        return 52;
    }

    @Override
    protected int[] specials() {
        return new int[] {ROOTS, ROAR, STOMP, GRAB};
    }

    @Override
    protected float reach() {
        return this.getBbWidth() * 0.5F + 3.2F;
    }

    @Override
    protected boolean canUse(int special, LivingEntity target, double distance) {
        return switch (special) {
            case GRAB -> distance < this.getBbWidth() * 0.5 + 6.5;
            case ROAR -> distance < 14.0;
            case STOMP -> distance < 16.0;
            default -> true;
        };
    }

    @Override
    protected void special(ServerLevel level, int action, int t, LivingEntity target) {
        switch (action) {
            case ROOTS -> {
                if (t == 20) {
                    this.playSound(ModSounds.BOSS_SPECIAL[Element.NATURA.ordinal()], 4.0F, 0.8F);
                    for (LivingEntity l : this.preyNear(30.0)) {
                        // a row of roots runs from the hands to each player
                        Vec3 from = this.position().add(this.forward().scale(this.getBbWidth() * 0.6));
                        Vec3 to = l.position().subtract(from);
                        double len = Math.sqrt(to.x * to.x + to.z * to.z);
                        int steps = (int) Math.max(2, Math.min(14, len / 1.6));
                        for (int i = 1; i <= steps; i++) {
                            Vec3 p = from.add(to.x * i / steps, 0.0, to.z * i / steps);
                            Zones.add(Zones.Kind.ROOTS, level, this, Element.NATURA, IceGolem.ground(level, p), 1.6F, i, 40, 7.0F);
                        }
                    }
                }
            }
            case ROAR -> {
                if (t == 16) {
                    this.playSound(ModSounds.BOSS_ROAR, 8.0F, 0.7F);
                    Fx.show(level, Fx.SHOCKWAVE, this, Element.NATURA, this.getX(), this.getY() + 0.3, this.getZ(), 14.0, 0, 18, 0.0F);
                    for (LivingEntity l : this.preyNear(14.0)) {
                        Vec3 out = l.position().subtract(this.position());
                        out = new Vec3(out.x, 0.0, out.z).normalize().scale(1.2);
                        l.push(out.x, 0.5, out.z);
                        l.needsSync = true;
                        l.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1));
                        l.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0));
                        if (l instanceof ServerPlayer p) {
                            Fx.shake(p, 0.8F, 30);
                        }
                    }
                }
            }
            case STOMP -> {
                if (t == 18) {
                    Zones.add(Zones.Kind.QUAKE, level, this, Element.NATURA, this.position(), 10.0F, 0, 14, 10.0F);
                    for (LivingEntity l : this.preyNear(30.0)) {
                        if (l instanceof ServerPlayer p) {
                            Fx.shake(p, 1.0F, 26);
                        }
                    }
                }
            }
            case GRAB -> this.grab(level, t, target);
            default -> {
            }
        }
    }

    /** The point of the right hand while it holds someone. */
    public Vec3 handPoint(float t) {
        Vec3 f = this.forward();
        Vec3 right = new Vec3(-f.z, 0.0, f.x);
        double lift = Math.min(1.0, Math.max(0.0, (t - GRAB_CLOSE) / 10.0));
        return this.position().add(f.scale(this.getBbWidth() * 0.5 + 2.2)).add(right.scale(-1.6)).add(0.0, 3.2 + lift * 2.8, 0.0);
    }

    private void grab(ServerLevel level, int t, LivingEntity target) {
        if (t == GRAB_CLOSE && target != null && this.distanceTo(target) < this.getBbWidth() * 0.5 + 6.5) {
            this.held = target;
            this.playSound(ModSounds.BOSS_VOICE[Element.NATURA.ordinal()], 5.0F, 1.0F);
        }
        if (this.held == null || !this.held.isAlive()) {
            this.held = null;
            return;
        }
        Vec3 hand = this.handPoint(t);
        if (t < this.duration(GRAB) - 1) {
            if (this.held instanceof ServerPlayer p) {
                p.teleportTo(hand.x, hand.y - 1.0, hand.z);
            } else {
                this.held.setPos(hand.x, hand.y - 1.0, hand.z);
            }
            this.held.setDeltaMovement(Vec3.ZERO);
            this.held.fallDistance = 0.0F;
            if (t % 6 == 0) {
                this.held.hurtServer(level, this.damageSources().mobAttack(this), 2.0F);
            }
        } else {
            // thrown away
            Vec3 f = this.forward();
            this.held.hurtServer(level, this.damageSources().mobAttack(this), 6.0F);
            this.held.setDeltaMovement(f.x * 1.6, 1.0, f.z * 1.6);
            this.held.needsSync = true;
            this.held = null;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return super.hurtServer(level, source, source.is(DamageTypeTags.IS_FIRE) ? amount * 1.5F : amount);
    }

    @Override
    protected int essence() {
        return 34;
    }
}
