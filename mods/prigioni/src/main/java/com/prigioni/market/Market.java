package com.prigioni.market;

import com.prigioni.ModSounds;
import com.prigioni.block.ModBlocks;
import com.prigioni.block.PedestalBlockEntity;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.item.ModItems;
import com.prigioni.net.Net;
import com.prigioni.net.Sync;
import com.prigioni.npc.Worker;
import com.prigioni.prison.Complex;
import com.prigioni.prison.Layout;
import com.prigioni.prison.Money;
import com.prigioni.prison.Places;
import com.prigioni.prison.PrisonData;
import com.prigioni.prison.Prisons;
import com.prigioni.util.Labels;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The prisons' market in the middle of the complex: Tonino sells guards, weapons, defenses, gym equipment, food
 * for the canteen and a few dirty tricks, and buys diamond and gold blocks. The best offers stand on the
 * pedestals (right click to buy); everything is in Tonino's list (right click on him).
 */
public final class Market {
    private Market() {
    }

    public enum Delivery {
        /** Into the buyer's inventory. */
        ITEM,
        /** Straight into the canteen's barrel of the buyer's prison. */
        CANTEEN
    }

    public record Offer(String id, Supplier<Item> item, int count, long price, Delivery delivery) {
        public ItemStack stack() {
            return new ItemStack(this.item.get(), this.count);
        }
    }

    /** The catalogue: the first twelve stand on the pedestals. */
    public static final List<Offer> CATALOGUE = List.of(
            new Offer("guard", () -> ModItems.GUARD_CONTRACT, 1, 300L, Delivery.ITEM),
            new Offer("armed_guard", () -> ModItems.ARMED_GUARD_CONTRACT, 1, 5_000L, Delivery.ITEM),
            new Offer("turret", () -> ModItems.TURRET, 1, 20_000L, Delivery.ITEM),
            new Offer("laser", () -> ModBlocks.LASER_EMITTER.asItem(), 2, 15_000L, Delivery.ITEM),
            new Offer("camera", () -> ModBlocks.SECURITY_CAMERA.asItem(), 1, 1_000L, Delivery.ITEM),
            new Offer("bench", () -> ModBlocks.BENCH_PRESS.asItem(), 1, 3_500L, Delivery.ITEM),
            new Offer("treadmill", () -> ModBlocks.TREADMILL.asItem(), 1, 3_500L, Delivery.ITEM),
            new Offer("rifle", () -> ModItems.RIFLE, 1, 9_000L, Delivery.ITEM),
            new Offer("vest", () -> ModItems.VEST, 1, 3_000L, Delivery.ITEM),
            new Offer("pizza", () -> ModItems.PIZZA, 8, 400L, Delivery.CANTEEN),
            new Offer("fake_photo", () -> ModItems.FAKE_PHOTO, 1, 25_000L, Delivery.ITEM),
            new Offer("tnt", () -> Items.TNT, 4, 4_000L, Delivery.ITEM),
            new Offer("potatoes", () -> Items.BAKED_POTATO, 16, 150L, Delivery.CANTEEN),
            new Offer("bread", () -> Items.BREAD, 16, 250L, Delivery.CANTEEN),
            new Offer("handcuffs", () -> ModItems.HANDCUFFS, 4, 400L, Delivery.ITEM),
            new Offer("baton", () -> ModItems.BATON, 1, 300L, Delivery.ITEM),
            new Offer("extinguisher", () -> ModItems.EXTINGUISHER, 1, 800L, Delivery.ITEM),
            new Offer("monitor", () -> ModBlocks.MONITOR.asItem(), 1, 1_500L, Delivery.ITEM),
            new Offer("electric_fence", () -> ModBlocks.ELECTRIC_FENCE.asItem(), 16, 6_000L, Delivery.ITEM),
            new Offer("barbed_wire", () -> ModBlocks.BARBED_WIRE.asItem(), 16, 800L, Delivery.ITEM),
            new Offer("flint_and_steel", () -> Items.FLINT_AND_STEEL, 1, 1_500L, Delivery.ITEM),
            new Offer("cell_door", () -> ModBlocks.CELL_DOOR.asItem(), 2, 2_000L, Delivery.ITEM));

    public static final int PEDESTALS = 12;

    /** What Tonino buys ("no questions asked"). */
    public record Sale(Supplier<Item> item, long price) {
    }

    public static final List<Sale> BUYS = List.of(
            new Sale(() -> Items.DIAMOND_BLOCK, 200L),
            new Sale(() -> Items.GOLD_BLOCK, 100L),
            new Sale(() -> Items.EMERALD_BLOCK, 150L),
            new Sale(() -> Items.DIAMOND, 20L),
            new Sale(() -> Items.GOLD_INGOT, 10L));

    // ------------------------------------------------------------------ the market is built

    public static void ready(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Complex c = Places.complex(server);
        Layout l = Places.marketLayout(server);
        if (c == null || l == null) {
            return;
        }
        int i = 0;
        for (BlockPos local : l.pedestals) {
            BlockPos w = Places.marketBlock(c, l, local);
            BlockEntity be = level.getBlockEntity(w);
            if (be instanceof PedestalBlockEntity p) {
                p.setOffer(i < PEDESTALS ? i : -1);
            }
            i++;
        }
        PrisonData data = PrisonData.get(server);
        if (data.seller != null) {
            Entity old = level.getEntity(data.seller);
            if (old != null) {
                old.discard();
            }
        }
        if (l.seller != null) {
            BlockPos s = Places.marketBlock(c, l, l.seller);
            Vec3 at = Vec3.atBottomCenterOf(s);
            Worker tonino = Worker.create(level, Worker.Job.SELLER, at);
            if (tonino != null) {
                tonino.setHome(at);
                Vec3 face = l.entrance == null ? Places.centre(c, Side.POOR) : Vec3.atBottomCenterOf(Places.marketBlock(c, l, l.entrance));
                tonino.face(face);
                data.seller = tonino.getUUID();
                data.changed();
            }
        }
        if (l.nameSpot != null) {
            Vec3 at = Vec3.atBottomCenterOf(Places.marketBlock(c, l, l.nameSpot));
            Labels.clear(level, c.market().inflate(4.0), "market");
            Labels.put(level, at, Component.translatable("prigioni.market.name").withStyle(s -> s.withColor(0xFF5FD7).withBold(true)), "market", 2.4F,
                    0x60000000);
        }
    }

    // ------------------------------------------------------------------ buying and selling

    public static void buyAt(ServerPlayer sp, PedestalBlockEntity be) {
        int i = be.offer();
        if (i < 0 || i >= CATALOGUE.size()) {
            return;
        }
        buy(sp, i);
    }

    public static boolean buy(ServerPlayer sp, int index) {
        if (index < 0 || index >= CATALOGUE.size()) {
            return false;
        }
        Side side = ModData.directorSide(sp);
        if (side == null) {
            Prisons.denied(sp, "prigioni.market.directors_only");
            return false;
        }
        Offer o = CATALOGUE.get(index);
        MinecraftServer server = sp.level().getServer();
        if (o.delivery() == Delivery.CANTEEN && Places.canteen(server, side) == null) {
            Prisons.denied(sp, "prigioni.market.no_canteen");
            return false;
        }
        if (!Money.pay(server, side, o.price())) {
            Prisons.denied(sp, "prigioni.money.not_enough");
            return false;
        }
        if (o.delivery() == Delivery.CANTEEN) {
            BlockEntity be = server.overworld().getBlockEntity(Places.canteen(server, side));
            ItemStack left = o.stack();
            if (be instanceof Container box) {
                for (int i = 0; i < box.getContainerSize() && !left.isEmpty(); i++) {
                    ItemStack s = box.getItem(i);
                    if (s.isEmpty()) {
                        box.setItem(i, left);
                        left = ItemStack.EMPTY;
                    } else if (ItemStack.isSameItemSameComponents(s, left) && s.getCount() < s.getMaxStackSize()) {
                        int move = Math.min(left.getCount(), s.getMaxStackSize() - s.getCount());
                        s.grow(move);
                        left.shrink(move);
                    }
                }
                box.setChanged();
            }
            if (!left.isEmpty() && !sp.getInventory().add(left)) {
                sp.drop(left, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            sp.sendOverlayMessage(Component.translatable("prigioni.market.to_canteen", o.stack().getHoverName()).withStyle(ChatFormatting.GREEN));
        } else {
            ItemStack s = o.stack();
            if (!sp.getInventory().add(s)) {
                sp.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            sp.sendOverlayMessage(Component.translatable("prigioni.market.bought", o.stack().getHoverName(), Money.format(o.price()))
                    .withStyle(ChatFormatting.GREEN));
        }
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.CASH, SoundSource.PLAYERS, 1.0F, 1.0F);
        Sync.dirty();
        return true;
    }

    /** Sells everything of one kind the player carries. */
    public static boolean sell(ServerPlayer sp, int index) {
        if (index < 0 || index >= BUYS.size()) {
            return false;
        }
        Side side = ModData.directorSide(sp);
        if (side == null) {
            Prisons.denied(sp, "prigioni.market.directors_only");
            return false;
        }
        Sale s = BUYS.get(index);
        int n = 0;
        var inv = sp.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(s.item().get())) {
                n += st.getCount();
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        if (n == 0) {
            Prisons.denied(sp, "prigioni.market.nothing_to_sell");
            return false;
        }
        long sum = s.price() * n;
        Money.add(sp.level().getServer(), side, sum, true);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.CASH_BIG, SoundSource.PLAYERS, 1.0F, 1.0F);
        sp.sendOverlayMessage(Component.translatable("prigioni.market.sold", n, new ItemStack(s.item().get()).getHoverName(), Money.format(sum))
                .withStyle(ChatFormatting.GREEN));
        return true;
    }

    /** The desk bell on the market's counter calls Tonino: his list opens (and the bell rings as usual). */
    public static void init() {
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (hand == net.minecraft.world.InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp
                    && level.getBlockState(hit.getBlockPos()).is(net.minecraft.world.level.block.Blocks.BELL)) {
                Complex c = Places.complex(sp.level().getServer());
                if (c != null && c.market().inflate(1.0).contains(Vec3.atCenterOf(hit.getBlockPos()))) {
                    openShop(sp);
                }
            }
            return net.minecraft.world.InteractionResult.PASS;
        });
    }

    public static void openShop(ServerPlayer sp) {
        Side side = ModData.directorSide(sp);
        if (ServerPlayNetworking.canSend(sp, Net.OpenShop.TYPE)) {
            ServerPlayNetworking.send(sp, new Net.OpenShop(side == null ? -1 : side.ordinal()));
        }
    }

    public static void action(ServerPlayer sp, int index, boolean sell) {
        if (sell) {
            sell(sp, index);
        } else {
            buy(sp, index);
        }
    }
}
