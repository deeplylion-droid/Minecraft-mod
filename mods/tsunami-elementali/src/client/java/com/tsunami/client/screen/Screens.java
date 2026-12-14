package com.tsunami.client.screen;

import com.tsunami.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Opens the bunker's screens (the server asks) and the gauntlet's wheel (key B). */
public final class Screens {
    private Screens() {
    }

    public static void open(int kind) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (kind == com.tsunami.bunker.Screens.CONSOLE) {
            mc.gui.setScreen(new ConsoleScreen());
        } else {
            mc.gui.setScreen(new ShopScreen(kind));
        }
    }

    public static void wheel() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.screen() != null) {
            return;
        }
        if (!mc.player.getInventory().contains(s -> s.is(ModItems.GUANTO_ELEMENTALE))) {
            mc.player.sendOverlayMessage(Component.translatable("screen.tsunami.wheel.no_gauntlet").withStyle(ChatFormatting.YELLOW));
            return;
        }
        mc.gui.setScreen(new PowerWheelScreen());
    }
}
