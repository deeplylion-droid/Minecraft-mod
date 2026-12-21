package com.claudetto.body;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The item in his hand used in the air, like a right-click that does not aim at a block or a creature: thrown (ender
 * pearls, snowballs, eggs, splash potions), shot (a bow held and let go), drunk or eaten, blown (a goat horn), looked
 * through (a spyglass), or whatever an item of a mod does when it is used. He can turn to a creature or a point first.
 * The use goes through {@code ServerPlayerGameMode.useItem}, where Fabric fires {@code UseItemCallback} for the mods.
 */
public final class UseItemTask implements Task {
    private static final double SEARCH = 48;

    private final Predicate<ItemStack> item;
    private final String itemName;
    private final String who;
    private final @Nullable EntityType<?> type;
    private final @Nullable Vec3 point;
    /** How long to keep it pressed, -1 = what the item wants (a bow: just charged; food: until eaten). */
    private final int holdTicks;
    private final boolean sneak;
    private @Nullable Entity target;
    private int ticks, held;
    private boolean started;
    private @Nullable ItemStack before;
    private Map<String, Integer> inventoryBefore = Map.of();
    private @Nullable String outcome;

    public UseItemTask(Predicate<ItemStack> item, String itemName, String who, @Nullable EntityType<?> type, @Nullable Vec3 point,
                       double seconds, boolean sneak) {
        this.item = item;
        this.itemName = itemName;
        this.who = who == null ? "" : who;
        this.type = type;
        this.point = point;
        this.holdTicks = seconds <= 0 ? -1 : (int) Math.round(Math.min(20, seconds) * 20);
        this.sneak = sneak;
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (++ticks > 20 * 40) {
            if (p.isUsingItem()) p.releaseUsingItem();
            return fail("Ci sto mettendo troppo: mi fermo.");
        }
        if (sneak) b.sneak = true;
        Vec3 aim = aim(level, p);
        if (aim == null && !who.isBlank()) return fail("Non vedo " + who + " qui vicino (fino a " + (int) SEARCH + " blocchi).");
        if (aim != null) {
            b.look(p, aim, 30f);
            if (!started && Body.angleTo(p, aim) > 5 && ticks < 40) return Status.RUNNING;
        }
        if (!started) {
            if (!Body.hold(p, item)) return fail("Non ho " + itemName + ".");
            before = p.getMainHandItem().copy();
            inventoryBefore = inventory(p.getInventory());
            if (sneak) p.setShiftKeyDown(true);
            InteractionResult r = p.gameMode.useItem(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND);
            started = true;
            if (!p.isUsingItem()) {
                if (r.consumesAction()) Body.swing(p);
                return finish(p, r.consumesAction());
            }
            return Status.RUNNING;
        }
        if (p.isUsingItem()) {
            held++;
            int limit = holdTicks >= 0 ? holdTicks : p.getUseItem().getUseDuration(p) > 1000 ? 22 : 100;
            if (held < limit) return Status.RUNNING;
            p.releaseUsingItem();
        }
        return finish(p, true);
    }

    /** Where to look: the creature (a bit above it when it is far, for what flies in an arc) or the point. */
    private @Nullable Vec3 aim(ServerLevel level, ServerPlayer p) {
        if (!who.isBlank()) {
            if (target == null || !target.isAlive() || target.isRemoved()) {
                String w = who.trim().toLowerCase(Locale.ROOT);
                target = level.getEntities(p, p.getBoundingBox().inflate(SEARCH), e -> e.isAlive() && !(e instanceof ItemEntity)
                                && (type != null && e.getType() == type || !w.isEmpty() && e.getName().getString().toLowerCase(Locale.ROOT).contains(w)))
                        .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
            }
            if (target == null) return null;
            Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
            double d = at.distanceTo(p.getEyePosition());
            return d > 6 ? at.add(0, 0.004 * d * d, 0) : at;
        }
        return point;
    }

    private Status finish(ServerPlayer p, boolean worked) {
        String name = before != null && !before.isEmpty() ? before.getHoverName().getString() + " [" + Things.id(before) + "]" : itemName;
        if (!worked) {
            outcome = "Ho provato a usare " + name + " in aria, ma non è successo niente (forse va usato su un blocco con \"usa\" o su una creatura con "
                    + "\"interagisci\").";
            return Status.DONE;
        }
        StringBuilder sb = new StringBuilder("Ho usato ").append(name);
        if (target != null) sb.append(" verso ").append(target.getName().getString());
        else if (point != null) sb.append(" verso ").append((int) Math.floor(point.x)).append(' ').append((int) Math.floor(point.y)).append(' ').append((int) Math.floor(point.z));
        if (held > 0) sb.append(" (tenuto premuto ").append(Math.round(held / 2.0) / 10.0).append(" s)");
        if (sneak) sb.append(" (accovacciato)");
        // What changed in his pockets: what he used up, what he got (a bottle back, a bucket of milk...)
        Map<String, Integer> now = inventory(p.getInventory());
        StringBuilder less = new StringBuilder(), more = new StringBuilder();
        for (var e : inventoryBefore.entrySet()) {
            int d = e.getValue() - now.getOrDefault(e.getKey(), 0);
            if (d > 0) less.append(less.length() > 0 ? ", " : "").append(d).append(' ').append(e.getKey());
        }
        for (var e : now.entrySet()) {
            int d = e.getValue() - inventoryBefore.getOrDefault(e.getKey(), 0);
            if (d > 0) more.append(more.length() > 0 ? ", " : "").append(d).append(' ').append(e.getKey());
        }
        if (less.length() > 0) sb.append(". In meno: ").append(less);
        if (more.length() > 0) sb.append(". In più: ").append(more);
        outcome = sb.append('.').toString();
        return Status.DONE;
    }

    private static Map<String, Integer> inventory(Inventory inv) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) out.merge(Things.id(s), s.getCount(), Integer::sum);
        }
        return out;
    }

    private Status fail(String why) {
        outcome = why;
        return Status.FAILED;
    }

    @Override
    public @Nullable String outcome() {
        return outcome;
    }

    @Override
    public String describe() {
        return "sto usando " + itemName + (who.isBlank() ? "" : " verso " + who) + (held > 0 ? " (lo tengo premuto)" : "");
    }
}
