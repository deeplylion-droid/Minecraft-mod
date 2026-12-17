package com.tsunami.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.tsunami.ModParticles;
import com.tsunami.Tsunami;
import com.tsunami.client.fx.FxClient;
import com.tsunami.client.fx.Submersion;
import com.tsunami.client.hud.TsunamiHud;
import com.tsunami.client.particle.FoamParticle;
import com.tsunami.client.render.BoltRenderer;
import com.tsunami.client.render.BossRenderer;
import com.tsunami.client.render.CreatureRenderer;
import com.tsunami.client.render.DebrisRenderer;
import com.tsunami.client.render.OrbRenderer;
import com.tsunami.client.render.ReactorRenderer;
import com.tsunami.client.render.SlimeRenderer;
import com.tsunami.client.render.Specs;
import com.tsunami.client.render.TurretRenderer;
import com.tsunami.client.screen.Screens;
import com.tsunami.client.wave.TitanView;
import com.tsunami.client.wave.WaveRenderer;
import com.tsunami.entity.ModEntities;
import com.tsunami.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

public class TsunamiClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Tsunami.id("main"));
    /** The gauntlet's wheel of powers. */
    public static final KeyMapping WHEEL = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.tsunami.wheel", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, CATEGORY));

    @Override
    public void onInitializeClient() {
        // what every item of the mod is for: up to three grey lines under its name
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (!Tsunami.MOD_ID.equals(id.getNamespace())) {
                return;
            }
            String base = stack.getItem() instanceof com.tsunami.item.EssenceItem ? "item.tsunami.essenza" : "item.tsunami." + id.getPath();
            for (int i = 1; i <= 3; i++) {
                String key = base + ".desc" + (i == 1 ? "" : String.valueOf(i));
                if (!net.minecraft.locale.Language.getInstance().has(key)) {
                    break;
                }
                lines.add(Component.translatable(key).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        });
        EntityRendererRegistry.register(ModEntities.ELEMENTALE_ACQUA, c -> new CreatureRenderer<>(c, Specs.WATER, 0.5F));
        EntityRendererRegistry.register(ModEntities.ELEMENTALE_MAGMA, c -> new CreatureRenderer<>(c, Specs.MAGMA, 0.6F));
        EntityRendererRegistry.register(ModEntities.SLIME_ACIDO, SlimeRenderer::new);
        EntityRendererRegistry.register(ModEntities.ALBERO_FURIOSO, c -> new CreatureRenderer<>(c, Specs.TREE, 0.8F));
        EntityRendererRegistry.register(ModEntities.OMBRA_VUOTO, c -> new CreatureRenderer<>(c, Specs.SHADE, 0.4F));
        EntityRendererRegistry.register(ModEntities.GOLEM_GHIACCIO, c -> new BossRenderer<>(c, Specs.ICE_GOLEM, 1.8F));
        EntityRendererRegistry.register(ModEntities.DEMONE_MAGMA, c -> new BossRenderer<>(c, Specs.MAGMA_DEMON, 2.0F));
        EntityRendererRegistry.register(ModEntities.RE_MELMA, c -> new BossRenderer<>(c, Specs.SLIME_KING, 2.6F));
        EntityRendererRegistry.register(ModEntities.GOLEM_ANCESTRALE, c -> new BossRenderer<>(c, Specs.ANCIENT_GOLEM, 2.4F));
        EntityRendererRegistry.register(ModEntities.DIO_VUOTO, c -> new BossRenderer<>(c, Specs.VOID_GOD, 1.6F));
        EntityRendererRegistry.register(ModEntities.SPIRITO_TEMPESTA, c -> new CreatureRenderer<>(c, Specs.STORM_SPIRIT, 0.4F));
        EntityRendererRegistry.register(ModEntities.SCORPIONE_SABBIA, c -> new CreatureRenderer<>(c, Specs.SCORPION, 0.8F));
        EntityRendererRegistry.register(ModEntities.STATUA_ORO, c -> new CreatureRenderer<>(c, Specs.GOLD_STATUE, 0.5F));
        EntityRendererRegistry.register(ModEntities.FRAMMENTO_GLITCH, c -> new CreatureRenderer<>(c, Specs.GLITCH_FRAGMENT, 0.4F));
        EntityRendererRegistry.register(ModEntities.ERRORE_CLONE, c -> new CreatureRenderer<>(c, Specs.ERROR_CLONE, 1.6F));
        EntityRendererRegistry.register(ModEntities.SIGNORE_TEMPESTA, c -> new BossRenderer<>(c, Specs.STORM_LORD, 1.6F));
        EntityRendererRegistry.register(ModEntities.VERME_SABBIE, c -> new BossRenderer<>(c, Specs.SANDWORM, 2.4F));
        EntityRendererRegistry.register(ModEntities.RE_ORO, c -> new BossRenderer<>(c, Specs.GOLD_KING, 2.2F));
        EntityRendererRegistry.register(ModEntities.ERRORE, c -> new BossRenderer<>(c, Specs.ERROR, 1.6F));
        EntityRendererRegistry.register(ModEntities.LANCIA_TEMPESTA, com.tsunami.client.render.StormSpearRenderer::new);
        EntityRendererRegistry.register(ModEntities.TORRETTA, TurretRenderer::new);
        EntityRendererRegistry.register(ModEntities.REATTORE, ReactorRenderer::new);
        EntityRendererRegistry.register(ModEntities.ELEMENT_BOLT, BoltRenderer::new);
        EntityRendererRegistry.register(ModEntities.ESSENCE_ORB, OrbRenderer::new);
        EntityRendererRegistry.register(ModEntities.DEBRIS, DebrisRenderer::new);

        ParticleProviderRegistry.getInstance().register(ModParticles.FOAM, FoamParticle.Provider::new);

        ClientPlayNetworking.registerGlobalReceiver(Net.WaveSync.TYPE, (p, context) -> ClientGame.wave = p.state());
        ClientPlayNetworking.registerGlobalReceiver(Net.TeamState.TYPE, (p, context) -> ClientGame.team = p);
        ClientPlayNetworking.registerGlobalReceiver(Net.Fx.TYPE, (p, context) -> FxClient.receive(p));
        ClientPlayNetworking.registerGlobalReceiver(Net.OpenScreen.TYPE, (p, context) -> Screens.open(p.kind()));

        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            registerGold(renderer, helper);
            if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
                helper.register(new com.tsunami.client.render.CrownLayer(avatar, context.getResourceManager()));
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(WaveRenderer::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(TitanView::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(FxClient::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(BunkerView::submit);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Submersion.tick(mc);
            com.tsunami.client.fx.WaveSounds.tick(mc);
            FxClient.tick(mc);
            BunkerView.tick(mc);
            while (WHEEL.consumeClick()) {
                Screens.wheel();
            }
        });

        // the element's colour first (under the rest of the HUD), then the game's things
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Tsunami.id("tint"), TsunamiHud::tint);
        HudElementRegistry.attachElementAfter(VanillaHudElements.BOSS_BAR, Tsunami.id("hud"), TsunamiHud::draw);
        HudElementRegistry.attachElementAfter(Tsunami.id("hud"), Tsunami.id("screen_fx"), com.tsunami.client.hud.ScreenFx::draw);

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientGame.reset();
            com.tsunami.client.hud.ScreenFx.reset();
            Submersion.reset();
            com.tsunami.client.fx.WaveSounds.stop();
            FxClient.reset();
            TsunamiHud.reset();
            BunkerView.reset();
        });

        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Tsunami.id("titans"),
                (ResourceManagerReloadListener) manager -> TitanView.reload());
    }

    /** The golden coat of the Midas touch on every living creature. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerGold(net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?, ?> renderer,
            net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.RegistrationHelper helper) {
        helper.register(new com.tsunami.client.render.Golden.Layer((net.minecraft.client.renderer.entity.RenderLayerParent) renderer));
    }
}
