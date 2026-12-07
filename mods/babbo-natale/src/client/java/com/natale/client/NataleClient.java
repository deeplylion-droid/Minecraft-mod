package com.natale.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.natale.ModParticles;
import com.natale.Natale;
import com.natale.client.costume.CostumeLayer;
import com.natale.client.fx.Dirty;
import com.natale.client.fx.FxClient;
import com.natale.client.fx.GiantReindeerFx;
import com.natale.client.fx.NaughtyClouds;
import com.natale.client.fx.Shake;
import com.natale.client.hud.NataleHud;
import com.natale.client.particle.ConfettiParticle;
import com.natale.client.particle.GlitterParticle;
import com.natale.client.particle.PoopParticle;
import com.natale.client.particle.StinkParticle;
import com.natale.client.render.BaubleRenderer;
import com.natale.client.render.GiantReindeerRenderer;
import com.natale.client.render.GiftRenderer;
import com.natale.client.render.ReindeerRenderer;
import com.natale.client.render.SleighRenderer;
import com.natale.client.render.StarBoltRenderer;
import com.natale.client.screen.ChooserScreen;
import com.natale.entity.ModEntities;
import com.natale.entity.Sleigh;
import com.natale.net.Net;
import com.natale.role.ModData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Input;

/** Client side of Babbo Natale: costumes, the chooser, the Z power, effects, renderers, HUD. */
public class NataleClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Natale.id("main"));
    /** Z: Santa's HO HO HO, the elves' glitter fart. */
    public static final KeyMapping POWER = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.natale.power", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, CATEGORY));

    /** The chooser the server asked for, opened as soon as nothing else is on screen. */
    private static Net.OpenChooser pendingChooser;

    @Override
    public void onInitializeClient() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new CostumeLayer(avatar, context.getResourceManager()));
            }
        });
        EntityRendererRegistry.register(ModEntities.REINDEER, ReindeerRenderer::new);
        EntityRendererRegistry.register(ModEntities.SLEIGH, SleighRenderer::new);
        EntityRendererRegistry.register(ModEntities.GIFT, GiftRenderer::new);
        EntityRendererRegistry.register(ModEntities.STAR_BOLT, StarBoltRenderer::new);
        EntityRendererRegistry.register(ModEntities.HARD_SNOWBALL, c -> new ThrownItemRenderer<>(c, 0.9F, false));
        EntityRendererRegistry.register(ModEntities.BAUBLE_BOMB, c -> new ThrownItemRenderer<>(c, 1.1F, false));
        EntityRendererRegistry.register(ModEntities.STINK_BOMB, ThrownItemRenderer::new);
        EntityRendererRegistry.register(ModEntities.POOP_BOMB, c -> new ThrownItemRenderer<>(c, 3.0F, false));
        // the Ender Dragon is the Giant Reindeer, the End crystals are Christmas baubles
        EntityRendererRegistry.register(EntityTypes.ENDER_DRAGON, GiantReindeerRenderer::new);
        EntityRendererRegistry.register(EntityTypes.END_CRYSTAL, BaubleRenderer::new);
        GiantReindeerFx.init();

        ParticleProviderRegistry.getInstance().register(ModParticles.CONFETTI, ConfettiParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.GLITTER, GlitterParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.STINK, StinkParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.POOP, PoopParticle.Provider::new);

        ClientPlayNetworking.registerGlobalReceiver(Net.OpenChooser.TYPE, (payload, context) -> {
            if (context.client().gui.screen() instanceof ChooserScreen chooser) {
                chooser.update(payload.blocked(), payload.holders());
            } else {
                pendingChooser = payload;
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.Fx.TYPE, (payload, context) -> FxClient.receive(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pendingChooser = null;
            Shake.reset();
            Dirty.reset();
        });
        ClientTickEvents.END_CLIENT_TICK.register(NataleClient::tick);

        // the sleigh is driven by its driver's client, like a boat
        Sleigh.INPUT = p -> {
            if (!(p instanceof LocalPlayer local)) {
                return 0;
            }
            Input in = local.input.keyPresses;
            return (in.forward() ? 1 : 0) | (in.backward() ? 2 : 0) | (in.left() ? 4 : 0) | (in.right() ? 8 : 0)
                    | (in.jump() ? 16 : 0) | (in.sprint() ? 64 : 0);
        };

        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Natale.id("dirty"), Dirty::hud);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Natale.id("gun_heat"), NataleHud::gunHeat);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Natale.id("power"), NataleHud::power);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Natale.id("sleigh"), NataleHud::sleigh);
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        NaughtyClouds.tick(mc);
        // the choice cannot be avoided: the chooser comes back whenever no other screen is open
        if (!ModData.choice(player).settled()) {
            if (pendingChooser != null && mc.gui.screen() == null) {
                mc.gui.setScreen(new ChooserScreen(pendingChooser.blocked(), pendingChooser.holders()));
            }
        } else {
            pendingChooser = null;
        }
        while (POWER.consumeClick()) {
            if (ModData.role(player) != null && mc.gui.screen() == null) {
                ClientPlayNetworking.send(new Net.Power(0));
            }
        }
    }
}
