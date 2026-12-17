package com.tsunami.entity;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.power.Gild;
import com.tsunami.power.Zones;
import com.tsunami.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Re d'oro: a fat king of solid gold with a cape, a crown, a sack of coins and a sceptre. It makes it rain gold
 * coins on every player (every coin gilds), its sceptre shoots the Midas ray that turns you into a golden statue,
 * it stomps a pool of molten gold, and it calls its golden guards. It leaves a pile of gold.
 */
public class GoldKing extends ElementalBoss {
    public static final int COINS = SPECIAL;
    public static final int MIDAS = SPECIAL + 1;
    public static final int STOMP = SPECIAL + 2;
    public static final int SUMMON = SPECIAL + 3;
    /** The coins start falling at {@link #RAIN_AT} and {@link #RAIN_AT2}, {@link #COINS_EACH} each time round every player. */
    public static final int RAIN_AT = 20;
    public static final int RAIN_AT2 = 25;
    public static final int COINS_EACH = 7;
    public static final float COIN_DAMAGE = 4.0F;
    /** The Midas ray from the sceptre: from {@link #RAY_FROM} to {@link #RAY_TO}. */
    public static final int RAY_FROM = 16;
    public static final int RAY_TO = 28;
    public static final float RAY_DAMAGE = 3.0F;
    public static final int STOMP_AT = 16;

    private Vec3 rayEnd;

    public GoldKing(EntityType<? extends GoldKing> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1250.0)
                .add(Attributes.ATTACK_DAMAGE, 18.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ARMOR, 18.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.FOLLOW_RANGE, 96.0);
    }

    @Override
    public Element element() {
        return Element.ORO;
    }

    @Override
    public float baseHealth() {
        return 1250.0F;
    }

    @Override
    public int duration(int action) {
        return switch (action) {
            case ATTACK -> 24;
            case ARRIVE -> ARRIVE_TICKS;
            case COINS -> 36;
            case MIDAS -> 32;
            case STOMP -> 28;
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
        return new int[] {COINS, MIDAS, STOMP, SUMMON, MIDAS};
    }

    @Override
    protected boolean canUse(int special, LivingEntity target, double distance) {
        return switch (special) {
            case MIDAS -> distance < 26.0 && this.hasLineOfSight(target);
            case STOMP -> distance < 10.0;
            case COINS -> distance < 40.0;
            default -> true;
        };
    }

    @Override
    protected void special(ServerLevel level, int action, int t, LivingEntity target) {
        switch (action) {
            case COINS -> {
                if (t == 8) {
                    this.playSound(ModSounds.BOSS_SPECIAL[Element.ORO.ordinal()], 5.0F, 1.0F);
                }
                if (t >= RAIN_AT && t <= RAIN_AT + 8 && t % 2 == 0) {
                    // the gem points at the sky: a golden beam goes up, then the coins come down
                    Vec3 gem = this.point(1.07, 9.6, -0.3);
                    Fx.show(level, Fx.MIDAS, this, Element.ORO, gem.x, gem.y, gem.z, gem.x, gem.y + 40.0, gem.z, 3.0F);
                }
                if (t == RAIN_AT || t == RAIN_AT2) {
                    int n = 0;
                    for (LivingEntity p : this.preyNear(40.0)) {
                        if (n++ >= 4) {
                            break;
                        }
                        this.rain(level, p);
                    }
                }
            }
            case MIDAS -> this.midas(level, t, target);
            case STOMP -> {
                if (t == STOMP_AT) {
                    Zones.add(Zones.Kind.QUAKE, level, this, Element.ORO, this.position(), 7.0F, 0, 1, 11.0F);
                    Zones.add(Zones.Kind.GOLD_POOL, level, this, Element.ORO, this.position(), 7.0F, 0, 90, 2.0F);
                    Fx.shakeAll(level, com.tsunami.game.TsunamiData.get(level.getServer()), 0.7F, 14);
                }
            }
            case SUMMON -> {
                if (t == 20) {
                    this.summon(level, ModEntities.STATUA_ORO, 3, 7);
                    this.playSound(ModSounds.BOSS_VOICE[Element.ORO.ordinal()], 5.0F, 0.8F);
                }
            }
            default -> {
            }
        }
    }

    /** Coins falling out of the sky round a player. */
    private void rain(ServerLevel level, LivingEntity p) {
        for (int i = 0; i < COINS_EACH; i++) {
            double a = this.random.nextDouble() * Math.PI * 2.0;
            double r = this.random.nextDouble() * 4.0;
            Vec3 to = p.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
            Vec3 from = to.add((this.random.nextDouble() - 0.5) * 3.0, 13.0 + this.random.nextDouble() * 5.0, (this.random.nextDouble() - 0.5) * 3.0);
            ElementBolt.shoot(level, this, Element.ORO, ElementBolt.COIN, from, to, 0.85F + this.random.nextFloat() * 0.3F, COIN_DAMAGE, 0.55F).life(80);
        }
    }

    /** The sceptre's ray: it follows the target a little, who stands on it is hurt and gilded fast. */
    private void midas(ServerLevel level, int t, LivingEntity target) {
        Vec3 from = this.sceptre();
        if (t == RAY_FROM - 6) {
            this.playSound(ModSounds.POWER_MIDAS, 5.0F, 0.8F);
            this.rayEnd = target != null ? target.position().add(0.0, 1.0, 0.0) : from.add(this.forward().scale(14.0));
        }
        if (t < RAY_FROM || t > RAY_TO || this.rayEnd == null) {
            return;
        }
        if (target != null) {
            Vec3 want = target.position().add(0.0, 1.0, 0.0);
            Vec3 d = want.subtract(this.rayEnd);
            double step = Math.min(d.length(), 0.5);
            if (step > 1.0E-3) {
                this.rayEnd = this.rayEnd.add(d.normalize().scale(step));
            }
        }
        Vec3 dir = this.rayEnd.subtract(from).normalize();
        Vec3 end = from.add(dir.scale(Math.max(from.distanceTo(this.rayEnd) + 6.0, 10.0)));
        if (t % 2 == 0) {
            Fx.show(level, Fx.MIDAS, this, Element.ORO, from.x, from.y, from.z, end.x, end.y, end.z, 3.0F);
        }
        if (t % 4 != 0) {
            return;
        }
        Vec3 seg = end.subtract(from);
        double len2 = seg.lengthSqr();
        for (LivingEntity l : this.preyNear(seg.length() + 2.0)) {
            Vec3 c = l.position().add(0.0, l.getBbHeight() * 0.5, 0.0);
            double k = Math.max(0.0, Math.min(1.0, c.subtract(from).dot(seg) / Math.max(1.0E-6, len2)));
            if (from.add(seg.scale(k)).distanceToSqr(c) < 1.4 * 1.4) {
                l.hurtServer(level, level.damageSources().source(ModDamage.ELEMENTAL, this), RAY_DAMAGE);
                Gild.add(level, l, this, 2, 60, 0.0F);
            }
        }
    }

    /** A point of the model in blocks: to its right, up, forward (from the model's manifest). */
    private Vec3 point(double right, double up, double forward) {
        Vec3 f = this.forward();
        return this.position().add(-f.z * right + f.x * forward, up, f.x * right + f.z * forward);
    }

    /** The tip of the sceptre's gem while it aims the Midas ray (0.8-1.4 s of the animation). */
    private Vec3 sceptre() {
        return this.point(1.0, 4.6, 6.7);
    }

    @Override
    protected void dropReward(ServerLevel level) {
        // a pile of gold, thrown all round
        for (int i = 0; i < 14; i++) {
            ItemStack stack = i < 2 ? new ItemStack(Items.GOLD_BLOCK) : i < 8 ? new ItemStack(Items.GOLD_INGOT, 2) : new ItemStack(Items.GOLD_NUGGET, 6);
            ItemEntity item = new ItemEntity(level, this.getX(), this.getY() + 2.5, this.getZ(), stack);
            double a = this.random.nextDouble() * Math.PI * 2.0;
            item.setDeltaMovement(Math.cos(a) * 0.3, 0.45, Math.sin(a) * 0.3);
            level.addFreshEntity(item);
        }
    }

    @Override
    protected int essence() {
        return 34;
    }
}
