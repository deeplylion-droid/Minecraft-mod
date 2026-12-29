package com.disabilities.client;

import com.disabilities.Disabilities;
import com.disabilities.Sided;
import com.disabilities.client.hud.Overlays;
import com.disabilities.client.render.Accessories;
import com.disabilities.client.render.ConditionLayer;
import com.disabilities.client.render.FirstPersonAids;
import com.disabilities.client.render.PaleSkins;
import com.disabilities.client.screen.ChooserScreen;
import com.disabilities.client.screen.GestureScreen;
import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.gesture.Gesture;
import com.disabilities.net.EpisodeKind;
import com.disabilities.net.Net;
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
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

public class DisabilitiesClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Disabilities.id("main"));
    public static final KeyMapping GESTURES = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.disabilities.gestures", InputConstants.Type.KEYBOARD, InputConstants.KEY_G, CATEGORY));

    /** The chooser the server asked for, opened as soon as nothing else is on screen. */
    private static Net.OpenChooser pendingChooser;
    /** Last known conditions of each player, to refresh their size when they change. */
    private static final Map<Integer, Long> SEEN = new HashMap<>();

    @Override
    public void onInitializeClient() {
        Sided.sonar = player -> Fx.sonar();
        RerollClient.init();
        AllClient.init();
        MoreFx.init();

        ClientPlayNetworking.registerGlobalReceiver(Net.OpenChooser.TYPE, (payload, context) -> {
            if (context.client().gui.screen() instanceof ChooserScreen chooser) {
                chooser.update(payload.taken(), payload.min(), payload.max());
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
        ClientPlayNetworking.registerGlobalReceiver(Net.Bubble.TYPE, (payload, context) ->
                Bubbles.show(payload.entityId(), payload.text(), payload.ticks()));
        ClientPlayNetworking.registerGlobalReceiver(Net.Episode.TYPE, (payload, context) ->
                Fx.onEpisode(EpisodeKind.byOrdinal(payload.kind()), payload.arg()));
        ClientPlayNetworking.registerGlobalReceiver(Net.Roster.TYPE, (payload, context) -> ClientHooks.setRoster(payload.masks()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pendingChooser = null;
            SEEN.clear();
            Bubbles.clear();
            Fx.reset();
            MoreFx.reset();
            RerollClient.reset();
            AllClient.reset();
            ClientHooks.setRoster(Map.of());
        });

        ClientTickEvents.END_CLIENT_TICK.register(DisabilitiesClient::tick);

        // mute: no chat, no talking commands
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            if (Me.has(Condition.MUTE)) {
                muteHint();
                return false;
            }
            return true;
        });
        ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
            String root = command.split(" ", 2)[0].toLowerCase(java.util.Locale.ROOT);
            if (Me.has(Condition.MUTE) && java.util.Set.of("msg", "tell", "w", "me", "say", "teammsg", "tm").contains(root)) {
                muteHint();
                return false;
            }
            return true;
        });

        // amnesia: no recipe book button
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractRecipeBookScreen<?> && Me.has(Condition.AMNESIA)) {
                Screens.getWidgets(screen).removeIf(w -> w instanceof ImageButton);
            }
        });

        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new ConditionLayer(avatar));
            }
        });
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Accessories.ID, Accessories.INSTANCE);
        FirstPersonAids.init();
        // the guide of the "every disability at once" challenge: beams over the places of the current step
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(com.disabilities.client.guide.GuideClient::submit);

        // analgesia: you cannot tell how hurt you are
        HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, vanilla -> (graphics, delta) -> {
            if (Me.has(Condition.ANALGESIA)) {
                Overlays.unknownHearts(graphics, delta);
            } else {
                vanilla.extractRenderState(graphics, delta);
            }
        });
    }

    private static void muteHint() {
        Minecraft.getInstance().gui.hud.setOverlayMessage(Component.translatable("disabilities.msg.mute").withStyle(ChatFormatting.RED), false);
    }

    private static void tick(Minecraft mc) {
        Fx.tick(mc);
        MoreFx.tick(mc);
        Overlays.tick(mc);
        RerollClient.tick(mc);
        AllClient.tick(mc);
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        // the chooser cannot be avoided: it comes back whenever no other screen is open
        if (!ModData.picks(player).settled()) {
            if (pendingChooser != null && mc.gui.screen() == null) {
                mc.gui.setScreen(new ChooserScreen(pendingChooser.taken(), pendingChooser.min(), pendingChooser.max()));
            }
        } else {
            pendingChooser = null;
        }
        // players whose conditions changed get their size recomputed (wheelchair)
        for (Player p : mc.level.players()) {
            long mask = ModData.picks(p).mask();
            Long seen = SEEN.put(p.getId(), mask);
            if (seen == null || seen != mask) {
                p.refreshDimensions();
            }
        }
        while (GESTURES.consumeClick()) {
            if (Me.has(Condition.MUTE)) {
                mc.gui.setScreen(new GestureScreen());
            } else {
                mc.gui.hud.setOverlayMessage(Component.translatable("disabilities.msg.not_mute").withStyle(ChatFormatting.GRAY), false);
            }
        }
        if (Me.has(Condition.AMNESIA) && mc.debugEntries.isOverlayVisible()) {
            mc.debugEntries.setOverlayVisible(false);
        }
        if (mc.level.getGameTime() % 1200 == 0) {
            SEEN.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        }
    }

    static void clearSkins() {
        PaleSkins.clear();
    }
}
