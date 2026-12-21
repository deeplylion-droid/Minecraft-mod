package com.claudetto.body;

import com.claudetto.Claudetto;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Predicate;

/**
 * The body of the bot: what his "keys" are this tick, where he looks, and the one task he is doing.
 * The brain only starts tasks (follow, gather, fight...); everything fast happens here, 20 times a second.
 */
public final class Body {
    /** Movement keys of this tick, reset at the start of every tick. */
    public float forward, strafe;
    public boolean jump, sprint, sneak;

    final Walker walker = new Walker();
    private @Nullable Task task;
    /** The task he was doing before a fight started by itself (it goes on after the fight). */
    private @Nullable Task paused;
    private final Deque<String> reports = new ArrayDeque<>();
    private int idleTicks;
    private int equipCheck;
    private @Nullable Vec3 idleLook;

    public void tick(ServerPlayer p) {
        forward = 0;
        strafe = 0;
        jump = false;
        sprint = false;
        sneak = false;
        if (--equipCheck <= 0) {
            equipCheck = 40;
            wearBestArmor(p);
        }
        defend(p);
        Task t = task;
        if (Claudetto.DEBUG && t != null && p.tickCount % 40 == 0) {
            Claudetto.LOG.info("[task] {} at {} {} {}", t.describe(), String.format("%.1f", p.getX()), String.format("%.1f", p.getY()), String.format("%.1f", p.getZ()));
        }
        if (t != null) {
            idleTicks = 0;
            Task.Status status = t.tick(this, p);
            if (status != Task.Status.RUNNING && task == t) {
                task = null;
                String outcome = t.outcome();
                if (outcome != null && !outcome.isBlank()) report(outcome);
                if (paused != null) {
                    task = paused;
                    paused = null;
                    walker.clear();
                } else if (!next.isEmpty()) {
                    // The next thing asked in the same answer; after a failure the rest makes no sense
                    if (status == Task.Status.FAILED) {
                        report("Non faccio il resto (" + String.join(", ", next.stream().map(Task::describe).toList()) + "): prima non è andata.");
                        next.clear();
                    } else {
                        task = next.poll();
                        walker.clear();
                    }
                }
            }
        } else {
            idle(p);
        }
        // Always float in water like a player holding space, unless a task decided where to go
        if (p.isInWater() && p.getAirSupply() < p.getMaxAirSupply() - 20) jump = true;
        p.xxa = strafe;
        p.zza = forward;
        p.setJumping(jump);
        p.setSprinting(sprint && forward > 0.5f && p.getFoodData().getFoodLevel() > 6 && !p.isUsingItem());
        p.setShiftKeyDown(sneak);
    }

    /** With nothing to do he looks at the nearest player, now and then somewhere else. */
    private void idle(ServerPlayer p) {
        idleTicks++;
        // getNearestPlayer(p, 12) would find himself (distance 0): until 1.0.1 he stared to the east instead of at the players
        Player near = p.level().getNearestPlayer(p.getX(), p.getY(), p.getZ(), 12, e -> e != p && !e.isSpectator());
        if (near != null && idleTicks % 200 < 150) {
            look(p, near.getEyePosition(), 12f);
        } else {
            if (idleLook == null || idleTicks % 80 == 0) {
                float yaw = p.getYRot() + (p.getRandom().nextFloat() - 0.5f) * 120f;
                idleLook = p.getEyePosition().add(Vec3.directionFromRotation((p.getRandom().nextFloat() - 0.6f) * 30f, yaw).scale(6));
            }
            look(p, idleLook, 6f);
        }
    }

    /** A reflex the brain is too slow for: a monster hits him, he hits back (and then goes on with his task). */
    private void defend(ServerPlayer p) {
        LivingEntity attacker = p.getLastHurtByMob();
        if (attacker == null || !attacker.isAlive() || !(attacker instanceof Enemy)) return;
        if (p.tickCount - p.getLastHurtByMobTimestamp() > 40 || p.distanceTo(attacker) > 10) return;
        if (task instanceof FightTask fight && fight.isAgainst(attacker)) return;
        if (task instanceof FightTask) return;
        String name = attacker.getName().getString();
        interrupt(FightTask.entity(attacker, name, 0));
        report("Mi ha attaccato " + name + ": mi difendo.");
    }

    // ---- tasks

    /** Starts a task now and keeps the current one to go on with afterwards. */
    public void interrupt(Task now) {
        Task old = task;
        if (old != null && !(old instanceof FightTask)) paused = old;
        walker.clear();
        task = now;
    }

    /** Tasks asked in the same answer of the brain, done one after the other (craft, then give). */
    private final java.util.ArrayDeque<Task> next = new java.util.ArrayDeque<>();

    /** After the current task (or now, if he is doing nothing). */
    public void then(Task newTask) {
        if (task == null && paused == null) {
            start(newTask);
            return;
        }
        next.add(newTask);
    }

    public void start(Task newTask) {
        paused = null;
        next.clear();
        Task old = task;
        if (old != null) old.stop(this);
        walker.clear();
        task = newTask;
    }

    public void stop() {
        paused = null;
        next.clear();
        Task old = task;
        task = null;
        if (old != null) old.stop(this);
        walker.clear();
    }

    public @Nullable Task task() {
        return task;
    }

    public void onRespawn(ServerPlayer p) {
        stop();
        report("Sono morto e sono rinato al punto di rinascita.");
    }

    public void report(String text) {
        synchronized (reports) {
            reports.add(text);
            while (reports.size() > 20) reports.poll();
        }
        Claudetto.LOG.info("[body] {}", text);
    }

    /** What happened to his tasks since the last call (for the brain). */
    public List<String> takeReports() {
        synchronized (reports) {
            List<String> out = new ArrayList<>(reports);
            reports.clear();
            return out;
        }
    }

    // ---- looking

    /** Turns the head (and the body with it) towards a point, at most {@code maxStep} degrees per tick. */
    public void look(ServerPlayer p, Vec3 target, float maxStep) {
        Vec3 eye = p.getEyePosition();
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) (-(Mth.atan2(dy, horizontal) * Mth.RAD_TO_DEG));
        float newYaw = approachDegrees(p.getYRot(), yaw, maxStep);
        float newPitch = Mth.clamp(approachDegrees(p.getXRot(), pitch, maxStep), -90f, 90f);
        p.setYRot(newYaw);
        p.setXRot(newPitch);
        p.setYHeadRot(newYaw);
    }

    public void lookAt(ServerPlayer p, Entity e, float maxStep) {
        look(p, e.getEyePosition(), maxStep);
    }

    /** Degrees between where he looks and the direction of the point (0 = straight at it). */
    public static float angleTo(ServerPlayer p, Vec3 target) {
        Vec3 eye = p.getEyePosition();
        float yaw = (float) (Mth.atan2(target.z - eye.z, target.x - eye.x) * Mth.RAD_TO_DEG) - 90f;
        return Math.abs(Mth.wrapDegrees(yaw - p.getYRot()));
    }

    private static float approachDegrees(float current, float target, float maxStep) {
        float delta = Mth.wrapDegrees(target - current);
        return current + Mth.clamp(delta, -maxStep, maxStep);
    }

    // ---- inventory

    /** Puts the first stack that matches in the main hand (moving it to the hotbar if needed). */
    public static boolean hold(ServerPlayer p, Predicate<ItemStack> what) {
        Inventory inv = p.getInventory();
        if (what.test(inv.getSelectedItem())) return true;
        for (int i = 0; i < 9; i++) {
            if (what.test(inv.getItem(i))) {
                inv.setSelectedSlot(i);
                return true;
            }
        }
        for (int i = 9; i < 36; i++) {
            if (what.test(inv.getItem(i))) {
                int slot = inv.getSelectedSlot();
                ItemStack inHand = inv.getItem(slot);
                inv.setItem(slot, inv.getItem(i));
                inv.setItem(i, inHand);
                return true;
            }
        }
        return false;
    }

    /** Holds the stack with the highest score (or keeps the hand as it is if nothing scores above 0). */
    public static void holdBest(ServerPlayer p, java.util.function.ToDoubleFunction<ItemStack> score) {
        Inventory inv = p.getInventory();
        int best = -1;
        double bestScore = score.applyAsDouble(inv.getSelectedItem());
        for (int i = 0; i < 36; i++) {
            double s = score.applyAsDouble(inv.getItem(i));
            if (s > bestScore + 1e-6) {
                bestScore = s;
                best = i;
            }
        }
        if (best >= 0) {
            ItemStack stack = inv.getItem(best);
            hold(p, s -> s == stack);
        }
    }

    public static int count(ServerPlayer p, Predicate<ItemStack> what) {
        Inventory inv = p.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && what.test(s)) n += s.getCount();
        }
        return n;
    }

    /** Wears any armour piece in his bag that is better than what he has on. */
    public static void wearBestArmor(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inv.getItem(i);
            Equippable eq = stack.get(DataComponents.EQUIPPABLE);
            if (eq == null) continue;
            EquipmentSlot slot = eq.slot();
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            ItemStack worn = p.getItemBySlot(slot);
            if (armorScore(p, stack, slot) > armorScore(p, worn, slot) + 0.01) {
                p.setItemSlot(slot, stack.copy());
                inv.setItem(i, worn.copy());
            }
        }
    }

    private static double armorScore(LivingEntity who, ItemStack stack, EquipmentSlot slot) {
        if (stack.isEmpty()) return 0;
        double[] total = {0};
        stack.forEachModifier(slot, (attribute, modifier) -> {
            if (attribute.is(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)
                    || attribute.is(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS)) {
                total[0] += modifier.amount();
            }
        });
        return total[0] + 0.001;
    }

    /** Swings the main hand: other players see the arm move. */
    public static void swing(ServerPlayer p) {
        p.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
    }

    public static double distanceToBlock(ServerPlayer p, BlockPos pos) {
        return p.getEyePosition().distanceTo(Vec3.atCenterOf(pos));
    }
}
