package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.power.Zones;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Demone di magma, the boss of the lava: fire breath, a rain of meteors, a fist that opens a ring of fire. */
public class MagmaDemon extends ElementalBoss {
    public static final int BREATH = SPECIAL;
    public static final int METEOR = SPECIAL + 1;
    public static final int SLAM = SPECIAL + 2;

    public MagmaDemon(EntityType<? extends MagmaDemon> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 300.0)
                .add(Attributes.ATTACK_DAMAGE, 14.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.6)
                .add(Attributes.FOLLOW_RANGE, 80.0);
    }

    @Override
    public Element element() {
        return Element.LAVA;
    }

    @Override
    public float baseHealth() {
        return 300.0F;
    }

    @Override
    public int duration(int action) {
        return switch (action) {
            case ATTACK -> 28;
            case ARRIVE -> ARRIVE_TICKS;
            case BREATH -> 40;
            case METEOR -> 36;
            case SLAM -> 28;
            default -> 0;
        };
    }

    @Override
    protected int attackHit() {
        return 11;
    }

    @Override
    public int deathTicks() {
        return 64;
    }

    @Override
    protected int deathThud() {
        // the fists hit the ground at 1.6 s
        return 32;
    }

    @Override
    protected int[] specials() {
        return new int[] {BREATH, METEOR, SLAM};
    }

    @Override
    protected boolean canUse(int special, LivingEntity target, double distance) {
        return switch (special) {
            case BREATH -> distance < 12.0 && this.hasLineOfSight(target);
            case SLAM -> distance < 14.0;
            default -> true;
        };
    }

    @Override
    protected void special(ServerLevel level, int action, int t, LivingEntity target) {
        switch (action) {
            case BREATH -> {
                if (t == 8) {
                    this.playSound(ModSounds.BOSS_SPECIAL[Element.LAVA.ordinal()], 4.0F, 1.0F);
                }
                if (t >= 10 && t <= 34) {
                    this.breath(level, target, t, 12.0F, 26.0F, 3.0F, ParticleTypes.FLAME, null, true);
                }
            }
            case METEOR -> {
                if (t == 24) {
                    this.playSound(ModSounds.BOSS_VOICE[Element.LAVA.ordinal()], 5.0F, 0.9F);
                    int n = 0;
                    for (LivingEntity l : this.preyNear(40.0)) {
                        for (int i = 0; i < 2 && n < 8; i++, n++) {
                            this.meteorAt(level, l.position().add((this.random.nextDouble() - 0.5) * 6.0, 0.0, (this.random.nextDouble() - 0.5) * 6.0));
                        }
                    }
                    for (int i = n; i < 4; i++) {
                        Vec3 near = this.position().add((this.random.nextDouble() - 0.5) * 24.0, 0.0, (this.random.nextDouble() - 0.5) * 24.0);
                        this.meteorAt(level, near);
                    }
                }
            }
            case SLAM -> {
                if (t == 16) {
                    Vec3 fist = this.position().add(this.forward().scale(this.getBbWidth() * 0.7));
                    Zones.fireRing(level, this, IceGolem.ground(level, fist), 10.0F, 8.0F, false);
                    Zones.add(Zones.Kind.QUAKE, level, this, Element.LAVA, IceGolem.ground(level, fist), 4.5F, 0, 10, 6.0F);
                }
            }
            default -> {
            }
        }
    }

    private void meteorAt(ServerLevel level, Vec3 ground) {
        Vec3 land = IceGolem.ground(level, ground);
        Vec3 from = land.add((this.random.nextDouble() - 0.5) * 10.0, 28.0 + this.random.nextDouble() * 8.0, (this.random.nextDouble() - 0.5) * 10.0);
        ElementBolt.shoot(level, this, Element.LAVA, ElementBolt.METEOR, from, land, 0.9F, 10.0F, 1.6F).life(200);
    }

    @Override
    protected int essence() {
        return 30;
    }
}
