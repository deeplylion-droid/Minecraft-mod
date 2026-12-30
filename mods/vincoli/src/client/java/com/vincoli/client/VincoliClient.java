package com.vincoli.client;

import com.vincoli.ModParticles;
import com.vincoli.client.fx.HatFlight;
import com.vincoli.client.fx.Trails;
import com.vincoli.client.guide.GuideClient;
import com.vincoli.client.hud.CardsHud;
import com.vincoli.client.hud.Huds;
import com.vincoli.client.hud.Titles;
import com.vincoli.client.particle.SlimeParticle;
import com.vincoli.client.render.BodyLayers;
import com.vincoli.client.render.RopeRenderer;
import com.vincoli.guide.GuideNet;
import com.vincoli.net.Net;
import com.vincoli.rule.Gates;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;

/** Client side: hats, shoes, shells and ropes, the posters, the HUD, and what the constraints do to the keys. */
public class VincoliClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Net.GameState.TYPE, (payload, context) -> ClientGame.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Cards.TYPE, (payload, context) -> CardsHud.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Event.TYPE, (payload, context) -> Titles.event(payload));
        ClientPlayNetworking.registerGlobalReceiver(GuideNet.GuideState.TYPE, (payload, context) -> GuideClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(GuideNet.Celebrate.TYPE, (payload, context) -> GuideClient.celebrate(payload.route(), payload.step()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(VincoliClient::tick);
        Gates.onClient = Titles::cannot;
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            GuideClient.submit(context);
            RopeRenderer.submit(context);
            HatFlight.submit(context);
        });
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new BodyLayers(avatar, context.getResourceManager()));
            }
        });
        ParticleProviderRegistry.getInstance().register(ModParticles.SLIME, SlimeParticle.Provider::new);
    }

    private static void reset() {
        ClientGame.clear();
        Input.reset();
        RopePhysics.reset();
        Trails.reset();
        HatFlight.reset();
        Huds.reset();
        GuideClient.reset();
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        ClientGame.tick();
        Input.tick(mc);
        RopePhysics.tick(mc);
        Trails.tick(mc);
        HatFlight.tick();
        GuideClient.tick(mc);
        Huds.tick();
    }

    /** Everything on the HUD (called from the HUD mixin, also with F1). */
    public static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Huds.draw(g, delta);
    }
}
