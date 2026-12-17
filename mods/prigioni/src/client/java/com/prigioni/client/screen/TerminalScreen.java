package com.prigioni.client.screen;

import com.prigioni.ModSounds;
import com.prigioni.client.ClientState;
import com.prigioni.data.Side;
import com.prigioni.net.Net;
import com.prigioni.prison.Money;
import com.prigioni.prison.Prisons;
import com.prigioni.prison.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The prison's computer (the director's terminal), a green screen: the level and the next one with its price,
 * the repair of what is broken, the money to take out in banknotes, and at the pyramid the deal with a super
 * criminal (who flies to the rival prison with a bomb).
 */
public class TerminalScreen extends Screen {
    /**
     * The monitor (textures/gui/terminal.png, 256 x 176): screen (8,8)-(247,167), title bar (12,12)-(243,25), text panel
     * (12,30)-(243,111), progress groove (12,116)-(243,127) with its fill (14,118)-(241,125), buttons (12,132)-(243,163).
     */
    public static final net.minecraft.resources.Identifier MONITOR = com.prigioni.Prigioni.id("textures/gui/terminal.png");
    public static final int W = 256;
    public static final int H = 176;
    private Side side;
    private long repairCost;
    private int missing;
    private int ticks;
    private final List<Button> buttons = new ArrayList<>();
    private Button upgrade;
    private Button repair;
    private Button nuke;

    public TerminalScreen(Net.OpenTerminal p) {
        super(Component.translatable("prigioni.terminal.title"));
        this.read(p);
    }

    private void read(Net.OpenTerminal p) {
        Side s = Side.byOrdinal(p.side());
        this.side = s == null ? Side.POOR : s;
        this.repairCost = p.repairCost();
        this.missing = p.missing();
    }

    public void update(Net.OpenTerminal p) {
        this.read(p);
        this.refresh();
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    @Override
    protected void init() {
        this.buttons.clear();
        int x = this.left();
        int y = this.top();
        // the banknotes: a row at the bottom of the text panel
        // (the poor prison's terminal hands out smaller sums than the rich one)
        long[] sums = this.side == Side.RICH ? new long[] {1_000L, 10_000L, 100_000L} : new long[] {100L, 1_000L, 10_000L};
        int bw = (228 - 3 * 3) / 4;
        for (int i = 0; i < sums.length; i++) {
            long sum = sums[i];
            this.add(Button.builder(Component.literal(Money.format(sum)), b -> this.send(Prisons.ACTION_WITHDRAW, sum))
                    .bounds(x + 14 + i * (bw + 3), y + 94, bw, 14).build());
        }
        this.add(Button.builder(Component.translatable("prigioni.terminal.all"), b -> this.send(Prisons.ACTION_WITHDRAW, Long.MAX_VALUE / 4))
                .bounds(x + 14 + 3 * (bw + 3), y + 94, bw, 14).build());
        // the big buttons: upgrade on top, repair and the deal under it
        this.upgrade = this.add(Button.builder(Component.empty(), b -> this.send(Prisons.ACTION_UPGRADE, 0L)).bounds(x + 13, y + 133, 230, 14).build());
        this.repair = this.add(Button.builder(Component.empty(), b -> this.send(Prisons.ACTION_REPAIR, 0L)).bounds(x + 13, y + 149, 230, 14).build());
        this.nuke = this.add(Button.builder(Component.translatable("prigioni.terminal.deal"), b -> this.send(Prisons.ACTION_NUKE, 0L))
                .bounds(x + 129, y + 149, 114, 14).build());
        this.refresh();
    }

    private Button add(Button b) {
        this.buttons.add(b);
        return this.addRenderableWidget(b);
    }

    private void refresh() {
        if (this.upgrade == null) {
            return;
        }
        int tier = ClientState.tier(this.side);
        Tier t = Tier.of(tier);
        Tier next = t.next();
        boolean building = ClientState.building(this.side);
        if (next == null) {
            this.upgrade.setMessage(Component.translatable("prigioni.terminal.max"));
            this.upgrade.active = false;
        } else {
            long cost = tier == 0 ? 0L : t.upgrade;
            this.upgrade.setMessage(Component.translatable("prigioni.terminal.upgrade", next.title(), Money.format(cost)));
            this.upgrade.active = !building && ClientState.cash(this.side) >= cost;
        }
        this.repair.setMessage(this.missing > 0 ? Component.translatable("prigioni.terminal.repair", this.missing, Money.format(this.repairCost))
                : Component.translatable("prigioni.terminal.nothing_to_repair"));
        this.repair.active = this.missing > 0 && !building;
        this.nuke.visible = tier >= 6;
        this.nuke.active = tier >= 6 && ClientState.supers(this.side) > 0;
        this.repair.setWidth(this.nuke.visible ? 114 : 230);
    }

    private void send(int action, long amount) {
        ClientPlayNetworking.send(new Net.TerminalAction(action, amount));
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.TYPING, 1.0F, 0.6F));
    }

    @Override
    public void tick() {
        this.ticks++;
        if (this.ticks % 10 == 0) {
            this.refresh();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, this.width, this.height, 0x90000000);
        int x = this.left();
        int y = this.top();
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, MONITOR, x, y, 0.0F, 0.0F, W, H, W, H);
        // a light band rolls down the screen
        int band = (int) ((this.ticks + a) * 1.5F) % (160 + 30) - 30;
        g.fill(x + 8, y + 8 + Mth.clamp(band, 0, 159), x + 248, y + 8 + Mth.clamp(band + 12, 0, 159), 0x0C40FF60);
        int green = 0xFF46FF6E;
        int dim = 0xFF1E9A3C;
        g.text(this.font, Component.literal("> ").append(this.side.prisonName()).withStyle(s -> s.withBold(true)), x + 16, y + 15, green);
        int tier = ClientState.tier(this.side);
        Tier t = Tier.of(tier);
        g.text(this.font, Component.translatable("prigioni.terminal.level", tier, t.title()), x + 16, y + 33, green);
        g.text(this.font, Component.translatable("prigioni.terminal.cash", Money.format(ClientState.cash(this.side))), x + 16, y + 44, green);
        g.text(this.font, Component.translatable("prigioni.terminal.prisoners", ClientState.prisoners(this.side),
                ClientState.capacity(this.side) + ClientState.supers(this.side), Money.format(t.income)), x + 16, y + 55, dim);
        g.text(this.font, Component.translatable("prigioni.terminal.withdraw"), x + 16, y + 82, dim);
        // the groove: the building works, or how much of the next level's price is in the safe
        boolean building = ClientState.building(this.side);
        float fill;
        Component label;
        if (building) {
            fill = Math.max(0.0F, ClientState.progress(this.side));
            label = Component.translatable("prigioni.terminal.building", Math.round(fill * 100));
        } else if (t.next() != null && tier > 0) {
            fill = Math.min(1.0F, ClientState.cash(this.side) / (float) Math.max(1L, t.upgrade));
            label = Component.translatable("prigioni.terminal.saving", t.next().title(), Math.round(fill * 100));
        } else {
            fill = 1.0F;
            label = Component.translatable(t.next() == null ? "prigioni.terminal.max" : "prigioni.terminal.free");
        }
        g.fill(x + 14, y + 118, x + 14 + Math.round(227 * fill), y + 126, building && (this.ticks / 8) % 2 == 0 ? 0xFF2ACF55 : 0xFF1E9A3C);
        g.text(this.font, label, x + 16, y + 66, building && (this.ticks / 8) % 2 == 0 ? green : dim);
        // a blinking cursor after the last line
        if ((this.ticks / 10) % 2 == 0) {
            g.fill(x + 236, y + 66, x + 241, y + 74, green);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }
}
