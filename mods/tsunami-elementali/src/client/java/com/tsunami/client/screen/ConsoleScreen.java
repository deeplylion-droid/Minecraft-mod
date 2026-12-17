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
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;

/**
 * The console of the dome: how the bunker stands and, in two tabs, what can be bought for the whole bunker
 * (a click buys it) and the rooms of the floors (bought on their pad, with Shift + right click). With the
 * floors of version 1.1 a single page no longer had room for everything: each tab is two columns.
 */
public class ConsoleScreen extends Screen {
    private static final int ROW = 21;
    private static final int ROOM_ROW = 10;
    private static final int COL_W = 114;
    private static final int GAP = 4;
    /** The open tab (0 = the bunker, 1 = the rooms of the floors), kept between openings. */
    private static int tab;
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

    private int contentTop() {
        return this.top() + 52;
    }

    private int columnX(int col) {
        return this.left() + 8 + col * (COL_W + GAP);
    }

    private int tabAt(double mx, double my) {
        for (int i = 0; i < 2; i++) {
            if (Panel.inside(mx, my, this.columnX(i), this.top() + 36, COL_W, 13)) {
                return i;
            }
        }
        return -1;
    }

    /** The entry under the mouse in the open tab (column-major, two columns). */
    private Upgrade at(double mx, double my) {
        List<Upgrade> list = tab == 0 ? this.console : this.rooms;
        int row = tab == 0 ? ROW : ROOM_ROW;
        int perColumn = (list.size() + 1) / 2;
        for (int i = 0; i < list.size(); i++) {
            int x = this.columnX(i / perColumn);
            int y = this.contentTop() + (i % perColumn) * row;
            if (Panel.inside(mx, my, x, y, COL_W, row - 1)) {
                return list.get(i);
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int t = this.tabAt(event.x(), event.y());
            if (t >= 0) {
                tab = t;
                return true;
            }
            Upgrade u = this.at(event.x(), event.y());
            if (tab == 0 && u != null && !ClientGame.has(u)) {
                ClientPlayNetworking.send(new Net.Buy(u.ordinal()));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_1 || key == InputConstants.KEY_2) {
            tab = key == InputConstants.KEY_1 ? 0 : 1;
            return true;
        }
        if (key == InputConstants.KEY_TAB) {
            tab = 1 - tab;
            return true;
        }
        return super.keyPressed(event);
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
        g.text(this.font, state, x0 + 9, y0 + 23, 0xFFFFFFFF);
        int integrity = Math.round(Mth.clamp(ClientGame.wave.integrity(), 0.0F, 1.0F) * 100);
        Component dome = Component.translatable("screen.tsunami.dome", integrity);
        g.text(this.font, dome, x0 + Panel.W - 9 - this.font.width(dome), y0 + 23, integrity > 60 ? 0xFF8CF29A : integrity > 30 ? 0xFFF0D060
                : 0xFFFF7050);

        // the two tabs
        int overTab = this.tabAt(mouseX, mouseY);
        for (int i = 0; i < 2; i++) {
            int x = this.columnX(i);
            int y = y0 + 36;
            boolean open = i == tab;
            g.fill(x, y, x + COL_W, y + 13, open ? 0xA040C8FF : i == overTab ? 0x6040C8FF : 0x40102030);
            if (open) {
                g.fill(x, y + 12, x + COL_W, y + 13, 0xFFBFF6FF);
            }
            Component label = Component.translatable(i == 0 ? "screen.tsunami.tab.bunker" : "screen.tsunami.tab.rooms");
            g.centeredText(this.font, label, x + COL_W / 2, y + 3, open ? 0xFFFFFFFF : 0xFFA8C0D0);
        }

        Upgrade hovered = this.at(mouseX, mouseY);
        if (tab == 0) {
            this.drawConsole(g, hovered);
        } else {
            this.drawRooms(g, hovered);
        }
        if (hovered != null) {
            g.setTooltipForNextFrame(this.font.split(Component.translatable(hovered.key() + ".desc"), 180), mouseX, mouseY);
        }
    }

    private void drawConsole(GuiGraphicsExtractor g, Upgrade hovered) {
        int perColumn = (this.console.size() + 1) / 2;
        for (int i = 0; i < this.console.size(); i++) {
            Upgrade u = this.console.get(i);
            int x = this.columnX(i / perColumn);
            int y = this.contentTop() + (i % perColumn) * ROW;
            boolean owned = ClientGame.has(u);
            boolean building = ClientGame.building(u);
            boolean blocked = u.needs != null && !ClientGame.has(u.needs);
            g.fill(x, y, x + COL_W, y + ROW - 2, u == hovered && !owned ? 0x6040C8FF : 0x40102030);
            this.fit(g, Component.translatable(u.key()), x + 3, y + 2, COL_W - 6, 1.0F, owned ? 0xFF8CF29A : blocked ? 0xFF8090A0 : 0xFFFFFFFF);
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
            this.fit(g, sub, x + 3, y + 11, COL_W - 6, 0.75F, owned ? 0xFF8CF29A : building ? 0xFFF0D060 : blocked ? 0xFF8090A0 : 0xFFD8F4FF);
        }
    }

    private void drawRooms(GuiGraphicsExtractor g, Upgrade hovered) {
        int perColumn = (this.rooms.size() + 1) / 2;
        for (int i = 0; i < this.rooms.size(); i++) {
            Upgrade u = this.rooms.get(i);
            int x = this.columnX(i / perColumn);
            int y = this.contentTop() + (i % perColumn) * ROOM_ROW;
            boolean owned = ClientGame.has(u);
            boolean building = ClientGame.building(u);
            Upgrade dig = Upgrade.digs(u.floor);
            boolean blocked = dig != null && !ClientGame.has(dig);
            if (u == hovered) {
                g.fill(x, y - 1, x + COL_W, y + ROOM_ROW - 2, 0x4040C8FF);
            }
            Component right = owned ? Component.literal("✔") : building ? Component.literal("...") : Bunker.price(u.cost());
            int w = (int) Math.ceil(this.font.width(right) * 0.75F);
            MutableComponent line = Component.translatable("screen.tsunami.floor_short", -u.floor).append(" ").append(Component.translatable(u.key()));
            int colour = owned ? 0xFF8CF29A : building ? 0xFFF0D060 : blocked ? 0xFF8090A0 : 0xFFE0E8F0;
            this.fit(g, line, x + 2, y, COL_W - 8 - w, 0.75F, colour);
            this.fit(g, right, x + COL_W - 3 - w, y, w + 1, 0.75F, owned ? 0xFF8CF29A : blocked ? 0xFF8090A0 : 0xFFD8F4FF);
        }
        this.fit(g, Component.translatable("screen.tsunami.pad_hint"), this.left() + 9, this.top() + 167, Panel.W - 18, 0.75F, 0xFF8090A0);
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
