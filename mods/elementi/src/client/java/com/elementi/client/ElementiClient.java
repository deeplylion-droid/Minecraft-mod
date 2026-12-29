package com.elementi.client;

import com.elementi.Elementi;
import com.elementi.ModParticles;
import com.elementi.client.fx.Auras;
import com.elementi.client.fx.WorldFx;
import com.elementi.client.guide.GuideClient;
import com.elementi.client.hud.CardsHud;
import com.elementi.client.hud.Huds;
import com.elementi.client.hud.Titles;
import com.elementi.client.particle.ElementParticle;
import com.elementi.client.render.ElementLayers;
import com.elementi.client.render.FireballRenderer;
import com.elementi.client.render.WaveRenderer;
import com.elementi.entity.ModEntities;
import com.elementi.guide.GuideNet;
import com.elementi.item.RelicItem;
import com.elementi.net.Net;
import com.elementi.rule.Exclusives;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;

/** Client side: the bodies of the elements, their effects, the cards, the HUD. */
public class ElementiClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Elementi.id("main"));
    public static final KeyMapping POWER = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.elementi.potere", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, CATEGORY));

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Net.GameState.TYPE, (payload, context) -> ClientGame.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Cards.TYPE, (payload, context) -> CardsHud.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Event.TYPE, (payload, context) -> Titles.event(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Show.TYPE, (payload, context) -> WorldFx.show(payload));
        ClientPlayNetworking.registerGlobalReceiver(GuideNet.GuideState.TYPE, (payload, context) -> GuideClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(GuideNet.Celebrate.TYPE, (payload, context) -> GuideClient.celebrate(payload.route(), payload.step()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(ElementiClient::tick);
        Exclusives.onClient = Titles::cannot;
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            GuideClient.submit(context);
            WorldFx.submit(context);
        });
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new ElementLayers(avatar, context.getResourceManager()));
            }
        });
        EntityRendererRegistry.register(ModEntities.FIREBALL, FireballRenderer::new);
        EntityRendererRegistry.register(ModEntities.WAVE, WaveRenderer::new);
        EntityRendererRegistry.register(ModEntities.GAS, NoopRenderer::new);
        particle(ModParticles.EMBER, ElementParticle.Kind.EMBER);
        particle(ModParticles.STEAM, ElementParticle.Kind.STEAM);
        particle(ModParticles.DROP, ElementParticle.Kind.DROP);
        particle(ModParticles.CLOD, ElementParticle.Kind.CLOD);
        particle(ModParticles.PUFF, ElementParticle.Kind.PUFF);
        particle(ModParticles.SPARK, ElementParticle.Kind.SPARK);
        particle(ModParticles.GAS, ElementParticle.Kind.GAS);
        particle(ModParticles.FLY, ElementParticle.Kind.FLY);
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (stack.getItem() instanceof RelicItem relic) {
                lines.add(Component.translatable("item.elementi.reliquia.desc", relic.element.title()).withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("elementi.solo." + relic.element.id).withStyle(ChatFormatting.WHITE));
            }
        });
    }

    private static void particle(SimpleParticleType type, ElementParticle.Kind kind) {
        ParticleProviderRegistry.getInstance().register(type, sprites -> new ElementParticle.Provider(sprites, kind));
    }

    private static void reset() {
        ClientGame.clear();
        Input.reset();
        WorldFx.reset();
        Auras.reset();
        Huds.reset();
        GuideClient.reset();
    }

    private static void tick(Minecraft mc) {
        Input.tick(mc, POWER);
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        ClientGame.tick();
        WorldFx.tick(mc);
        Auras.tick(mc);
        GuideClient.tick(mc);
        Huds.tick();
    }

    /** Everything on the HUD (called from the HUD mixin, also with F1). */
    public static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Huds.draw(g, delta);
    }
}
