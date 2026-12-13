package com.poliziotti.entity;

import com.poliziotti.ModSounds;
import com.poliziotti.Poliziotti;
import com.poliziotti.util.Fx;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfVariants;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;

/**
 * The K9: a black police dog with a blue collar and a vest. It follows its cop, goes for any crook on the run
 * and pins it down (the crook is stunned while the dog holds it), and it sniffs out the crooks still disguised
 * as villagers: it barks at them. It cannot be hurt.
 */
public class PoliceDog extends Wolf {
    /** How far it smells a disguised crook. */
    public static final double SNIFF = 10.0;
    /** How far from its cop it chases crooks on its own. */
    public static final double CHASE = 24.0;
    /**
     * Faster while it chases a crook on the run (+40%): a wolf (speed 0.3) is slower than a running crook
     * (0.34), and a mob covers about 2.2 x speed^2 blocks a tick, so 0.42 is 7.8 blocks a second against 5.1.
     */
    public static final double CHASE_BOOST = 0.4;
    private static final Identifier CHASE_SPEED = Poliziotti.id("k9_chase");
    /** How far it sees a crook to go for, and keeps after it (a wolf: 16). */
    public static final double FOLLOW = 32.0;
    /** How far from its cop it can be: further than this it comes back (a dog holding a crook: {@link #LEASH_HUNTING}). */
    public static final double LEASH = 40.0;
    public static final double LEASH_HUNTING = 80.0;

    public static AttributeSupplier.Builder createAttributes() {
        return Wolf.createAttributes().add(Attributes.FOLLOW_RANGE, FOLLOW);
    }

    private final Map<UUID, Long> sniffed = new HashMap<>();

    public PoliceDog(EntityType<? extends PoliceDog> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Crook.class, 10, true, false,
                (target, level) -> target instanceof Crook c && c.isOnTheRun() && this.nearOwner(c)));
    }

    private boolean nearOwner(LivingEntity e) {
        LivingEntity owner = this.getOwner();
        return owner == null || owner.distanceToSqr(e) < CHASE * CHASE;
    }

    /** Made for a cop: tame, black, blue collar. */
    public void setUp(ServerLevel level, Player cop) {
        this.tame(cop);
        level.registryAccess().lookup(Registries.WOLF_VARIANT).flatMap(r -> r.get(WolfVariants.BLACK))
                .ifPresent(v -> this.setComponent(DataComponents.WOLF_VARIANT, v));
        this.setComponent(DataComponents.WOLF_COLLAR, DyeColor.BLUE);
        this.setCustomName(net.minecraft.network.chat.Component.translatable("poliziotti.pet.dog"));
        this.setPersistenceRequired();
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return target instanceof Crook c && !c.isCaught();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, damage);
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.getTarget() instanceof Crook c && (c.isCaught() || !c.isAlive())) {
            this.setTarget(null);
        }
        AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        boolean chasing = this.getTarget() instanceof Crook c && c.isOnTheRun();
        if (speed != null && chasing != speed.hasModifier(CHASE_SPEED)) {
            if (chasing) {
                speed.addTransientModifier(new AttributeModifier(CHASE_SPEED, CHASE_BOOST, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            } else {
                speed.removeModifier(CHASE_SPEED);
            }
        }
        if (this.tickCount % 20 == 0 && !this.isInSittingPose()) {
            this.sniff(level);
        }
        // never too far from its cop, but a crook it is after (or holding down) is not dropped half way: the cop
        // is coming (the first version came back at 40 blocks, and the crook got up and ran)
        LivingEntity owner = this.getOwner();
        boolean hunting = this.getTarget() instanceof Crook c && !c.isCaught();
        double leash = hunting ? LEASH_HUNTING : LEASH;
        if (owner instanceof ServerPlayer p && p.level() == level && this.distanceToSqr(p) > leash * leash && !this.isOrderedToSit()) {
            this.setTarget(null);
            this.teleportTo(p.getX(), p.getY(), p.getZ());
        }
    }

    private void sniff(ServerLevel level) {
        long now = level.getGameTime();
        this.sniffed.values().removeIf(t -> now - t > 400);
        for (Crook c : level.getEntitiesOfClass(Crook.class, this.getBoundingBox().inflate(SNIFF), Crook::isDisguised)) {
            if (this.sniffed.containsKey(c.getUUID())) {
                continue;
            }
            this.sniffed.put(c.getUUID(), now);
            this.getLookControl().setLookAt(c, 30, 30);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.DOG_BARK, SoundSource.NEUTRAL, 1.4F, 1.0F);
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, c.getX(), c.getY() + c.getBbHeight() + 0.4, c.getZ(), 4, 0.25, 0.15, 0.25, 0.0);
            Fx.say(this, "poliziotti.say.woof", 3, 50, Fx.STYLE_SHOUT);
            break;
        }
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }
}
