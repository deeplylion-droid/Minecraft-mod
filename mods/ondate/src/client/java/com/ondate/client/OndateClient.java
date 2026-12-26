package com.ondate.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ondate.Ondate;
import com.ondate.client.abyss.AbyssClient;
import com.ondate.client.abyss.Curtain;
import com.ondate.client.hud.OndateHud;
import com.ondate.client.render.DeepRenderer;
import com.ondate.client.screen.RemoteScreen;
import com.ondate.entity.ModEntities;
import com.ondate.game.Phase;
import com.ondate.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** The client: the screens of the game, the remote, the siren, the light at the centre of the bunker. */
public class OndateClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Ondate.id("main"));
    /** Hides the game's panel (no key by default). */
    public static final KeyMapping HIDE = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.ondate.hide", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY));
    /**
     * Opens the remote without the item in hand (also as a spectator, after dying): only for the director or an
     * operator. B as in bunker: J and R are Ancient Creature's (its species journal and the mount ability).
     */
    public static final KeyMapping REMOTE = KeyMappingHelper.registerKeyMapping(
            new KeyMapping("key.ondate.remote", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, CATEGORY));

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Net.GameState.TYPE, (payload, context) -> ClientGame.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Event.TYPE, (payload, context) -> OndateHud.event(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.AbyssState.TYPE, (payload, context) -> AbyssClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Cracks.TYPE, (payload, context) -> AbyssClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Sonar.TYPE, (payload, context) -> AbyssClient.sonar(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Remote.TYPE, (payload, context) -> RemoteScreen.receive(payload));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ClientGame.clear());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientGame.clear());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Sounds.tick();
            AbyssClient.tick();
            while (HIDE.consumeClick()) {
                OndateHud.hidden = !OndateHud.hidden;
                if (mc.player != null) {
                    mc.player.sendOverlayMessage(Component.translatable(OndateHud.hidden ? "ondate.msg.hud_hidden" : "ondate.msg.hud_shown"));
                }
            }
            while (REMOTE.consumeClick()) {
                // only on a server with Ondate (it sends the state of the game to whoever joins)
                if (mc.player != null && mc.gui.screen() == null && ClientGame.state() != null) {
                    ClientPlayNetworking.send(new Net.Press(com.ondate.server.Remote.OPEN, 0));
                }
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(OndateClient::beam);
        LevelRenderEvents.COLLECT_SUBMITS.register(AbyssClient::submit);
        EntityRendererRegistry.register(ModEntities.RANA_PESCATRICE, context -> new DeepRenderer<>(context, DeepRenderer.ANGLER));
        EntityRendererRegistry.register(ModEntities.CALAMARO_COLOSSALE, context -> new DeepRenderer<>(context, DeepRenderer.SQUID));
        // the curtain of bubbles covers the change of world, its loading screen included
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof LevelLoadingScreen) {
                ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> Curtain.draw(graphics));
            }
        });
    }

    /** While the bunker is being built a column of light shows its centre (yellow; green in the pause, red with the siren). */
    private static void beam(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        Net.GameState s = ClientGame.state();
        if (mc.level == null || s == null || !ClientGame.is(Net.HERE) || OndateHud.hidden) {
            return;
        }
        Phase phase = ClientGame.phase();
        if (phase != Phase.PREPARING && phase != Phase.PAUSE && phase != Phase.ALARM) {
            return;
        }
        Vec3 camera = context.levelState().cameraRenderState.pos;
        BlockPos c = ClientGame.centre();
        double dx = c.getX() + 0.5 - camera.x;
        double dz = c.getZ() + 0.5 - camera.z;
        if (dx * dx + dz * dz < 6.0 * 6.0) {
            // in the bunker (or standing in it): no column in front of the eyes
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int colour = phase == Phase.ALARM ? 0xFFFF3020 : phase == Phase.PAUSE ? 0xFF60FF80 : 0xFFFFD23C;
        // from the top of the roof at the centre (or of the ground): seen from outside, never a post in the room
        int base = Math.max(c.getY(), mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, c.getX(), c.getZ()));
        if (camera.y < base && dx * dx + dz * dz < 12.0 * 12.0) {
            // under the roof, in the bunker: no column
            return;
        }
        PoseStack poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(c.getX() - camera.x, base - camera.y, c.getZ() - camera.z);
        int height = Math.max(8, mc.level.getMaxY() - base);
        BeaconRenderer.submitBeaconBeam(poseStack, context.submitNodeCollector(), BeaconRenderer.BEAM_LOCATION, 1.0F,
                mc.level.getGameTime() + partial, 0, height, colour, 0.2F, 0.25F);
        poseStack.popPose();
    }
}
