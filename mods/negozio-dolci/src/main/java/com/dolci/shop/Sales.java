package com.dolci.shop;

import com.dolci.money.Money;
import com.dolci.npc.BubbleStyle;
import com.dolci.npc.Cast;
import com.dolci.npc.Customer;
import com.dolci.npc.Talk;
import com.dolci.registry.ModParticles;
import com.dolci.registry.ModSounds;
import com.dolci.sweet.Effects;
import com.dolci.sweet.Sweet;
import com.dolci.sweet.SweetItem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Selling a sweet: a click on a villager (or a customer) with a sweet in hand. The buyer takes it, pays
 * (the banknotes fly to the seller, who is the only one who can pick them up), eats it, says something, and
 * the sweet's effect starts.
 */
public final class Sales {
    /** When the money flies, when the eating starts and ends, when the effect starts (ticks). */
    public static final int PAY = 5;
    public static final int EAT_START = 14;
    public static final int EAT_END = 36;
    public static final int DONE = 40;
    /** How long the banknotes fly before they reach the seller. */
    private static final int FLIGHT = 14;

    private record Sale(UUID seller, String sellerName, Sweet sweet, int price, long start, ItemStack held, ItemStack before) {
    }

    private static final Map<UUID, Sale> SALES = new HashMap<>();

    /** A banknote in the air towards its seller, and when it lands. */
    private record Flying(ItemEntity item, UUID seller, long landAt) {
    }

    private static final List<Flying> FLYING = new ArrayList<>();

    private Sales() {
    }

    public static boolean busy(LivingEntity entity) {
        return SALES.containsKey(entity.getUUID());
    }

    public static boolean canBuy(LivingEntity entity) {
        return entity instanceof Villager || entity instanceof Customer;
    }

    /**
     * Who buys when the seller clicks the cash register with a sweet in hand. From behind the counter the register
     * (and its sign with the total) stands right between the seller and the customer in front of it, so a click on
     * the customer's face often lands on the register: the sale goes to the buyer in front of it, the customers
     * waiting in line first, then the nearest. Same answer on both sides (the customers' state is synchronised).
     */
    public static @Nullable LivingEntity buyerAt(Level level, BlockPos register, Direction facing) {
        AABB box = new AABB(register).expandTowards(facing.getStepX() * 2.5, 0.0, facing.getStepZ() * 2.5).inflate(0.9, 1.5, 0.9);
        double fx = register.getX() + 0.5 + facing.getStepX();
        double fz = register.getZ() + 0.5 + facing.getStepZ();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && canBuy(e))) {
            boolean waiting = false;
            if (e instanceof Customer c) {
                Customer.State s = c.state();
                if (s != Customer.State.WAIT && s != Customer.State.ARRIVE) {
                    continue;
                }
                waiting = s == Customer.State.WAIT;
            } else if (e.isBaby() || (e instanceof Villager v && v.isTrading())) {
                continue;
            }
            double dx = e.getX() - fx;
            double dz = e.getZ() - fz;
            double score = dx * dx + dz * dz - (waiting ? 100.0 : 0.0);
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    /** A click with a sweet on a buyer, on both sides; true when the click is used up. */
    public static boolean trySell(Player seller, LivingEntity buyer, ItemStack stack) {
        if (!(stack.getItem() instanceof SweetItem item) || !canBuy(buyer) || seller.isSpectator() || !buyer.isAlive()) {
            return false;
        }
        if (buyer.level().isClientSide) {
            return true;
        }
        if (busy(buyer) || Effects.get(buyer) != null || (buyer instanceof Customer c && !c.canBuy())) {
            return true;
        }
        if (buyer instanceof Villager villager && villager.isTrading()) {
            return false;
        }
        Sweet sweet = item.sweet();
        ServerLevel level = (ServerLevel) buyer.level();
        ItemStack one = stack.copyWithCount(1);
        if (!seller.getAbilities().instabuild) {
            stack.shrink(1);
        }
        ItemStack before = buyer.getItemBySlot(EquipmentSlot.MAINHAND).copy();
        buyer.setItemSlot(EquipmentSlot.MAINHAND, one);
        if (buyer instanceof Mob mob) {
            mob.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        }
        Effects.stopWalking(buyer);
        if (buyer instanceof Customer c) {
            c.onSaleStart(seller);
        }
        SALES.put(buyer.getUUID(), new Sale(seller.getUUID(), seller.getName().getString(), sweet, Cast.get().price(sweet),
                level.getGameTime(), one, before));
        level.playSound(null, buyer.getX(), buyer.getY(), buyer.getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F,
                buyer instanceof Customer cu ? cu.getVoicePitch() : 1.0F);
        return true;
    }

    /** Every tick, for every living entity on the server. */
    public static void tick(LivingEntity buyer) {
        if (SALES.isEmpty()) {
            return;
        }
        Sale sale = SALES.get(buyer.getUUID());
        if (sale == null || !(buyer.level() instanceof ServerLevel level)) {
            return;
        }
        if (!buyer.isAlive()) {
            SALES.remove(buyer.getUUID());
            return;
        }
        int t = (int) (level.getGameTime() - sale.start());
        @Nullable Player seller = level.getPlayerByUUID(sale.seller());
        Effects.stopWalking(buyer);
        Vec3 v = buyer.getDeltaMovement();
        buyer.setDeltaMovement(v.x * 0.4, v.y, v.z * 0.4);
        if (seller != null) {
            if (buyer instanceof Villager villager) {
                villager.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(seller, true));
            } else if (buyer instanceof Mob mob) {
                mob.getLookControl().setLookAt(seller, 30.0F, 30.0F);
            }
        }
        if (t == PAY) {
            pay(level, buyer, seller, sale);
        }
        if (t >= EAT_START && t < EAT_END && (t - EAT_START) % 4 == 0) {
            eatBite(level, buyer, sale.held());
        }
        if (t >= DONE || t < 0) {
            finish(level, buyer, seller, sale);
        }
    }

    private static void pay(ServerLevel level, LivingEntity buyer, @Nullable Player seller, Sale sale) {
        long amount = buyer instanceof Customer c ? c.payment(sale.sweet(), sale.price()) : sale.price();
        List<ItemStack> notes = Money.split(amount);
        // from the head, landing at the seller's chest: high enough to clear the register on the counter (with the
        // old arc, from the chest to the belly, a note often hit the register and stayed on the counter)
        Vec3 from = new Vec3(buyer.getX(), buyer.getY() + buyer.getBbHeight() * 0.9, buyer.getZ());
        boolean rich = amount >= 100;
        for (int i = 0; i < notes.size(); i++) {
            ItemStack note = notes.get(i);
            ItemEntity item = new ItemEntity(level, from.x, from.y, from.z, note);
            if (seller != null) {
                Vec3 to = new Vec3(seller.getX(), seller.getY() + 1.2, seller.getZ());
                int flight = FLIGHT + i * 2;
                item.setDeltaMovement(launch(to.subtract(from), flight));
                item.setTarget(seller.getUUID());
                item.setPickUpDelay(flight - 2);
                FLYING.add(new Flying(item, seller.getUUID(), level.getGameTime() + flight));
            } else {
                item.setDeltaMovement(0, 0.2, 0);
                item.setPickUpDelay(10);
            }
            item.setThrower(buyer.getUUID());
            level.addFreshEntity(item);
        }
        level.playSound(null, buyer.getX(), buyer.getY(), buyer.getZ(), ModSounds.BANKNOTES.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.sendParticles(ModParticles.BANKNOTE.get(), from.x, from.y + 0.2, from.z, rich ? 30 : 6, 0.25, 0.2, 0.25, rich ? 0.12 : 0.04);
        if (rich) {
            level.playSound(null, buyer.getX(), buyer.getY(), buyer.getZ(), ModSounds.MONEY_RAIN.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
            level.sendParticles(ModParticles.CONFETTI.get(), from.x, from.y + 1.2, from.z, 24, 0.6, 0.3, 0.6, 0.1);
        }
    }

    /**
     * The starting speed that takes an item entity by {@code d} in {@code ticks}: every tick an item falls by 0.04
     * (not horizontally), moves, then keeps 98% of its speed; the movement is linear in the starting speed.
     */
    public static Vec3 launch(Vec3 d, int ticks) {
        double a = (1.0 - Math.pow(0.98, ticks)) / 0.02;
        double fall = 0.0;
        double vy = 0.0;
        for (int k = 0; k < ticks; k++) {
            vy -= 0.04;
            fall += vy;
            vy *= 0.98;
        }
        return new Vec3(d.x / a, (d.y - fall) / a, d.z / a);
    }

    private static void eatBite(ServerLevel level, LivingEntity buyer, ItemStack food) {
        Vec3 look = Vec3.directionFromRotation(0, buyer.getYHeadRot());
        double y = buyer.getEyeY() - 0.15;
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food), buyer.getX() + look.x * 0.35, y,
                buyer.getZ() + look.z * 0.35, 6, 0.08, 0.05, 0.08, 0.05);
        level.playSound(null, buyer.getX(), buyer.getY(), buyer.getZ(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL,
                0.6F, 0.9F + level.random.nextFloat() * 0.3F);
    }

    private static void finish(ServerLevel level, LivingEntity buyer, @Nullable Player seller, Sale sale) {
        SALES.remove(buyer.getUUID());
        buyer.setItemSlot(EquipmentSlot.MAINHAND, sale.before());
        Sweet sweet = sale.sweet();
        if (level.random.nextInt(3) == 0) {
            level.playSound(null, buyer.getX(), buyer.getY(), buyer.getZ(), ModSounds.BURP.get(), SoundSource.NEUTRAL, 0.8F,
                    buyer instanceof Customer c ? c.getVoicePitch() : 1.0F);
        }
        Effects.start(buyer, sweet, seller);
        Cast cast = Cast.get();
        String name = buyer instanceof Customer c ? c.profileName() : "";
        String effect = Cast.fill(cast.effectLine(sweet, level.random), name, sweet, sale.price(), sale.sellerName(),
                Customer.shopName());
        if (buyer instanceof Customer c) {
            Talk.say(buyer, c.reaction(sweet), 60, c.bubbleStyle());
        } else {
            String happy = Cast.fill(cast.characterLine("allegro", "contento", level.random), name, sweet, sale.price(),
                    sale.sellerName(), Customer.shopName());
            Talk.say(buyer, happy, 60, BubbleStyle.NORMAL);
        }
        Later.run(70, () -> {
            if (buyer.isAlive() && Effects.is(buyer, sweet)) {
                Talk.say(buyer, effect, 70, Talk.style(sweet));
            }
        });
    }

    /** Forgets the sales of an entity that went away (gives back what it held). */
    public static void forget(LivingEntity entity) {
        Sale sale = SALES.remove(entity.getUUID());
        if (sale != null && entity.isAlive()) {
            entity.setItemSlot(EquipmentSlot.MAINHAND, sale.before());
        }
    }

    /**
     * Every server tick: a banknote still lying around a little after it should have landed hit something on the
     * way (a taller counter, a shelf): it goes to its seller, if he is near, so the money is never lost mid-scene.
     */
    public static void serverTick() {
        if (FLYING.isEmpty()) {
            return;
        }
        Iterator<Flying> it = FLYING.iterator();
        while (it.hasNext()) {
            Flying f = it.next();
            ItemEntity item = f.item();
            if (item.isRemoved()) {
                it.remove();
                continue;
            }
            if (item.level().getGameTime() < f.landAt() + 8) {
                continue;
            }
            it.remove();
            Player seller = item.level().getPlayerByUUID(f.seller());
            if (seller != null && seller.isAlive() && seller.distanceToSqr(item) < 12 * 12) {
                item.setPos(seller.getX(), seller.getY() + 0.5, seller.getZ());
                item.setDeltaMovement(Vec3.ZERO);
                item.setNoPickUpDelay();
            }
        }
    }

    public static void clear() {
        SALES.clear();
        FLYING.clear();
    }
}
