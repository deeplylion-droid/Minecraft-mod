package com.limiti.client;

import com.limiti.Limiti;
import com.limiti.Sided;
import com.limiti.client.guide.GuideClient;
import com.limiti.client.render.Accessories;
import com.limiti.client.render.LimitsLayer;
import com.limiti.client.screen.ChooserScreen;
import com.limiti.client.screen.GestureScreen;
import com.limiti.gesture.Gesture;
import com.limiti.limit.Limit;
import com.limiti.limit.ModData;
import com.limiti.net.Net;
import com.limiti.server.Speech;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.ARGB;

import java.util.List;
import java.util.Map;

public class LimitiClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Limiti.id("main"));
    public static final KeyMapping GESTURES = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.limiti.gestures", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, CATEGORY));

    /** The chooser the server asked for, opened as soon as nothing else is on screen. */
    private static Net.OpenChooser pendingChooser;
    private static long lastHint;

    @Override
    public void onInitializeClient() {
        Sided.sonar = player -> Fx.sonar();
        Sided.voiceHeard = Fx::voiceHeard;

        ClientPlayNetworking.registerGlobalReceiver(Net.OpenChooser.TYPE, (payload, context) -> {
            if (context.client().gui.screen() instanceof ChooserScreen chooser) {
                chooser.update(payload.blocked(), payload.holders());
            } else {
                pendingChooser = payload;
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.ShowGesture.TYPE, (payload, context) -> {
            Gesture gesture = Gesture.byOrdinal(payload.gesture());
            if (gesture != null) {
                Bubbles.gesture(payload.entityId(), gesture);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.Ping.TYPE, (payload, context) -> Pings.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.GuideState.TYPE, (payload, context) -> GuideClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Celebrate.TYPE, (payload, context) -> GuideClient.celebrate(payload.route(), payload.step()));
        ClientPlayNetworking.registerGlobalReceiver(Net.Roster.TYPE, (payload, context) -> ClientHooks.setRoster(payload.limits()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pendingChooser = null;
            Bubbles.clear();
            Pings.clear();
            Fx.reset();
            GuideClient.reset();
            ClientHooks.setRoster(Map.of());
        });

        ClientTickEvents.END_CLIENT_TICK.register(LimitiClient::tick);

        // mute: no chat, no talking commands
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            if (Me.has(Limit.MUTE)) {
                hint("limiti.msg.mute", ChatFormatting.RED);
                return false;
            }
            return true;
        });
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            String root = command.split(" ", 2)[0].toLowerCase(java.util.Locale.ROOT);
            if (Me.has(Limit.MUTE) && Speech.TALKING.contains(root)) {
                hint("limiti.msg.mute", ChatFormatting.RED);
                return false;
            }
            return true;
        });

        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new LimitsLayer(avatar));
            }
        });
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Accessories.ID, Accessories.INSTANCE);

        HudElementRegistry.attachElementAfter(VanillaHudElements.BOSS_BAR, Limiti.id("guide"), GuideClient::hud);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Limiti.id("my_limit"), LimitiClient::myLimit);
        HudElementRegistry.attachElementBefore(VanillaHudElements.TITLE_AND_SUBTITLE, Limiti.id("celebration"), GuideClient::celebration);
        LevelRenderEvents.COLLECT_SUBMITS.register(GuideClient::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(Pings::submit);
    }

    public static void hint(String key, ChatFormatting color) {
        long now = System.currentTimeMillis();
        if (now - lastHint > 1200) {
            lastHint = now;
            Minecraft.getInstance().gui.hud.setOverlayMessage(Component.translatable(key).withStyle(color), false);
        }
    }

    /** Your own limit, as an icon next to the hotbar. */
    private static void myLimit(GuiGraphicsExtractor g, net.minecraft.client.DeltaTracker delta) {
        LocalPlayer player = Me.player();
        if (player == null || player.isSpectator() || !Me.choice().settled()) {
            return;
        }
        Limit limit = Me.choice().get();
        if (limit == null) {
            return;
        }
        int x = g.guiWidth() / 2 - 91 - 32;
        int y = g.guiHeight() - 24;
        g.fill(x - 1, y - 1, x + 23, y + 23, 0x80000000);
        g.outline(x - 1, y - 1, 24, 24, 0xFF000000 | limit.color);
        g.blit(RenderPipelines.GUI_TEXTURED, ChooserScreen.icon(limit), x + 1, y + 1, 0, 0, 20, 20, 32, 32, 32, 32, ARGB.white(1.0F));
    }

    private static void tick(Minecraft mc) {
        Fx.tick(mc);
        Pings.tick(mc);
        GuideClient.tick(mc);
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        // the choice cannot be avoided: the chooser comes back whenever no other screen is open
        if (!ModData.choice(player).settled()) {
            if (pendingChooser != null && mc.gui.screen() == null) {
                mc.gui.setScreen(new ChooserScreen(pendingChooser.blocked(), pendingChooser.holders()));
            }
        } else {
            pendingChooser = null;
        }
        // tied hands: no inventory
        if (Me.has(Limit.TIED) && mc.gui.screen() instanceof InventoryScreen) {
            mc.gui.setScreen(null);
            hint("limiti.msg.tied", ChatFormatting.YELLOW);
        }
        while (GESTURES.consumeClick()) {
            if (ModData.choice(player).settled() && mc.gui.screen() == null) {
                mc.gui.setScreen(new GestureScreen());
            }
        }
        // blind: no debug screen (coordinates, where you look)
        if (Me.has(Limit.BLIND) && mc.debugEntries.isOverlayVisible()) {
            mc.debugEntries.setOverlayVisible(false);
        }
    }
}
