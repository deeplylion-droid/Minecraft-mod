package com.tsunami.entity;

import com.tsunami.ModSounds;
import com.tsunami.effect.ModEffects;
import com.tsunami.element.Element;
import com.tsunami.net.Net;
import com.tsunami.power.Zones;
import com.tsunami.util.Fx;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * L'Errore, the last boss: a giant made of the world's broken pixels, a halo of error and a jaw that hangs open.
 * It deletes a cube of world round you (a flickering frame warns), makes fake copies of itself that burst at one
 * blow, freezes everybody in a lag and appears behind someone, and copies at random the attacks of the bosses
 * before it. It jumps from place to place in a flicker.
 */
public class ErrorBoss extends ElementalBoss {
    public static final int DELETE = SPECIAL;
    public static final int CLONE = SPECIAL + 1;
    public static final int LAG = SPECIAL + 2;
    public static final int COPY = SPECIAL + 3;
    /** {@code delete}: the frame appears at {@link #DELETE_WARN} and deletes at {@link #DELETE_AT} (the fists close). */
    public static final int DELETE_WARN = 8;
    public static final int DELETE_AT = 24;
    public static final float DELETE_HALF = 3.0F;
    public static final float DELETE_DAMAGE = 16.0F;
    public static final int CLONE_AT = 20;
    public static final int CLONES = 3;
    /** {@code lag}: everybody near frozen for {@link #LAG_TICKS} from {@link #LAG_AT}; it appears behind someone at {@link #LAG_JUMP}. */
    public static final int LAG_AT = 8;
    public static final int LAG_TICKS = 40;
    public static final int LAG_JUMP = 24;
    public static final int COPY_AT = 24;

    private int blink = 180;

    public ErrorBoss(EntityType<? extends ErrorBoss> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1600.0)
                .add(Attributes.ATTACK_DAMAGE, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ARMOR, 16.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 2.0)
                .add(Attributes.FOLLOW_RANGE, 96.0);
    }

    @Override
    public Element element() {
        return Element.GLITCH;
    }

    @Override
    public float baseHealth() {
        return 1600.0F;
    }

    @Override
    public int duration(int action) {
        return switch (action) {
            case ATTACK -> 24;
            case ARRIVE -> ARRIVE_TICKS;
            case DELETE -> 40;
            case CLONE -> 32;
            case LAG -> 36;
            case COPY -> 44;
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
        return 44;
    }

    @Override
    protected int[] specials() {
        return new int[] {DELETE, CLONE, LAG, COPY, DELETE, COPY};
    }

    @Override
    protected boolean canUse(int special, LivingEntity target, double distance) {
        return switch (special) {
            case DELETE -> distance < 36.0;
            case LAG -> distance < 30.0;
            case CLONE -> this.clones().size() < CLONES;
            default -> distance < 40.0;
        };
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = this.getTarget();
        if (--this.blink <= 0 && this.action() == NONE && target != null && !this.isDeadOrDying() && !com.tsunami.power.Gild.isStatue(this)) {
            this.blink = 160 + this.random.nextInt(100);
            double a = this.random.nextDouble() * Math.PI * 2;
            double r = 8.0 + this.random.nextDouble() * 6.0;
            this.jump(level, target.getX() + Math.cos(a) * r, target.getZ() + Math.sin(a) * r);
        }
    }

    /** Gone here, there in a flicker of pixels. */
    private boolean jump(ServerLevel level, double x, double z) {
        Vec3 from = this.position();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        if (this.randomTeleport(x, y + 1.0, z, false, state -> false)) {
            Fx.show(level, Fx.GLITCH_PUFF, this, Element.GLITCH, from.x, from.y, from.z, this.getBbWidth(), this.getBbHeight(), 0, 1.0F);
            Fx.show(level, Fx.GLITCH_PUFF, this, Element.GLITCH, this.getX(), this.getY(), this.getZ(), this.getBbWidth(), this.getBbHeight(), 0, 1.0F);
            level.playSound(null, from.x, from.y, from.z, ModSounds.GLITCH, SoundSource.HOSTILE, 4.0F, 0.6F);
            return true;
        }
        return false;
    }

    @Override
    protected void special(ServerLevel level, int action, int t, LivingEntity target) {
        switch (action) {
            case DELETE -> {
                if (t == DELETE_WARN) {
                    this.playSound(ModSounds.BOSS_SPECIAL[Element.GLITCH.ordinal()], 5.0F, 1.0F);
                    int n = 0;
                    for (LivingEntity p : this.preyNear(36.0)) {
                        if (n++ >= 3) {
                            break;
                        }
                        Vec3 at = p.position();
                        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
                        Zones.add(Zones.Kind.DELETE, level, this, Element.GLITCH, new Vec3(at.x, Math.min(at.y, y), at.z), DELETE_HALF, DELETE_AT - DELETE_WARN,
                                1, DELETE_DAMAGE);
                    }
                }
            }
            case CLONE -> {
                if (t == CLONE_AT) {
                    this.makeClones(level);
                }
            }
            case LAG -> {
                if (t == LAG_AT) {
                    this.playSound(ModSounds.GLITCH_LAG, 5.0F, 1.0F);
                    for (LivingEntity p : this.preyNear(36.0)) {
                        p.addEffect(new MobEffectInstance(ModEffects.LAG, LAG_TICKS, 0, false, false, true));
                        if (p instanceof ServerPlayer sp) {
                            Net.send(sp, Fx.fx(Fx.LAG, sp.getId(), LAG_TICKS, sp.getX(), sp.getY(), sp.getZ(), 0, 0, 0, 1.0F));
                        }
                    }
                }
                if (t == LAG_JUMP) {
                    List<LivingEntity> near = this.preyNear(36.0);
                    if (!near.isEmpty()) {
                        LivingEntity p = near.get(this.random.nextInt(near.size()));
                        Vec3 back = Vec3.directionFromRotation(0.0F, p.getYRot()).scale(-(this.getBbWidth() * 0.5 + 2.5));
                        if (this.jump(level, p.getX() + back.x, p.getZ() + back.z)) {
                            this.faceTowards(p, 180.0F);
                            this.setTarget(p);
                        }
                    }
                }
            }
            case COPY -> {
                if (t == COPY_AT) {
                    this.copy(level, target);
                }
            }
            default -> {
            }
        }
    }

    /** Fake copies of itself round about; it swaps place with one of them, so nobody knows which is which. */
    private void makeClones(ServerLevel level) {
        this.playSound(ModSounds.BOSS_VOICE[Element.GLITCH.ordinal()], 5.0F, 1.3F);
        List<ErrorClone> made = new ArrayList<>();
        for (int i = 0; i < CLONES; i++) {
            ErrorClone c = ModEntities.ERRORE_CLONE.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (c == null) {
                continue;
            }
            double a = Math.PI * 2.0 * i / CLONES + this.random.nextDouble() * 0.6;
            double r = 7.0 + this.random.nextDouble() * 3.0;
            double x = this.getX() + Math.cos(a) * r;
            double z = this.getZ() + Math.sin(a) * r;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
            c.snapTo(x, y, z, this.getYRot(), 0.0F);
            c.yBodyRot = this.getYRot();
            c.setTarget(this.getTarget());
            c.setPersistenceRequired();
            c.addTag(ElementalMob.SIEGE_TAG);
            level.addFreshEntity(c);
            Fx.show(level, Fx.GLITCH_PUFF, c, Element.GLITCH, x, y, z, this.getBbWidth(), this.getBbHeight(), 0, 1.0F);
            made.add(c);
        }
        if (!made.isEmpty()) {
            // swap with one of them
            ErrorClone c = made.get(this.random.nextInt(made.size()));
            Vec3 me = this.position();
            Vec3 it = c.position();
            this.teleportTo(it.x, it.y, it.z);
            c.teleportTo(me.x, me.y, me.z);
        }
    }

    /** One of the attacks of the bosses before it, at random. */
    private void copy(ServerLevel level, LivingEntity target) {
        List<LivingEntity> prey = this.preyNear(40.0);
        if (prey.isEmpty()) {
            return;
        }
        this.playSound(ModSounds.GLITCH, 5.0F, 0.5F);
        Fx.show(level, Fx.GLITCH_PUFF, this, Element.GLITCH, this.getX(), this.getY(), this.getZ(), this.getBbWidth() + 2.0F, this.getBbHeight(), 0, 1.0F);
        int which = this.random.nextInt(6);
        int n = 0;
        for (LivingEntity p : prey) {
            if (n++ >= 4) {
                break;
            }
            Vec3 at = p.position();
            switch (which) {
                // the void god's black hole
                case 0 -> Zones.add(Zones.Kind.BLACK_HOLE, level, this, Element.VUOTO, at, 7.0F, 6, 80, 4.0F);
                // the magma demon's meteors
                case 1 -> ElementBolt.shoot(level, this, Element.LAVA, ElementBolt.METEOR, at.add(0.0, 18.0, 0.0), at, 0.9F, 10.0F, 1.6F);
                // the ancient golem's roots
                case 2 -> Zones.add(Zones.Kind.ROOTS, level, this, Element.NATURA, at, 3.5F, 16, 70, 8.0F);
                // the ice golem's spikes
                case 3 -> Zones.add(Zones.Kind.SPIKES, level, this, Element.ACQUA, at, 3.0F, 16, 1, 10.0F);
                // the storm lord's lightning
                case 4 -> Zones.add(Zones.Kind.STRIKE, level, this, Element.TEMPESTA, at, 3.0F, 16, 1, 12.0F);
                // the gold king's coins
                default -> {
                    for (int i = 0; i < 6; i++) {
                        double a = this.random.nextDouble() * Math.PI * 2.0;
                        double r = this.random.nextDouble() * 3.5;
                        Vec3 to = at.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
                        ElementBolt.shoot(level, this, Element.ORO, ElementBolt.COIN, to.add(0.0, 15.0, 0.0), to, 0.95F, 4.0F, 0.55F).life(80);
                    }
                }
            }
        }
    }

    /** Its fake copies still standing. */
    public List<ErrorClone> clones() {
        return this.level().getEntitiesOfClass(ErrorClone.class, this.getBoundingBox().inflate(48.0));
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            for (ErrorClone c : this.clones()) {
                c.vanish(level);
            }
        }
    }

    @Override
    protected int essence() {
        return 40;
    }
}
