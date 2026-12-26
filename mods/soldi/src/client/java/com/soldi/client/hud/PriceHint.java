package com.soldi.client.hud;

import com.soldi.block.CounterBlock;
import com.soldi.client.ClientMatch;
import com.soldi.client.Faces;
import com.soldi.economy.Counter;
import com.soldi.item.BanknoteItem;
import com.soldi.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Under the crosshair, what the thing you are looking at costs (a bed, a portal, a cake) or pays (the counter). */
public final class PriceHint {
    private PriceHint() {
    }

    public static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || !ClientMatch.playing() || ClientMatch.paused() || mc.gui.screen() != null || p.isSpectator() || p.isCreative()) {
            return;
        }
        Net.Prices prices = ClientMatch.prices();
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult e && e.getEntity() instanceof Player && p.getMainHandItem().getItem() instanceof BanknoteItem) {
            show(g, "banconota", Component.translatable("soldi.hint.give"), 0xFF8CF29A);
            return;
        }
        if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = mc.level.getBlockState(b.getBlockPos());
            if (state.getBlock() instanceof CounterBlock) {
                counter(g, p.getMainHandItem());
                return;
            }
            if (state.getBlock() instanceof BedBlock && prices.sleep() > 0) {
                cost(g, "dormire", ClientMatch.cost(prices.sleep()));
                return;
            }
            if (state.getBlock() instanceof CakeBlock) {
                cost(g, "mangiare", ClientMatch.food(new ItemStack(net.minecraft.world.item.Items.CAKE)));
                return;
            }
        }
        // a portal can not be aimed at: it is enough to stand in front of it
        BlockPos feet = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-2, -1, -2), feet.offset(2, 1, 2))) {
            BlockState state = mc.level.getBlockState(pos);
            if (state.is(Blocks.NETHER_PORTAL) && prices.nether() > 0) {
                cost(g, "portale_nether", ClientMatch.cost(prices.nether()));
                return;
            }
            if (state.is(Blocks.END_PORTAL) && prices.end() > 0) {
                cost(g, "portale_end", ClientMatch.cost(prices.end()));
                return;
            }
        }
    }

    private static void cost(GuiGraphicsExtractor g, String icon, int price) {
        if (price <= 0) {
            return;
        }
        Net.Entry me = ClientMatch.mine();
        boolean deadly = me != null && me.balance() <= price;
        show(g, icon, Component.literal("−" + ClientMatch.euros(price)), deadly ? 0xFFFF4030 : 0xFFFFC0A0);
    }

    private static void counter(GuiGraphicsExtractor g, ItemStack hand) {
        if (hand.isEmpty() || hand.getItem() instanceof BanknoteItem) {
            show(g, "vendita", Component.translatable("soldi.hint.counter"), 0xFFFFE8B0);
            return;
        }
        double price = ClientMatch.sale(hand);
        if (price <= 0.0) {
            show(g, "vendita", Component.translatable("soldi.hint.not_bought"), 0xFFB0B0B0);
            return;
        }
        int euros = Counter.euros(price, hand.getCount());
        if (euros < 1) {
            show(g, "vendita", Component.translatable("soldi.hint.too_few", Counter.pieces(price, 1, Integer.MAX_VALUE)), 0xFFB0B0B0);
        } else {
            show(g, "vendita", Component.literal("+" + ClientMatch.euros(euros)), 0xFF8CF29A);
        }
    }

    private static void show(GuiGraphicsExtractor g, String icon, Component text, int colour) {
        Font font = Minecraft.getInstance().font;
        int w = font.width(text) + 18;
        int x = g.guiWidth() / 2 - w / 2;
        int y = g.guiHeight() / 2 + 12;
        g.fill(x - 2, y - 2, x + w + 2, y + 14, 0x80000000);
        Faces.icon(g, icon, x, y - 1, 14.0F, -1);
        g.text(font, text, x + 17, y + 2, colour);
    }
}
