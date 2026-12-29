package com.catena.client;

import com.catena.Catena;
import com.catena.ModParticles;
import com.catena.client.guide.GuideClient;
import com.catena.client.hud.DeathHud;
import com.catena.client.hud.DrawHud;
import com.catena.client.hud.Huds;
import com.catena.client.hud.Titles;
import com.catena.client.particle.CatenaParticle;
import com.catena.client.render.Anims;
import com.catena.client.render.ShackleLayer;
import com.catena.client.rope.Balls;
import com.catena.client.rope.ChainRopes;
import com.catena.entity.ModEntities;
import com.catena.item.ModItems;
import com.catena.net.Net;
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
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** Client side: the chains and their pull, the shackles, the partner's panel, the race, the scenes. */
public class CatenaClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Catena.id("main"));
    public static final KeyMapping YANK = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.catena.yank", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, CATEGORY));

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Net.Chains.TYPE, (payload, context) -> ClientGame.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.GameState.TYPE, (payload, context) -> ClientGame.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Event.TYPE, (payload, context) -> Titles.event(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Draw.TYPE, (payload, context) -> DrawHud.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Death.TYPE, (payload, context) -> DeathHud.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.GuideState.TYPE, (payload, context) -> GuideClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Celebrate.TYPE, (payload, context) -> GuideClient.celebrate(payload.route(), payload.step()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(CatenaClient::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            GuideClient.submit(context);
            ChainRopes.submit(context);
            Balls.submit(context);
        });
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new ShackleLayer(avatar, context.getResourceManager()));
                ChainRopes.load(context.getResourceManager());
            }
        });
        EntityRendererRegistry.register(ModEntities.POOP, ThrownItemRenderer::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.SPARK, sprites -> new CatenaParticle.Provider(sprites, CatenaParticle.Kind.SPARK));
        ParticleProviderRegistry.getInstance().register(ModParticles.LINK, sprites -> new CatenaParticle.Provider(sprites, CatenaParticle.Kind.LINK));
        ParticleProviderRegistry.getInstance().register(ModParticles.STINK, sprites -> new CatenaParticle.Provider(sprites, CatenaParticle.Kind.STINK));
        ParticleProviderRegistry.getInstance().register(ModParticles.FLY, sprites -> new CatenaParticle.Provider(sprites, CatenaParticle.Kind.FLY));
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (stack.is(ModItems.POOP)) {
                lines.add(Component.translatable("item.catena.cacca.desc").withStyle(ChatFormatting.GRAY));
            }
        });
    }

    private static void reset() {
        ClientGame.clear();
        ChainPhysics.reset();
        ChainRopes.reset();
        Balls.reset();
        Anims.reset();
        ChainLoops.reset();
        Huds.reset();
        GuideClient.reset();
    }

    private static void tick(Minecraft mc) {
        while (YANK.consumeClick()) {
            if (mc.player != null && ClientGame.state() != null && ClientGame.running()) {
                ClientPlayNetworking.send(Net.Pull.INSTANCE);
            }
        }
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        ClientGame.tick(mc);
        ChainPhysics.tick(mc);
        Anims.tick(mc);
        ChainRopes.tick(mc);
        Balls.tick(mc);
        ChainLoops.tick(mc);
        GuideClient.tick(mc);
        Huds.tick();
        flies(mc);
    }

    /** Somebody could not hold it: flies round him (not in front of his own eyes). */
    private static void flies(Minecraft mc) {
        if (mc.level.getGameTime() % 9 != 0) {
            return;
        }
        for (Player p : mc.level.players()) {
            if (ChainLoops.stinks(p) && !(p == mc.player && mc.options.getCameraType().isFirstPerson())) {
                mc.level.addParticle(ModParticles.FLY, p.getX(), p.getY() + 0.8 + Math.random() * 1.1, p.getZ(), 0.0, 0.0, 0.0);
            }
        }
    }

    /** Everything on the HUD (called from the HUD mixin, also with F1). */
    public static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Huds.draw(g, delta);
    }
}
