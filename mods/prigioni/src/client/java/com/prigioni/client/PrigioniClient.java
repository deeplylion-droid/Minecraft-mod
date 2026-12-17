package com.prigioni.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.prigioni.ModParticles;
import com.prigioni.Prigioni;
import com.prigioni.block.ModBlocks;
import com.prigioni.client.cctv.CameraView;
import com.prigioni.client.fx.Bubbles;
import com.prigioni.client.fx.FxClient;
import com.prigioni.client.fx.Popups;
import com.prigioni.client.fx.Shake;
import com.prigioni.client.hud.Banners;
import com.prigioni.client.hud.PrisonHud;
import com.prigioni.client.hud.ScreenFx;
import com.prigioni.client.npc.NpcRenderer;
import com.prigioni.client.particle.BanknoteParticle;
import com.prigioni.client.particle.SparkParticle;
import com.prigioni.client.particle.StunStarParticle;
import com.prigioni.client.render.LaserRenderer;
import com.prigioni.client.render.NukeRenderer;
import com.prigioni.client.render.PedestalRenderer;
import com.prigioni.client.render.TurretRenderer;
import com.prigioni.client.render.VehicleRenderer;
import com.prigioni.client.screen.CallScreen;
import com.prigioni.client.screen.ChooserScreen;
import com.prigioni.client.screen.PhoneScreen;
import com.prigioni.client.screen.ShopScreen;
import com.prigioni.client.screen.TerminalScreen;
import com.prigioni.client.skin.UniformSkins;
import com.prigioni.client.sound.Loops;
import com.prigioni.data.ModData;
import com.prigioni.data.Role;
import com.prigioni.entity.ModEntities;
import com.prigioni.item.PhoneItem;
import com.prigioni.net.Net;
import com.prigioni.npc.Npc;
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
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

/**
 * Client side: the people (prisoners, guards, Tonino and the drivers, the bandits, the super criminals), the
 * vehicles, the turrets and the bomb; the market's pedestals and the lasers; the scoreboard at the top, the big
 * titles, the bubbles and the money flying; the chooser, the terminal, the phone, the shop, the calls and the
 * security cameras; the uniform of the prisoner players; the sounds that last.
 */
public class PrigioniClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Prigioni.id("main"));
    /** Z: the director's phone, the prisoner's shout. */
    public static final KeyMapping ACTION = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.prigioni.action", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, CATEGORY));

    /** The last chooser the server sent: it comes back whenever no other screen is open, until you have chosen. */
    private static Net.@Nullable OpenChooser pendingChooser;
    private static int shoutCooldown;

    @Override
    public void onInitializeClient() {
        npc(ModEntities.PRISONER);
        npc(ModEntities.GUARD);
        npc(ModEntities.WORKER);
        npc(ModEntities.BANDIT);
        EntityRendererRegistry.register(ModEntities.VEHICLE, VehicleRenderer::new);
        EntityRendererRegistry.register(ModEntities.TURRET, TurretRenderer::new);
        EntityRendererRegistry.register(ModEntities.NUKE, NukeRenderer::new);
        BlockEntityRenderers.register(ModBlocks.PEDESTAL_ENTITY, PedestalRenderer::new);
        BlockEntityRenderers.register(ModBlocks.LASER_ENTITY, LaserRenderer::new);

        ParticleProviderRegistry.getInstance().register(ModParticles.BANKNOTE, BanknoteParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.STUN_STAR, StunStarParticle.Provider::new);
        ParticleProviderRegistry.getInstance().register(ModParticles.SPARK, SparkParticle.Provider::new);

        PhoneItem.CLIENT_OPEN = p -> openPhone();

        ClientPlayNetworking.registerGlobalReceiver(Net.OpenChooser.TYPE, (payload, context) -> {
            if (context.client().gui.screen() instanceof ChooserScreen chooser) {
                chooser.update(payload);
            } else {
                pendingChooser = payload;
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.State.TYPE, (payload, context) -> ClientState.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Banner.TYPE, (payload, context) -> Banners.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Popup.TYPE, (payload, context) -> Popups.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Bubble.TYPE, (payload, context) -> Bubbles.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Fx.TYPE, (payload, context) -> FxClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.OpenTerminal.TYPE, (payload, context) -> {
            if (context.client().gui.screen() instanceof TerminalScreen terminal) {
                terminal.update(payload);
            } else if (!(context.client().gui.screen() instanceof ChooserScreen)) {
                context.client().gui.setScreen(new TerminalScreen(payload));
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.OpenShop.TYPE, (payload, context) -> {
            if (!(context.client().gui.screen() instanceof ChooserScreen)) {
                context.client().gui.setScreen(new ShopScreen(payload));
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Net.Cameras.TYPE, (payload, context) -> CameraView.open(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Call.TYPE, (payload, context) -> {
            if (!(context.client().gui.screen() instanceof ChooserScreen)) {
                context.client().gui.setScreen(new CallScreen(payload));
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(PrigioniClient::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(Bubbles::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(Popups::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(FxClient::submit);

        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Prigioni.id("screen_fx"), ScreenFx::render);
        HudElementRegistry.attachElementAfter(VanillaHudElements.BOSS_BAR, Prigioni.id("prisons"), PrisonHud::render);
        HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE, Prigioni.id("banners"), Banners::render);

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pendingChooser = null;
            ClientState.reset();
            Banners.reset();
            Bubbles.reset();
            CameraView.reset();
            FxClient.reset();
            Loops.stopAll();
            Popups.reset();
            PrisonHud.reset();
            ScreenFx.reset();
            Shake.reset();
            UniformSkins.reset();
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T extends Npc> void npc(EntityType<T> type) {
        EntityRendererRegistry.register(type, c -> (EntityRenderer) new NpcRenderer(c));
    }

    /** The phone opens for directors only. */
    public static void openPhone() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (ModData.directorSide(mc.player) == null) {
            mc.player.sendOverlayMessage(Component.translatable("prigioni.phone.not_director"));
            return;
        }
        mc.gui.setScreen(new PhoneScreen());
    }

    private static void tick(Minecraft mc) {
        ClientState.tick();
        CameraView.tick(mc);
        if (mc.player == null || mc.level == null) {
            return;
        }
        PrisonHud.tick(mc);
        Banners.tick(mc);
        Bubbles.tick(mc);
        Popups.tick(mc);
        FxClient.tick(mc);
        ScreenFx.tick();
        Loops.tick(mc);
        if (!mc.isPaused()) {
            Shake.tick();
        }
        if (shoutCooldown > 0) {
            shoutCooldown--;
        }
        Role role = ModData.role(mc.player);
        while (ACTION.consumeClick()) {
            if (mc.gui.screen() != null) {
                continue;
            }
            if (role.isDirector()) {
                openPhone();
            } else if (role.isPrisoner() && shoutCooldown == 0) {
                shoutCooldown = 20;
                ClientPlayNetworking.send(new Net.Shout());
            }
        }
        // the choice cannot be skipped: the chooser comes back whenever no other screen is open
        if (!role.settled()) {
            if (pendingChooser != null && mc.gui.screen() == null) {
                mc.gui.setScreen(new ChooserScreen(pendingChooser));
            }
        } else {
            pendingChooser = null;
        }
    }
}
