package com.tsunami.entity;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.item.ModItems;
import com.tsunami.power.Zones;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Dio del vuoto, the last boss: black holes from its hands, a beam from its seven eyes that sweeps after
 * you, shades out of the portal in its belly, and it vanishes and comes back somewhere else. It leaves the
 * elemental crown.
 */
public class VoidGod extends ElementalBoss {
    public static final int CAST = SPECIAL;
    public static final int BEAM = SPECIAL + 1;
    public static final int SUMMON = SPECIAL + 2;
    public static final int BEAM_FROM = 16;
    public static final int BEAM_TO = 52;

    /** Where the beam ends now (synced: the clients draw it from the eyes to here). */
    private static final EntityDataAccessor<Vector3fc> DATA_BEAM = SynchedEntityData.defineId(VoidGod.class, EntityDataSerializers.VECTOR3);

    private Vec3 beamEnd;
    private int blink = 200;

    public VoidGod(EntityType<? extends VoidGod> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 780.0)
                .add(Attributes.ATTACK_DAMAGE, 15.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.FOLLOW_RANGE, 96.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BEAM, new Vector3f());
    }

    public Vec3 beamEnd() {
        Vector3fc v = this.entityData.get(DATA_BEAM);
        return new Vec3(v.x(), v.y(), v.z());
    }

    @Override
    public Element element() {
        return Element.VUOTO;
    }

    @Override
    public float baseHealth() {
        return 780.0F;
    }

    @Override
    public int duration(int action) {
        return switch (action) {
            case ATTACK -> 32;
            case ARRIVE -> ARRIVE_TICKS;
            case CAST -> 30;
            case BEAM -> 60;
            case SUMMON -> 40;
            default -> 0;
        };
    }

    @Override
    protected int attackHit() {
        return 12;
    }

    @Override
    public int deathTicks() {
        return 72;
    }

    @Override
    protected int deathThud() {
        // it collapses onto its arms at 2.2 s
        return 44;
    }

    @Override
    protected int[] specials() {
        return new int[] {CAST, BEAM, SUMMON, BEAM};
    }

    @Override
    protected boolean canUse(int special, LivingEntity target, double distance) {
        return switch (special) {
            case BEAM -> distance < 34.0 && this.hasLineOfSight(target);
            case CAST -> distance < 30.0;
            default -> true;
        };
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = this.getTarget();
        if (--this.blink <= 0 && this.action() == NONE && target != null && !this.isDeadOrDying()) {
            this.blink = 220 + this.random.nextInt(160);
            double a = this.random.nextDouble() * Math.PI * 2;
            double r = 9.0 + this.random.nextDouble() * 6.0;
            Vec3 from = this.position();
            Vec3 to = this.groundOutsideBunker(target.getX() + Math.cos(a) * r, target.getZ() + Math.sin(a) * r);
            if (this.randomTeleport(to.x, to.y + 1.0, to.z, false, state -> false)) {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 4.0, from.z, 120, 1.5, 3.0, 1.5, 0.1);
                level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 4.0, this.getZ(), 120, 1.5, 3.0, 1.5, 0.6);
                level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, this.getSoundSource(), 4.0F, 0.4F);
            }
        }
    }

    @Override
    protected void special(ServerLevel level, int action, int t, LivingEntity target) {
        switch (action) {
            case CAST -> {
                if (t == 20 && target != null) {
                    Zones.add(Zones.Kind.BLACK_HOLE, level, this, Element.VUOTO, target.position(), 7.0F, 6, 80, 4.0F);
                    this.playSound(ModSounds.BOSS_SPECIAL[Element.VUOTO.ordinal()], 5.0F, 1.0F);
                }
            }
            case BEAM -> this.beam(level, t, target);
            case SUMMON -> {
                if (t == 24) {
                    this.summon(level, ModEntities.OMBRA_VUOTO, 3, 7);
                    this.playSound(ModSounds.BOSS_VOICE[Element.VUOTO.ordinal()], 5.0F, 0.8F);
                }
            }
            default -> {
            }
        }
    }

    /** The eyes' beam: its end follows the target at a limited speed, it hurts whoever stands on its line. */
    private void beam(ServerLevel level, int t, LivingEntity target) {
        Vec3 eyes = this.headPoint();
        if (t == BEAM_FROM - 6) {
            this.playSound(ModSounds.BOSS_SPECIAL[Element.VUOTO.ordinal()], 5.0F, 1.4F);
            Vec3 start = target != null ? target.position().add(this.forward().scale(-3.0)) : eyes.add(this.forward().scale(12.0));
            this.beamEnd = start;
        }
        if (t < BEAM_FROM || t > BEAM_TO || this.beamEnd == null) {
            if (t == BEAM_TO + 1) {
                this.entityData.set(DATA_BEAM, new Vector3f());
            }
            return;
        }
        if (target != null) {
            Vec3 want = target.position().add(0.0, 0.6, 0.0);
            Vec3 d = want.subtract(this.beamEnd);
            double step = Math.min(d.length(), 0.42);
            if (step > 1.0E-3) {
                this.beamEnd = this.beamEnd.add(d.normalize().scale(step));
            }
        }
        // the beam stops at the first block
        Vec3 dir = this.beamEnd.subtract(eyes);
        Vec3 far = eyes.add(dir.normalize().scale(Math.max(dir.length() + 4.0, 8.0)));
        BlockHitResult hit = level.clip(new ClipContext(eyes, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = hit.getType() == HitResult.Type.MISS ? far : hit.getLocation();
        this.entityData.set(DATA_BEAM, new Vector3f((float) end.x, (float) end.y, (float) end.z));
        if (t % 3 == 0) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, end.x, end.y, end.z, 10, 0.4, 0.4, 0.4, 0.2);
        }
        if (t % 2 != 0) {
            return;
        }
        Vec3 seg = end.subtract(eyes);
        double len2 = seg.lengthSqr();
        for (LivingEntity l : this.preyNear(seg.length() + 2.0)) {
            Vec3 c = l.position().add(0.0, l.getBbHeight() * 0.5, 0.0);
            double k = Math.max(0.0, Math.min(1.0, c.subtract(eyes).dot(seg) / Math.max(1.0E-6, len2)));
            Vec3 nearest = eyes.add(seg.scale(k));
            if (nearest.distanceToSqr(c) < 1.3 * 1.3) {
                if (l.hurtServer(level, level.damageSources().source(ModDamage.ELEMENTAL, this), 3.0F)) {
                    l.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                }
            }
        }
    }

    @Override
    protected void dropReward(ServerLevel level) {
        ItemEntity crown = new ItemEntity(level, this.getX(), this.getY() + 3.0, this.getZ(), new ItemStack(ModItems.CORONA_ELEMENTALE));
        crown.setDeltaMovement(0.0, 0.3, 0.0);
        crown.setUnlimitedLifetime();
        crown.setGlowingTag(true);
        level.addFreshEntity(crown);
    }

    @Override
    protected int essence() {
        return 40;
    }
}
