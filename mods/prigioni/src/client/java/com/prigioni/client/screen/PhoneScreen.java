package com.prigioni.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.prigioni.ModSounds;
import com.prigioni.Prigioni;
import com.prigioni.client.ClientState;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.net.Net;
import com.prigioni.phone.Phone;
import com.prigioni.vehicle.Transfers;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

/**
 * The director's phone: a home page of apps (the bus of prisoners, a prank call to the rival, the cameras, the
 * fire brigade, the tip-off to the mafia, and at the pyramid the plane of the super criminals). Each app is a page
 * with a back arrow. Number keys open the apps from the home page.
 */
public class PhoneScreen extends Screen {
    /** The phone (textures/gui/phone.png, 120 x 220): the screen is (10,9)-(109,210), with a wallpaper already on it. */
    public static final Identifier PHONE = Prigioni.id("textures/gui/phone.png");
    public static final int W = 120;
    public static final int H = 220;
    /** Where the app icons go (top left corners on the phone): two columns, three rows. */
    private static final int[][] ICON_SPOTS = {{26, 48}, {62, 48}, {26, 96}, {62, 96}, {26, 144}, {62, 144}};

    /** The apps of the home page, in order: icon file, the server's number, colour. */
    private record App(String id, String icon, int number, int colour) {
    }

    private static final List<App> APPS = List.of(
            new App("bus", "transfer", Phone.APP_BUS, 0xFFE8A020),
            new App("call", "contacts", Phone.APP_CALL, 0xFF30B050),
            new App("cameras", "cameras", Phone.APP_CAMERAS, 0xFF3070D0),
            new App("fire", "firefighters", Phone.APP_FIRE, 0xFFD03028),
            new App("tip", "tip", Phone.APP_TIP, 0xFF505050),
            new App("plane", "plane", Phone.APP_PLANE, 0xFF8040C0));

    private @Nullable App page;
    private int busCount = 5;
    private @Nullable EditBox callName;
    private @Nullable EditBox callText;
    private int ticks;
    private final boolean[] icons = new boolean[APPS.size()];

    public PhoneScreen() {
        super(Component.translatable("prigioni.phone.title"));
    }

    /** The apps on the home page: the plane only at the pyramid. */
    private List<App> apps() {
        Side side = this.minecraft == null || this.minecraft.player == null ? null : ModData.directorSide(this.minecraft.player);
        boolean pyramid = side != null && ClientState.tier(side) >= 6;
        return APPS.stream().filter(a -> pyramid || a.number != Phone.APP_PLANE).toList();
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private static Identifier icon(App app) {
        return Prigioni.id("textures/gui/app/" + app.icon + ".png");
    }

    @Override
    protected void init() {
        for (int i = 0; i < APPS.size(); i++) {
            this.icons[i] = this.minecraft.getResourceManager().getResource(icon(APPS.get(i))).isPresent();
        }
        this.build();
    }

    private boolean hasIcon(App app) {
        return this.icons[APPS.indexOf(app)];
    }

    private void build() {
        this.clearWidgets();
        this.callName = null;
        this.callText = null;
        if (this.page == null) {
            return;
        }
        // x, y: the phone's corner; the page sits on a dark sheet inside the screen, under the status bar
        int x = this.left();
        int y = this.top();
        this.addRenderableWidget(Button.builder(Component.literal("<"), b -> this.open(null)).bounds(x + 13, y + 25, 14, 14).build());
        int bx = x + 16;
        int bw = 88;
        switch (this.page.id) {
            case "bus" -> {
                this.addRenderableWidget(Button.builder(Component.literal("-"), b -> this.busCount = Math.max(1, this.busCount - 1))
                        .bounds(bx, y + 100, 24, 20).build());
                this.addRenderableWidget(Button.builder(Component.literal("+"), b -> this.busCount = Math.min(Transfers.BUS_SEATS, this.busCount + 1))
                        .bounds(bx + bw - 24, y + 100, 24, 20).build());
                this.addRenderableWidget(Button.builder(Component.translatable("prigioni.phone.bus.send"), b -> this.send(Phone.APP_BUS, this.busCount,
                        "", "")).bounds(bx, y + 128, bw, 20).build());
            }
            case "call" -> {
                this.callName = new EditBox(this.font, bx, y + 54, bw, 16, Component.translatable("prigioni.phone.call.name"));
                this.callName.setMaxLength(32);
                this.callName.setHint(Component.translatable("prigioni.phone.call.name_hint"));
                this.addRenderableWidget(this.callName);
                this.callText = new EditBox(this.font, bx, y + 86, bw, 16, Component.translatable("prigioni.phone.call.text"));
                this.callText.setMaxLength(120);
                this.callText.setHint(Component.translatable("prigioni.phone.call.text_hint"));
                this.addRenderableWidget(this.callText);
                this.addRenderableWidget(Button.builder(Component.translatable("prigioni.phone.call.send"), b -> {
                    String name = this.callName == null ? "" : this.callName.getValue();
                    String text = this.callText == null ? "" : this.callText.getValue();
                    if (!text.isBlank()) {
                        this.send(Phone.APP_CALL, 0, name, text);
                    }
                }).bounds(bx, y + 108, bw, 20).build());
                this.setInitialFocus(this.callName);
            }
            case "tip" -> this.addRenderableWidget(Button.builder(Component.translatable("prigioni.phone.tip.send"), b -> this.send(Phone.APP_TIP, 0, "",
                    "")).bounds(bx, y + 150, bw, 20).build());
            case "plane" -> this.addRenderableWidget(Button.builder(Component.translatable("prigioni.phone.plane.send"), b -> this.send(Phone.APP_PLANE, 0,
                    "", "")).bounds(bx, y + 150, bw, 20).build());
            default -> {
            }
        }
    }

    private void open(@Nullable App app) {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PHONE_TAP, 1.0F, 0.6F));
        // some apps do their thing at once
        if (app != null && (app.number == Phone.APP_CAMERAS || app.number == Phone.APP_FIRE)) {
            this.send(app.number, 0, "", "");
            return;
        }
        this.page = app;
        this.build();
    }

    private void send(int app, int number, String text, String text2) {
        ClientPlayNetworking.send(new Net.PhoneAction(app, number, text, text2));
        this.onClose();
    }

    private @Nullable App appAt(double mx, double my) {
        if (this.page != null) {
            return null;
        }
        List<App> apps = this.apps();
        for (int i = 0; i < apps.size(); i++) {
            int[] r = this.slot(i, apps.size());
            if (mx >= r[0] && mx < r[0] + 32 && my >= r[1] && my < r[1] + 42) {
                return apps.get(i);
            }
        }
        return null;
    }

    /** The top left corner of the i-th icon (with five apps the last one sits in the middle of its row). */
    private int[] slot(int i, int count) {
        int[] spot = count == 5 && i == 4 ? new int[]{44, 144} : ICON_SPOTS[Math.min(i, ICON_SPOTS.length - 1)];
        return new int[]{this.left() + spot[0], this.top() + spot[1]};
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        App app = this.appAt(event.x(), event.y());
        if (app != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.open(app);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        List<App> apps = this.apps();
        if (this.page == null && k >= InputConstants.KEY_1 && k < InputConstants.KEY_1 + apps.size()) {
            this.open(apps.get(k - InputConstants.KEY_1));
            return true;
        }
        if (this.page != null && event.isEscape()) {
            this.open(null);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void tick() {
        this.ticks++;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, this.width, this.height, 0x70000000);
        int x = this.left();
        int y = this.top();
        g.blit(RenderPipelines.GUI_TEXTURED, PHONE, x, y, 0.0F, 0.0F, W, H, W, H);
        // the status bar: the world's time on the left (the battery and the signal are drawn on the phone)
        long time = this.minecraft.level == null ? 0L : (this.minecraft.level.getOverworldClockTime() + 6000L) % 24000L;
        String clock = String.format("%02d:%02d", time / 1000, (time % 1000) * 60 / 1000);
        g.text(this.font, clock, x + 15, y + 13, 0xFFFFFFFF);
        Side side = this.minecraft.player == null ? null : ModData.directorSide(this.minecraft.player);
        if (this.page == null) {
            if (side != null) {
                // the money in a pill under the status bar
                Component cash = Component.literal(com.prigioni.prison.Money.format(ClientState.cash(side)));
                int cw = this.font.width(cash) + 10;
                g.fill(x + W / 2 - cw / 2, y + 27, x + W / 2 + cw / 2, y + 39, 0xA0000000);
                g.centeredText(this.font, cash, x + W / 2, y + 29, 0xFF9CFF8A);
            }
            this.home(g, mouseX, mouseY);
        } else {
            this.pageBody(g);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private void home(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        App hovered = this.appAt(mouseX, mouseY);
        List<App> apps = this.apps();
        for (int i = 0; i < apps.size(); i++) {
            App app = apps.get(i);
            int[] r = this.slot(i, apps.size());
            int ix = r[0];
            int iy = r[1] - (app == hovered ? 2 : 0);
            if (this.hasIcon(app)) {
                g.blit(RenderPipelines.GUI_TEXTURED, icon(app), ix, iy, 0.0F, 0.0F, 32, 32, 32, 32);
            } else {
                g.fill(ix + 2, iy, ix + 30, iy + 32, app.colour);
                g.fill(ix, iy + 2, ix + 32, iy + 30, app.colour);
                g.centeredText(this.font, Component.translatable("prigioni.phone.app." + app.id + ".glyph"), ix + 16, iy + 12, 0xFFFFFFFF);
            }
            Component label = Component.translatable("prigioni.phone.app." + app.id);
            g.pose().pushMatrix();
            g.pose().translate(ix + 16, iy + 34);
            float s = Math.min(0.75F, 33.0F / Math.max(1, this.font.width(label)));
            g.pose().scale(s, s);
            g.centeredText(this.font, label, 0, 0, 0xFFFFFFFF);
            g.pose().popMatrix();
        }
    }

    private void pageBody(GuiGraphicsExtractor g) {
        App app = this.page;
        if (app == null) {
            return;
        }
        int x = this.left();
        int y = this.top();
        // a dark sheet over the wallpaper (inside the round corners), the app's colour as its header
        g.fill(x + 13, y + 24, x + 107, y + 200, 0xC0101014);
        g.fill(x + 13, y + 24, x + 107, y + 40, app.colour);
        g.centeredText(this.font, Component.translatable("prigioni.phone.app." + app.id).withStyle(s -> s.withBold(true)), x + W / 2 + 7, y + 28,
                0xFFFFFFFF);
        int tx = x + 16;
        int tw = 88;
        switch (app.id) {
            case "bus" -> {
                this.lines(g, Component.translatable("prigioni.phone.bus.text"), tx, y + 46, tw);
                Component n = Component.literal(String.valueOf(this.busCount));
                g.pose().pushMatrix();
                g.pose().translate(x + W / 2.0F, y + 104);
                g.pose().scale(1.6F, 1.6F);
                g.centeredText(this.font, n, 0, 0, 0xFFFFFFFF);
                g.pose().popMatrix();
            }
            case "call" -> {
                g.text(this.font, Component.translatable("prigioni.phone.call.name"), tx, y + 44, 0xFFE0E0E0);
                g.text(this.font, Component.translatable("prigioni.phone.call.text"), tx, y + 76, 0xFFE0E0E0);
                this.lines(g, Component.translatable("prigioni.phone.call.help"), tx, y + 134, tw);
            }
            case "tip" -> this.lines(g, Component.translatable("prigioni.phone.tip.text"), tx, y + 46, tw);
            case "plane" -> this.lines(g, Component.translatable("prigioni.phone.plane.text"), tx, y + 46, tw);
            default -> {
            }
        }
    }

    private void lines(GuiGraphicsExtractor g, Component text, int x, int y, int w) {
        for (FormattedCharSequence line : this.font.split(text, w)) {
            g.text(this.font, line, x, y, 0xFFE8E8E8);
            y += 10;
        }
    }
}
