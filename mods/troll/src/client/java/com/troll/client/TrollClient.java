package com.troll.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.troll.ModParticles;
import com.troll.ModSounds;
import com.troll.Troll;
import com.troll.client.fx.GlitchFx;
import com.troll.client.fx.GlitchParticle;
import com.troll.client.hud.ScreenFx;
import com.troll.client.hud.TrollHud;
import com.troll.client.render.GlitchLayer;
import com.troll.client.screen.WheelScreen;
import com.troll.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;

/** The client side: the wheel (Z), the king's HUD, the effects on the screen and on the bodies. */
public class TrollClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Troll.id("main"));
    // Z: free in vanilla 26.3, Iris, Simple Voice Chat and the other mods of the group
    public static final KeyMapping WHEEL = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.troll.wheel", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, CATEGORY));

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Net.Config.TYPE, (payload, context) -> ClientState.config = payload.config());
        ClientPlayNetworking.registerGlobalReceiver(Net.Fx.TYPE, (payload, context) -> GlitchFx.handle(context.client(), payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientState.reset();
            Targeting.clear();
            GlitchFx.reset();
            ScreenFx.reset();
        });
        ClientTickEvents.END_CLIENT_TICK.register(TrollClient::tick);

        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new GlitchLayer(avatar, context.getResourceManager()));
            }
        });
        ParticleProviderRegistry.getInstance().register(ModParticles.GLITCH, GlitchParticle.Pixel.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.STEP, GlitchParticle.Step.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.SHIELD, GlitchParticle.Shield.Provider::new);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Troll.id("king"), TrollHud::extract);
    }

    private static void tick(Minecraft mc) {
        ScreenFx.tick();
        Casting.tick();
        if (mc.player == null || mc.level == null) {
            while (WHEEL.consumeClick()) {
                // nothing to do on the title screen
            }
            return;
        }
        while (WHEEL.consumeClick()) {
            if (mc.gui.screen() == null && ClientState.amKing() && !mc.player.isSpectator()) {
                Casting.play(ModSounds.WHEEL_OPEN, 1.0F);
                mc.gui.setScreen(new WheelScreen());
            }
        }
        Targeting.tick(mc);
        TrollHud.tick();
        GlitchFx.tick(mc);
        LocalTricks.tick(mc);
    }
}
