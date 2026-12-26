package com.soldi.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.soldi.ModSounds;
import com.soldi.Soldi;
import com.soldi.client.ClientMatch;
import com.soldi.client.SoldiClient;
import com.soldi.client.Sounds;
import com.soldi.item.BanknoteItem;
import com.soldi.net.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** The open wallet: how much is in it, and the seven banknotes to take out (click, or the keys 1-7; shift = ten). */
public final class WalletScreen extends Screen {
    private static final Identifier TEX = Soldi.id("textures/gui/portafoglio_aperto.png");
    private static final int W = 248;
    private static final int H = 150;
    private static final int NOTE_W = 52;
    private static final int NOTE_H = 26;

    private final long[] taken = new long[BanknoteItem.VALUES.length];
    private int ticks;

    public WalletScreen() {
        super(Component.translatable("soldi.wallet.title"));
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private int noteX(int i) {
        int row = i < 4 ? 4 : 3;
        int k = i < 4 ? i : i - 4;
        int wide = row * NOTE_W + (row - 1) * 4;
        return this.left() + (W - wide) / 2 + k * (NOTE_W + 4);
    }

    private int noteY(int i) {
        return this.top() + (i < 4 ? 54 : 97);
    }

    private static int balance() {
        Net.Entry me = ClientMatch.mine();
        return me == null ? 0 : me.balance();
    }

    @Override
    protected void init() {
        Sounds.ui(ModSounds.WALLET, 1.0F, 0.8F);
    }

    @Override
    public void tick() {
        this.ticks++;
        if (!ClientMatch.playing()) {
            this.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void take(int i, boolean many) {
        int value = BanknoteItem.VALUES[i];
        if (balance() - 1 < value) {
            Sounds.ui(ModSounds.ERROR, 1.0F, 0.6F);
            return;
        }
        ClientPlayNetworking.send(new Net.Withdraw(value, many ? 10 : 1));
        this.taken[i] = this.ticks + 1L;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (int i = 0; i < BanknoteItem.VALUES.length; i++) {
                if (this.over(i, event.x(), event.y())) {
                    this.take(i, event.hasShiftDown());
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean over(int i, double mx, double my) {
        int x = this.noteX(i);
        int y = this.noteY(i);
        return mx >= x && mx < x + NOTE_W && my >= y && my < y + NOTE_H + 11;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        int n = k >= InputConstants.KEY_1 && k <= InputConstants.KEY_7 ? k - InputConstants.KEY_1
                : k >= InputConstants.KEY_NUMPAD1 && k <= InputConstants.KEY_NUMPAD7 ? k - InputConstants.KEY_NUMPAD1 : -1;
        if (n >= 0) {
            this.take(n, event.hasShiftDown());
            return true;
        }
        if (SoldiClient.WALLET.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, this.width, this.height, 0x70000000);
        int x = this.left();
        int y = this.top();
        g.blit(RenderPipelines.GUI_TEXTURED, TEX, x, y, 0.0F, 0.0F, W, H, 256, 256);
        int balance = balance();
        String text = ClientMatch.euros(balance);
        g.pose().pushMatrix();
        g.pose().translate(x + W / 2.0F, y + 18);
        g.pose().scale(2.0F, 2.0F);
        Net.MatchState s = ClientMatch.state();
        g.centeredText(this.font, text, 0, 0, s != null && balance <= s.broke() ? 0xFFFF6050 : 0xFF8CF29A);
        g.pose().popMatrix();
        for (int i = 0; i < BanknoteItem.VALUES.length; i++) {
            int value = BanknoteItem.VALUES[i];
            boolean can = balance - 1 >= value;
            boolean over = this.over(i, mouseX, mouseY);
            float since = this.ticks + a - this.taken[i];
            // a note that was just taken flies up out of the wallet
            float lift = over && can ? 3.0F : 0.0F;
            int nx = this.noteX(i);
            int ny = this.noteY(i);
            note(g, value, nx, ny - lift, can ? -1 : 0xFF505050);
            if (this.taken[i] > 0 && since >= 0.0F && since < 8.0F) {
                note(g, value, nx, ny - 6.0F - since * 7.0F, ARGB.white(1.0F - since / 8.0F));
            }
            String label = String.valueOf(value);
            g.centeredText(this.font, "€ " + label, nx + NOTE_W / 2, ny + NOTE_H + 2, can ? over ? 0xFFFFE070 : 0xFFF0E0C0 : 0xFF706050);
            g.pose().pushMatrix();
            g.pose().translate(nx + 1, ny + NOTE_H + 3);
            g.pose().scale(0.6F, 0.6F);
            g.text(this.font, String.valueOf(i + 1), 0, 0, 0xFFB09060);
            g.pose().popMatrix();
        }
        Component tip = Component.translatable("soldi.wallet.tip");
        g.centeredText(this.font, tip, this.width / 2, y + H + 6, 0xFFE0D8C8);
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private static void note(GuiGraphicsExtractor g, int value, float x, float y, int colour) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(NOTE_W / 64.0F, NOTE_H / 32.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, Soldi.id("textures/gui/banconota/" + value + ".png"), 0, 0, 0.0F, 0.0F, 64, 32, 64, 32, 64, 32, colour);
        g.pose().popMatrix();
    }
}
