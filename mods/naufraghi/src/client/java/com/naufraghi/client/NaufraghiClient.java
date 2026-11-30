package com.naufraghi.client;

import com.naufraghi.client.pile.AssemblyRenderer;
import com.naufraghi.client.pile.PileHud;
import com.naufraghi.client.raft.ClientSea;
import com.naufraghi.client.raft.RaftCarry;
import com.naufraghi.client.raft.RaftRenderer;
import com.naufraghi.client.render.StructureRenderer;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** Client side of Naufraghi: renderers, HUD, effects. */
public class NaufraghiClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.ASSEMBLY, AssemblyRenderer::new);
        EntityRendererRegistry.register(ModEntities.RAFT, RaftRenderer::new);
        EntityRendererRegistry.register(ModEntities.WATER_FILTER, c -> new StructureRenderer<>(c, "water_filter"));
        EntityRendererRegistry.register(ModEntities.SAIL, c -> new StructureRenderer<>(c, "sail"));
        EntityRendererRegistry.register(ModEntities.ANCHOR, c -> new StructureRenderer<>(c, "anchor"));
        EntityRendererRegistry.register(ModEntities.RAIN_CATCHER, c -> new StructureRenderer<>(c, "rain_catcher"));
        EntityRendererRegistry.register(ModEntities.CRATE, c -> new StructureRenderer<>(c, "crate"));
        EntityRendererRegistry.register(ModEntities.GRILL, c -> new StructureRenderer<>(c, "grill"));
        EntityRendererRegistry.register(ModEntities.FISH_TRAP, c -> new StructureRenderer<>(c, "fish_trap"));
        EntityRendererRegistry.register(ModEntities.PARASOL, c -> new StructureRenderer<>(c, "parasol"));
        EntityRendererRegistry.register(ModEntities.THROWN_SPEAR, com.naufraghi.client.weapon.ThrownSpearRenderer::new);
        EntityRendererRegistry.register(ModEntities.BOOMERANG, com.naufraghi.client.weapon.BoomerangRenderer::new);
        EntityRendererRegistry.register(ModEntities.ANACONDA, com.naufraghi.client.anaconda.AnacondaRenderer::new);
        EntityRendererRegistry.register(ModEntities.DEBRIS, com.naufraghi.client.sea.DebrisRenderer::new);
        EntityRendererRegistry.register(ModEntities.HOOK, com.naufraghi.client.sea.HookRenderer::new);
        EntityRendererRegistry.register(ModEntities.SHARK, com.naufraghi.client.shark.SharkRenderer::new);
        EntityRendererRegistry.register(ModEntities.CRAB, com.naufraghi.client.critter.CrabRenderer::new);
        EntityRendererRegistry.register(ModEntities.SEAGULL, com.naufraghi.client.critter.SeagullRenderer::new);
        EntityRendererRegistry.register(ModEntities.JELLYFISH, com.naufraghi.client.critter.JellyfishRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(Net.SeaState.TYPE, (payload, context) -> ClientSea.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.SharkNear.TYPE, (payload, context) -> com.naufraghi.client.fx.ScreenFx.tension());
        ClientPlayNetworking.registerGlobalReceiver(Net.SharkBite.TYPE, (payload, context) -> com.naufraghi.client.fx.ScreenFx.bitten());
        ClientPlayNetworking.registerGlobalReceiver(Net.RaftShake.TYPE, (payload, context) -> com.naufraghi.client.fx.ScreenFx.shake(1.6F, 12));
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() && player.getItemInHand(hand).is(com.naufraghi.item.ModItems.JOURNAL)) {
                net.minecraft.client.Minecraft.getInstance().gui.setScreen(new com.naufraghi.client.screen.JournalScreen());
                return net.minecraft.world.InteractionResult.SUCCESS;
            }
            return net.minecraft.world.InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
                helper.register(new com.naufraghi.client.clothes.ClothesLayer(avatar, context.getResourceManager()));
            }
        });
        ClientTickEvents.START_CLIENT_TICK.register(com.naufraghi.client.anaconda.Swallowed::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            ClientSea.tick();
            RaftCarry.tick(mc);
            PileHud.tick(mc);
        });
    }
}
