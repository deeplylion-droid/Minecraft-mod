package com.naufraghi.entity;

import com.naufraghi.turtle.Hatching;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A baby turtle just out of its egg: it knows one thing only, the way to the sea. To look at (and
 * to every zombie on the beach) it is a vanilla baby turtle; gulls carry it off, crabs pinch it.
 * The hatching ({@link Hatching}) tells it where the sea is and counts what becomes of it.
 */
public class Hatchling extends Turtle {
    /**
     * How fast it crawls (times the turtle's own speed). On the sand the turtle's move control
     * settles at a speed s = 0.222 x CRAWL x 0.25 and it moves about 1.2 s squared blocks a tick:
     * 3.4 is about 0.85 blocks a second (1.4 was 0.22: twelve blocks took most of a minute).
     */
    public static final double CRAWL = 3.4;
    /** How fast it swims out once it is safe. */
    public static final double SWIM = 3.8;
    /** In the water this long and it is safe. */
    public static final int SAFE_TICKS = 30;
    /** Safe, it swims out this long and is gone. */
    public static final int SWIM_TICKS = 140;
    private @Nullable Vec3 sea;
    private @Nullable Vec3 from;
    private int wet;
    private int repath;
    private int swum = -1;
    /** The gull coming for it, or carrying it. */
    public @Nullable Seagull hunter;
    /** The hatching has written down what became of it. */
    public boolean counted;

    public Hatchling(EntityType<? extends Hatchling> type, Level level) {
        super(type, level);
        this.setAge(-24000);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Turtle.createAttributes().add(Attributes.MAX_HEALTH, 4.0);
    }

    @Override
    protected void registerGoals() {
        // none: it only knows the way to the sea
    }

    /** Where it is going (a point in the water) and where it was born. */
    public void setSea(Vec3 sea, Vec3 from) {
        this.sea = sea;
        this.from = from;
    }

    /** In the sea, out of everybody's reach. */
    public boolean safe() {
        return this.swum >= 0;
    }

    /** On the sand, where the gulls and the crabs can have it. */
    public boolean onLand() {
        return this.isAlive() && !this.safe() && !this.isPassenger() && !this.isInWater();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        try {
            this.crawl(level);
        } catch (RuntimeException e) {
            com.naufraghi.Naufraghi.LOGGER.error("A hatchling failed", e);
            this.discard();
        }
    }

    private void crawl(ServerLevel level) {
        if (this.getAge() > -20000) {
            // it never grows up here
            this.setAge(-24000);
        }
        if (this.isPassenger()) {
            this.wet = 0;
            return;
        }
        Vec3 sea = this.sea;
        if (sea == null) {
            // summoned by hand: nobody told it where the sea is
            return;
        }
        this.wet = this.isInWater() ? this.wet + 1 : 0;
        if (this.swum < 0 && this.wet >= SAFE_TICKS) {
            this.swum = 0;
            this.repath = 0;
            Hatching.saved(level, this);
        }
        if (this.swum >= 0 && ++this.swum > SWIM_TICKS) {
            level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.1, this.getZ(), 8, 0.2, 0.1, 0.2, 0.02);
            this.discard();
            return;
        }
        if (--this.repath > 0) {
            return;
        }
        this.repath = 20 + this.random.nextInt(8);
        Vec3 goal = sea;
        if (this.swum >= 0 && this.from != null) {
            // out to the open sea, the way it was going
            Vec3 out = new Vec3(sea.x - this.from.x, 0.0, sea.z - this.from.z);
            if (out.lengthSqr() > 0.01) {
                goal = sea.add(out.normalize().scale(14.0)).add(0.0, -1.5, 0.0);
            }
        }
        boolean going = this.getNavigation().moveTo(goal.x, goal.y, goal.z, this.swum >= 0 ? SWIM : CRAWL);
        if (!going) {
            // no way found (a hole, a ledge): it scrambles straight on
            Vec3 to = new Vec3(goal.x - this.getX(), 0.0, goal.z - this.getZ());
            if (to.lengthSqr() > 0.01) {
                to = to.normalize();
                float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
                this.setYRot(yaw);
                this.yBodyRot = yaw;
                this.setDeltaMovement(this.getDeltaMovement().add(to.x * 0.12, this.onGround() ? 0.3 : 0.0, to.z * 0.12));
            }
        }
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        return 0;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            Hatching.died(level, this, source);
        }
    }
}
