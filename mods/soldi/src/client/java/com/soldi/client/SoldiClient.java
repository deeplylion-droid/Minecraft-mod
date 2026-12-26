package com.soldi.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.soldi.ModParticles;
import com.soldi.Soldi;
import com.soldi.client.fx.MoneyFx;
import com.soldi.client.fx.Popups;
import com.soldi.client.guide.GuideClient;
import com.soldi.client.hud.LotteryHud;
import com.soldi.client.hud.PriceHint;
import com.soldi.client.hud.RankingHud;
import com.soldi.client.hud.ScreenFx;
import com.soldi.client.hud.Titles;
import com.soldi.client.hud.WalletHud;
import com.soldi.client.mixin.ContainerScreenAccessor;
import com.soldi.client.particle.MoneyParticle;
import com.soldi.client.render.CollectorRenderer;
import com.soldi.client.screen.CounterScreen;
import com.soldi.client.screen.RemoteScreen;
import com.soldi.client.screen.WalletScreen;
import com.soldi.entity.ModEntities;
import com.soldi.item.BanknoteItem;
import com.soldi.net.Net;
import com.soldi.server.Remote;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Client side: the wallet, the ranking, the titles, the screens, the prices in the tooltips, the tax collector. */
public class SoldiClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Soldi.id("main"));
    /** Held: everybody's ranking and the prices. */
    public static final KeyMapping RANKING = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.soldi.ranking", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, CATEGORY));
    /** The wallet: banknotes to take out. */
    public static final KeyMapping WALLET = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.soldi.wallet", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, CATEGORY));
    /** The director's remote without having it in hand (also as a spectator). */
    public static final KeyMapping REMOTE = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.soldi.remote", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, CATEGORY));

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Net.MatchState.TYPE, (payload, context) -> ClientMatch.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Prices.TYPE, (payload, context) -> ClientMatch.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Receipt.TYPE, (payload, context) -> WalletHud.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Pop.TYPE, (payload, context) -> Popups.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Event.TYPE, (payload, context) -> {
            Titles.event(payload);
            MoneyFx.event(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.Lottery.TYPE, (payload, context) -> LotteryHud.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Remote.TYPE, (payload, context) -> RemoteScreen.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.OpenCounter.TYPE, (payload, context) ->
                context.client().gui.setScreen(new CounterScreen(BlockPos.of(payload.pos()))));
        ClientPlayNetworking.registerGlobalReceiver(Net.GuideState.TYPE, (payload, context) -> GuideClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Celebrate.TYPE, (payload, context) -> GuideClient.celebrate(payload.route(), payload.step()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(SoldiClient::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            GuideClient.submit(context);
            Popups.submit(context);
        });
        EntityRendererRegistry.register(ModEntities.COLLECTOR, CollectorRenderer::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.NOTE, sprites -> new MoneyParticle.Provider(sprites, false));
        ParticleProviderRegistry.getInstance().register(ModParticles.COIN, sprites -> new MoneyParticle.Provider(sprites, true));
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> prices(stack, lines));
    }

    private static void reset() {
        ClientMatch.clear();
        WalletHud.reset();
        Titles.reset();
        LotteryHud.reset();
        RankingHud.hideFinal();
        GuideClient.reset();
    }

    private static void tick(Minecraft mc) {
        if (!mc.isPaused()) {
            WalletHud.tick();
            Titles.tick();
            RankingHud.tick();
            LotteryHud.tick();
            ScreenFx.tick();
            GuideClient.tick(mc);
            Popups.tick(mc);
        }
        while (WALLET.consumeClick()) {
            if (mc.player != null && mc.gui.screen() == null) {
                if (ClientMatch.playing()) {
                    mc.gui.setScreen(new WalletScreen());
                } else {
                    mc.player.sendOverlayMessage(Component.translatable("soldi.msg.no_match"));
                }
            }
        }
        while (REMOTE.consumeClick()) {
            if (mc.player != null && mc.gui.screen() == null && ClientMatch.state() != null) {
                ClientPlayNetworking.send(new Net.Press(Remote.OPEN, 0));
            }
        }
        while (RANKING.consumeClick()) {
            // held down: RankingHud looks at it by itself
        }
    }

    /** Everything on the HUD, from the back to the front (called from the HUD mixin, also with F1). */
    public static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        float partial = delta.getGameTimeDeltaPartialTick(false);
        ScreenFx.draw(g, partial);
        GuideClient.hud(g, delta);
        WalletHud.draw(g, partial);
        PriceHint.draw(g);
        GuideClient.celebration(g, delta);
        LotteryHud.draw(g, partial);
        Titles.draw(g, partial);
        RankingHud.draw(g, partial);
    }

    // ------------------------------------------------------------------ the prices in the tooltips

    private static void prices(ItemStack stack, List<Component> lines) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientMatch.playing() || mc.player == null || stack.getItem() instanceof BanknoteItem) {
            return;
        }
        if (mc.gui.screen() instanceof CounterScreen) {
            return;
        }
        if (mc.gui.screen() instanceof AbstractContainerScreen<?> screen) {
            Slot slot = ((ContainerScreenAccessor) screen).soldi$hovered();
            if (slot instanceof ResultSlot && slot.getItem() == stack) {
                int cost = ClientMatch.craft(stack);
                lines.add(Component.translatable(cost > 0 ? "soldi.tooltip.craft" : "soldi.tooltip.craft_free", ClientMatch.euros(cost))
                        .withStyle(cost > 0 ? ChatFormatting.RED : ChatFormatting.GREEN));
            }
        }
        if (stack.has(DataComponents.FOOD)) {
            int cost = ClientMatch.food(stack);
            lines.add(Component.translatable(cost > 0 ? "soldi.tooltip.eat" : "soldi.tooltip.eat_free", ClientMatch.euros(cost))
                    .withStyle(cost > 0 ? ChatFormatting.RED : ChatFormatting.GREEN));
        }
        double sale = ClientMatch.sale(stack);
        if (sale > 0.0) {
            lines.add(Component.translatable("soldi.tooltip.sale", CounterScreen.rate(sale)).withStyle(ChatFormatting.GREEN));
        }
    }
}
