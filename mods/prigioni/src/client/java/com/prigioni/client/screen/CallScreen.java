package com.prigioni.client.screen;

import com.prigioni.ModSounds;
import com.prigioni.net.Net;
import com.prigioni.phone.Phone;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * The phone rings: who calls (the name the rival typed, true or not) and two buttons. Answer: you hear the message,
 * written letter by letter. A boss's offer ("@boss") asks yes or no: the boss pays five times as much.
 */
public class CallScreen extends Screen {
    public static final int W = 150;
    public static final int H = 240;
    private final String caller;
    private final String message;
    private final boolean boss;
    private boolean answered;
    private int ticks;
    private int answeredAt;

    public CallScreen(Net.Call call) {
        super(Component.translatable("prigioni.call.title"));
        this.boss = "@boss".equals(call.caller());
        this.caller = call.caller();
        this.message = call.message();
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int x = this.left() + 14;
        int y = this.top() + H - 60;
        int bw = (W - 28 - 6) / 2;
        if (this.boss) {
            this.addRenderableWidget(Button.builder(Component.translatable("prigioni.call.boss_yes"), b -> this.bossAnswer(true))
                    .bounds(x, y, bw, 20).build());
            this.addRenderableWidget(Button.builder(Component.translatable("prigioni.call.boss_no"), b -> this.bossAnswer(false))
                    .bounds(x + bw + 6, y, bw, 20).build());
        } else if (!this.answered) {
            this.addRenderableWidget(Button.builder(Component.translatable("prigioni.call.answer"), b -> this.answer()).bounds(x, y, bw, 20).build());
            this.addRenderableWidget(Button.builder(Component.translatable("prigioni.call.decline"), b -> this.hangUp()).bounds(x + bw + 6, y, bw, 20)
                    .build());
        } else {
            this.addRenderableWidget(Button.builder(Component.translatable("prigioni.call.hang_up"), b -> this.hangUp()).bounds(x, y, W - 28, 20)
                    .build());
        }
    }

    private void answer() {
        this.answered = true;
        this.answeredAt = this.ticks;
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PHONE_PICKUP, 1.0F, 0.8F));
        this.init();
    }

    private void hangUp() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PHONE_HANGUP, 1.0F, 0.8F));
        this.onClose();
    }

    private void bossAnswer(boolean yes) {
        ClientPlayNetworking.send(new Net.PhoneAction(Phone.APP_BOSS, yes ? 1 : 0, "", ""));
        this.hangUp();
    }

    /** Still ringing (the screen plays the ring until you answer). */
    public boolean ringing() {
        return !this.answered && !this.boss || this.boss && this.ticks < 600;
    }

    @Override
    public void tick() {
        this.ticks++;
        // nobody answers a boss for ever: the offer is gone after 30 s
        if (this.boss && this.ticks > 600) {
            this.onClose();
        }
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
        float t = this.ticks + a;
        // the phone shakes while it rings
        int shake = this.ringing() && !this.answered && ((int) t / 2) % 8 < 4 ? (int) (Mth.sin(t * 2.5F) * 2.0F) : 0;
        x += shake;
        g.fill(x + 3, y, x + W - 3, y + H, 0xFF111114);
        g.fill(x, y + 3, x + W, y + H - 3, 0xFF111114);
        int top = this.boss ? 0xFF3A0A0A : 0xFF0E2A1E;
        int bottom = this.boss ? 0xFF100404 : 0xFF061410;
        g.fillGradient(x + 8, y + 22, x + W - 8, y + H - 22, top, bottom);
        int cx = x + W / 2;
        g.centeredText(this.font, Component.translatable(this.boss ? "prigioni.call.unknown" : this.answered ? "prigioni.call.on_call"
                : "prigioni.call.incoming"), cx, y + 34, 0xFFB0B0B0);
        // a round picture: a question mark, or a hat for the boss
        int r = 22;
        int py = y + 52;
        g.fill(cx - r + 4, py, cx + r - 4, py + 2 * r, this.boss ? 0xFF5A1010 : 0xFF2A5A44);
        g.fill(cx - r, py + 4, cx + r, py + 2 * r - 4, this.boss ? 0xFF5A1010 : 0xFF2A5A44);
        g.pose().pushMatrix();
        g.pose().translate(cx, py + r - 8);
        g.pose().scale(2.2F, 2.2F);
        g.centeredText(this.font, Component.literal(this.boss ? "$" : "?"), 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
        Component name = this.boss ? Component.translatable("prigioni.call.boss_name") : Component.literal(this.caller);
        g.pose().pushMatrix();
        g.pose().translate(cx, py + 2 * r + 8);
        float s = Math.min(1.3F, (W - 24.0F) / Math.max(1, this.font.width(name)));
        g.pose().scale(s, s);
        g.centeredText(this.font, name, 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
        int ty = py + 2 * r + 26;
        Component body = null;
        if (this.boss) {
            body = Component.translatable("prigioni.call.boss_text", this.message);
        } else if (this.answered) {
            int shown = Math.min(this.message.length(), Math.max(0, (int) ((t - this.answeredAt - 8) * 1.2F)));
            body = Component.literal("\"" + this.message.substring(0, shown) + (shown < this.message.length() ? "_" : "\""));
        }
        if (body != null) {
            for (FormattedCharSequence line : this.font.split(body, W - 28)) {
                g.text(this.font, line, x + 14, ty, 0xFFE8E8E8);
                ty += 10;
            }
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }
}
