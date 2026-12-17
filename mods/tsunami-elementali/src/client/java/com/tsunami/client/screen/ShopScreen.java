package com.tsunami.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsunami.Tsunami;
import com.tsunami.bunker.Bunker;
import com.tsunami.bunker.Shop;
import com.tsunami.client.ClientGame;
import com.tsunami.net.Net;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A room's screen (workshop, forge, laboratory, terminal): what it makes and for how many essences. */
public class ShopScreen extends Screen {
    private static final int ROW = 12;
    private static final int ROW2 = 18;
    private final int kind;
    private final List<Shop.Offer> offers;
    private final ItemStack[] icons;

    public ShopScreen(int kind) {
        super(Component.translatable("screen.tsunami." + name(kind)));
        this.kind = kind;
        this.offers = Shop.offers(kind);
        this.icons = new ItemStack[this.offers.size()];
        for (int i = 0; i < this.offers.size(); i++) {
            this.icons[i] = this.offers.get(i).item().get();
        }
    }

    private static String name(int kind) {
        return switch (kind) {
            case com.tsunami.bunker.Screens.FORGE -> "forge";
            case com.tsunami.bunker.Screens.LAB -> "lab";
            case com.tsunami.bunker.Screens.WORKSHOP -> "workshop";
            case com.tsunami.bunker.Screens.TERMINAL -> "terminal";
            case com.tsunami.bunker.Screens.ARMORY -> "armory";
            default -> "console";
        };
    }

    private int left() {
        return (this.width - Panel.W) / 2;
    }

    private int top() {
        return (this.height - Panel.H) / 2;
    }

    private int firstRow() {
        return this.top() + 26;
    }

    /** Long lists (the workshop, with every power) go in two columns of taller rows. */
    private boolean twoColumns() {
        return this.offers.size() > 12;
    }

    private int perColumn() {
        return this.twoColumns() ? (this.offers.size() + 1) / 2 : this.offers.size();
    }

    private int rowHeight() {
        return this.twoColumns() ? ROW2 : ROW;
    }

    private int columnWidth() {
        return this.twoColumns() ? (Panel.W - 16 - 4) / 2 : Panel.W - 16;
    }

    private int cellX(int i) {
        return this.left() + 8 + (i / this.perColumn()) * (this.columnWidth() + 4);
    }

    private int cellY(int i) {
        return this.firstRow() + (i % this.perColumn()) * this.rowHeight();
    }

    private int at(double mx, double my) {
        for (int i = 0; i < this.offers.size(); i++) {
            if (Panel.inside(mx, my, this.cellX(i), this.cellY(i), this.columnWidth(), this.rowHeight() - 1)) {
                return i;
            }
        }
        return -1;
    }

    private boolean owned(Shop.Offer o) {
        return o.kind() == Shop.Kind.POWER && (ClientGame.team.powers() & o.power().bit()) != 0;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int i = this.at(event.x(), event.y());
            if (i >= 0 && !this.owned(this.offers.get(i))) {
                ClientPlayNetworking.send(new Net.Shop(this.kind, i));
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
        super.extractRenderState(g, mouseX, mouseY, a);
        int x0 = this.left();
        int y0 = this.top();
        Panel.draw(g, x0, y0);
        g.centeredText(this.font, this.title, x0 + Panel.W / 2, y0 + 9, 0xFFBFF6FF);
        int hovered = this.at(mouseX, mouseY);
        int cw = this.columnWidth();
        int rh = this.rowHeight();
        boolean two = this.twoColumns();
        for (int i = 0; i < this.offers.size(); i++) {
            Shop.Offer o = this.offers.get(i);
            int x = this.cellX(i);
            int y = this.cellY(i);
            boolean owned = this.owned(o);
            g.fill(x, y, x + cw, y + rh - 1, i == hovered && !owned ? 0x6040C8FF : 0x40102030);
            int iy = y + (rh - 12) / 2;
            if (o.kind() == Shop.Kind.POWER) {
                g.blit(RenderPipelines.GUI_TEXTURED, Tsunami.id("textures/gui/power/" + o.power().id + ".png"), x + 1, iy, 0, 0, 12, 12, 32, 32, 32, 32,
                        0xFFFFFFFF);
            } else {
                g.pose().pushMatrix();
                g.pose().translate(x + 1, iy);
                g.pose().scale(0.75F, 0.75F);
                g.item(this.icons[i], 0, 0);
                g.pose().popMatrix();
            }
            Component right = owned ? Component.translatable("screen.tsunami.unlocked")
                    : o.kind() == Shop.Kind.CALL ? Component.translatable("screen.tsunami.call") : Bunker.price(o.cost());
            int titleColour = owned ? 0xFF8CF29A : 0xFFFFFFFF;
            int priceColour = owned ? 0xFF8CF29A : 0xFFD8F4FF;
            if (two) {
                // the name on top, the price small underneath
                fit(g, o.title(), x + 15, y + 1, cw - 17, 1.0F, titleColour);
                fit(g, right, x + 15, y + 10, cw - 17, 0.75F, priceColour);
            } else {
                int w = this.font.width(right);
                fit(g, o.title(), x + 16, y + 1, cw - 26 - w, 1.0F, titleColour);
                g.text(this.font, right, x + cw - 4 - w, y + 1, priceColour);
            }
        }
        if (hovered >= 0) {
            Shop.Offer o = this.offers.get(hovered);
            String key = o.kind() == Shop.Kind.POWER ? "power.tsunami." + o.power().id + ".desc" : "shop.tsunami." + o.id().toLowerCase(Locale.ROOT) + ".desc";
            g.setTooltipForNextFrame(this.font.split(Component.translatable(key), 200), mouseX, mouseY);
        }
    }

    /** Text at the given scale, made smaller still if it does not fit in {@code maxW} pixels. */
    private void fit(GuiGraphicsExtractor g, Component c, int x, int y, int maxW, float scale, int colour) {
        float s = scale;
        int w = this.font.width(c);
        if (w * s > maxW && w > 0) {
            s = Math.max(0.5F, maxW / (float) w);
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y + (scale - s) * 4.0F);
        g.pose().scale(s, s);
        g.text(this.font, c, 0, 0, colour);
        g.pose().popMatrix();
    }
}
