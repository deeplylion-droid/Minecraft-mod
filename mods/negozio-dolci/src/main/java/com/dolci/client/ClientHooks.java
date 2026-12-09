package com.dolci.client;

import com.dolci.client.screen.DirectorScreen;
import com.dolci.client.screen.SignScreen;
import com.dolci.deco.ShopSignBlockEntity;
import com.dolci.network.Net;
import com.dolci.npc.Customer;
import net.minecraft.client.Minecraft;

/** Entry points from the common code into the client (only ever called on the client). */
public final class ClientHooks {
    private ClientHooks() {
    }

    public static void onEffect(Net.EffectSync msg) {
        ClientEffects.apply(msg);
    }

    public static void onBubble(Net.Bubble msg) {
        Bubbles.add(msg);
    }

    public static void openDirector(Net.OpenDirector msg) {
        Minecraft.getInstance().setScreen(new DirectorScreen(msg));
    }

    public static void openSign(ShopSignBlockEntity sign) {
        Minecraft.getInstance().setScreen(new SignScreen(sign));
    }

    public static void onCustomerState(Customer customer) {
        customer.refreshDimensions();
    }
}
