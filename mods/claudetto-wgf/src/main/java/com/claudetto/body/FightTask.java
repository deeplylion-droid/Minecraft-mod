package com.claudetto.body;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.UUID;

/**
 * Fights like a player: runs close, holds the best weapon, hits when the attack is charged (with a jump now and then
 * for a critical hit) and side-steps. Three ways to choose the target: one entity, the nearest monsters, a kind of mob.
 * With a player as the target it is a joke: it stops after a few hits.
 */
public final class FightTask implements Task {
    private final @Nullable UUID entity;
    private final @Nullable EntityType<?> type;
    private final boolean monsters;
    private final String name;
    private final int wanted;
    private final int maxHits;
    private @Nullable LivingEntity current;
    private int kills, hits, ticks, sinceSeen, fleeing;
    private final Drops drops = new Drops();
    /** Set when the fight is over: first he picks up what the dead dropped, then the task ends with this. */
    private @Nullable Status ending;
    private int endingTicks;
    /** After a kill: a moment to pick up what it dropped before the next one (they run away while hit). */
    private int sweep;
    private @Nullable String outcome;

    private FightTask(@Nullable UUID entity, @Nullable EntityType<?> type, boolean monsters, String name, int wanted, int maxHits) {
        this.entity = entity;
        this.type = type;
        this.monsters = monsters;
        this.name = name;
        this.wanted = Math.max(1, wanted);
        this.maxHits = maxHits;
    }

    public static FightTask entity(Entity e, String name, int maxHits) {
        return new FightTask(e.getUUID(), null, false, name, 1, maxHits);
    }

    public static FightTask monsters(int count) {
        return new FightTask(null, null, true, "i mostri", count, 0);
    }

    public static FightTask kind(EntityType<?> type, String name, int count) {
        return new FightTask(null, type, false, name, count, 0);
    }

    public boolean isAgainst(Entity e) {
        return current == e || (entity != null && entity.equals(e.getUUID()));
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (ending != null) {
            if (++endingTicks > 20 * 6 || (!drops.tick(b, p) && endingTicks > 25)) return ending;
            return Status.RUNNING;
        }
        if (sweep > 0) {
            sweep--;
            if (!drops.tick(b, p) && sweep < 45) sweep = 0;
            return Status.RUNNING;
        }
        if (++ticks > 20 * 90) {
            outcome = "Il combattimento contro " + name + " va avanti da troppo: mi fermo.";
            return Status.DONE;
        }
        if (fleeing > 0) {
            fleeing--;
            if (current != null && current.isAlive()) {
                Vec3 away = p.position().subtract(current.position()).normalize().scale(14).add(p.position());
                b.walker.walk(b, p, BlockPos.containing(away), 2);
                b.sprint = true;
            }
            return fleeing == 0 ? Status.DONE : Status.RUNNING;
        }
        if (current == null || !current.isAlive()) {
            if (current != null && current.isDeadOrDying()) {
                kills++;
                drops.mark(current.position());
                if (kills < wanted && entity == null) {
                    current = null;
                    sweep = 60;
                    return Status.RUNNING;
                }
            }
            if (kills >= wanted || (entity != null && current != null)) {
                return end(Status.DONE, kills > 0 ? "Ho ucciso " + (wanted > 1 ? kills + " " : "") + name + "." : "Ho finito con " + name + ".");
            }
            current = findTarget(level, p);
            sinceSeen = 0;
            if (current == null) {
                return end(kills > 0 ? Status.DONE : Status.FAILED,
                        kills > 0 ? "Ho ucciso " + kills + " " + name + ": non ne vedo altri." : "Non vedo " + name + " qui vicino.");
            }
        }
        LivingEntity t = current;
        if (t.level() != p.level() || p.distanceTo(t) > 40) {
            outcome = name + " è scappato.";
            return Status.FAILED;
        }
        if (t instanceof Player pl && (pl.isCreative() || pl.isSpectator())) {
            outcome = "Non posso colpire " + name + " (è in creativa o spettatore).";
            return Status.FAILED;
        }
        // Too hurt against a monster: run away and let the brain decide
        if (p.getHealth() <= 5f && t instanceof Enemy) {
            outcome = "Ho poca vita (" + (int) Math.ceil(p.getHealth()) + "): scappo da " + name + ".";
            fleeing = 20 * 6;
            return Status.RUNNING;
        }
        ItemStack inHand = p.getMainHandItem();
        holdWeapon(p);
        // A weapon just taken counts from the next tick (see EntityTask.hit)
        boolean swapped = p.getMainHandItem() != inHand;
        AABB box = t.getBoundingBox();
        double reach = p.entityInteractionRange();
        double dist = Math.sqrt(box.distanceToSqr(p.getEyePosition()));
        if (dist > reach - 0.25) {
            Status s = b.walker.walk(b, p, t.blockPosition(), 1);
            if (s == Status.FAILED && ++sinceSeen > 20 * 8) {
                outcome = "Non riesco ad arrivare a " + name + ".";
                return Status.FAILED;
            }
            b.sprint = dist > 5;
            return Status.RUNNING;
        }
        sinceSeen = 0;
        Vec3 aim = new Vec3(t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ());
        b.look(p, aim, 45f);
        b.forward = dist > 2.2 ? 0.6f : 0f;
        b.strafe = (float) Math.sin(ticks * 0.15) * 0.4f;
        float charge = p.getAttackStrengthScale(0.5f);
        // A small jump when almost charged: the hit lands while falling and is critical
        if (charge > 0.75f && charge < 0.85f && p.onGround() && p.getRandom().nextInt(3) == 0) b.jump = true;
        boolean falling = !p.onGround() && p.getDeltaMovement().y < 0;
        if (!swapped && charge >= 0.95f && Body.angleTo(p, aim) < 25 && (falling || p.onGround() || charge >= 1f)) {
            p.attack(t);
            // As the client's punch packet does after every click: the next hit waits for the arm to charge again
            p.resetAttackStrengthTicker();
            Body.swing(p);
            hits++;
            if (maxHits > 0 && hits >= maxHits) {
                outcome = "Ho dato " + hits + (hits == 1 ? " colpo" : " colpi") + " a " + name + ".";
                return Status.DONE;
            }
        }
        return Status.RUNNING;
    }

    private Status end(Status status, String text) {
        outcome = text;
        ending = status;
        endingTicks = 0;
        return Status.RUNNING;
    }

    private @Nullable LivingEntity findTarget(ServerLevel level, ServerPlayer p) {
        if (entity != null) {
            Entity e = level.getEntity(entity);
            return e instanceof LivingEntity le && le.isAlive() ? le : null;
        }
        AABB area = p.getBoundingBox().inflate(20, 8, 20);
        return level.getEntitiesOfClass(LivingEntity.class, area, e -> e != p && e.isAlive() && !(e instanceof Player)
                        && (monsters ? e instanceof Enemy : e.getType() == type))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    private static void holdWeapon(ServerPlayer p) {
        Body.holdBest(p, FightTask::weaponScore);
    }

    static double weaponScore(ItemStack s) {
        if (s.isEmpty()) return 0;
        double[] dmg = {0};
        s.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE)) dmg[0] += modifier.amount();
        });
        return dmg[0];
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "sto combattendo contro " + name + (wanted > 1 ? " (" + kills + "/" + wanted + ")" : "");
    }
}
