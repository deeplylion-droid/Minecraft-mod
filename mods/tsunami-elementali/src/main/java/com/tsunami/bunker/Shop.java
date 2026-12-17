package com.tsunami.bunker;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.game.Game;
import com.tsunami.game.TsunamiData;
import com.tsunami.item.ModItems;
import com.tsunami.net.Net;
import com.tsunami.power.Power;
import com.tsunami.power.Powers;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * What the rooms make with the team's essences: the workshop (gauntlet, ice sword, powers), the magma forge
 * (hammer, trident), the laboratory (acid launcher, potions) and the terminal (call the next tsunami).
 * The same list is shown by the client's screens.
 */
public final class Shop {
    private Shop() {
    }

    public enum Kind {
        ITEM, POWER, CALL
    }

    public record Offer(String id, Kind kind, int[] cost, Supplier<ItemStack> item, Power power) {
        public Component title() {
            return switch (this.kind) {
                case POWER -> this.power.title();
                case ITEM -> this.item.get().getHoverName();
                case CALL -> Component.translatable("tsunami.shop.call");
            };
        }
    }

    private static int[] cost(Element e, int n) {
        int[] c = new int[Element.values().length];
        c[e.ordinal()] = n;
        return c;
    }

    private static Offer item(String id, Element e, int n, Supplier<ItemStack> stack) {
        return new Offer(id, Kind.ITEM, cost(e, n), stack, null);
    }

    public static List<Offer> offers(int screen) {
        List<Offer> out = new ArrayList<>();
        switch (screen) {
            case Screens.WORKSHOP -> {
                out.add(item("guanto", Element.ACQUA, 10, () -> new ItemStack(ModItems.GUANTO_ELEMENTALE)));
                out.add(item("spada_ghiaccio", Element.ACQUA, 20, () -> new ItemStack(ModItems.SPADA_GHIACCIO)));
                for (Power p : Power.ALL) {
                    out.add(new Offer(p.id, Kind.POWER, cost(p.element, p.cost), () -> new ItemStack(ModItems.GUANTO_ELEMENTALE), p));
                }
            }
            case Screens.FORGE -> {
                out.add(item("martello_magma", Element.LAVA, 20, () -> new ItemStack(ModItems.MARTELLO_MAGMA)));
                out.add(item("tridente_magma", Element.LAVA, 16, () -> new ItemStack(ModItems.TRIDENTE_MAGMA)));
                out.add(item("diamanti", Element.LAVA, 8, () -> new ItemStack(Items.DIAMOND, 3)));
            }
            case Screens.LAB -> {
                out.add(item("lanciatore_acido", Element.ACIDO, 16, () -> new ItemStack(ModItems.LANCIATORE_ACIDO)));
                out.add(item("cura", Element.ACIDO, 4, () -> {
                    ItemStack s = new ItemStack(Items.SPLASH_POTION, 3);
                    s.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.STRONG_HEALING));
                    return s;
                }));
                out.add(item("antidoto", Element.ACIDO, 2, () -> new ItemStack(Items.MILK_BUCKET)));
            }
            case Screens.ARMORY -> {
                out.add(item("lancia_tempesta", Element.TEMPESTA, 24, () -> new ItemStack(ModItems.LANCIA_TEMPESTA)));
                out.add(item("cannone_oro", Element.ORO, 24, () -> new ItemStack(ModItems.CANNONE_ORO)));
                out.add(item("totem", Element.SABBIA, 14, () -> new ItemStack(Items.TOTEM_OF_UNDYING)));
                out.add(item("mele_oro", Element.ORO, 8, () -> new ItemStack(Items.GOLDEN_APPLE, 4)));
            }
            case Screens.TERMINAL -> out.add(new Offer("chiama", Kind.CALL, cost(Element.ACQUA, 0), () -> new ItemStack(Items.BELL), null));
            default -> {
            }
        }
        return out;
    }

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Shop.TYPE, (payload, ctx) -> ctx.server().execute(() -> buy(ctx.player(), payload.screen(),
                payload.item())));
        ServerPlayNetworking.registerGlobalReceiver(Net.Buy.TYPE, (payload, ctx) -> ctx.server().execute(() -> {
            Upgrade u = payload.upgrade() >= 0 && payload.upgrade() < Upgrade.values().length ? Upgrade.values()[payload.upgrade()] : null;
            if (u != null && u.console()) {
                Bunker.buy(ctx.player(), u);
            }
        }));
    }

    public static void buy(ServerPlayer p, int screen, int index) {
        List<Offer> list = offers(screen);
        if (index < 0 || index >= list.size()) {
            return;
        }
        Offer o = list.get(index);
        TsunamiData d = TsunamiData.get(p.level().getServer());
        switch (o.kind()) {
            case POWER -> Powers.unlock(p, o.power());
            case CALL -> {
                if (Game.callNow(p.level().getServer())) {
                    for (ServerPlayer other : p.level().getServer().getPlayerList().getPlayers()) {
                        other.sendSystemMessage(Component.translatable("tsunami.shop.called", p.getDisplayName()).withStyle(ChatFormatting.RED));
                    }
                } else {
                    p.sendOverlayMessage(Component.translatable("tsunami.shop.not_calm").withStyle(ChatFormatting.YELLOW));
                }
            }
            case ITEM -> {
                if (!d.canPay(o.cost())) {
                    p.sendOverlayMessage(Component.translatable("tsunami.buy.poor", Bunker.price(o.cost())).withStyle(ChatFormatting.RED));
                    p.level().playSound(null, p.blockPosition(), ModSounds.KEYPAD_ERROR, SoundSource.PLAYERS, 0.8F, 1.0F);
                    return;
                }
                d.pay(o.cost());
                ItemStack stack = o.item().get();
                Component name = stack.getHoverName();
                if (!p.getInventory().add(stack)) {
                    p.spawnAtLocation((net.minecraft.server.level.ServerLevel) p.level(), stack);
                }
                Game.syncTeam(p.level().getServer());
                p.level().playSound(null, p.blockPosition(), ModSounds.BUY, SoundSource.PLAYERS, 1.0F, 1.0F);
                p.sendOverlayMessage(Component.translatable("tsunami.shop.bought", name).withStyle(ChatFormatting.AQUA));
            }
        }
    }
}
