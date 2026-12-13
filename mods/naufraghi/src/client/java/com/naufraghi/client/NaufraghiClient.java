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
        EntityRendererRegistry.register(ModEntities.HAMMOCK, c -> new StructureRenderer<>(c, "hammock"));
        EntityRendererRegistry.register(ModEntities.CRAB_TRACK, com.naufraghi.client.render.CrabTrackRenderer::new);
        EntityRendererRegistry.register(ModEntities.VOLLEY_NET, com.naufraghi.client.volley.VolleyNetRenderer::new);
        EntityRendererRegistry.register(ModEntities.VOLLEY_BALL, com.naufraghi.client.volley.VolleyBallRenderer::new);
        EntityRendererRegistry.register(ModEntities.PYRE, c -> new StructureRenderer<>(c, "pyre"));
        EntityRendererRegistry.register(ModEntities.BOARD, com.naufraghi.client.quest.BoardRenderer::new);
        EntityRendererRegistry.register(ModEntities.TOBIA, com.naufraghi.client.tobia.TobiaRenderer::new);
        EntityRendererRegistry.register(ModEntities.THROWN_SPEAR, com.naufraghi.client.weapon.ThrownSpearRenderer::new);
        EntityRendererRegistry.register(ModEntities.BOOMERANG, com.naufraghi.client.weapon.BoomerangRenderer::new);
        EntityRendererRegistry.register(ModEntities.ANACONDA, com.naufraghi.client.anaconda.AnacondaRenderer::new);
        EntityRendererRegistry.register(ModEntities.DEBRIS, com.naufraghi.client.sea.DebrisRenderer::new);
        EntityRendererRegistry.register(ModEntities.WHALE, com.naufraghi.client.whale.WhaleRenderer::new);
        EntityRendererRegistry.register(ModEntities.HOOK, com.naufraghi.client.sea.HookRenderer::new);
        EntityRendererRegistry.register(ModEntities.SHARK, com.naufraghi.client.shark.SharkRenderer::new);
        EntityRendererRegistry.register(ModEntities.CRAB, com.naufraghi.client.critter.CrabRenderer::new);
        // a baby turtle to look at: the vanilla one
        EntityRendererRegistry.register(ModEntities.HATCHLING, net.minecraft.client.renderer.entity.TurtleRenderer::new);
        EntityRendererRegistry.register(ModEntities.SEAGULL, com.naufraghi.client.critter.SeagullRenderer::new);
        EntityRendererRegistry.register(ModEntities.MONKEY, com.naufraghi.client.critter.MonkeyRenderer::new);
        // 2.1: the pirates and their ship's cannons, the relic of the temple and its wave, the powder kegs
        EntityRendererRegistry.register(ModEntities.PIRATE, com.naufraghi.client.escape.PirateRenderer::new);
        EntityRendererRegistry.register(ModEntities.PIRATE_CANNON, com.naufraghi.client.escape.CannonRenderer::new);
        EntityRendererRegistry.register(ModEntities.CANNONBALL, c -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(c, 1.4F, false));
        EntityRendererRegistry.register(ModEntities.MUSKET_BALL, c -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(c, 0.5F, false));
        EntityRendererRegistry.register(ModEntities.RELIC, com.naufraghi.client.escape.RelicRenderer::new);
        EntityRendererRegistry.register(ModEntities.TIDE_WAVE, com.naufraghi.client.escape.TideWaveRenderer::new);
        EntityRendererRegistry.register(ModEntities.PRIMED_KEG, net.minecraft.client.renderer.entity.TntRenderer::new);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(com.naufraghi.block.ModBlocks.LAMP_ENTITY,
                com.naufraghi.client.escape.LampRenderer::new);
        // a line under the name of the things of the mod: what a shell is and where the sea leaves it, what a thing is for
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (!id.getNamespace().equals(com.naufraghi.Naufraghi.MOD_ID) || lines.isEmpty()) {
                return;
            }
            int at = 1;
            com.naufraghi.shell.ShellKind kind = com.naufraghi.shell.ShellKind.of(stack);
            if (kind != null) {
                lines.add(at++, net.minecraft.network.chat.Component.translatable("naufraghi.shell.tier." + kind.tier.name().toLowerCase(java.util.Locale.ROOT))
                        .withStyle(kind.tier.rarity.color()).append(net.minecraft.network.chat.Component.literal(" · ").withStyle(net.minecraft.ChatFormatting.DARK_GRAY))
                        .append(net.minecraft.network.chat.Component.translatable("naufraghi.shell.tooltip").withStyle(net.minecraft.ChatFormatting.GRAY)));
                lines.add(at, net.minecraft.network.chat.Component.translatable("naufraghi.shell.where." + kind.id)
                        .withStyle(net.minecraft.ChatFormatting.DARK_GRAY, net.minecraft.ChatFormatting.ITALIC));
                return;
            }
            String key = "naufraghi.tip." + id.getPath();
            if (net.minecraft.locale.Language.getInstance().has(key)) {
                lines.add(at++, net.minecraft.network.chat.Component.translatable(key).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            if (stack.getItem() instanceof com.naufraghi.item.StructureItem) {
                lines.add(at, net.minecraft.network.chat.Component.translatable("naufraghi.tip.structure")
                        .withStyle(net.minecraft.ChatFormatting.DARK_GRAY, net.minecraft.ChatFormatting.ITALIC));
            }
        });
        EntityRendererRegistry.register(ModEntities.THROWN_COCONUT, context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, 1.3F, false));
        EntityRendererRegistry.register(ModEntities.JELLYFISH, com.naufraghi.client.critter.JellyfishRenderer::new);
        EntityRendererRegistry.register(ModEntities.GIANT_CLAM, com.naufraghi.client.critter.ClamRenderer::new);
        EntityRendererRegistry.register(ModEntities.GRAVE, com.naufraghi.client.render.GraveRenderer::new);
        EntityRendererRegistry.register(ModEntities.BILGE_PUMP, com.naufraghi.client.render.BilgePumpRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(Net.SeaState.TYPE, (payload, context) -> ClientSea.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.QuestState.TYPE, (payload, context) -> com.naufraghi.client.quest.ClientQuests.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Bubble.TYPE, (payload, context) -> com.naufraghi.client.tobia.Bubbles.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Ship.TYPE, (payload, context) -> com.naufraghi.client.rescue.ShipView.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Ending.TYPE, (payload, context) -> com.naufraghi.client.rescue.Ending.start(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Intro.TYPE, (payload, context) -> com.naufraghi.client.fx.Intro.start(payload.ticks()));
        ClientPlayNetworking.registerGlobalReceiver(Net.Ping.TYPE, (payload, context) -> com.naufraghi.client.hud.PingHud.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Storm.TYPE, (payload, context) -> com.naufraghi.client.fx.StormFx.receive(payload));
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(com.naufraghi.client.rescue.ShipView::submit);
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(com.naufraghi.client.rescue.PirateShipView::submit);
        ClientPlayNetworking.registerGlobalReceiver(Net.PirateShip.TYPE, (payload, context) -> com.naufraghi.client.rescue.PirateShipView.receive(payload));
        EntityRendererRegistry.register(ModEntities.FLARE, c -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(c, 1.6F, true));
        ClientPlayNetworking.registerGlobalReceiver(Net.OpenBoard.TYPE, (payload, context) ->
                net.minecraft.client.Minecraft.getInstance().gui.setScreen(new com.naufraghi.client.screen.BoardScreen()));
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(com.naufraghi.client.tobia.Bubbles::submit);
        ClientPlayNetworking.registerGlobalReceiver(Net.SharkNear.TYPE, (payload, context) -> com.naufraghi.client.fx.ScreenFx.tension());
        ClientPlayNetworking.registerGlobalReceiver(Net.SharkBite.TYPE, (payload, context) -> com.naufraghi.client.fx.ScreenFx.bitten());
        ClientPlayNetworking.registerGlobalReceiver(Net.RaftShake.TYPE, (payload, context) -> com.naufraghi.client.fx.ScreenFx.shake(1.6F, 12));
        ClientPlayNetworking.registerGlobalReceiver(Net.Shake.TYPE, (payload, context) -> com.naufraghi.client.fx.ScreenFx.shake(payload.strength(), payload.ticks()));
        ClientPlayNetworking.registerGlobalReceiver(Net.WreckState.TYPE, (payload, context) -> com.naufraghi.wreck.Wreck.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.VaultBoxes.TYPE, (payload, context) -> com.naufraghi.escape.Vaults.received(payload.boxes()));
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
        net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry particles = net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry.getInstance();
        particles.register(com.naufraghi.ModParticles.WIND_STREAK, com.naufraghi.client.particle.WindStreakParticle.Provider::new);
        particles.register(com.naufraghi.ModParticles.SPRAY, com.naufraghi.client.particle.SprayParticle.Provider::new);
        particles.register(com.naufraghi.ModParticles.FLYING_LEAF, com.naufraghi.client.particle.FlyingLeafParticle.Provider::new);
        particles.register(com.naufraghi.ModParticles.SHINE, com.naufraghi.client.particle.ShineParticle.Provider::new);
        particles.register(com.naufraghi.ModParticles.FLARE_SPARK, com.naufraghi.client.particle.FlareSparkParticle.Provider::new);
        particles.register(com.naufraghi.ModParticles.WHALE_MIST, com.naufraghi.client.particle.WhaleMistParticle.Provider::new);
        particles.register(com.naufraghi.ModParticles.WHALE_DROP, com.naufraghi.client.particle.WhaleDropParticle.Provider::new);
        particles.register(com.naufraghi.ModParticles.WHALE_FOAM, com.naufraghi.client.particle.WhaleMistParticle.Foam::new);
        ClientTickEvents.START_CLIENT_TICK.register(com.naufraghi.client.anaconda.Swallowed::startTick);
        ClientTickEvents.START_CLIENT_TICK.register(com.naufraghi.client.volley.VolleyClient::startTick);
        ClientTickEvents.START_CLIENT_TICK.register(com.naufraghi.client.whale.WhaleClient::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            ClientSea.tick();
            RaftCarry.tick(mc);
            PileHud.tick(mc);
            com.naufraghi.client.tobia.Bubbles.tick(mc);
            com.naufraghi.client.fx.Intro.tick(mc);
            com.naufraghi.client.fx.StormFx.tick(mc);
            com.naufraghi.client.clam.ClamHold.tick(mc);
            com.naufraghi.client.rescue.PirateShipView.tick(mc);
        });
    }
}
