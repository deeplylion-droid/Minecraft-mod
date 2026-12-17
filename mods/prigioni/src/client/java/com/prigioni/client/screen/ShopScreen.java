package com.prigioni.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.prigioni.ModSounds;
import com.prigioni.client.ClientState;
import com.prigioni.data.Side;
import com.prigioni.market.Market;
import com.prigioni.net.Net;
import com.prigioni.prison.Money;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Tonino's counter: everything the market sells (two columns, pages), with the price, greyed when your prison cannot
 * pay it; at the bottom what Tonino buys (diamonds, gold, emeralds) and how much each.
 */
public class ShopScreen extends Screen {
    public static final int W = 300;
    public static final int H = 214;
    public static final int PER_PAGE = 12;
    public static final int ROW = 22;
    private final @Nullable Side side;
    private int page;
    private Button prev;
    private Button next;

    public ShopScreen(Net.OpenShop p) {
        super(Component.translatable("prigioni.shop.title"));
        this.side = Side.byOrdinal(p.side());
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private int pages() {
        return (Market.CATALOGUE.size() + PER_PAGE - 1) / PER_PAGE;
    }

    @Override
    protected void init() {
        int x = this.left();
        int y = this.top();
        this.prev = this.addRenderableWidget(Button.builder(Component.literal("<"), b -> this.turn(-1)).bounds(x + 8, y + 6, 16, 14).build());
        this.next = this.addRenderableWidget(Button.builder(Component.literal(">"), b -> this.turn(1)).bounds(x + W - 24, y + 6, 16, 14).build());
        this.turn(0);
    }

    private void turn(int d) {
        this.page = Mth.clamp(this.page + d, 0, this.pages() - 1);
        this.prev.active = this.page > 0;
        this.next.active = this.page < this.pages() - 1;
    }

    /** The offer under the mouse, or -1. */
    private int offerAt(double mx, double my) {
        int x = this.left() + 8;
        int y = this.top() + 26;
        int colW = (W - 20) / 2;
        for (int k = 0; k < PER_PAGE; k++) {
            int i = this.page * PER_PAGE + k;
            if (i >= Market.CATALOGUE.size()) {
                break;
            }
            int cx = x + (k % 2) * (colW + 4);
            int cy = y + (k / 2) * ROW;
            if (mx >= cx && mx < cx + colW && my >= cy && my < cy + ROW - 2) {
                return i;
            }
        }
        return -1;
    }

    private int saleAt(double mx, double my) {
        int y = this.top() + H - 30;
        int x0 = this.left() + 70;
        for (int i = 0; i < Market.BUYS.size(); i++) {
            int x = x0 + i * 44;
            if (mx >= x && mx < x + 42 && my >= y && my < y + 24) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int i = this.offerAt(event.x(), event.y());
            if (i >= 0) {
                ClientPlayNetworking.send(new Net.ShopAction(i, false));
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.CASH, 1.0F, 0.5F));
                return true;
            }
            int s = this.saleAt(event.x(), event.y());
            if (s >= 0) {
                ClientPlayNetworking.send(new Net.ShopAction(s, true));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, this.width, this.height, 0x80000000);
        int x = this.left();
        int y = this.top();
        // a wooden counter
        g.fill(x - 3, y - 3, x + W + 3, y + H + 3, 0xFF3A2414);
        g.fillGradient(x, y, x + W, y + H, 0xFFE8D8B8, 0xFFC8B088);
        g.fill(x, y, x + W, y + 22, 0xFF8A2A1A);
        g.centeredText(this.font, this.title.copy().withStyle(s -> s.withBold(true)), x + W / 2, y + 4, 0xFFFFF0D0);
        Component cash = this.side == null ? Component.translatable("prigioni.shop.directors_only")
                : Component.translatable("prigioni.shop.cash", this.side.prisonName(), Money.format(ClientState.cash(this.side)));
        g.pose().pushMatrix();
        g.pose().translate(x + W / 2.0F, y + 14);
        g.pose().scale(0.75F, 0.75F);
        g.centeredText(this.font, cash, 0, 0, 0xFFFFE080);
        g.pose().popMatrix();
        long have = this.side == null ? 0L : ClientState.cash(this.side);
        int hovered = this.offerAt(mouseX, mouseY);
        int colW = (W - 20) / 2;
        for (int k = 0; k < PER_PAGE; k++) {
            int i = this.page * PER_PAGE + k;
            if (i >= Market.CATALOGUE.size()) {
                break;
            }
            Market.Offer o = Market.CATALOGUE.get(i);
            int cx = x + 8 + (k % 2) * (colW + 4);
            int cy = y + 26 + (k / 2) * ROW;
            boolean afford = have >= o.price();
            g.fill(cx, cy, cx + colW, cy + ROW - 2, i == hovered ? 0x60FFFFFF : 0x30000000);
            ItemStack st = o.stack();
            g.item(st, cx + 2, cy + 2);
            if (o.count() > 1) {
                g.text(this.font, String.valueOf(o.count()), cx + 12, cy + 11, 0xFFFFFFFF, true);
            }
            Component name = st.getHoverName();
            g.pose().pushMatrix();
            g.pose().translate(cx + 21, cy + 2);
            float sc = Math.min(0.75F, (colW - 24.0F) / Math.max(1, this.font.width(name)));
            g.pose().scale(sc, sc);
            g.text(this.font, name, 0, 0, 0xFF2A1A0A);
            g.pose().popMatrix();
            Component price = Component.literal(Money.format(o.price()));
            g.text(this.font, price, cx + 21, cy + 11, afford ? 0xFF1A7A20 : 0xFFA02020);
            if (o.delivery() == Market.Delivery.CANTEEN) {
                g.pose().pushMatrix();
                g.pose().translate(cx + colW - 3 - this.font.width(Component.translatable("prigioni.shop.canteen")) * 0.6F, cy + 12);
                g.pose().scale(0.6F, 0.6F);
                g.text(this.font, Component.translatable("prigioni.shop.canteen"), 0, 0, 0xFF6A5030);
                g.pose().popMatrix();
            }
        }
        g.centeredText(this.font, Component.literal((this.page + 1) + "/" + this.pages()), x + W / 2, y + H - 44, 0xFF6A5030);
        // what Tonino buys
        g.fill(x, y + H - 34, x + W, y + H, 0x40000000);
        g.text(this.font, Component.translatable("prigioni.shop.buys"), x + 8, y + H - 26, 0xFF2A1A0A);
        int sale = this.saleAt(mouseX, mouseY);
        for (int i = 0; i < Market.BUYS.size(); i++) {
            Market.Sale s = Market.BUYS.get(i);
            int sx = x + 70 + i * 44;
            int sy = y + H - 30;
            g.fill(sx, sy, sx + 42, sy + 24, i == sale ? 0x60FFFFFF : 0x30000000);
            g.item(new ItemStack(s.item().get()), sx + 2, sy + 4);
            g.pose().pushMatrix();
            g.pose().translate(sx + 20, sy + 8);
            g.pose().scale(0.6F, 0.6F);
            g.text(this.font, Money.shortFormat(s.price()), 0, 0, 0xFF1A6A20);
            g.pose().popMatrix();
        }
        super.extractRenderState(g, mouseX, mouseY, a);
        if (hovered >= 0) {
            g.setTooltipForNextFrame(this.font.split(Component.translatable("prigioni.offer." + Market.CATALOGUE.get(hovered).id() + ".desc"), 180), mouseX, mouseY);
        } else if (sale >= 0) {
            g.setTooltipForNextFrame(Component.translatable("prigioni.shop.sell_all"), mouseX, mouseY);
        }
    }
}
