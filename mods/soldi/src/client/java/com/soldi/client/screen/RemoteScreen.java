package com.soldi.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.soldi.Soldi;
import com.soldi.client.ClientMatch;
import com.soldi.client.Faces;
import com.soldi.client.SoldiClient;
import com.soldi.net.Net;
import com.soldi.server.Remote;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The director's remote: nine big buttons (also the keys 1-9) with the events of the file, and a row below with
 * start/stop, pause, the amount for the next match and "read the file again". The answer is written on the
 * remote, never in the chat.
 */
public final class RemoteScreen extends Screen {
    private static final Identifier TEX = Soldi.id("textures/gui/telecomando.png");
    private static final int W = 220;
    private static final int H = 176;
    private static final int AREA_X = 11;
    private static final int AREA_W = 198;
    private static final int BUTTON_W = 64;
    private static final int BUTTON_H = 31;
    private static final int GAP = 3;
    private static final int PER_PAGE = 9;

    private static Net.@Nullable Remote data;
    private static String message = "";
    private static boolean messageError;
    private static long messageAt;

    private int amount = 100;
    private int page;
    private int ticks;
    private long stopArmedAt = -1000;

    public RemoteScreen() {
        super(Component.translatable("soldi.remote.title"));
        if (data != null) {
            this.amount = data.amount();
        }
    }

    /** The server's answer: opens the remote, or updates it if it is open. */
    public static void receive(Net.Remote r) {
        Minecraft mc = Minecraft.getInstance();
        boolean other = data == null || !data.buttons().equals(r.buttons());
        data = r;
        if (!r.message().isEmpty()) {
            message = r.message();
            messageError = r.error();
            messageAt = mc.level == null ? 0 : mc.level.getGameTime();
        }
        if (mc.gui.screen() instanceof RemoteScreen screen) {
            screen.amount = r.amount();
            if (other) {
                screen.rebuildWidgets();
            }
        } else if (r.open()) {
            message = "";
            mc.gui.setScreen(new RemoteScreen());
        }
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private static void press(int action, int number) {
        ClientPlayNetworking.send(new Net.Press(action, number));
    }

    private static List<Net.Button> buttons() {
        return data == null ? List.of() : data.buttons();
    }

    private int pages() {
        return Math.max(1, (buttons().size() + PER_PAGE - 1) / PER_PAGE);
    }

    @Override
    protected void init() {
        int x0 = this.left() + AREA_X;
        int y0 = this.top() + 48;
        List<Net.Button> all = buttons();
        this.page = Math.min(this.page, this.pages() - 1);
        for (int i = 0; i < PER_PAGE; i++) {
            int k = this.page * PER_PAGE + i;
            if (k >= all.size()) {
                break;
            }
            Net.Button b = all.get(k);
            this.addRenderableWidget(new Key(i + 1, x0 + i % 3 * (BUTTON_W + GAP), y0 + i / 3 * (BUTTON_H + GAP), b.icon(), b.name(),
                    () -> ClientMatch.running() && !ClientMatch.paused(), () -> press(Remote.EVENT, k)));
        }
        int y = this.top() + H - 24;
        this.addRenderableWidget(new Small(x0, y, 52, () -> ClientMatch.running() ? "ferma" : "avvia",
                () -> ClientMatch.running() ? Component.translatable(this.stopArmed() ? "soldi.remote.stop_sure" : "soldi.remote.stop") : Component.translatable("soldi.remote.start"),
                () -> true, this::startOrStop));
        this.addRenderableWidget(new Small(x0 + 54, y, 52, () -> ClientMatch.paused() ? "avvia" : "pausa",
                () -> Component.translatable(ClientMatch.paused() ? "soldi.remote.resume" : "soldi.remote.pause"), ClientMatch::running, () -> press(Remote.PAUSE, 0)));
        this.addRenderableWidget(new Small(x0 + 108, y, 52, () -> "ricarica", () -> Component.translatable("soldi.remote.reload"), () -> true, () -> press(Remote.RELOAD, 0)));
        // the amount for the next match, or the page of the events
        this.addRenderableWidget(new Small(x0 + 162, y, 17, () -> "", () -> Component.literal(ClientMatch.running() ? "◀" : "−"),
                () -> !ClientMatch.running() || this.pages() > 1, () -> this.change(-1)));
        this.addRenderableWidget(new Small(x0 + 181, y, 17, () -> "", () -> Component.literal(ClientMatch.running() ? "▶" : "+"),
                () -> !ClientMatch.running() || this.pages() > 1, () -> this.change(1)));
    }

    private boolean stopArmed() {
        return this.ticks - this.stopArmedAt < 60;
    }

    private void startOrStop() {
        if (!ClientMatch.running()) {
            press(Remote.START, this.amount);
        } else if (this.stopArmed()) {
            this.stopArmedAt = -1000;
            press(Remote.STOP, 0);
        } else {
            this.stopArmedAt = this.ticks;
        }
    }

    private void change(int step) {
        if (ClientMatch.running()) {
            this.page = Math.floorMod(this.page + step, this.pages());
            this.rebuildWidgets();
            return;
        }
        int[] steps = {10, 20, 30, 50, 75, 100, 150, 200, 300, 500, 750, 1000, 1500, 2000, 3000, 5000, 10000};
        int i = 0;
        while (i < steps.length - 1 && steps[i] < this.amount) {
            i++;
        }
        if (steps[i] != this.amount && step < 0) {
            i = Math.max(0, i - 1) + 1;
        } else if (steps[i] != this.amount && step > 0) {
            i--;
        }
        this.amount = steps[Mth.clamp(i + step, 0, steps.length - 1)];
        press(Remote.AMOUNT, this.amount);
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
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        int n = k >= InputConstants.KEY_1 && k <= InputConstants.KEY_9 ? k - InputConstants.KEY_1 + 1
                : k >= InputConstants.KEY_NUMPAD1 && k <= InputConstants.KEY_NUMPAD9 ? k - InputConstants.KEY_NUMPAD1 + 1 : 0;
        if (n > 0) {
            for (var child : this.children()) {
                if (child instanceof Key key && key.number == n) {
                    if (key.active) {
                        key.playDownSound(Minecraft.getInstance().getSoundManager());
                        key.action.run();
                    }
                    return true;
                }
            }
        }
        if (k == InputConstants.KEY_LEFT || k == InputConstants.KEY_RIGHT) {
            this.change(k == InputConstants.KEY_LEFT ? -1 : 1);
            return true;
        }
        if (SoldiClient.REMOTE.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, this.width, this.height, 0x60000000);
        int x = this.left();
        int y = this.top();
        g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y, 0.0F, 0.0F, W, H, 256, 256);
        Component st = this.status(a);
        int sw = this.font.width(st);
        float k = Math.min(1.0F, (AREA_W - 8) / (float) sw);
        g.pose().pushMatrix();
        g.pose().translate(x + W / 2.0F, y + 35 + 4.0F * (1.0F - k));
        g.pose().scale(k, k);
        g.centeredText(this.font, st, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
        super.extractRenderState(g, mouseX, mouseY, a);
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level == null ? 0 : mc.level.getGameTime();
        int ty = y + H + 4;
        if (!message.isEmpty() && now - messageAt < 120) {
            int w = this.font.width(message) + 8;
            g.fill(this.width / 2 - w / 2, ty - 2, this.width / 2 + w / 2, ty + 10, 0xC0000000);
            g.centeredText(this.font, message, this.width / 2, ty, messageError ? 0xFFFF6A5A : 0xFF8CF29A);
            ty += 14;
        }
        if (data != null) {
            for (String p : data.problems()) {
                g.centeredText(this.font, this.font.plainSubstrByWidth("⚠ " + p, this.width - 20), this.width / 2, ty, 0xFFFFC040);
                ty += 10;
            }
        }
    }

    private Component status(float partial) {
        Net.MatchState s = ClientMatch.state();
        return switch (ClientMatch.phase()) {
            case IDLE -> Component.translatable("soldi.remote.status.idle", ClientMatch.euros(this.amount));
            case FINISHED -> Component.translatable("soldi.remote.status.finished", ClientMatch.euros(this.amount));
            case RUNNING -> {
                int in = 0;
                int all = 0;
                if (s != null) {
                    for (Net.Entry e : s.players()) {
                        if (!e.watcher()) {
                            all++;
                            in += e.out() ? 0 : 1;
                        }
                    }
                }
                float tax = ClientMatch.taxLeft(partial);
                Component c = Component.translatable("soldi.remote.status.running", in, all, tax < 0.0F ? "-" : ClientMatch.clock(tax));
                yield ClientMatch.paused() ? Component.translatable("soldi.remote.status.paused").append(" · ").append(c) : c;
            }
        };
    }

    // ------------------------------------------------------------------ the buttons

    /** A big button with its icon, drawn with the frames of the sheet. */
    static final class Key extends AbstractButton {
        final int number;
        private final String icon;
        private final BooleanSupplier enabled;
        final Runnable action;

        Key(int number, int x, int y, String icon, String name, BooleanSupplier enabled, Runnable action) {
            super(x, y, BUTTON_W, BUTTON_H, Component.literal(name));
            this.number = number;
            this.icon = icon;
            this.enabled = enabled;
            this.action = action;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (this.active) {
                this.action.run();
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            this.active = this.enabled.getAsBoolean();
            int u = !this.active ? 128 : this.isHoveredOrFocused() ? 64 : 0;
            int x = this.getX();
            int y = this.getY();
            g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y, u, 184, BUTTON_W, 8, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y + 8, u, 192, BUTTON_W, BUTTON_H - 16, BUTTON_W, 24, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y + BUTTON_H - 8, u, 216, BUTTON_W, 8, 256, 256);
            Minecraft mc = Minecraft.getInstance();
            Faces.icon(g, this.icon, x + BUTTON_W / 2.0F - 8.0F, y + 3, 16.0F, this.active ? -1 : 0xFF808080);
            String name = this.getMessage().getString();
            float k = Math.min(0.8F, (BUTTON_W - 6) / (float) mc.font.width(name));
            g.pose().pushMatrix();
            g.pose().translate(x + BUTTON_W / 2.0F, y + 20.0F + 4.0F * (0.8F - k));
            g.pose().scale(k, k);
            g.centeredText(mc.font, name, 0, 0, this.active ? 0xFFFFFFFF : 0xFF909090);
            g.pose().popMatrix();
            g.pose().pushMatrix();
            g.pose().translate(x + 4, y + 3);
            g.pose().scale(0.6F, 0.6F);
            g.text(mc.font, String.valueOf(this.number), 0, 0, this.active ? 0xFFFFE070 : 0xFF707070);
            g.pose().popMatrix();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    /** A small button of the last row. */
    static final class Small extends AbstractButton {
        private final Supplier<String> icon;
        private final Supplier<Component> label;
        private final BooleanSupplier enabled;
        private final Runnable action;

        Small(int x, int y, int w, Supplier<String> icon, Supplier<Component> label, BooleanSupplier enabled, Runnable action) {
            super(x, y, w, 14, label.get());
            this.icon = icon;
            this.label = label;
            this.enabled = enabled;
            this.action = action;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (this.active) {
                this.action.run();
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            this.active = this.enabled.getAsBoolean();
            this.setMessage(this.label.get());
            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            g.fill(x, y, x + w, y + 14, 0xFF000000);
            g.fill(x + 1, y + 1, x + w - 1, y + 13, !this.active ? 0xFF2A2A2A : this.isHoveredOrFocused() ? 0xFF9A7A28 : 0xFF5C4818);
            Minecraft mc = Minecraft.getInstance();
            String icon = this.icon.get();
            int from = icon.isEmpty() ? 0 : 11;
            if (!icon.isEmpty()) {
                Faces.icon(g, icon, x + 2, y + 2, 10.0F, this.active ? -1 : 0xFF808080);
            }
            float k = Math.min(0.85F, (w - from - 4) / (float) Math.max(1, mc.font.width(this.getMessage())));
            g.pose().pushMatrix();
            g.pose().translate(x + from + (w - from) / 2.0F, y + 3.0F + 4.0F * (1.0F - k));
            g.pose().scale(k, k);
            g.centeredText(mc.font, this.getMessage(), 0, 0, this.active ? 0xFFFFFFFF : 0xFF808080);
            g.pose().popMatrix();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE, this.getMessage());
        }
    }
}
