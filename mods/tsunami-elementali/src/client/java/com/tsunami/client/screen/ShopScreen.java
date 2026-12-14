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

    private int at(double mx, double my) {
        int x = this.left() + 8;
        for (int i = 0; i < this.offers.size(); i++) {
            if (Panel.inside(mx, my, x, this.firstRow() + i * ROW, Panel.W - 16, ROW - 1)) {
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
        for (int i = 0; i < this.offers.size(); i++) {
            Shop.Offer o = this.offers.get(i);
            int x = x0 + 8;
            int y = this.firstRow() + i * ROW;
            boolean owned = this.owned(o);
            g.fill(x, y, x + Panel.W - 16, y + ROW - 1, i == hovered && !owned ? 0x6040C8FF : 0x40102030);
            if (o.kind() == Shop.Kind.POWER) {
                g.blit(RenderPipelines.GUI_TEXTURED, Tsunami.id("textures/gui/power/" + o.power().id + ".png"), x + 1, y, 0, 0, 12, 12, 32, 32, 32, 32,
                        0xFFFFFFFF);
            } else {
                g.pose().pushMatrix();
                g.pose().translate(x + 1, y);
                g.pose().scale(0.75F, 0.75F);
                g.item(this.icons[i], 0, 0);
                g.pose().popMatrix();
            }
            g.text(this.font, o.title(), x + 16, y + 1, owned ? 0xFF8CF29A : 0xFFFFFFFF);
            Component right = owned ? Component.translatable("screen.tsunami.unlocked")
                    : o.kind() == Shop.Kind.CALL ? Component.translatable("screen.tsunami.call") : Bunker.price(o.cost());
            int w = this.font.width(right);
            g.text(this.font, right, x + Panel.W - 20 - w, y + 1, owned ? 0xFF8CF29A : 0xFFD8F4FF);
        }
        if (hovered >= 0) {
            Shop.Offer o = this.offers.get(hovered);
            String key = o.kind() == Shop.Kind.POWER ? "power.tsunami." + o.power().id + ".desc" : "shop.tsunami." + o.id().toLowerCase(Locale.ROOT) + ".desc";
            g.setTooltipForNextFrame(this.font.split(Component.translatable(key), 200), mouseX, mouseY);
        }
    }
}
