package com.troll.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.troll.Troll;
import com.troll.client.Casting;
import com.troll.client.ClientState;
import com.troll.client.Targeting;
import com.troll.client.TrollClient;
import com.troll.client.hud.ScreenFx;
import com.troll.client.render.Tint;
import com.troll.config.TrollConfig;
import com.troll.power.Power;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * The king's wheel (Z): the eight powers in a circle, each with its recharge, and in the middle the
 * button that shows or hides his glitch form. Hold Z, point at one and let go; or tap Z and click; or
 * press 1-8 (9 = form). While it is open the target stays whoever he was looking at.
 */
public class WheelScreen extends Screen {
    private static final Identifier BASE = Troll.id("textures/gui/wheel_base.png");
    private static final Identifier SECTOR = Troll.id("textures/gui/wheel_sector.png");
    private static final Identifier CENTER = Troll.id("textures/gui/wheel_center.png");
    private static final Identifier FORM = Troll.id("textures/gui/power/forma.png");
    /** The art is 256 px drawn at this size; the icons sit on this circle. */
    private static final int SIZE = 224;
    private static final int RADIUS = 78;
    private static final int INNER = 44;
    private static final int OUTER = 112;
    private static final int FORM_INDEX = 8;

    private final long openedAt = System.currentTimeMillis();
    private int ticks;
    /** Z was let go since the wheel opened: only then does Z close it (the held key repeats). */
    private boolean letGo;
    private final double startX;
    private final double startY;

    public WheelScreen() {
        super(Component.empty());
        this.letGo = !TrollClient.WHEEL.isDown();
        var mc = net.minecraft.client.Minecraft.getInstance();
        this.startX = mc.mouseHandler.getScaledXPos(mc.getWindow());
        this.startY = mc.mouseHandler.getScaledYPos(mc.getWindow());
    }

    private int cx() {
        return this.width / 2;
    }

    private int cy() {
        return this.height / 2;
    }

    private static float angle(int i) {
        return (float) (i * Math.PI * 2.0 / Power.ALL.length - Math.PI / 2.0);
    }

    /** The power under this point, 8 = the middle, -1 = nothing. */
    private int at(double mx, double my) {
        double dx = mx - this.cx();
        double dy = my - this.cy();
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d < INNER) {
            return FORM_INDEX;
        }
        if (d > OUTER) {
            return -1;
        }
        double a = Math.atan2(dy, dx) + Math.PI / 2.0;
        return Math.floorMod((int) Math.round(a / (Math.PI * 2.0 / Power.ALL.length)), Power.ALL.length);
    }

    private void use(int i) {
        if (i == FORM_INDEX) {
            Casting.toggleForm();
        } else {
            Casting.cast(Power.ALL[i]);
        }
        this.onClose();
    }

    @Override
    public void tick() {
        this.ticks++;
        if (!ClientState.amKing()) {
            this.onClose();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int i = this.at(event.x(), event.y());
        if (i >= 0 && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.use(i);
            return true;
        }
        this.onClose();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key >= InputConstants.KEY_1 && key < InputConstants.KEY_1 + 9) {
            this.use(key - InputConstants.KEY_1);
            return true;
        }
        if (TrollClient.WHEEL.matches(event)) {
            if (this.letGo) {
                this.onClose();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        // never "consumed": vanilla must see the key go up, or it would stay down
        if (TrollClient.WHEEL.matches(event) && this.minecraft != null && !this.letGo) {
            this.letGo = true;
            double mx = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
            double my = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());
            boolean moved = Math.abs(mx - this.startX) + Math.abs(my - this.startY) > 6.0;
            int i = this.at(mx, my);
            if (moved && i >= 0) {
                this.use(i);
            } else if (System.currentTimeMillis() - this.openedAt > 350) {
                this.onClose();
            }
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        TrollConfig cfg = ClientState.config;
        int cx = this.cx();
        int cy = this.cy();
        float t = this.ticks + a;
        float in = Mth.clamp((System.currentTimeMillis() - this.openedAt) / 110.0F, 0.0F, 1.0F);
        float scale = 0.8F + 0.2F * in;
        int alpha = (int) (255 * in);
        int hovered = this.at(mouseX, mouseY);
        AbstractClientPlayer target = Targeting.current(this.minecraft);

        g.fill(0, 0, this.width, this.height, ARGB.color((int) (90 * in), 0x05000A));
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(scale, scale);
        g.blit(RenderPipelines.GUI_TEXTURED, Tint.of(BASE), -SIZE / 2, -SIZE / 2, 0, 0, SIZE, SIZE, 256, 256, 256, 256, ARGB.color(alpha, 0xFFFFFF));
        if (hovered >= 0 && hovered < Power.ALL.length) {
            Power p = Power.ALL[hovered];
            boolean ok = usable(p, target);
            g.pose().pushMatrix();
            g.pose().rotate((float) (hovered * Math.PI * 2.0 / Power.ALL.length));
            g.blit(RenderPipelines.GUI_TEXTURED, Tint.of(SECTOR), -SIZE / 2, -SIZE / 2, 0, 0, SIZE, SIZE, 256, 256, 256, 256,
                    ARGB.color(alpha, !ok ? 0x606068 : Tint.custom() ? 0xFFFFFF : cfg.color()));
            g.pose().popMatrix();
        }

        for (Power p : Power.ALL) {
            int i = p.ordinal();
            float ang = angle(i);
            int x = Math.round(Mth.cos(ang) * RADIUS);
            int y = Math.round(Mth.sin(ang) * RADIUS);
            boolean active = cfg.power(p).active();
            long cooling = ClientState.cooling(p);
            boolean ok = usable(p, target);
            boolean hover = i == hovered;
            int size = hover ? 34 : 28;
            // a hovered icon shakes like a bad signal
            int jx = hover && ok && ((int) t % 5) == 0 ? 2 : 0;
            if (hover && ok) {
                g.blit(RenderPipelines.GUI_TEXTURED, ScreenFx.icon(p), x - size / 2 + 2, y - size / 2 - 5, 0, 0, size, size, 32, 32, 32, 32,
                        ARGB.color(alpha / 2, cfg.color2()));
            }
            g.blit(RenderPipelines.GUI_TEXTURED, ScreenFx.icon(p), x - size / 2 + jx, y - size / 2 - 5, 0, 0, size, size, 32, 32, 32, 32,
                    ARGB.color(alpha, !active ? 0x303034 : ok ? 0xFFFFFF : 0x808088));
            if (cooling > 0) {
                float k = Mth.clamp(cooling / (float) Math.max(1, cfg.power(p).cooldown()), 0.0F, 1.0F);
                pie(g, x, y - 5, size / 2 + 1, k, ARGB.color((int) (170 * in), 0x000000));
                g.centeredText(this.font, Component.literal(String.valueOf((cooling + 19) / 20)), x, y - 9, ARGB.color(alpha, 0xFFD060));
            }
            g.pose().pushMatrix();
            g.pose().translate(x, y + size / 2.0F - 3.0F);
            g.pose().scale(0.65F, 0.65F);
            Component name = Component.literal(cfg.power(p).name());
            int lw = this.font.width(name);
            g.fill(-lw / 2 - 2, -1, lw / 2 + 2, 9, ARGB.color((int) (120 * in), 0x000000));
            g.centeredText(this.font, name, 0, 0, ARGB.color(alpha, hover ? 0xFFFF90 : ok ? 0xE8E0F0 : 0x808088));
            g.pose().popMatrix();
            g.pose().pushMatrix();
            g.pose().translate(x - size / 2.0F - 1.0F, y - size / 2.0F - 6.0F);
            g.pose().scale(0.65F, 0.65F);
            g.text(this.font, Component.literal(String.valueOf(i + 1)), 0, 0, ARGB.color(alpha, 0xA098B0));
            g.pose().popMatrix();
        }

        // the middle: his glitch form, on or off
        boolean form = ClientState.me() != null && com.troll.data.ModData.king(ClientState.me()).form();
        int cs = hovered == FORM_INDEX ? 62 : 56;
        g.blit(RenderPipelines.GUI_TEXTURED, Tint.of(CENTER), -cs / 2, -cs / 2, 0, 0, cs, cs, 64, 64, 64, 64, ARGB.color(alpha, 0xFFFFFF));
        g.blit(RenderPipelines.GUI_TEXTURED, Tint.of(FORM), -13, -16, 0, 0, 26, 26, 32, 32, 32, 32, ARGB.color(alpha, form ? 0xFFFFFF : 0x787080));
        g.pose().pushMatrix();
        g.pose().translate(0.0F, 11.0F);
        g.pose().scale(0.6F, 0.6F);
        g.centeredText(this.font, Component.translatable(form ? "troll.wheel.form_on" : "troll.wheel.form_off"), 0, 0,
                ARGB.color(alpha, form ? cfg.color2() : 0xA098B0));
        g.pose().popMatrix();
        g.pose().popMatrix();

        // above: whom; below: what the pointed power does
        int top = cy - SIZE / 2 - 14;
        Component who = target != null ? Component.translatable("troll.wheel.target", target.getDisplayName())
                : Component.translatable("troll.wheel.no_target");
        g.centeredText(this.font, who, cx, Math.max(4, top), ARGB.color(alpha, target != null ? cfg.color2() : 0xFF7070));
        int bottom = Math.min(this.height - 26, cy + SIZE / 2 + 4);
        if (hovered == FORM_INDEX) {
            g.centeredText(this.font, Component.translatable("troll.wheel.form"), cx, bottom, ARGB.color(alpha, 0xFFFF90));
            g.centeredText(this.font, Component.translatable("troll.wheel.form.hint"), cx, bottom + 11, ARGB.color(alpha, 0xC8C0D0));
        } else if (hovered >= 0) {
            Power p = Power.ALL[hovered];
            TrollConfig.PowerCfg pc = cfg.power(p);
            g.centeredText(this.font, Component.literal(pc.name().toUpperCase(Locale.ITALIAN)), cx, bottom, ARGB.color(alpha, 0xFFFF90));
            Component line = !pc.active() ? Component.translatable("troll.wheel.disabled")
                    : p.needsTarget && target == null ? Component.translatable("troll.wheel.need_target")
                    : Component.literal(pc.hint());
            g.centeredText(this.font, line, cx, bottom + 11, ARGB.color(alpha, 0xC8C0D0));
        } else {
            g.centeredText(this.font, Component.translatable("troll.wheel.help", TrollClient.WHEEL.getTranslatedKeyMessage()), cx, bottom,
                    ARGB.color(alpha, 0xA098B0));
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private static boolean usable(Power p, AbstractClientPlayer target) {
        return ClientState.config.power(p).active() && ClientState.cooling(p) <= 0 && (!p.needsTarget || target != null);
    }

    /** The recharge as a dark slice of a cake that shrinks clockwise. */
    private static void pie(GuiGraphicsExtractor g, int cx, int cy, int r, float left, int color) {
        for (int y = -r; y < r; y++) {
            int runStart = Integer.MIN_VALUE;
            for (int x = -r; x <= r; x++) {
                boolean in = x < r && x * x + y * y < r * r && inSlice(x + 0.5, y + 0.5, left);
                if (in && runStart == Integer.MIN_VALUE) {
                    runStart = x;
                } else if (!in && runStart != Integer.MIN_VALUE) {
                    g.fill(cx + runStart, cy + y, cx + x, cy + y + 1, color);
                    runStart = Integer.MIN_VALUE;
                }
            }
        }
    }

    private static boolean inSlice(double x, double y, float left) {
        double a = Math.atan2(x, -y);
        if (a < 0.0) {
            a += Math.PI * 2.0;
        }
        return a > (1.0 - left) * Math.PI * 2.0;
    }
}
