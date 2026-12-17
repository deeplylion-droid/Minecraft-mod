package com.tsunami.entity;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.power.Zones;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Verme delle sabbie: the front of a colossal worm risen out of the ground. It dives under the sand (nothing can
 * hurt it then) and bursts out under a player after a ring of quicksand warns where; it blasts sand that blinds; it
 * swallows a player and spits him out chewed; it calls scorpions out of the sand.
 */
public class Sandworm extends ElementalBoss {
    public static final int BURROW = SPECIAL;
    public static final int SANDBLAST = SPECIAL + 1;
    public static final int SWALLOW = SPECIAL + 2;
    public static final int SUMMON = SPECIAL + 3;
    /** {@code burrow}: under the ground (cannot be hurt) from {@link #HIDE_FROM} to {@link #HIDE_TO}; it moves at {@link #MOVE_AT}, bites at {@link #BITE_AT}. */
    public static final int HIDE_FROM = 16;
    public static final int HIDE_TO = 42;
    public static final int WARN_AT = 22;
    public static final int MOVE_AT = 40;
    public static final int BITE_AT = 46;
    public static final float BITE_RADIUS = 4.5F;
    public static final float BITE_DAMAGE = 14.0F;
    /**
     * {@code swallow}: the mouth closes on a player at {@link #GULP_AT}; the head goes back up with him and the gulp runs
     * down the body (1.05-1.65 s of the animation): at {@link #SPIT_AT} he is spat out at the foot of the worm.
     */
    public static final int GULP_AT = 12;
    public static final int SPIT_AT = 33;
    public static final float SPIT_DAMAGE = 10.0F;
    /** Where the swallowed one is (tick, pixels forward, pixels up; from the model's manifest): mouth, head, base. */
    private static final double[][] GULLET = {{GULP_AT, 78.6, 38.5}, {21, 47.5, 100.3}, {SPIT_AT, 0.0, 12.0}};
    /** The mouth during {@code sandblast} (seconds, pixels forward, pixels up) and at rest. */
    private static final double[][] BLAST_MOUTH = {{0.5, 37.9, 136.8}, {1.1, 58.2, 98.9}, {1.7, 57.0, 103.3}};
    private static final double REST_FORWARD = 21.9;
    private static final double REST_UP = 143.1;

    private Vec3 burstAt;
    private LivingEntity swallowed;

    public Sandworm(EntityType<? extends Sandworm> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1100.0)
                .add(Attributes.ATTACK_DAMAGE, 17.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ARMOR, 14.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.FOLLOW_RANGE, 96.0);
    }

    @Override
    public Element element() {
        return Element.SABBIA;
    }

    @Override
    public float baseHealth() {
        return 1100.0F;
    }

    @Override
    public int duration(int action) {
        return switch (action) {
            case ATTACK -> 24;
            case ARRIVE -> ARRIVE_TICKS;
            case BURROW -> 60;
            case SANDBLAST -> 40;
            case SWALLOW -> 36;
            case SUMMON -> 30;
            default -> 0;
        };
    }

    @Override
    protected int attackHit() {
        return 13;
    }

    @Override
    public int deathTicks() {
        return 60;
    }

    @Override
    protected int deathThud() {
        return 44;
    }

    @Override
    protected int[] specials() {
        return new int[] {BURROW, SANDBLAST, SWALLOW, SUMMON, BURROW};
    }

    @Override
    protected float reach() {
        return 5.5F;
    }

    @Override
    protected boolean canUse(int special, LivingEntity target, double distance) {
        return switch (special) {
            case BURROW -> distance > 7.0 && distance < 40.0;
            case SANDBLAST -> distance < 16.0 && this.hasLineOfSight(target);
            case SWALLOW -> distance < this.reach() + 3.0;
            default -> true;
        };
    }

    /** Under the ground: nothing reaches it. */
    public boolean hidden() {
        if (this.action() != BURROW) {
            return false;
        }
        float t = this.actionTime(0.0F);
        return t >= HIDE_FROM && t <= HIDE_TO;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.hidden() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    protected void special(ServerLevel level, int action, int t, LivingEntity target) {
        switch (action) {
            case BURROW -> this.burrow(level, t, target);
            case SANDBLAST -> {
                if (t == 8) {
                    this.playSound(ModSounds.BOSS_SPECIAL[Element.SABBIA.ordinal()], 5.0F, 1.0F);
                }
                if (t >= 10 && t <= 34) {
                    BlockParticleOption sand = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
                    this.breath(level, target, t - 10, 16.0F, 26.0F, 5.0F, sand, new MobEffectInstance(MobEffects.BLINDNESS, 50, 0), false);
                }
            }
            case SWALLOW -> this.swallow(level, t, target);
            case SUMMON -> {
                if (t == 20) {
                    this.summon(level, ModEntities.SCORPIONE_SABBIA, 4, 8);
                    this.playSound(ModSounds.BOSS_VOICE[Element.SABBIA.ordinal()], 5.0F, 0.8F);
                }
            }
            default -> {
            }
        }
    }

    private void burrow(ServerLevel level, int t, LivingEntity target) {
        BlockParticleOption sand = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
        if (t == 2) {
            this.playSound(ModSounds.WORM_BURROW, 5.0F, 0.6F);
        }
        if (t < 20 && t % 3 == 0) {
            level.sendParticles(sand, this.getX(), this.getY() + 0.5, this.getZ(), 30, 2.0, 0.4, 2.0, 0.2);
        }
        if (t == WARN_AT) {
            // the quicksand opens where it will come out: run!
            Vec3 at = target != null ? target.position() : this.position().add(this.forward().scale(10.0));
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
            this.burstAt = new Vec3(at.x, y, at.z);
            Zones.add(Zones.Kind.QUICKSAND, level, this, Element.SABBIA, this.burstAt, BITE_RADIUS, 0, BITE_AT - WARN_AT, 1.0F);
        }
        if (t == MOVE_AT && this.burstAt != null) {
            this.teleportTo(this.burstAt.x, this.burstAt.y, this.burstAt.z);
            this.playSound(ModSounds.WORM_EMERGE, 6.0F, 0.7F);
        }
        if (t == BITE_AT && this.burstAt != null) {
            level.sendParticles(sand, this.burstAt.x, this.burstAt.y + 1.0, this.burstAt.z, 160, 2.5, 1.5, 2.5, 0.45);
            for (LivingEntity l : this.preyNear(BITE_RADIUS + 6.0)) {
                double dx = l.getX() - this.burstAt.x;
                double dz = l.getZ() - this.burstAt.z;
                if (dx * dx + dz * dz <= BITE_RADIUS * BITE_RADIUS
                        && l.hurtServer(level, level.damageSources().source(ModDamage.ELEMENTAL, this), BITE_DAMAGE)) {
                    l.setDeltaMovement(dx * 0.15, 1.35, dz * 0.15);
                    l.needsSync = true;
                    l.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
                }
            }
            com.tsunami.util.Fx.shakeAll(level, com.tsunami.game.TsunamiData.get(level.getServer()), 0.8F, 20);
        }
    }

    /** Linear between the keys {time, forward px, up px}: a point in front of the worm, in blocks from its feet. */
    private Vec3 along(double[][] keys, double time) {
        double f = keys[keys.length - 1][1];
        double u = keys[keys.length - 1][2];
        if (time <= keys[0][0]) {
            f = keys[0][1];
            u = keys[0][2];
        } else {
            for (int i = 0; i + 1 < keys.length; i++) {
                if (time <= keys[i + 1][0]) {
                    double k = (time - keys[i][0]) / (keys[i + 1][0] - keys[i][0]);
                    f = Mth.lerp(k, keys[i][1], keys[i + 1][1]);
                    u = Mth.lerp(k, keys[i][2], keys[i + 1][2]);
                    break;
                }
            }
        }
        Vec3 fwd = this.forward();
        return this.position().add(fwd.x * f / 16.0, u / 16.0, fwd.z * f / 16.0);
    }

    @Override
    public Vec3 headPoint() {
        if (this.action() == SANDBLAST) {
            return this.along(BLAST_MOUTH, this.actionTime(0.0F) / 20.0);
        }
        Vec3 fwd = this.forward();
        return this.position().add(fwd.x * REST_FORWARD / 16.0, REST_UP / 16.0, fwd.z * REST_FORWARD / 16.0);
    }

    private void swallow(ServerLevel level, int t, LivingEntity target) {
        Vec3 fwd = this.forward();
        Vec3 mouth = this.along(GULLET, GULP_AT);
        if (t == GULP_AT) {
            this.swallowed = null;
            double best = 6.0 * 6.0;
            for (LivingEntity l : this.preyNear(this.reach() + 4.0)) {
                Vec3 to = l.position().subtract(this.position());
                double flat = to.x * to.x + to.z * to.z;
                if (flat < (this.reach() + 3.0) * (this.reach() + 3.0) && (to.x * fwd.x + to.z * fwd.z) > 0.0) {
                    double d = l.distanceToSqr(mouth);
                    if (d < best * 9.0) {
                        best = d;
                        this.swallowed = l;
                    }
                }
            }
            if (this.swallowed != null) {
                this.playSound(ModSounds.BOSS_SPECIAL[Element.SABBIA.ordinal()], 5.0F, 0.7F);
            }
        }
        LivingEntity s = this.swallowed;
        if (s == null || !s.isAlive()) {
            return;
        }
        if (t > GULP_AT && t < SPIT_AT) {
            // in the mouth, then down the gullet: held there, chewed, in the dark
            Vec3 at = this.along(GULLET, t).subtract(0.0, s.getBbHeight() * 0.5, 0.0);
            if (s instanceof ServerPlayer p) {
                p.teleportTo(at.x, at.y, at.z);
            } else {
                s.setPos(at.x, at.y, at.z);
            }
            s.setDeltaMovement(Vec3.ZERO);
            s.fallDistance = 0.0F;
            if (t % 6 == 0) {
                s.hurtServer(level, level.damageSources().source(ModDamage.SAND, this), 1.5F);
                s.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0));
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), at.x, at.y + 0.8, at.z, 12, 0.5, 0.5, 0.5,
                        0.1);
            }
        }
        if (t == SPIT_AT) {
            // out at the foot of the worm, in front, clear of the body
            Vec3 out = this.position().add(fwd.x * (this.getBbWidth() * 0.5 + 1.2), 1.0, fwd.z * (this.getBbWidth() * 0.5 + 1.2));
            if (s instanceof ServerPlayer p) {
                p.teleportTo(out.x, out.y, out.z);
            } else {
                s.setPos(out.x, out.y, out.z);
            }
            if (s.hurtServer(level, level.damageSources().source(ModDamage.ELEMENTAL, this), SPIT_DAMAGE)) {
                s.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0));
            }
            s.setDeltaMovement(fwd.x * 1.1, 0.55, fwd.z * 1.1);
            s.needsSync = true;
            s.fallDistance = 0.0F;
            level.playSound(null, s.getX(), s.getY(), s.getZ(), ModSounds.WORM_EMERGE, SoundSource.HOSTILE, 2.0F, 1.3F);
            this.swallowed = null;
        }
    }

    @Override
    public void die(DamageSource source) {
        this.swallowed = null;
        super.die(source);
    }

    @Override
    protected int essence() {
        return 32;
    }
}
