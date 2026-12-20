package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.power.Zones;
import com.tsunami.util.Fx;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Signore della tempesta: a giant of thunderclouds on a tornado instead of legs, with a crown of lightning. It
 * calls lightning on every player (a pulsing ring on the ground warns where it falls), sends tornadoes that carry
 * you away, claps its hands in a thunderclap that blinds, calls storm spirits, and while it walks the sky strikes
 * at random round the players.
 */
public class StormLord extends ElementalBoss {
    public static final int LIGHTNING = SPECIAL;
    public static final int TORNADO = SPECIAL + 1;
    public static final int THUNDERCLAP = SPECIAL + 2;
    public static final int SUMMON = SPECIAL + 3;
    /** The arm comes down at this tick of {@code lightning}: the warning rings start {@link #STRIKE_WARNING} ticks before. */
    public static final int STRIKE_AT = 20;
    public static final int STRIKE_WARNING = 16;
    /** The tornado leaves at this tick and travels this many blocks a tick for {@link #TORNADO_TICKS}. */
    public static final int TORNADO_AT = 24;
    public static final float TORNADO_SPEED = 0.19F;
    public static final int TORNADO_TICKS = 150;
    public static final int CLAP_AT = 18;

    private int sky = 80;

    public StormLord(EntityType<? extends StormLord> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 950.0)
                .add(Attributes.ATTACK_DAMAGE, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.FOLLOW_RANGE, 96.0);
    }

    @Override
    public Element element() {
        return Element.TEMPESTA;
    }

    @Override
    public float baseHealth() {
        return 950.0F;
    }

    @Override
    public int duration(int action) {
        return switch (action) {
            case ATTACK -> 24;
            case ARRIVE -> ARRIVE_TICKS;
            case LIGHTNING -> 40;
            case TORNADO -> 44;
            case THUNDERCLAP -> 32;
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
        return 60;
    }

    @Override
    protected int deathThud() {
        return 40;
    }

    @Override
    protected int[] specials() {
        return new int[] {LIGHTNING, TORNADO, THUNDERCLAP, SUMMON, LIGHTNING};
    }

    @Override
    protected boolean canUse(int special, LivingEntity target, double distance) {
        return switch (special) {
            case TORNADO -> distance > 6.0 && distance < 32.0;
            case THUNDERCLAP -> distance < 12.0;
            case LIGHTNING -> distance < 44.0;
            default -> true;
        };
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.isDeadOrDying() || this.action() == ARRIVE || com.tsunami.power.Gild.isStatue(this)) {
            return;
        }
        // the sky strikes at random round the players while the lord walks
        if (--this.sky <= 0) {
            this.sky = 50 + this.random.nextInt(60);
            List<LivingEntity> near = this.preyNear(36.0);
            if (!near.isEmpty()) {
                LivingEntity p = near.get(this.random.nextInt(near.size()));
                double a = this.random.nextDouble() * Math.PI * 2.0;
                double r = 1.5 + this.random.nextDouble() * 4.5;
                this.strikeAt(level, p.getX() + Math.cos(a) * r, p.getZ() + Math.sin(a) * r, p.getY(), 2.5F, 18, 8.0F);
            }
        }
    }

    @Override
    protected void special(ServerLevel level, int action, int t, LivingEntity target) {
        switch (action) {
            case LIGHTNING -> {
                if (t == STRIKE_AT - STRIKE_WARNING) {
                    this.playSound(ModSounds.BOSS_SPECIAL[Element.TEMPESTA.ordinal()], 5.0F, 1.0F);
                    // a bolt on each player near (at most four), and some more round about
                    int n = 0;
                    for (LivingEntity p : this.preyNear(44.0)) {
                        if (n++ >= 4) {
                            break;
                        }
                        this.strikeAt(level, p.getX(), p.getZ(), p.getY(), 3.0F, STRIKE_WARNING, 12.0F);
                    }
                    for (int i = 0; i < 4; i++) {
                        Vec3 c = target != null ? target.position() : this.position();
                        double a = this.random.nextDouble() * Math.PI * 2.0;
                        double r = 4.0 + this.random.nextDouble() * 8.0;
                        this.strikeAt(level, c.x + Math.cos(a) * r, c.z + Math.sin(a) * r, 2.5F, STRIKE_WARNING + i * 3, 10.0F);
                    }
                }
            }
            case TORNADO -> {
                if (t == TORNADO_AT) {
                    Vec3 fwd = this.forward();
                    Vec3 start = this.position().add(fwd.scale(this.getBbWidth() * 0.5 + 2.0));
                    Vec3 dir = target != null ? target.position().subtract(start) : fwd;
                    dir = new Vec3(dir.x, 0.0, dir.z);
                    dir = dir.lengthSqr() < 1.0E-4 ? fwd : dir.normalize();
                    Zones.add(Zones.Kind.TORNADO, level, this, Element.TEMPESTA, start, 3.5F, 0, TORNADO_TICKS, 3.0F, dir.scale(TORNADO_SPEED));
                    // when angry, two more at the sides
                    if (this.getHealth() < this.getMaxHealth() * 0.5F) {
                        for (int s = -1; s <= 1; s += 2) {
                            Vec3 d2 = dir.yRot(s * 0.5F);
                            Zones.add(Zones.Kind.TORNADO, level, this, Element.TEMPESTA, start, 3.0F, 0, TORNADO_TICKS, 3.0F, d2.scale(TORNADO_SPEED));
                        }
                    }
                }
            }
            case THUNDERCLAP -> {
                if (t == CLAP_AT) {
                    Zones.add(Zones.Kind.QUAKE, level, this, Element.TEMPESTA, this.position(), 11.0F, 0, 1, 12.0F);
                    level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 6.0F, 0.7F);
                    for (LivingEntity p : this.preyNear(18.0)) {
                        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0));
                        com.tsunami.power.Storm.shock(p, 1.0F);
                        if (p instanceof ServerPlayer sp) {
                            com.tsunami.net.Net.send(sp, Fx.fx(Fx.FLASH, this.getId(), Element.TEMPESTA.ordinal(), this.getX(), this.getY(), this.getZ(), 0, 0, 0, 1.0F));
                        }
                    }
                }
            }
            case SUMMON -> {
                if (t == 20) {
                    this.summon(level, ModEntities.SPIRITO_TEMPESTA, 3, 7);
                    this.playSound(ModSounds.BOSS_VOICE[Element.TEMPESTA.ordinal()], 5.0F, 0.8F);
                }
            }
            default -> {
            }
        }
    }

    /** A bolt from the sky on the ground at x, z, after a warning ring. */
    private void strikeAt(ServerLevel level, double x, double z, float radius, int warning, float damage) {
        this.strikeAt(level, x, z, Double.MAX_VALUE, radius, warning, damage);
    }

    /** As above; {@code floorY} is the height of the player it is meant for: under the dome it strikes there, like the other attacks. */
    private void strikeAt(ServerLevel level, double x, double z, double floorY, float radius, int warning, float damage) {
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        if (floorY < y - 2.0 && y - floorY < 14.0) {
            // under the dome (not deep underground: the floors below are safe from the sky)
            y = Math.floor(floorY);
        }
        Zones.add(Zones.Kind.STRIKE, level, this, Element.TEMPESTA, new Vec3(x, y, z), radius, warning, 1, damage);
    }

    @Override
    protected int essence() {
        return 30;
    }
}
