package com.chiride.client;

import com.chiride.ChiRide;
import com.chiride.ModParticles;
import com.chiride.client.fx.Laughs;
import com.chiride.client.guide.GuideClient;
import com.chiride.client.hud.Huds;
import com.chiride.client.hud.Titles;
import com.chiride.client.hud.VarHud;
import com.chiride.client.particle.ConfettiParticle;
import com.chiride.client.particle.HaParticle;
import com.chiride.client.particle.StinkParticle;
import com.chiride.client.render.ClownLayer;
import com.chiride.client.screen.PickScreen;
import com.chiride.game.Ghosts;
import com.chiride.game.MatchData;
import com.chiride.guide.GuideNet;
import com.chiride.net.Net;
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

/** Client side: the clown costume, the VAR, the laugh meters, the temptations, the key Z. */
public class ChiRideClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(ChiRide.id("main"));
    /** Votes while the VAR is open; otherwise accuses, or (for a ghost) calls a temptation. */
    public static final KeyMapping VAR = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.chiride.var", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, CATEGORY));

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Net.State.TYPE, (payload, context) -> ClientMatch.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Meters.TYPE, (payload, context) -> ClientMatch.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Case.TYPE, (payload, context) -> VarHud.open(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Event.TYPE, (payload, context) -> Titles.event(payload));
        ClientPlayNetworking.registerGlobalReceiver(GuideNet.GuideState.TYPE, (payload, context) -> GuideClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(GuideNet.Celebrate.TYPE, (payload, context) -> GuideClient.celebrate(payload.route(), payload.step()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientTickEvents.START_CLIENT_TICK.register(ChiRideClient::keys);
        ClientTickEvents.END_CLIENT_TICK.register(ChiRideClient::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(GuideClient::submit);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new ClownLayer(avatar, context.getResourceManager()));
            }
        });
        ParticleProviderRegistry.getInstance().register(ModParticles.CONFETTI, ConfettiParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.HA, HaParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.STINK, StinkParticle.Provider::new);
        Ghosts.onClient = p -> {
            Net.Person who = ClientMatch.phase() == MatchData.Phase.RUNNING ? ClientMatch.person(p.getUUID()) : null;
            return who != null && who.is(Net.OUT) && !p.isCreative();
        };
    }

    private static void reset() {
        ClientMatch.clear();
        MicCheck.reset();
        Laughs.reset();
        Huds.reset();
        GuideClient.reset();
    }

    /** Before vanilla looks at the mouse: a ghost's left click is a honk. */
    private static void keys(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        while (VAR.consumeClick()) {
            if (VarHud.canVote()) {
                vote();
            } else if (mc.gui.screen() == null && PickScreen.useful()) {
                mc.gui.setScreen(new PickScreen());
            }
        }
        if (ClientMatch.ghost() && mc.gui.screen() == null) {
            boolean honk = false;
            while (mc.options.keyAttack.consumeClick()) {
                honk = true;
            }
            if (honk && ClientPlayNetworking.canSend(Net.Haunt.TYPE)) {
                ClientPlayNetworking.send(new Net.Haunt(Ghosts.HONK));
            }
        }
    }

    /** My vote in the VAR. */
    public static void vote() {
        VarHud.voted();
        ClientPlayNetworking.send(new Net.Vote());
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        ClientMatch.tick();
        MicCheck.tick();
        Laughs.tick(mc);
        GuideClient.tick(mc);
        Huds.tick();
    }

    /** Everything on the HUD (called from the HUD mixin, also with F1). */
    public static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Huds.draw(g, delta);
    }
}
