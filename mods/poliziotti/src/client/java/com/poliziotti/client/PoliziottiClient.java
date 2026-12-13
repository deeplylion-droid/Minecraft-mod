package com.poliziotti.client;

import com.poliziotti.ModParticles;
import com.poliziotti.Poliziotti;
import com.poliziotti.client.crook.CrookRenderer;
import com.poliziotti.client.fx.Bubbles;
import com.poliziotti.client.fx.FxClient;
import com.poliziotti.client.fx.ScanGlow;
import com.poliziotti.client.fx.Shake;
import com.poliziotti.client.fx.WaterJet;
import com.poliziotti.client.hud.PoliceHud;
import com.poliziotti.client.particle.GoldSparkleParticle;
import com.poliziotti.client.particle.SmokePuffParticle;
import com.poliziotti.client.particle.WaterDropParticle;
import com.poliziotti.client.render.GraffitiRenderer;
import com.poliziotti.client.render.PetLayers;
import com.poliziotti.client.render.PrisonRenderer;
import com.poliziotti.client.render.Sway;
import com.poliziotti.client.render.UniformLayer;
import com.poliziotti.client.screen.ChooserScreen;
import com.poliziotti.data.ModData;
import com.poliziotti.entity.ModEntities;
import com.poliziotti.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ChickenRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.jspecify.annotations.Nullable;

/** Client side: drawing the crooks, uniforms, prisons, pets, graffiti, bubbles, effects and the police radio. */
public class PoliziottiClient implements ClientModInitializer {
    /** The last chooser the server sent: it comes back whenever no other screen is open, until you have chosen. */
    private static Net.@Nullable OpenChooser pendingChooser;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.CROOK, CrookRenderer::new);
        EntityRendererRegistry.register(ModEntities.CARDBOARD_PRISON, c -> new PrisonRenderer<>(c, "cardboard_prison", false));
        EntityRendererRegistry.register(ModEntities.LASER_CELL, c -> new PrisonRenderer<>(c, "laser_cell", true));
        EntityRendererRegistry.register(ModEntities.POLICE_DOG, WolfRenderer::new);
        EntityRendererRegistry.register(ModEntities.POLICE_CHICKEN, ChickenRenderer::new);
        EntityRendererRegistry.register(ModEntities.GRAFFITI, GraffitiRenderer::new);
        EntityRendererRegistry.register(ModEntities.SMOKE_BOMB, ThrownItemRenderer::new);

        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new UniformLayer(avatar, context.getResourceManager()));
            }
            if (type == ModEntities.POLICE_DOG && renderer instanceof WolfRenderer wolf) {
                helper.register(new PetLayers.DogVest(wolf, context.getResourceManager()));
            }
            if (type == ModEntities.POLICE_CHICKEN && renderer instanceof ChickenRenderer chicken) {
                helper.register(new PetLayers.ChickenCap(chicken, context.getResourceManager()));
            }
        });

        ParticleProviderRegistry.getInstance().register(ModParticles.WATER_DROP, WaterDropParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.GOLD_SPARKLE, GoldSparkleParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.SMOKE_PUFF, SmokePuffParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.SMOKE_CLOUD, SmokePuffParticle.Provider::cloud);

        ClientPlayNetworking.registerGlobalReceiver(Net.OpenChooser.TYPE, (payload, context) -> {
            if (context.client().gui.screen() instanceof ChooserScreen chooser) {
                chooser.update(payload.poor(), payload.rich());
            } else {
                pendingChooser = payload;
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.Bubble.TYPE, (payload, context) -> Bubbles.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Alert.TYPE, (payload, context) -> PoliceHud.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Scan.TYPE, (payload, context) -> ScanGlow.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Fx.TYPE, (payload, context) -> FxClient.receive(payload));

        ClientTickEvents.END_CLIENT_TICK.register(PoliziottiClient::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(Bubbles::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(FxClient::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(PoliceHud::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(WaterJet::submit);

        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Poliziotti.id("lens"), PoliceHud::overlays);
        HudElementRegistry.attachElementAfter(VanillaHudElements.BOSS_BAR, Poliziotti.id("radio"), PoliceHud::alerts);

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pendingChooser = null;
            Bubbles.reset();
            FxClient.reset();
            PoliceHud.reset();
            ScanGlow.reset();
            Shake.reset();
            Sway.reset();
            WaterJet.reset();
        });
    }

    private static void tick(Minecraft mc) {
        Sway.endFrame();
        if (mc.player == null || mc.level == null) {
            return;
        }
        Bubbles.tick(mc);
        FxClient.tick(mc);
        PoliceHud.tick(mc);
        WaterJet.tick(mc);
        if (!mc.isPaused()) {
            Shake.tick();
        }
        // the choice cannot be skipped: the chooser comes back whenever no other screen is open
        if (!ModData.role(mc.player).settled()) {
            if (pendingChooser != null && mc.gui.screen() == null) {
                mc.gui.setScreen(new ChooserScreen(pendingChooser.poor(), pendingChooser.rich()));
            }
        } else {
            pendingChooser = null;
        }
    }
}
