package com.ascensore.client;

import com.ascensore.Ascensore;
import com.ascensore.ModEntities;
import com.ascensore.client.fx.Scare;
import com.ascensore.client.fx.Shake;
import com.ascensore.client.fx.Zoom;
import com.ascensore.client.hud.Cards;
import com.ascensore.client.lift.ClientLift;
import com.ascensore.client.lift.LiftView;
import com.ascensore.client.people.Looks;
import com.ascensore.client.people.Monster;
import com.ascensore.client.people.PersonaRenderer;
import com.ascensore.client.sound.Sounds;
import com.ascensore.net.Fx;
import com.ascensore.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/** The client: draws what the server decides. */
public class AscensoreClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Zoom.init();
        EntityRendererRegistry.register(ModEntities.PERSONA, PersonaRenderer::new);
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            LiftView.submit(context);
            Scare.submit(context);
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.Sync.TYPE, (p, context) -> ClientLift.receive(p.state()));
        ClientPlayNetworking.registerGlobalReceiver(Net.Event.TYPE, (p, context) -> event(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.Scare.TYPE, (p, context) -> {
            Scare.start(p);
            if (!p.lost()) {
                Cards.taken();
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.Result.TYPE, (p, context) -> {
            Cards.result(p);
            Sounds.ui("vittoria", 1.0F, 0.9F);
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.SkinPng.TYPE, (p, context) -> Looks.receive(p));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(AscensoreClient::reset));
        ClientTickEvents.END_CLIENT_TICK.register(AscensoreClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> Sounds.stopAll());
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Ascensore.id("mostri"), (ResourceManagerReloadListener) manager -> reloaded());
        // the black covers the change of world, its loading screen included
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof LevelLoadingScreen) {
                ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> Cards.draw(graphics));
            }
        });
    }

    private static void tick(Minecraft mc) {
        ClientLift.tick();
        Scare.tick();
        Zoom.tick();
        if (!mc.isPaused()) {
            Sounds.tick();
        }
    }

    private static void reset() {
        ClientLift.reset();
        Scare.stop();
        Cards.reset();
        Sounds.stopAll();
        Looks.clear();
    }

    /** The resources were read again. */
    public static void reloaded() {
        Monster.clear();
        Looks.reloaded();
    }

    private static void event(Net.Event e) {
        switch (e.kind()) {
            case Fx.SHAKE -> Shake.start(e.a() / 100.0F, e.b());
            case Fx.FLICKER -> {
                ClientLift.flicker(e.a());
                ClientLift.changed();
            }
            case Fx.LAMP -> ClientLift.changed();
            case Fx.SLAM -> Shake.start(0.25F, 5);
            case Fx.DEPART -> Shake.start(0.35F, 12);
            case Fx.JAM -> Shake.start(e.a() == 2 ? 0.12F : 0.0F, 4);
            case Fx.LOCKED -> Sounds.ui("maniglia", 0.8F, 0.35F);
            default -> {
            }
        }
        Cards.event(e);
    }
}
