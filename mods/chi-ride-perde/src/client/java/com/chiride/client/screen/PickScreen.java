package com.chiride.client.screen;

import com.chiride.client.ChiRideClient;
import com.chiride.client.ClientMatch;
import com.chiride.client.Faces;
import com.chiride.client.hud.Art;
import com.chiride.client.hud.Text;
import com.chiride.client.hud.VarHud;
import com.chiride.game.Temptation;
import com.chiride.net.Net;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

/** Z: whoever still plays chooses who laughed, a ghost chooses what will make them laugh. Click, or the numbers. The game goes on. */
public class PickScreen extends Screen {
    private record Card(Component name, @Nullable UUID face, @Nullable Temptation tempt, boolean can) {
    }

    private static final int W = 62;
    private static final int H = 66;
    private static final int GAP = 6;

    private final boolean ghost = ClientMatch.ghost();
    /** Z was let go since it opened: only then does Z close it (the held key repeats). */
    private boolean letGo;

    public PickScreen() {
        super(Component.empty());
        this.letGo = !ChiRideClient.VAR.isDown();
    }

    /** Is there anything to choose now? */
    public static boolean useful() {
        if (!ClientMatch.counts() || ClientMatch.me() == null) {
            return false;
        }
        return ClientMatch.ghost() ? ClientMatch.ghostWait() <= 0 && ClientMatch.tempt() == null : ClientMatch.flag(Net.ACCUSE);
    }

    private List<Card> cards() {
        List<Card> out = new ArrayList<>();
        if (this.ghost) {
            for (Temptation t : Temptation.values()) {
                out.add(new Card(Component.translatable("chiride.tentazione." + t.id), null, t, ClientMatch.possible(t)));
            }
            return out;
        }
        for (Net.Person p : ClientMatch.people()) {
            if (this.minecraft.player != null && !p.id().equals(this.minecraft.player.getUUID()) && !p.is(Net.OUT)) {
                out.add(new Card(Component.literal(p.name()), p.id(), null, p.is(Net.ONLINE)));
            }
        }
        return out;
    }

    private int columns(int n) {
        return Math.max(1, Math.min(n, Math.min(this.ghost ? 4 : 6, (this.width - 16) / (W + GAP))));
    }

    private int[] place(int i, int n) {
        int columns = this.columns(n);
        int rows = (n + columns - 1) / columns;
        int inRow = i / columns == rows - 1 ? n - columns * (rows - 1) : columns;
        int x = this.width / 2 - (inRow * (W + GAP) - GAP) / 2 + i % columns * (W + GAP);
        int y = this.height / 2 - (rows * (H + GAP) - GAP) / 2 + 12 + i / columns * (H + GAP);
        return new int[]{x, y};
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (!ChiRideClient.VAR.isDown()) {
            this.letGo = true;
        }
        // while the VAR is open nobody can accuse anybody
        if (!useful() || !this.ghost && VarHud.showing()) {
            this.onClose();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, this.width, this.height, 0x70100818);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial);
        List<Card> cards = this.cards();
        int top = cards.isEmpty() ? this.height / 2 : this.place(0, cards.size())[1];
        Component title = Component.translatable(this.ghost ? "chiride.scegli.tentazione" : "chiride.scegli.accusa");
        Component under = Component.translatable(this.ghost ? "chiride.scegli.tentazione.sotto" : "chiride.scegli.accusa.sotto");
        Text.centered(g, this.font, title, this.width / 2.0F, top - 40.0F, Text.fit(this.font, title, this.width - 20.0F, 1.8F), 0xFFFFD24A);
        Text.centered(g, this.font, under, this.width / 2.0F, top - 18.0F, Text.fit(this.font, under, this.width - 20.0F, 1.0F), 0xFFFFFFFF);
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            int[] at = this.place(i, cards.size());
            boolean over = c.can && mouseX >= at[0] && mouseX < at[0] + W && mouseY >= at[1] && mouseY < at[1] + H;
            g.fill(at[0], at[1], at[0] + W, at[1] + H, over ? 0xE05A2A50 : 0xD0241428);
            g.outline(at[0], at[1], W, H, over ? 0xFFFFE080 : c.can ? 0xFFB07038 : 0xFF504050);
            int tint = c.can ? 0xFFFFFFFF : 0xFF605860;
            if (c.face != null) {
                Faces.draw(g, c.face, at[0] + 15, at[1] + 8, 32, tint);
                Art.draw(g, com.chiride.ChiRide.id("textures/gui/vietato.png"), at[0] + 38.0F, at[1] + 28.0F, 64, 64, 0.28F, over ? 0xFFFFFFFF : 0x00FFFFFF);
            } else if (c.tempt != null) {
                Art.draw(g, Art.icon(c.tempt), at[0] + 13.0F, at[1] + 6.0F, 32, 32, 36.0F / 32.0F, tint);
            }
            Text.centered(g, this.font, c.name, at[0] + W / 2.0F, at[1] + 50.0F, Text.fit(this.font, c.name, W - 6.0F, 0.95F), ARGB.opaque(c.can ? 0xFFFFFF : 0x807880));
            Text.left(g, this.font, Component.literal(String.valueOf(i + 1)), at[0] + 4.0F, at[1] + 4.0F, 1.0F, 0xFFFFD24A);
        }
    }

    private void choose(int i) {
        List<Card> cards = this.cards();
        if (i < 0 || i >= cards.size() || !cards.get(i).can) {
            return;
        }
        Card c = cards.get(i);
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        if (c.face != null) {
            ClientPlayNetworking.send(new Net.Accuse(c.face));
        } else if (c.tempt != null) {
            ClientPlayNetworking.send(new Net.Haunt(c.tempt.ordinal()));
        }
        this.onClose();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int n = this.cards().size();
            for (int i = 0; i < n; i++) {
                int[] at = this.place(i, n);
                if (event.x() >= at[0] && event.x() < at[0] + W && event.y() >= at[1] && event.y() < at[1] + H) {
                    this.choose(i);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (int i = 0; i < 9; i++) {
            if (this.minecraft.options.keyHotbarSlots[i].matches(event)) {
                this.choose(i);
                return true;
            }
        }
        if (ChiRideClient.VAR.matches(event)) {
            if (VarHud.canVote()) {
                ChiRideClient.vote();
                this.onClose();
            } else if (this.letGo) {
                this.onClose();
            }
            return true;
        }
        return super.keyPressed(event);
    }
}
