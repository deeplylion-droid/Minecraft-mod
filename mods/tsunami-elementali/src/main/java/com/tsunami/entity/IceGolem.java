package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.power.Zones;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Golem di ghiaccio marino, the boss of the water: ice spikes from the ground, frost breath, water elementals. */
public class IceGolem extends ElementalBoss {
    public static final int SLAM = SPECIAL;
    public static final int BREATH = SPECIAL + 1;
    public static final int SUMMON = SPECIAL + 2;

    public IceGolem(EntityType<? extends IceGolem> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 220.0)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.6)
                .add(Attributes.FOLLOW_RANGE, 80.0);
    }

    @Override
    public Element element() {
        return Element.ACQUA;
    }

    @Override
    public float baseHealth() {
        return 220.0F;
    }

    @Override
    public int duration(int action) {
        return switch (action) {
            case ATTACK -> 28;
            case ARRIVE -> ARRIVE_TICKS;
            case SLAM -> 32;
            case BREATH -> 40;
            case SUMMON -> 30;
            default -> 0;
        };
    }

    @Override
    protected int attackHit() {
        return 12;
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
        return new int[] {SLAM, BREATH, SUMMON};
    }

    @Override
    protected boolean canUse(int special, LivingEntity target, double distance) {
        return switch (special) {
            case BREATH -> distance < 11.0 && this.hasLineOfSight(target);
            case SLAM -> distance < 22.0;
            default -> true;
        };
    }

    @Override
    protected void special(ServerLevel level, int action, int t, LivingEntity target) {
        switch (action) {
            case SLAM -> {
                if (t == 18) {
                    Vec3 feet = this.position();
                    Zones.add(Zones.Kind.QUAKE, level, this, Element.ACQUA, feet, 5.5F, 0, 10, 6.0F);
                    // a line of spikes runs to the target, then a ring of them round it
                    if (target != null) {
                        Vec3 to = target.position().subtract(feet);
                        double len = Math.sqrt(to.x * to.x + to.z * to.z);
                        int steps = (int) Math.min(8, len / 2.5);
                        for (int i = 1; i <= steps; i++) {
                            Vec3 p = feet.add(to.x * i / (steps + 1.0), 0.0, to.z * i / (steps + 1.0));
                            Zones.add(Zones.Kind.SPIKES, level, this, Element.ACQUA, ground(level, p), 1.8F, 2 + i * 2, 24, 7.0F);
                        }
                        Zones.add(Zones.Kind.SPIKES, level, this, Element.ACQUA, ground(level, target.position()), 3.0F, 4 + steps * 2, 30, 9.0F);
                    }
                    this.playSound(ModSounds.BOSS_SLAM, 5.0F, 0.8F);
                }
            }
            case BREATH -> {
                if (t == 8) {
                    this.playSound(ModSounds.BOSS_SPECIAL[Element.ACQUA.ordinal()], 4.0F, 1.0F);
                }
                if (t >= 10 && t <= 34) {
                    this.breath(level, target, t, 11.0F, 28.0F, 2.5F, ParticleTypes.SNOWFLAKE, new MobEffectInstance(MobEffects.SLOWNESS, 60, 2), false);
                    if (t % 4 == 0) {
                        for (LivingEntity l : this.preyNear(12.0)) {
                            l.setTicksFrozen(Math.min(l.getTicksRequiredToFreeze() + 60, l.getTicksFrozen() + 12));
                        }
                    }
                }
            }
            case SUMMON -> {
                if (t == 20) {
                    this.summon(level, ModEntities.ELEMENTALE_ACQUA, 3, 6);
                    this.playSound(ModSounds.BOSS_VOICE[Element.ACQUA.ordinal()], 5.0F, 1.2F);
                }
            }
            default -> {
            }
        }
    }

    static Vec3 ground(ServerLevel level, Vec3 p) {
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, net.minecraft.util.Mth.floor(p.x),
                net.minecraft.util.Mth.floor(p.z));
        return new Vec3(p.x, Math.abs(y - p.y) < 6 ? y : p.y, p.z);
    }

    @Override
    protected int essence() {
        return 28;
    }
}
