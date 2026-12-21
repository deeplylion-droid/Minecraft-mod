package com.claudetto.body;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * One thing done to a creature (or any entity) nearby, like a player: a right-click on it with what is in the hand
 * (feed, shear, milk, tame, leash, name, ride...), a few hits (left-click: also for the things of the mods that are
 * taken apart by hitting them), or a trade with a villager without the screen: he pays one of its offers with what he
 * has and gets what it sells, the villager gains experience as with a player. A right-click goes through Fabric's
 * {@code UseEntityCallback} first, as for a real player (the server fires it in the packet handler, which a bot never
 * passes), so the mods see it; a hit goes through {@code Player.attack}, where Fabric fires {@code AttackEntityCallback}.
 */
public final class EntityTask implements Task {
    public enum Mode { INTERACT, TRADE, HIT }

    private static final double REACH = 2.8;
    private static final double SEARCH = 24;

    private final Mode mode;
    private final String who;
    private final @Nullable EntityType<?> type;
    private final @Nullable Predicate<ItemStack> item;
    private final String itemName;
    private final int offer, times;
    private final boolean sneak;
    private @Nullable Entity target;
    private int ticks, walkFails, hits, sinceHit;
    private float healthBefore = -1;
    private @Nullable String outcome;

    private EntityTask(Mode mode, String who, @Nullable EntityType<?> type, @Nullable Predicate<ItemStack> item, String itemName, int offer, int times,
                       boolean sneak) {
        this.mode = mode;
        this.who = who;
        this.type = type;
        this.item = item;
        this.itemName = itemName;
        this.offer = offer;
        this.times = times;
        this.sneak = sneak;
    }

    public static EntityTask interact(String who, @Nullable EntityType<?> type, @Nullable Predicate<ItemStack> item, String itemName, boolean sneak) {
        return new EntityTask(Mode.INTERACT, who, type, item, itemName, 0, 1, sneak);
    }

    public static EntityTask trade(String who, @Nullable EntityType<?> type, int offer, int times) {
        return new EntityTask(Mode.TRADE, who, type, null, "", offer, Math.max(1, Math.min(12, times)), false);
    }

    /** {@code times} hits (1-10), each when the arm has charged again (or after a second at most), crouching if asked. */
    public static EntityTask hit(String who, @Nullable EntityType<?> type, @Nullable Predicate<ItemStack> item, String itemName, int times, boolean sneak) {
        return new EntityTask(Mode.HIT, who, type, item, itemName, 0, Math.max(1, Math.min(10, times)), sneak);
    }

    @Override
    public Status tick(Body b, ServerPlayer p) {
        ServerLevel level = (ServerLevel) p.level();
        if (++ticks > 20 * 60) return fail("Ci sto mettendo troppo: mi fermo.");
        if (target == null || !target.isAlive() || target.isRemoved()) {
            if (mode == Mode.HIT && hits > 0) {
                outcome = "Ho colpito " + (target != null ? target.getName().getString() : who) + " " + hits + (hits == 1 ? " volta" : " volte")
                        + (target instanceof LivingEntity && !(target instanceof net.minecraft.world.entity.decoration.ArmorStand) ? ": è morto." : ": non c'è più (si è rotto o smontato).");
                return Status.DONE;
            }
            target = find(level, p);
            if (target == null) return fail("Non vedo " + who + " qui vicino (fino a " + (int) SEARCH + " blocchi).");
        }
        Entity t = target;
        if (sneak) b.sneak = true;
        // As far as a player reaches: from the eyes to the nearest point of the creature (big ones too)
        double reach = Math.sqrt(t.getBoundingBox().distanceToSqr(p.getEyePosition()));
        if (reach > REACH || !p.hasLineOfSight(t)) {
            Status s = b.walker.walk(b, p, t.blockPosition(), 1);
            if (s == Status.FAILED) {
                b.walker.clear();
                if (++walkFails > 3) return fail("Non riesco ad arrivare da " + t.getName().getString() + ".");
            }
            if (reach > REACH + 0.4) return Status.RUNNING;
        }
        b.walker.clear();
        Vec3 at = t.position().add(0, t.getBbHeight() * 0.6, 0);
        b.look(p, at, 40f);
        if (Body.angleTo(p, at) > 25) return Status.RUNNING;
        return switch (mode) {
            case INTERACT -> interact(b, p, level, t);
            case TRADE -> trade(p, level, t);
            case HIT -> hit(b, p, t);
        };
    }

    private Status hit(Body b, ServerPlayer p, Entity t) {
        ItemStack before = p.getMainHandItem();
        if (item != null && !Body.hold(p, item)) return fail("Non ho " + itemName + ".");
        // A weapon just taken in the hand counts from the next tick: vanilla gives its attack damage (and starts
        // the charge again) in the player's tick, so a hit in the same tick would be a punch
        if (p.getMainHandItem() != before) {
            sinceHit = 0;
            return Status.RUNNING;
        }
        if (healthBefore < 0 && t instanceof LivingEntity l) healthBefore = l.getHealth();
        // The arm charges fully before each hit, like a player who does not spam the click (at most three seconds,
        // for the slowest axes; a weapon just taken in the hand starts uncharged). An armor stand breaks only with
        // two hits within 5 ticks, as a player does with a double click: those are hit at click speed.
        boolean doubleClick = t instanceof net.minecraft.world.entity.decoration.ArmorStand;
        sinceHit++;
        if (doubleClick ? hits > 0 && sinceHit < 2 : sinceHit < 60 && p.getAttackStrengthScale(0.5f) < 0.98f) return Status.RUNNING;
        if (sneak) p.setShiftKeyDown(true);
        if (com.claudetto.Claudetto.DEBUG) {
            com.claudetto.Claudetto.LOG.info("[hit] {} charge {} health {}", t.getName().getString(), String.format("%.2f", p.getAttackStrengthScale(0.5f)),
                    t instanceof LivingEntity l ? String.format("%.2f", l.getHealth()) : "-");
        }
        p.attack(t);
        // As the client's punch packet does after every click: the arm has to charge again
        p.resetAttackStrengthTicker();
        Body.swing(p);
        hits++;
        sinceHit = 0;
        if (t.isRemoved() || !t.isAlive()) {
            outcome = "Ho colpito " + t.getName().getString() + " " + hits + (hits == 1 ? " volta" : " volte")
                    + (t instanceof LivingEntity && !(t instanceof net.minecraft.world.entity.decoration.ArmorStand) ? ": è morto." : ": non c'è più (si è rotto o smontato).");
            return Status.DONE;
        }
        if (hits < times) return Status.RUNNING;
        StringBuilder sb = new StringBuilder("Ho colpito ").append(t.getName().getString()).append(' ').append(hits).append(hits == 1 ? " volta" : " volte");
        if (sneak) sb.append(" (accovacciato)");
        if (t instanceof LivingEntity l) {
            sb.append(": vita ").append(Math.round(l.getHealth() * 10) / 10.0).append('/').append(Math.round(l.getMaxHealth()));
            if (healthBefore >= 0 && l.getHealth() >= healthBefore) sb.append(" (non gli ho fatto niente)");
        }
        outcome = sb.append('.').toString();
        return Status.DONE;
    }

    private Status interact(Body b, ServerPlayer p, ServerLevel level, Entity t) {
        if (item != null) {
            if (!Body.hold(p, item)) return fail("Non ho " + itemName + ".");
        } else if (!p.getMainHandItem().isEmpty() && !Body.hold(p, ItemStack::isEmpty)) {
            Body.hold(p, s -> !(s.getItem() instanceof BlockItem));
        }
        ItemStack before = p.getMainHandItem().copy();
        net.minecraft.world.phys.AABB around = t.getBoundingBox().inflate(1.5);
        java.util.Set<Integer> lying = new java.util.HashSet<>();
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, around)) lying.add(e.getId());
        Vec3 location = new Vec3(0, t.getBbHeight() * 0.6, 0);
        if (sneak) p.setShiftKeyDown(true);
        // First the mods (Fabric fires this in the packet handler of a real player), then vanilla
        InteractionResult r = net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker()
                .interact(p, level, InteractionHand.MAIN_HAND, t, new net.minecraft.world.phys.EntityHitResult(t, location.add(t.position())));
        if (r == InteractionResult.PASS) r = p.interactOn(t, InteractionHand.MAIN_HAND, location);
        Body.swing(p);
        // A villager's screen or a chest boat: nobody sees it, close it
        if (p.containerMenu != p.inventoryMenu) p.closeContainer();
        String name = t.getName().getString();
        if (!r.consumesAction()) {
            outcome = "Ho provato con " + name + (item != null ? " usando " + itemName : " a mano vuota") + ", ma non è successo niente.";
            return Status.DONE;
        }
        StringBuilder sb = new StringBuilder("Fatto con ").append(name);
        if (sneak) sb.append(" (accovacciato)");
        if (!before.isEmpty()) sb.append(" (avevo in mano ").append(before.getCount()).append(' ').append(Things.id(before)).append(')');
        if (p.getVehicle() == t) sb.append(": ci sei salito sopra (con \"fermati\" scendi)");
        if (t instanceof net.minecraft.world.entity.Leashable l && l.isLeashed()) sb.append(": è al guinzaglio");
        // What changed: what he holds now (a bucket of milk...), what fell on the ground (wool...)
        ItemStack after = p.getMainHandItem();
        if (!ItemStack.isSameItem(before, after) || before.getCount() != after.getCount()) {
            sb.append(". In mano adesso ho ").append(after.isEmpty() ? "niente" : after.getCount() + " " + after.getHoverName().getString() + " [" + Things.id(after) + "]");
        }
        java.util.Map<String, Integer> fell = new java.util.LinkedHashMap<>();
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, around)) {
            if (lying.contains(e.getId())) continue;
            ItemStack st = e.getItem();
            fell.merge(st.getHoverName().getString() + " [" + Things.id(st) + "]", st.getCount(), Integer::sum);
        }
        if (!fell.isEmpty()) {
            StringBuilder f = new StringBuilder();
            for (var e : fell.entrySet()) f.append(f.length() > 0 ? ", " : "").append(e.getValue()).append(' ').append(e.getKey());
            sb.append(". È caduto per terra: ").append(f).append(" (con \"raccatta\" lo prendi)");
        }
        outcome = sb.append('.').toString();
        return Status.DONE;
    }

    private Status trade(ServerPlayer p, ServerLevel level, Entity t) {
        if (!(t instanceof AbstractVillager trader)) return fail(t.getName().getString() + " non commercia.");
        if (trader instanceof Villager v && (v.isBaby() || v.getVillagerData().profession().unwrapKey()
                .map(k -> k.identifier().getPath()).filter(j -> !j.equals("none") && !j.equals("nitwit")).isEmpty())) {
            return fail(t.getName().getString() + " non ha un mestiere: non vende niente.");
        }
        MerchantOffers offers = trader.getOffers();
        if (offer < 1 || offer > offers.size()) {
            return fail("L'offerta " + offer + " non c'è: " + t.getName().getString() + " ne ha " + offers.size() + " (guardale con \"creature\").");
        }
        MerchantOffer o = offers.get(offer - 1);
        Inventory inv = p.getInventory();
        int done = 0;
        String lack = null;
        for (int i = 0; i < times; i++) {
            if (o.isOutOfStock()) {
                lack = "l'offerta è esaurita (domani ne ha di nuovo)";
                break;
            }
            ItemStack costA = o.getCostA();
            ItemStack costB = o.getCostB();
            ItemCost a = o.getItemCostA();
            Optional<ItemCost> bCost = o.getItemCostB();
            if (count(inv, a::test) < costA.getCount()) {
                lack = "mi mancano " + (costA.getCount() - count(inv, a::test)) + " " + Things.id(costA);
                break;
            }
            if (bCost.isPresent() && count(inv, bCost.get()::test) < costB.getCount()) {
                lack = "mi mancano " + (costB.getCount() - count(inv, bCost.get()::test)) + " " + Things.id(costB);
                break;
            }
            remove(inv, a::test, costA.getCount());
            bCost.ifPresent(c -> remove(inv, c::test, costB.getCount()));
            ItemStack result = o.assemble();
            if (!inv.add(result) && !result.isEmpty()) {
                ItemEntity drop = new ItemEntity(level, p.getX(), p.getY() + 0.5, p.getZ(), result);
                drop.setPickUpDelay(10);
                level.addFreshEntity(drop);
            }
            trader.setTradingPlayer(p);
            trader.notifyTrade(o);
            trader.setTradingPlayer(null);
            done++;
        }
        if (done > 0) {
            level.broadcastEntityEvent(trader, (byte) 14);
            trader.playSound(trader.getNotifyTradeSound(), 1f, 1f);
            Body.swing(p);
        }
        String what = o.getCostA().getCount() + " " + Things.id(o.getCostA()) + (o.getCostB().isEmpty() ? "" : " + " + o.getCostB().getCount() + " " + Things.id(o.getCostB()))
                + " → " + o.getResult().getCount() + " " + Things.id(o.getResult());
        if (done == 0) return fail("Non ho comprato niente da " + t.getName().getString() + " (" + what + "): " + lack + ".");
        outcome = "Ho comprato " + done + (done == 1 ? " volta" : " volte") + " da " + t.getName().getString() + " (" + what + ")"
                + (lack != null ? ", poi " + lack : "") + ".";
        return Status.DONE;
    }

    private static int count(Inventory inv, Predicate<ItemStack> what) {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && what.test(s)) n += s.getCount();
        }
        return n;
    }

    private static void remove(Inventory inv, Predicate<ItemStack> what, int n) {
        for (int i = 0; i < 36 && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty() || !what.test(s)) continue;
            int take = Math.min(n, s.getCount());
            s.shrink(take);
            n -= take;
        }
    }

    /** The nearest creature that matches: a player's name, a custom name, or a kind (id or Italian word). */
    private @Nullable Entity find(ServerLevel level, ServerPlayer p) {
        String w = who.trim().toLowerCase(Locale.ROOT);
        return level.getEntities(p, p.getBoundingBox().inflate(SEARCH), e -> e.isAlive() && !(e instanceof ItemEntity)
                        && (type != null && e.getType() == type || !w.isEmpty() && e.getName().getString().toLowerCase(Locale.ROOT).contains(w)))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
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
        return switch (mode) {
            case TRADE -> "sto commerciando con " + who + " (offerta " + offer + ")";
            case HIT -> "sto colpendo " + who + " (" + hits + " colpi su " + times + ")";
            case INTERACT -> "sto usando " + (item != null ? itemName : "la mano") + " su " + who;
        };
    }
}
