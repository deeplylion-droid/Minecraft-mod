package com.ondate.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.ondate.Ondate;
import com.ondate.abyss.AbyssPhase;
import com.ondate.client.ClientGame;
import com.ondate.client.abyss.AbyssClient;
import com.ondate.client.abyss.AbyssHud;
import com.ondate.client.hud.OndateHud;
import com.ondate.game.Phase;
import com.ondate.net.Net;
import com.ondate.server.Remote;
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
 * The director's remote: nine big buttons (also the keys 1-9) to prepare, go on, pause, call the boss, change
 * the time, move the centre, read the files again and stop everything; above them the scenario and the
 * minutes for the next game, and where the game is. Nothing goes in the chat: the answer of the server is
 * written on the remote.
 */
public final class RemoteScreen extends Screen {
    private static final Identifier TEX = Ondate.id("textures/gui/telecomando.png");
    private static final int W = 220;
    private static final int H = 176;
    /** The area inside the frame (from the GUI sheet). */
    private static final int AREA_X = 11;
    private static final int AREA_Y = 33;
    private static final int AREA_W = 198;
    private static final int BUTTON_W = 64;
    private static final int BUTTON_H = 29;
    private static final int GAP = 3;
    /** The minus of the number pad (SDL3 scancode). */
    private static final int KEYPAD_MINUS = 86;

    private static Net.@Nullable Remote data;
    private static String message = "";
    private static boolean messageError;
    private static long messageAt;

    private int minutes = 5;
    private int chosen;
    private long stopArmedAt = -1000;
    private int ticks;

    public RemoteScreen() {
        super(Component.translatable("ondate.remote.title"));
        if (data != null) {
            this.minutes = data.minutes();
            this.chosen = data.chosen();
        }
    }

    /** The server's answer: opens the remote, or updates it if it is open. */
    public static void receive(Net.Remote r) {
        Minecraft mc = Minecraft.getInstance();
        data = r;
        if (!r.message().isEmpty()) {
            message = r.message();
            messageError = r.error();
            messageAt = mc.level == null ? 0 : mc.level.getGameTime();
        }
        if (mc.gui.screen() instanceof RemoteScreen screen) {
            screen.minutes = r.minutes();
            screen.chosen = r.chosen();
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

    @Override
    protected void init() {
        int x0 = this.left() + AREA_X;
        int y0 = this.top() + 62;
        // row 1
        this.key(1, x0, y0, () -> Component.translatable("ondate.remote.prepare", this.minutes), () -> !running(),
                () -> press(Remote.PREPARE, this.minutes));
        this.key(2, x0 + BUTTON_W + GAP + 2, y0, () -> Component.translatable(nextLabel()), () -> running() && (ClientGame.phase() != Phase.BOSS || abyss())
                && ClientGame.phase() != Phase.VICTORY && ClientGame.phase() != Phase.DEFEAT, () -> press(Remote.NEXT, 0));
        this.key(3, x0 + 2 * (BUTTON_W + GAP + 2), y0, () -> Component.translatable(ClientGame.paused() && !ClientGame.is(Net.WAITING) ? "ondate.remote.resume" : "ondate.remote.pause"),
                () -> fighting() || ClientGame.phase() == Phase.PREPARING, () -> press(Remote.PAUSE, 0));
        // row 2
        int y1 = y0 + BUTTON_H + GAP;
        this.key(4, x0, y1, () -> Component.translatable("ondate.remote.boss"), () -> (fighting() || ClientGame.phase() == Phase.PREPARING)
                && ClientGame.phase() != Phase.BOSS && hasBoss(), () -> press(Remote.BOSS, 0));
        this.key(5, x0 + BUTTON_W + GAP + 2, y1, () -> Component.translatable("ondate.remote.less"), RemoteScreen::countdown,
                () -> press(Remote.TIME, -30));
        this.key(6, x0 + 2 * (BUTTON_W + GAP + 2), y1, () -> Component.translatable("ondate.remote.more"), RemoteScreen::countdown,
                () -> press(Remote.TIME, 30));
        // row 3
        int y2 = y1 + BUTTON_H + GAP;
        this.key(7, x0, y2, () -> Component.translatable("ondate.remote.centre"), () -> !fighting() && !abyss(), () -> press(Remote.CENTRE, 0));
        this.key(8, x0 + BUTTON_W + GAP + 2, y2, () -> Component.translatable("ondate.remote.reload"), () -> true, () -> press(Remote.RELOAD, 0));
        this.key(9, x0 + 2 * (BUTTON_W + GAP + 2), y2, () -> this.stopArmed() ? Component.translatable("ondate.remote.stop_sure")
                : Component.translatable("ondate.remote.stop"), RemoteScreen::running, this::stop);
        // the small arrows of the scenario and the minutes
        int sy = this.top() + 46;
        this.addRenderableWidget(new Small(this.left() + AREA_X + 2, sy, "◀", () -> !running(), () -> this.scenario(-1)));
        this.addRenderableWidget(new Small(this.left() + AREA_X + 118, sy, "▶", () -> !running(), () -> this.scenario(1)));
        this.addRenderableWidget(new Small(this.left() + AREA_X + 136, sy, "−", () -> !running(), () -> this.minutes(-1)));
        this.addRenderableWidget(new Small(this.left() + AREA_X + AREA_W - 16, sy, "+", () -> !running(), () -> this.minutes(1)));
    }

    private void key(int number, int x, int y, Supplier<Component> label, BooleanSupplier enabled, Runnable action) {
        this.addRenderableWidget(new Key(number, x, y, label, enabled, action));
    }

    private static boolean running() {
        Phase p = ClientGame.phase();
        return p.running() && p != Phase.VICTORY && p != Phase.DEFEAT;
    }

    private static boolean fighting() {
        return ClientGame.phase().fighting();
    }

    /** The house that sinks, not the waves around a bunker: the game that is on, or the scenario chosen for the next. */
    private static boolean abyss() {
        return ClientGame.is(Net.ABYSS) || !ClientGame.phase().running() && data != null && data.abyss();
    }

    private static boolean countdown() {
        Phase p = ClientGame.phase();
        if (abyss() && AbyssClient.running()) {
            AbyssPhase a = AbyssClient.phase();
            return a == AbyssPhase.BUILD || a == AbyssPhase.SIREN || a == AbyssPhase.STAGE || a == AbyssPhase.BOSS;
        }
        return p == Phase.PREPARING || p == Phase.ALARM || p == Phase.PAUSE;
    }

    private static boolean hasBoss() {
        Net.GameState s = ClientGame.state();
        return s == null || !s.boss().isEmpty();
    }

    private static String nextLabel() {
        if (abyss()) {
            return switch (ClientGame.phase()) {
                case PREPARING -> "ondate.remote.abyss.start";
                case ALARM -> "ondate.remote.abyss.now";
                default -> "ondate.remote.abyss.next";
            };
        }
        return switch (ClientGame.phase()) {
            case PREPARING -> "ondate.remote.next.start";
            case ALARM -> "ondate.remote.next.now";
            default -> "ondate.remote.next";
        };
    }

    private boolean stopArmed() {
        return this.ticks - this.stopArmedAt < 60;
    }

    private void stop() {
        if (this.stopArmed()) {
            this.stopArmedAt = -1000;
            press(Remote.STOP, 0);
        } else {
            this.stopArmedAt = this.ticks;
        }
    }

    private void scenario(int step) {
        if (data == null || data.ids().isEmpty()) {
            return;
        }
        this.chosen = Math.floorMod(this.chosen + step, data.ids().size());
        press(Remote.SCENARIO, this.chosen);
    }

    private void minutes(int step) {
        int[] steps = {1, 2, 3, 4, 5, 6, 8, 10, 12, 15, 20, 25, 30, 40, 50, 60};
        int i = 0;
        while (i < steps.length - 1 && steps[i] < this.minutes) {
            i++;
        }
        if (steps[i] != this.minutes && step < 0) {
            i = Math.max(0, i - 1) + 1;
        }
        i = Mth.clamp(i + step, 0, steps.length - 1);
        this.minutes = steps[i];
        press(Remote.MINUTES, this.minutes);
    }

    @Override
    public void tick() {
        this.ticks++;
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
        if (!running()) {
            if (k == InputConstants.KEY_LEFT) {
                this.scenario(-1);
                return true;
            }
            if (k == InputConstants.KEY_RIGHT) {
                this.scenario(1);
                return true;
            }
            if (k == InputConstants.KEY_UP || k == InputConstants.KEY_EQUALS || k == InputConstants.KEY_ADD) {
                this.minutes(1);
                return true;
            }
            if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_MINUS || k == KEYPAD_MINUS) {
                this.minutes(-1);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, this.width, this.height, 0x60000000);
        int x = this.left();
        int y = this.top();
        g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y, 0.0F, 0.0F, W, H, 256, 256);
        // where the game is
        Component st = status(a);
        int sw = this.font.width(st);
        int room = W - 28;
        if (sw > room) {
            // a long status (waiting for somebody, paused...) is made smaller to stay on the remote
            float k = room / (float) sw;
            g.pose().pushMatrix();
            g.pose().translate(x + W / 2.0F, y + 35 + 4.5F * (1.0F - k));
            g.pose().scale(k, k);
            g.centeredText(this.font, st, 0, 0, 0xFFFFFFFF);
            g.pose().popMatrix();
        } else {
            g.centeredText(this.font, st, x + W / 2, y + 35, 0xFFFFFFFF);
        }
        // the scenario and the minutes for the next game
        int sy = y + 46;
        g.fill(x + AREA_X + 14, sy, x + AREA_X + 116, sy + 13, 0xFF101418);
        g.fill(x + AREA_X + 150, sy, x + AREA_X + AREA_W - 18, sy + 13, 0xFF101418);
        String name = scenarioName();
        Component sc = Component.literal(this.font.plainSubstrByWidth(name, 98));
        g.centeredText(this.font, sc, x + AREA_X + 65, sy + 3, running() ? 0xFF909090 : 0xFF9CFF8A);
        g.centeredText(this.font, Component.translatable("ondate.remote.minutes", this.minutes), x + AREA_X + 165, sy + 3,
                running() ? 0xFF909090 : 0xFFFFD23C);
        super.extractRenderState(g, mouseX, mouseY, a);
        // the answer of the server, or the problems of the file, under the remote
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level == null ? 0 : mc.level.getGameTime();
        int ty = y + H + 4;
        if (!message.isEmpty() && now - messageAt < 120) {
            int w = this.font.width(message) + 8;
            g.fill(this.width / 2 - w / 2, ty - 2, this.width / 2 + w / 2, ty + 10, 0xC0000000);
            g.centeredText(this.font, message, this.width / 2, ty, messageError ? 0xFFFF6A5A : 0xFF8CF29A);
            ty += 14;
        }
        if (data != null && !data.problems().isEmpty() && !running()) {
            List<String> problems = data.problems();
            for (int i = 0; i < Math.min(3, problems.size()); i++) {
                String line = this.font.plainSubstrByWidth("⚠ " + problems.get(i), this.width - 20);
                g.centeredText(this.font, line, this.width / 2, ty, 0xFFFFC040);
                ty += 10;
            }
        }
        if (data != null && !data.director().isEmpty()) {
            g.text(this.font, Component.translatable("ondate.remote.director", data.director()), x + 6, y + H - 11, 0xFFB0B0A0);
        }
    }

    private static String scenarioName() {
        if (data == null || data.names().isEmpty()) {
            return "-";
        }
        Net.GameState s = ClientGame.state();
        int i = Mth.clamp(currentChosen(), 0, data.names().size() - 1);
        if (running() && s != null && !s.scenario().isEmpty()) {
            // the one being played
            i = data.names().indexOf(s.scenario());
            if (i < 0) {
                return s.scenario();
            }
        }
        int waves = i < data.waves().size() ? data.waves().get(i) : 0;
        String full = data.names().get(i) + " (" + waves + ")";
        // a long name does not fit in the box: the file's name is shorter ("dinosauri (8)")
        if (Minecraft.getInstance().font.width(full) > 98 && i < data.ids().size()) {
            return data.ids().get(i) + " (" + waves + ")";
        }
        return full;
    }

    private static int currentChosen() {
        Minecraft mc = Minecraft.getInstance();
        return mc.gui.screen() instanceof RemoteScreen r ? r.chosen : data == null ? 0 : data.chosen();
    }

    private static Component status(float partial) {
        Net.GameState s = ClientGame.state();
        Phase p = ClientGame.phase();
        String clock = OndateHud.clock(ClientGame.remaining(partial));
        boolean dive = abyss() && AbyssClient.phase() == AbyssPhase.DIVE;
        Component c = abyss() && p == Phase.ALARM ? Component.translatable("ondate.remote.status.abyss.alarm", clock)
                : dive ? Component.translatable("ondate.remote.status.abyss.dive", s == null ? "" : s.waveName(), AbyssHud.metres(AbyssClient.depth(partial)))
                : abyss() && p == Phase.WAVE ? Component.translatable("ondate.remote.status.abyss.stage", s == null ? 0 : s.wave(), s == null ? 0 : s.waves(), clock)
                : switch (p) {
            case IDLE -> Component.translatable("ondate.remote.status.idle");
            case PREPARING -> Component.translatable("ondate.remote.status.prepare", clock);
            case ALARM -> s != null && s.wave() > s.waves() ? Component.translatable("ondate.remote.status.boss_alarm", clock)
                    : Component.translatable("ondate.remote.status.alarm", s == null ? 0 : s.wave(), clock);
            case WAVE -> Component.translatable("ondate.remote.status.wave", s == null ? 0 : s.wave(), s == null ? 0 : s.waves(),
                    s == null ? 0 : s.left());
            case PAUSE -> Component.translatable("ondate.remote.status.pause", clock);
            case BOSS -> Component.translatable("ondate.remote.status.boss", s == null ? 0 : s.left());
            case VICTORY -> Component.translatable("ondate.hud.victory");
            case DEFEAT -> Component.translatable("ondate.hud.defeat");
        };
        if (ClientGame.is(Net.WAITING)) {
            c = Component.translatable("ondate.remote.status.waiting").append(" · ").append(c);
        } else if (ClientGame.paused()) {
            c = Component.translatable("ondate.remote.status.paused").append(" · ").append(c);
        }
        return c;
    }

    // ------------------------------------------------------------------ the buttons

    /** A big button of the remote, drawn with the frames of the GUI sheet. */
    static final class Key extends AbstractButton {
        final int number;
        private final Supplier<Component> label;
        private final BooleanSupplier enabled;
        final Runnable action;

        Key(int number, int x, int y, Supplier<Component> label, BooleanSupplier enabled, Runnable action) {
            super(x, y, BUTTON_W, BUTTON_H, flat(label.get()));
            this.number = number;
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
            Component text = this.label.get();
            this.setMessage(flat(text));
            int u = !this.active ? 128 : this.isHoveredOrFocused() ? 64 : 0;
            int x = this.getX();
            int y = this.getY();
            // nine-slice the 64x40 frame into 64x29: top 8 rows, middle stretched, bottom 8 rows
            g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y, u, 184, BUTTON_W, 8, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y + 8, u, 192, BUTTON_W, BUTTON_H - 16, BUTTON_W, 24, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y + BUTTON_H - 8, u, 216, BUTTON_W, 8, 256, 256);
            Minecraft mc = Minecraft.getInstance();
            int colour = this.active ? 0xFFFFFFFF : 0xFFA0A0A0;
            String s = text.getString();
            String[] lines = s.split("\n");
            int lh = 10;
            int ty = y + (BUTTON_H - lines.length * lh) / 2 + 1;
            for (String line : lines) {
                int w = mc.font.width(line);
                if (w > BUTTON_W - 6) {
                    // a word too long for the button ("Premi ancora"): a little smaller
                    float k = (BUTTON_W - 6) / (float) w;
                    g.pose().pushMatrix();
                    g.pose().translate(x + BUTTON_W / 2.0F, ty + 4.0F * (1.0F - k));
                    g.pose().scale(k, k);
                    g.centeredText(mc.font, line, 0, 0, colour);
                    g.pose().popMatrix();
                } else {
                    g.centeredText(mc.font, line, x + BUTTON_W / 2, ty, colour);
                }
                ty += lh;
            }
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

        /** The label on one line (the button draws it on two). */
        private static Component flat(Component c) {
            return Component.literal(c.getString().replace('\n', ' '));
        }
    }

    /** A small arrow of the selectors. */
    static final class Small extends AbstractButton {
        private final BooleanSupplier enabled;
        private final Runnable action;

        Small(int x, int y, String label, BooleanSupplier enabled, Runnable action) {
            super(x, y, 14, 13, Component.literal(label));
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
            int bg = !this.active ? 0xFF2A2A2A : this.isHoveredOrFocused() ? 0xFF8A9A4A : 0xFF5A6A30;
            g.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), 0xFF000000);
            g.fill(this.getX() + 1, this.getY() + 1, this.getX() + this.getWidth() - 1, this.getY() + this.getHeight() - 1, bg);
            g.centeredText(Minecraft.getInstance().font, this.getMessage(), this.getX() + this.getWidth() / 2, this.getY() + 3,
                    this.active ? 0xFFFFFFFF : 0xFF808080);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE, this.getMessage());
        }
    }
}
