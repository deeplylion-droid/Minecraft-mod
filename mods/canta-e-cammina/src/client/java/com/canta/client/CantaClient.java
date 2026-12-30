package com.canta.client;

import com.canta.Canta;
import com.canta.ModParticles;
import com.canta.client.fx.Notes;
import com.canta.client.guide.GuideClient;
import com.canta.client.hud.Huds;
import com.canta.client.hud.Titles;
import com.canta.client.particle.NoteParticle;
import com.canta.client.particle.TomatoParticle;
import com.canta.client.render.DivaLayer;
import com.canta.client.render.Spotlight;
import com.canta.guide.GuideNet;
import com.canta.net.Net;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;

/** Client side: the bar, the curtain, the ranking, the singer in her glasses under the spotlight, the notes in the air. */
public class CantaClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Canta.id("main"));
    /** Held down, it counts as singing (for the singer only): for the tests, and when the microphone does not work. */
    public static final KeyMapping SING = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.canta.canta", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, CATEGORY));

    private static boolean singing;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Net.State.TYPE, (payload, context) -> ClientShow.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Meter.TYPE, (payload, context) -> ClientShow.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Event.TYPE, (payload, context) -> Titles.event(payload));
        ClientPlayNetworking.registerGlobalReceiver(GuideNet.GuideState.TYPE, (payload, context) -> GuideClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(GuideNet.Celebrate.TYPE, (payload, context) -> GuideClient.celebrate(payload.route(), payload.step()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(CantaClient::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            GuideClient.submit(context);
            Spotlight.submit(context);
        });
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new DivaLayer(avatar, context.getResourceManager()));
            }
        });
        ParticleProviderRegistry.getInstance().register(ModParticles.NOTE, NoteParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.TOMATO, TomatoParticle.Provider::new);
    }

    private static void reset() {
        singing = false;
        ClientShow.clear();
        Spotlight.reset();
        Notes.reset();
        Huds.reset();
        GuideClient.reset();
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        ClientShow.tick();
        boolean down = SING.isDown() && ClientShow.meSinger();
        if (down != singing && ClientPlayNetworking.canSend(Net.Key.TYPE)) {
            singing = down;
            ClientPlayNetworking.send(new Net.Key(down));
        }
        Spotlight.tick(mc);
        Notes.tick(mc);
        GuideClient.tick(mc);
        Huds.tick();
    }

    /** Everything on the HUD (called from the HUD mixin, also with F1). */
    public static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Huds.draw(g, delta);
    }
}
