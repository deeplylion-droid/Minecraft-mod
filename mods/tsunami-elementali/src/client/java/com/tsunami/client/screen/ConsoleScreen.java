package com.tsunami.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsunami.bunker.Bunker;
import com.tsunami.bunker.Upgrade;
import com.tsunami.client.ClientGame;
import com.tsunami.element.Element;
import com.tsunami.game.Phase;
import com.tsunami.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;

/**
 * The console of the dome: how the bunker stands, what can be bought for the whole bunker (a click buys
 * it) and, on the right, the rooms of the pads (bought on their pad, with Shift + right click).
 */
public class ConsoleScreen extends Screen {
    private static final int ROW = 15;
    private final List<Upgrade> console = new ArrayList<>();
    private final List<Upgrade> rooms = new ArrayList<>();

    public ConsoleScreen() {
        super(Component.translatable("screen.tsunami.console"));
        for (Upgrade u : Upgrade.values()) {
            (u.console() ? this.console : this.rooms).add(u);
        }
    }

    private int left() {
        return (this.width - Panel.W) / 2;
    }

    private int top() {
        return (this.height - Panel.H) / 2;
    }

    private Upgrade at(double mx, double my) {
        int x = this.left() + 8;
        int y = this.top() + 48;
        for (int i = 0; i < this.console.size(); i++) {
            if (Panel.inside(mx, my, x, y + i * ROW, 112, ROW - 1)) {
                return this.console.get(i);
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Upgrade u = this.at(event.x(), event.y());
            if (u != null && !ClientGame.has(u)) {
                ClientPlayNetworking.send(new Net.Buy(u.ordinal()));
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
        // the state of the bunker
        Phase phase = ClientGame.phase();
        Element e = ClientGame.element();
        MutableComponent state = Component.translatable("screen.tsunami.phase." + phase.name().toLowerCase(java.util.Locale.ROOT));
        if (e != null && phase != Phase.VICTORY) {
            state = state.append(Component.literal("  ")).append(e.title());
        }
        g.text(this.font, state, x0 + 9, y0 + 26, 0xFFFFFFFF);
        int integrity = Math.round(Mth.clamp(ClientGame.wave.integrity(), 0.0F, 1.0F) * 100);
        g.text(this.font, Component.translatable("screen.tsunami.dome", integrity), x0 + 9, y0 + 36, integrity > 60 ? 0xFF8CF29A : integrity > 30 ? 0xFFF0D060
                : 0xFFFF7050);

        Upgrade hovered = this.at(mouseX, mouseY);
        for (int i = 0; i < this.console.size(); i++) {
            Upgrade u = this.console.get(i);
            int x = x0 + 8;
            int y = y0 + 48 + i * ROW;
            boolean owned = ClientGame.has(u);
            boolean building = ClientGame.building(u);
            boolean blocked = u.needs != null && !ClientGame.has(u.needs);
            g.fill(x, y, x + 112, y + ROW - 1, u == hovered && !owned ? 0x6040C8FF : 0x40102030);
            g.text(this.font, Component.translatable(u.key()), x + 3, y + 1, owned ? 0xFF8CF29A : blocked ? 0xFF8090A0 : 0xFFFFFFFF);
            Component sub;
            if (building) {
                sub = Component.translatable("screen.tsunami.building");
            } else if (owned) {
                sub = Component.translatable("screen.tsunami.bought");
            } else if (blocked) {
                sub = Component.translatable("screen.tsunami.needs", Component.translatable(u.needs.key()));
            } else {
                sub = Bunker.price(u.cost());
            }
            small(g, sub, x + 3, y + 9, owned ? 0xFF8CF29A : building ? 0xFFF0D060 : blocked ? 0xFF8090A0 : 0xFFD8F4FF);
        }

        // the rooms of the pads
        int rx = x0 + 128;
        int ry = y0 + 26;
        small(g, Component.translatable("screen.tsunami.rooms"), rx, ry, 0xFFBFF6FF);
        ry += 9;
        for (Upgrade u : this.rooms) {
            boolean owned = ClientGame.has(u);
            boolean building = ClientGame.building(u);
            MutableComponent line = Component.translatable("screen.tsunami.floor_short", -u.floor).append(" ").append(Component.translatable(u.key()));
            small(g, line, rx, ry, owned ? 0xFF8CF29A : building ? 0xFFF0D060 : 0xFFE0E8F0);
            Component right = owned ? Component.literal("✔") : building ? Component.literal("...") : Bunker.price(u.cost());
            int w = (int) (this.font.width(right) * 0.75F);
            small(g, right, x0 + Panel.W - 8 - w, ry, owned ? 0xFF8CF29A : 0xFFD8F4FF);
            ry += 9;
        }
        small(g, Component.translatable("screen.tsunami.pad_hint"), rx, y0 + 164, 0xFF8090A0);
        if (hovered != null) {
            g.setTooltipForNextFrame(this.font.split(Component.translatable(hovered.key() + ".desc"), 180), mouseX, mouseY);
        }
    }

    private void small(GuiGraphicsExtractor g, Component c, int x, int y, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75F, 0.75F);
        g.text(this.font, c, 0, 0, colour);
        g.pose().popMatrix();
    }
}
