package com.tsunami.entity;

import com.tsunami.ModDamage;
import com.tsunami.Tsunami;
import com.tsunami.block.ModBlocks;
import com.tsunami.bunker.Bunker;
import com.tsunami.element.Element;
import com.tsunami.game.TsunamiData;
import com.tsunami.power.Zones;
import com.tsunami.server.ModRules;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Every elemental shot: the monsters' bolts and globs, the bosses' meteors and orbs, the turrets' energy
 * and the players' powers. The server decides what it hits; the client draws a glowing ball of the
 * element ({@link #size()} blocks wide) with its trail.
 */
public class ElementBolt extends ThrowableProjectile {
    /** A straight bolt (water, void). */
    public static final int BOLT = 0;
    /** A heavy glob that falls (lava, acid): it splashes where it lands. */
    public static final int GLOB = 1;
    /** A falling meteor: it blows up in a ring of fire. */
    public static final int METEOR = 2;
    /** An orb that bends towards its target. */
    public static final int ORB = 3;
    /** An ice shard. */
    public static final int SHARD = 4;
    /** A turret's energy shot (it hurts only the elementals). */
    public static final int ENERGY = 5;
    /** A spinning gold coin (the Gold King's rain, the gold cannon): every coin gilds who it hits. */
    public static final int COIN = 6;

    private static final ParticleOptions SAND_DUST = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.FALLING_DUST,
            net.minecraft.world.level.block.Blocks.SAND.defaultBlockState());
    private static final ParticleOptions GLITCH_DUST = new net.minecraft.core.particles.DustColorTransitionOptions(0xFF2BD6, 0x1A0026, 1.3F);

    private static final EntityDataAccessor<Integer> DATA_ELEMENT = SynchedEntityData.defineId(ElementBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(ElementBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(ElementBolt.class, EntityDataSerializers.FLOAT);

    private float damage = 4.0F;
    private float splash;
    /** One of many bolts fired together (see {@link #stream()}). */
    private boolean stream;
    private int life = 100;
    private int homing = -1;
    private boolean byPlayer;
    private boolean byTurret;
    /** A weapon's shot (the gold cannon): its own damage type, not a power's. */
    private net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> weapon;

    public ElementBolt(EntityType<? extends ElementBolt> type, Level level) {
        super(type, level);
    }

    /**
     * A shot of {@code owner}, from its eyes (or {@code from}) towards {@code to} at {@code speed} blocks a
     * tick.
     */
    public static ElementBolt shoot(ServerLevel level, Entity owner, Element e, int kind, Vec3 from, Vec3 to, float speed, float damage,
            float size) {
        ElementBolt b = new ElementBolt(ModEntities.ELEMENT_BOLT, level);
        b.setOwner(owner);
        b.setPos(from.x, from.y, from.z);
        b.entityData.set(DATA_ELEMENT, e == null ? -1 : e.ordinal());
        b.entityData.set(DATA_KIND, kind);
        b.entityData.set(DATA_SIZE, size);
        b.damage = damage;
        b.byPlayer = owner instanceof Player;
        b.byTurret = owner instanceof Turret;
        Vec3 dir = to.subtract(from);
        if (kind == GLOB || kind == METEOR) {
            // a lob: fly time from the distance, enough height to land on the target
            double flat = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
            double t = Math.max(8.0, flat / speed);
            double g = b.getDefaultGravity();
            double vy = (dir.y + 0.5 * g * t * t) / t;
            b.setDeltaMovement(dir.x / t, vy, dir.z / t);
        } else {
            b.setDeltaMovement(dir.normalize().scale(speed));
        }
        level.addFreshEntity(b);
        return b;
    }

    public ElementBolt splash(float radius) {
        this.splash = radius;
        return this;
    }

    /** A bolt of a torrent: every bolt that hits counts, not only the first of the half second. */
    public ElementBolt stream() {
        this.stream = true;
        return this;
    }

    public ElementBolt homing(Entity target) {
        this.homing = target == null ? -1 : target.getId();
        return this;
    }

    public ElementBolt life(int ticks) {
        this.life = ticks;
        return this;
    }

    /** The shot of a weapon: it hurts with this damage type (a boss feels it all, unlike the powers). */
    public ElementBolt weapon(net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> type) {
        this.weapon = type;
        return this;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ELEMENT, 0);
        builder.define(DATA_KIND, BOLT);
        builder.define(DATA_SIZE, 0.5F);
    }

    public Element element() {
        return Element.byIndex(this.entityData.get(DATA_ELEMENT));
    }

    public int kind() {
        return this.entityData.get(DATA_KIND);
    }

    public float size() {
        return this.entityData.get(DATA_SIZE);
    }

    @Override
    protected double getDefaultGravity() {
        int k = this.kind();
        return k == GLOB ? 0.045 : k == METEOR ? 0.06 : k == COIN ? 0.012 : 0.0;
    }

    @Override
    protected float getAirDrag() {
        return 1.0F;
    }

    @Override
    public void tick() {
        super.tick();
        Level lvl = this.level();
        if (lvl.isClientSide()) {
            this.trail();
            return;
        }
        if (this.tickCount > this.life) {
            this.discard();
            return;
        }
        if (this.homing >= 0 && this.kind() == ORB) {
            Entity t = lvl.getEntity(this.homing);
            if (t != null && t.isAlive()) {
                Vec3 want = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(this.position()).normalize();
                Vec3 v = this.getDeltaMovement();
                double speed = v.length();
                this.setDeltaMovement(v.normalize().scale(0.86).add(want.scale(0.14)).normalize().scale(speed));
            }
        }
    }

    private void trail() {
        Element e = this.element();
        int colour = this.kind() == ENERGY ? 0x6FF6FF : e == null ? 0xFFFFFF : e.colour;
        float size = this.size();
        Level lvl = this.level();
        int n = size > 1.5F ? 4 : 2;
        for (int i = 0; i < n; i++) {
            double ox = (this.random.nextDouble() - 0.5) * size;
            double oy = (this.random.nextDouble() - 0.5) * size;
            double oz = (this.random.nextDouble() - 0.5) * size;
            lvl.addParticle(new DustParticleOptions(colour, Math.min(4.0F, 0.8F + size)), this.getX() + ox, this.getY() + oy, this.getZ() + oz, 0, 0, 0);
        }
        ParticleOptions extra = extraParticle(e, this.kind());
        if (extra != null && this.tickCount % 2 == 0) {
            lvl.addParticle(extra, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
        }
    }

    private static ParticleOptions extraParticle(Element e, int kind) {
        if (kind == ENERGY) {
            return ParticleTypes.ELECTRIC_SPARK;
        }
        if (kind == SHARD) {
            return ParticleTypes.SNOWFLAKE;
        }
        if (kind == COIN) {
            return ParticleTypes.WAX_ON;
        }
        if (e == null) {
            return null;
        }
        return switch (e) {
            case ACQUA -> ParticleTypes.SPLASH;
            case LAVA -> kind == METEOR ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME;
            case ACIDO -> ParticleTypes.ITEM_SLIME;
            case NATURA -> ParticleTypes.HAPPY_VILLAGER;
            case VUOTO -> ParticleTypes.REVERSE_PORTAL;
            case TEMPESTA -> ParticleTypes.ELECTRIC_SPARK;
            case SABBIA -> SAND_DUST;
            case ORO -> ParticleTypes.WAX_ON;
            case GLITCH -> GLITCH_DUST;
        };
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (!super.canHitEntity(target) || !(target instanceof LivingEntity living) || !living.isAlive()) {
            return false;
        }
        return canHurt(this.getOwner(), living, this.byPlayer, this.byTurret);
    }

    /** The monsters hurt the players (and their turrets do not care), the players and the turrets hurt the monsters. */
    public static boolean canHurt(Entity owner, Entity target, boolean byPlayer, boolean byTurret) {
        if (target == owner) {
            return false;
        }
        if (target instanceof Player p && (p.isSpectator() || p.isCreative() && !byPlayer)) {
            return false;
        }
        if (byPlayer || byTurret) {
            return !(target instanceof Player) && !(target instanceof Turret) && !(target instanceof Reactor);
        }
        // a monster's shot: never another creature of the tsunamis
        return !(target instanceof Elemental) && !(target instanceof Turret) && !(target instanceof Reactor);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (this.level() instanceof ServerLevel level && hit.getEntity() instanceof LivingEntity living) {
            if (this.stream) {
                // only the direct hit: its own splash right after stays inside the half second and adds nothing
                living.damageCooldownTime = 0;
            }
            this.hurt(level, living, this.damage);
        }
    }

    private void hurt(ServerLevel level, LivingEntity living, float amount) {
        Element e = this.element();
        Entity owner = this.getOwner();
        DamageSource source;
        float k = 1.0F;
        if (this.byTurret) {
            source = level.damageSources().source(ModDamage.TURRET, owner);
            if (living instanceof ElementalBoss) {
                k = Turret.BOSS_SHARE;
            }
            if (com.tsunami.bunker.Boosts.battery(level.getServer())) {
                // the laser battery of floor 5
                k *= 2.0F;
            }
        } else if (this.byPlayer) {
            source = level.damageSources().source(this.weapon != null ? this.weapon : ModDamage.POWER, this, owner);
            Element target = Elemental.of(living);
            if (target != null) {
                k = target.hitBy(e);
            }
            if (this.weapon == null) {
                // the arcane amplifier of floor 4
                k *= com.tsunami.bunker.Boosts.powerDamage(level.getServer());
            }
        } else {
            source = owner == null ? level.damageSources().source(ModDamage.FURY) : level.damageSources().source(ModDamage.ELEMENTAL, this, owner);
        }
        if (this.weapon == ModDamage.CANNON) {
            // a stream of coins: every coin counts (the usual half second after a hit would swallow two in three)
            living.damageCooldownTime = 0;
        }
        boolean hurt = living.hurtServer(level, source, amount * k);
        if (Tsunami.DEBUG) {
            Tsunami.LOG.info("[bolt] {} of {} hurts {} for {}: {} ({} left)", this.kind(), e, living.getType().toShortString(), amount * k, hurt,
                    living.getHealth());
        }
        if (hurt) {
            effects(level, living, e, this.kind(), this.position(), owner);
        }
    }

    /** What an elemental hit does besides the damage. */
    public static void effects(ServerLevel level, LivingEntity living, Element e, int kind, Vec3 from) {
        effects(level, living, e, kind, from, null);
    }

    /** What an elemental hit does besides the damage; {@code by} is who threw it (the gold statues shatter in its name). */
    public static void effects(ServerLevel level, LivingEntity living, Element e, int kind, Vec3 from, Entity by) {
        if (kind == COIN) {
            // a statue made by a player's coins shatters at the end
            com.tsunami.power.Gild.add(level, living, by, 1, by instanceof Player ? 80 : 50, by instanceof Player ? 12.0F : 0.0F);
            return;
        }
        if (kind == SHARD) {
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
            living.setTicksFrozen(Math.min(living.getTicksRequiredToFreeze() + 40, living.getTicksFrozen() + 80));
            return;
        }
        if (e == null || kind == ENERGY) {
            return;
        }
        switch (e) {
            case ACQUA -> {
                living.clearFire();
                Vec3 push = living.position().subtract(from);
                push = new Vec3(push.x, 0, push.z);
                if (push.lengthSqr() > 1.0E-4) {
                    push = push.normalize().scale(0.6);
                    living.push(push.x, 0.25, push.z);
                    living.needsSync = true;
                }
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0));
            }
            case LAVA -> living.igniteForSeconds(4.0F);
            case ACIDO -> living.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
            case NATURA -> living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 2));
            case VUOTO -> {
                living.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                living.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 16, 0));
            }
            case TEMPESTA -> com.tsunami.power.Storm.shock(living, 1.0F);
            case SABBIA -> {
                living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0));
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1));
            }
            case ORO -> com.tsunami.power.Gild.add(level, living, by, 1, by instanceof Player ? 80 : 50, by instanceof Player ? 12.0F : 0.0F);
            case GLITCH -> {
                living.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0));
                if (level.getRandom().nextFloat() < 0.3F) {
                    glitchHop(level, living, 2.5 + level.getRandom().nextDouble() * 2.5);
                }
            }
        }
    }

    /** The glitch throws a creature a few blocks away, in a flicker (it never lands inside a block). */
    public static boolean glitchHop(ServerLevel level, LivingEntity living, double distance) {
        Vec3 from = living.position();
        for (int i = 0; i < 8; i++) {
            double a = level.getRandom().nextDouble() * Math.PI * 2.0;
            double x = from.x + Math.cos(a) * distance;
            double z = from.z + Math.sin(a) * distance;
            if (com.tsunami.bunker.Bunker.onPlatform(level, x, z, 0.5) != com.tsunami.bunker.Bunker.onPlatform(level, from.x, from.z, 0.5)) {
                continue; // never into the bunker from outside, nor out of it
            }
            if (living.randomTeleport(x, from.y + 1.0, z, false, state -> false)) {
                com.tsunami.util.Fx.show(level, com.tsunami.util.Fx.GLITCH_PUFF, living, Element.GLITCH, from.x, from.y, from.z, living.getBbWidth(),
                        living.getBbHeight(), 0, 0.0F);
                com.tsunami.util.Fx.show(level, com.tsunami.util.Fx.GLITCH_PUFF, living, Element.GLITCH, living.getX(), living.getY(), living.getZ(),
                        living.getBbWidth(), living.getBbHeight(), 0, 0.0F);
                level.playSound(null, from.x, from.y, from.z, com.tsunami.ModSounds.GLITCH, SoundSource.HOSTILE, 0.9F, 0.8F + level.getRandom().nextFloat() * 0.6F);
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        Element e = this.element();
        Vec3 at = result.getLocation();
        int kind = this.kind();
        if (Tsunami.DEBUG) {
            Tsunami.LOG.info("[bolt] {} of {} after {} ticks hits {} at {}", kind, e, this.tickCount, result instanceof EntityHitResult eh
                    ? eh.getEntity().getType().toShortString() : result.getType(), at);
        }
        if (kind == METEOR) {
            // a player's meteor says its own ring (the splash), the bosses' the old one
            Zones.fireRing(level, this.getOwner(), at, this.splash > 0.0F ? this.splash : 6.0F, this.splash > 0.0F ? this.damage * 0.75F : 7.0F,
                    this.byPlayer);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0F, 0.7F);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 30, 1.5, 0.5, 1.5, 0.2);
        } else if (this.splash > 0.0F) {
            this.splashAt(level, at);
        }
        if (result.getType() == HitResult.Type.BLOCK && result instanceof BlockHitResult bh) {
            this.mark(level, bh.getBlockPos().relative(bh.getDirection()), e, kind);
        }
        burst(level, at, e, kind);
        this.discard();
    }

    private void splashAt(ServerLevel level, Vec3 at) {
        float r = this.splash;
        if (this.byPlayer && !this.byTurret && this.weapon == null) {
            // the arcane amplifier of floor 4
            r *= com.tsunami.bunker.Boosts.powerRadius(level.getServer());
        }
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r));
        Entity owner = this.getOwner();
        for (LivingEntity living : near) {
            if (living.distanceToSqr(at) <= r * r && canHurt(owner, living, this.byPlayer, this.byTurret)) {
                float falloff = 1.0F - 0.5F * (float) (Math.sqrt(living.distanceToSqr(at)) / r);
                this.hurt(level, living, this.damage * 0.6F * falloff);
            }
        }
    }

    /** What a glob leaves where it lands (only if the destruction rule is on, never on the bunker). */
    private void mark(ServerLevel level, BlockPos pos, Element e, int kind) {
        if (e == null || this.byTurret || !ModRules.on(level.getServer(), ModRules.DESTRUCTION) || kind != GLOB && kind != METEOR) {
            return;
        }
        TsunamiData d = TsunamiData.get(level.getServer());
        if (Bunker.protects(d, pos) || !level.getBlockState(pos).isAir()) {
            return;
        }
        BlockState state = switch (e) {
            case LAVA -> ModBlocks.EMBERS.defaultBlockState();
            case ACIDO -> ModBlocks.ACID_PUDDLE.defaultBlockState();
            default -> null;
        };
        if (state != null && state.canSurvive(level, pos) && this.random.nextFloat() < 0.6F) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
        }
    }

    public static void burst(ServerLevel level, Vec3 at, Element e, int kind) {
        int colour = kind == ENERGY ? 0x6FF6FF : e == null ? 0xFFFFFF : e.colour;
        level.sendParticles(new DustParticleOptions(colour, 2.0F), at.x, at.y, at.z, 16, 0.4, 0.4, 0.4, 0.0);
        ParticleOptions extra = extraParticle(e, kind);
        if (extra != null) {
            level.sendParticles(extra, at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.05);
        }
        if (e == Element.ACQUA) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 0.8F, 1.3F);
        } else if (e == Element.LAVA) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 1.0F, 1.0F);
        } else if (kind == SHARD) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.6F, 1.6F);
        } else if (kind == COIN) {
            level.playSound(null, at.x, at.y, at.z, com.tsunami.ModSounds.COIN, SoundSource.HOSTILE, 0.5F, 0.8F + level.getRandom().nextFloat() * 0.5F);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }
}
