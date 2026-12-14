package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.block.ModBlocks;
import com.tsunami.bunker.Bunker;
import com.tsunami.bunker.Layout;
import com.tsunami.element.Element;
import com.tsunami.game.TsunamiData;
import com.tsunami.power.Zones;
import com.tsunami.server.ModRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Re melma, the boss of the acid: huge jumps that land in a shockwave and acid, a barrage of spit, slimes pinched off its body. */
public class SlimeKing extends ElementalBoss {
    public static final int JUMP = SPECIAL;
    public static final int SPIT = SPECIAL + 1;
    public static final int SPLIT = SPECIAL + 2;
    /** The jump: it leaves the ground at this tick and lands at {@link #LAND}. */
    public static final int LAUNCH = 10;
    public static final int LAND = 25;

    private Vec3 jumpTo;

    public SlimeKing(EntityType<? extends SlimeKing> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 260.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.6)
                .add(Attributes.FOLLOW_RANGE, 80.0);
    }

    @Override
    public Element element() {
        return Element.ACIDO;
    }

    @Override
    public float baseHealth() {
        return 260.0F;
    }

    @Override
    public int duration(int action) {
        return switch (action) {
            case ATTACK -> 28;
            case ARRIVE -> ARRIVE_TICKS;
            case JUMP -> 32;
            case SPIT -> 24;
            case SPLIT -> 20;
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
        // the crown lands on the ground at about 2 s
        return 40;
    }

    @Override
    protected int[] specials() {
        return new int[] {JUMP, SPIT, SPLIT, JUMP};
    }

    @Override
    protected boolean canUse(int special, LivingEntity target, double distance) {
        return switch (special) {
            // not a hop on the spot when it is already where it would land (by the bunker, with everybody inside)
            case JUMP -> distance > 5.0 && distance < 26.0 && this.landingFor(target.position()).distanceToSqr(this.position()) > 16.0;
            case SPIT -> distance < 20.0 && this.hasLineOfSight(target);
            default -> true;
        };
    }

    @Override
    protected void special(ServerLevel level, int action, int t, LivingEntity target) {
        switch (action) {
            case JUMP -> {
                if (t == LAUNCH) {
                    Vec3 to = this.landingFor(target != null ? target.position() : this.position().add(this.forward().scale(8.0)));
                    this.jumpTo = to;
                    int flight = LAND - LAUNCH;
                    double g = 0.08 * 0.98;
                    Vec3 d = to.subtract(this.position());
                    double vy = (d.y + 0.5 * g * flight * flight) / flight;
                    this.setDeltaMovement(d.x / flight, Math.max(0.6, vy), d.z / flight);
                    this.needsSync = true;
                    this.playSound(ModSounds.BOSS_SPECIAL[Element.ACIDO.ordinal()], 4.0F, 0.8F);
                }
                if (t > LAUNCH && t < LAND && this.jumpTo != null) {
                    // keep the aim (the air does not slow a king down)
                    Vec3 v = this.getDeltaMovement();
                    int left = LAND - t;
                    Vec3 d = this.jumpTo.subtract(this.position());
                    this.setDeltaMovement(d.x / Math.max(1, left), v.y, d.z / Math.max(1, left));
                }
                if (t == LAND || t > LAND && t < LAND + 3 && this.onGround() && !this.hitThisAction.contains(-1)) {
                    if (!this.hitThisAction.contains(-1)) {
                        this.hitThisAction.add(-1);
                        this.landing(level);
                    }
                }
            }
            case SPIT -> {
                // one shot on each pulse of the animation's barrage (0.50, 0.62, 0.74, 0.86, 0.98 s), from the skull's mouth
                if ((t == 10 || t == 12 || t == 15 || t == 17 || t == 20) && target != null) {
                    Vec3 from = this.position().add(this.forward().scale(1.3)).add(0.0, 1.55, 0.0);
                    Vec3 aim = target.position().add((this.random.nextDouble() - 0.5) * 5.0, 0.0, (this.random.nextDouble() - 0.5) * 5.0);
                    ElementBolt.shoot(level, this, Element.ACIDO, ElementBolt.GLOB, from, aim, 0.8F, 6.0F, 0.8F).splash(2.4F);
                }
            }
            case SPLIT -> {
                if (t == 14) {
                    for (int i = 0; i < 2; i++) {
                        AcidSlime s = ModEntities.SLIME_ACIDO.create(level, EntitySpawnReason.MOB_SUMMONED);
                        if (s != null) {
                            s.setSize(2, true);
                            Vec3 side = new Vec3(-this.forward().z, 0.0, this.forward().x).scale(i == 0 ? 3.2 : -3.2);
                            s.snapTo(this.getX() + side.x, this.getY() + 1.0, this.getZ() + side.z, this.random.nextFloat() * 360.0F, 0.0F);
                            s.addTag(ElementalMob.SIEGE_TAG);
                            s.setPersistenceRequired();
                            s.setTarget(target);
                            level.addFreshEntity(s);
                        }
                    }
                }
            }
            default -> {
            }
        }
    }

    /**
     * Where a jump at {@code to} lands: never on the bunker. With the target under the dome it jumped on the roof and
     * stayed there (out of reach of everybody, and every jump landed on the same spot): now it lands on the ground
     * just past the platform, on its own side.
     */
    private Vec3 landingFor(Vec3 to) {
        TsunamiData d = TsunamiData.get(this.level().getServer());
        if (d == null || !d.bunker) {
            return to;
        }
        double cx = d.cx + 0.5;
        double cz = d.cz + 0.5;
        double edge = Layout.PLATFORM + 1.0 + this.getBbWidth() * 0.5;
        double tx = to.x - cx;
        double tz = to.z - cz;
        if (tx * tx + tz * tz >= edge * edge) {
            return to;
        }
        double ox = this.getX() - cx;
        double oz = this.getZ() - cz;
        double l = Math.sqrt(ox * ox + oz * oz);
        if (l < 1.0E-3) {
            ox = 1.0;
            oz = 0.0;
            l = 1.0;
        }
        double x = cx + ox / l * edge;
        double z = cz + oz / l * edge;
        int y = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        return new Vec3(x, y, z);
    }

    private void landing(ServerLevel level) {
        Vec3 at = this.position();
        Zones.add(Zones.Kind.QUAKE, level, this, Element.ACIDO, at, 7.5F, 0, 12, 11.0F);
        if (!ModRules.on(level.getServer(), ModRules.DESTRUCTION)) {
            return;
        }
        TsunamiData d = TsunamiData.get(level.getServer());
        for (int i = 0; i < 10; i++) {
            double a = this.random.nextDouble() * Math.PI * 2;
            double r = 2.0 + this.random.nextDouble() * 5.0;
            BlockPos p = BlockPos.containing(at.x + Math.cos(a) * r, at.y, at.z + Math.sin(a) * r);
            for (int dy = 1; dy >= -2; dy--) {
                BlockPos q = p.above(dy);
                if (level.getBlockState(q).isAir() && ModBlocks.ACID_PUDDLE.defaultBlockState().canSurvive(level, q) && !Bunker.protects(d, q)) {
                    level.setBlock(q, ModBlocks.ACID_PUDDLE.defaultBlockState(), Block.UPDATE_ALL);
                    break;
                }
            }
        }
    }

    @Override
    protected int essence() {
        return 30;
    }
}
