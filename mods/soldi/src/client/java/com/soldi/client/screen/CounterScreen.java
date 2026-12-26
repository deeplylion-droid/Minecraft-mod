package com.soldi.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.soldi.ModSounds;
import com.soldi.Soldi;
import com.soldi.client.ClientMatch;
import com.soldi.client.Sounds;
import com.soldi.economy.Counter;
import com.soldi.net.Net;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The counter: everything you have that it buys, with what it pays for all of it. Click = sell all, right click = one euro's worth. */
public final class CounterScreen extends Screen {
    private static final Identifier TEX = Soldi.id("textures/gui/banco.png");
    private static final int W = 248;
    private static final int H = 186;
    private static final int CELL_W = 26;
    private static final int CELL_H = 34;
    private static final int COLUMNS = 8;
    private static final int ROWS = 4;

    private record Goods(Item item, ItemStack sample, int count, double price, int euros) {
    }

    private final BlockPos pos;
    private List<Goods> goods = new ArrayList<>();
    private int page;

    public CounterScreen(BlockPos pos) {
        super(Component.translatable("soldi.counter.title"));
        this.pos = pos;
    }

    @Override
    protected void init() {
        this.collect();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientMatch.playing() || mc.player == null || mc.player.position().distanceToSqr(this.pos.getX() + 0.5, this.pos.getY() + 1.0, this.pos.getZ() + 0.5) > 64.0) {
            this.onClose();
            return;
        }
        this.collect();
    }

    private void collect() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        Map<Item, int[]> counts = new LinkedHashMap<>();
        Map<Item, ItemStack> samples = new LinkedHashMap<>();
        Inventory inv = mc.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && ClientMatch.sale(s) > 0.0) {
                counts.computeIfAbsent(s.getItem(), k -> new int[1])[0] += s.getCount();
                samples.putIfAbsent(s.getItem(), s);
            }
        }
        List<Goods> out = new ArrayList<>();
        counts.forEach((item, n) -> {
            ItemStack s = samples.get(item);
            double price = ClientMatch.sale(s);
            // tools are sold one by one
            int count = s.isDamageableItem() ? 1 : n[0];
            out.add(new Goods(item, s, n[0], price, Counter.euros(price, count)));
        });
        out.sort(Comparator.comparingInt((Goods x) -> -x.euros).thenComparingDouble(x -> -x.price));
        this.goods = out;
        this.page = Math.min(this.page, Math.max(0, (out.size() - 1) / (COLUMNS * ROWS)));
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private int cellX(int i) {
        return this.left() + (W - COLUMNS * (CELL_W + 2) + 2) / 2 + i % COLUMNS * (CELL_W + 2);
    }

    private int cellY(int i) {
        return this.top() + 34 + i / COLUMNS * (CELL_H + 1);
    }

    private int over(double mx, double my) {
        for (int i = 0; i < COLUMNS * ROWS; i++) {
            int x = this.cellX(i);
            int y = this.cellY(i);
            if (mx >= x && mx < x + CELL_W && my >= y && my < y + CELL_H) {
                int k = this.page * COLUMNS * ROWS + i;
                return k < this.goods.size() ? k : -1;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int k = this.over(event.x(), event.y());
        boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        if (k >= 0 && (left || event.button() == InputConstants.MOUSE_BUTTON_RIGHT)) {
            Goods x = this.goods.get(k);
            if (x.euros < 1) {
                Sounds.ui(ModSounds.ERROR, 1.0F, 0.6F);
            } else {
                ClientPlayNetworking.send(new Net.Sell(this.pos.asLong(), BuiltInRegistries.ITEM.getId(x.item), !left));
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int pages = Math.max(1, (this.goods.size() + COLUMNS * ROWS - 1) / (COLUMNS * ROWS));
        this.page = Math.floorMod(this.page - (int) Math.signum(scrollY), pages);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (Minecraft.getInstance().options.keyInventory.matches(event)) {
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
        g.text(this.font, this.title, x + 12, y + 18, 0xFFFFE8B0);
        Net.Entry me = ClientMatch.mine();
        String money = ClientMatch.euros(me == null ? 0 : me.balance());
        g.text(this.font, money, x + W - 12 - this.font.width(money), y + 18, 0xFF8CF29A);
        Net.MatchState s = ClientMatch.state();
        if (s != null && s.sale() != 1.0F) {
            Component c = Component.literal(s.event());
            g.centeredText(this.font, c, x + W / 2, y + 18, s.sale() < 1.0F ? 0xFFFF6050 : 0xFF8CF29A);
        }
        int over = this.over(mouseX, mouseY);
        int first = this.page * COLUMNS * ROWS;
        for (int i = 0; i < COLUMNS * ROWS; i++) {
            int k = first + i;
            int cx = this.cellX(i);
            int cy = this.cellY(i);
            Goods item = k < this.goods.size() ? this.goods.get(k) : null;
            int u = item == null || item.euros < 1 ? 52 : k == over ? 26 : 0;
            g.blit(RenderPipelines.GUI_TEXTURED, TEX, cx, cy, u, 192.0F, CELL_W, CELL_H, 256, 256);
            if (item == null) {
                continue;
            }
            g.item(item.sample, cx + 5, cy + 3);
            String n = String.valueOf(item.count);
            g.pose().pushMatrix();
            g.pose().translate(cx + 24 - this.font.width(n) * 0.75F, cy + 15);
            g.pose().scale(0.75F, 0.75F);
            g.text(this.font, n, 0, 0, 0xFFFFFFFF);
            g.pose().popMatrix();
            String price = item.euros < 1 ? "-" : item.euros > 9999 ? item.euros / 1000 + "k" : String.valueOf(item.euros);
            float k2 = Math.min(0.9F, 21.0F / this.font.width(price));
            g.pose().pushMatrix();
            g.pose().translate(cx + CELL_W / 2.0F, cy + 25.0F + 4.0F * (0.9F - k2));
            g.pose().scale(k2, k2);
            g.text(this.font, price, -this.font.width(price) / 2, 0, item.euros < 1 ? 0xFF807060 : 0xFF3A2A14, false);
            g.pose().popMatrix();
        }
        if (this.goods.isEmpty()) {
            g.centeredText(this.font, Component.translatable("soldi.counter.empty"), x + W / 2, y + 96, 0xFFD8C8A8);
        }
        int pages = Math.max(1, (this.goods.size() + COLUMNS * ROWS - 1) / (COLUMNS * ROWS));
        Component tip = pages > 1 ? Component.translatable("soldi.counter.tip_pages", this.page + 1, pages) : Component.translatable("soldi.counter.tip");
        g.centeredText(this.font, tip, this.width / 2, y + H + 5, 0xFFE0D8C8);
        super.extractRenderState(g, mouseX, mouseY, a);
        if (over >= 0) {
            Goods item = this.goods.get(over);
            List<Component> lines = new ArrayList<>();
            lines.add(item.sample.getHoverName());
            lines.add(rate(item.price).copy().withStyle(net.minecraft.ChatFormatting.GREEN));
            g.setTooltipForNextFrame(this.font, lines, java.util.Optional.empty(), mouseX, mouseY);
        }
    }

    /** "€ 3 l'uno", or "4 pezzi per € 1". */
    public static Component rate(double price) {
        if (price >= 1.0 && Math.abs(price - Math.rint(price)) < 1.0e-6) {
            return Component.translatable("soldi.rate.each", ClientMatch.euros(Math.round(price)));
        }
        if (price >= 1.0) {
            return Component.translatable("soldi.rate.each", "€ " + String.format(java.util.Locale.ROOT, "%.2f", price).replace('.', ','));
        }
        return Component.translatable("soldi.rate.pieces", Counter.pieces(price, 1, Integer.MAX_VALUE));
    }
}
