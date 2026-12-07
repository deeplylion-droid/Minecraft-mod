package com.natale.client.hud;

import com.natale.client.NataleClient;
import com.natale.client.screen.ChooserScreen;
import com.natale.entity.Sleigh;
import com.natale.item.ModItems;
import com.natale.item.SnowballGunItem;
import com.natale.power.Powers;
import com.natale.role.Marks;
import com.natale.role.ModData;
import com.natale.role.Role;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * The little extras next to the hotbar: your role with the Z power's cooldown, the sleigh's reindeer and
 * stardust while you ride it, the snowball gun's heat under the crosshair.
 */
public final class NataleHud {
    private NataleHud() {
    }

    public static void power(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        Role role = ModData.role(player);
        if (role == null) {
            return;
        }
        int x = g.guiWidth() / 2 - 91 - 54;
        int y = g.guiHeight() - 34;
        int w = 22;
        int h = 32;
        long now = player.level().getGameTime();
        Marks marks = ModData.marks(player);
        long left = Math.max(0, marks.powerReadyAt() - now);
        int total = role.isSanta() ? Powers.HO_COOLDOWN : Powers.FART_COOLDOWN;
        int color = 0xFF000000 | role.color;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0x90000000);
        g.outline(x - 1, y - 1, w + 2, h + 2, left > 0 ? 0xFF404040 : color);
        g.blit(RenderPipelines.GUI_TEXTURED, ChooserScreen.portrait(role), x + 1, y, 0, 0, w - 2, h, 96, 144, 96, 144, ARGB.white(1.0F));
        if (left > 0) {
            int cover = Math.round(h * Math.min(1.0F, (float) left / total));
            g.fill(x, y + h - cover, x + w, y + h, 0xA0000000);
            String s = String.valueOf((left + 19) / 20);
            g.centeredText(mc.font, s, x + w / 2, y + h / 2 - 4, 0xFFFFFFFF);
        } else {
            // ready: the key, blinking gently
            float pulse = 0.6F + 0.4F * Mth.sin((now + delta.getGameTimeDeltaPartialTick(false)) * 0.2F);
            Component key = NataleClient.POWER.getTranslatedKeyMessage();
            int kw = mc.font.width(key);
            g.fill(x + w - kw - 3, y + h - 10, x + w, y + h, 0xC0000000);
            g.text(mc.font, key, x + w - kw - 1, y + h - 9, ARGB.color(Math.round(255 * pulse), 0xFFE070));
        }
    }

    public static void sleigh(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !(player.getVehicle() instanceof Sleigh sleigh)) {
            return;
        }
        int x = g.guiWidth() / 2 + 91 + 8;
        int y = g.guiHeight() - 40;
        int n = sleigh.reindeer();
        g.fill(x - 2, y - 2, x + 92, y + 38, 0x90000000);
        g.item(new ItemStack(ModItems.REINDEER_SPAWN_EGG), x, y);
        g.text(mc.font, Component.translatable("natale.hud.reindeer", n, Sleigh.MAX_REINDEER), x + 19, y + 4, n > 0 ? 0xFFFFFFFF : 0xFFFF7070);
        int fy = y + 18;
        g.item(new ItemStack(ModItems.STARDUST), x, fy);
        int fuel = sleigh.fuel();
        float k = Mth.clamp((float) fuel / Sleigh.MAX_FUEL, 0.0F, 1.0F);
        int bx = x + 19;
        int bw = 70;
        g.fill(bx, fy + 2, bx + bw, fy + 7, 0xFF202020);
        g.fill(bx, fy + 2, bx + Math.round(bw * k), fy + 7, fuel > 200 ? 0xFFF2C230 : 0xFFE04040);
        int sec = fuel / 20;
        g.text(mc.font, Component.literal(String.format("%d:%02d", sec / 60, sec % 60)), bx, fy + 9, fuel > 200 ? 0xFFE8E8E8 : 0xFFFF7070);
    }

    public static void gunHeat(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        ItemStack stack = player.getMainHandItem().getItem() instanceof SnowballGunItem ? player.getMainHandItem()
                : player.getOffhandItem().getItem() instanceof SnowballGunItem ? player.getOffhandItem() : ItemStack.EMPTY;
        if (stack.isEmpty()) {
            return;
        }
        int heat = SnowballGunItem.heat(stack);
        boolean cooling = player.getCooldowns().isOnCooldown(stack);
        if (heat <= 0 && !cooling) {
            return;
        }
        float k = cooling ? 1.0F - player.getCooldowns().getCooldownPercent(stack, delta.getGameTimeDeltaPartialTick(false))
                : (float) heat / SnowballGunItem.MAX_HEAT;
        int w = 40;
        int x = g.guiWidth() / 2 - w / 2;
        int y = g.guiHeight() / 2 + 12;
        g.fill(x - 1, y - 1, x + w + 1, y + 4, 0x90000000);
        int c = cooling ? 0xFFFF5030 : ARGB.srgbLerp(k, 0xFF7FD8FF, 0xFFFF5030);
        g.fill(x, y, x + Math.round(w * Math.min(1.0F, k)), y + 3, c);
        if (cooling) {
            g.centeredText(mc.font, Component.translatable("natale.hud.overheat"), g.guiWidth() / 2, y + 6, 0xFFFF7050);
        }
    }
}
