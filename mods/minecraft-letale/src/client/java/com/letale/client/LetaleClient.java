package com.letale.client;

import com.letale.Letale;
import com.letale.ModParticles;
import com.letale.client.fx.Ambience;
import com.letale.client.fx.FxClient;
import com.letale.client.fx.Lasers;
import com.letale.client.fx.Nukes;
import com.letale.client.fx.Shake;
import com.letale.client.guide.GuideClient;
import com.letale.client.hud.Overlays;
import com.letale.client.hud.RunHud;
import com.letale.client.particle.LetaleParticle;
import com.letale.client.particle.LetaleParticle.Kind;
import com.letale.client.render.AfflictionLayer;
import com.letale.client.render.CreeperBombLayer;
import com.letale.client.render.RabidEyesLayer;
import com.letale.client.render.SpiderSacLayer;
import com.letale.client.run.DeathCinematic;
import com.letale.client.run.RunClient;
import com.letale.client.run.WakeUp;
import com.letale.entity.ModEntities;
import com.letale.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.EntityTypes;

/**
 * Client side: the death cinematic and the waking up, the hearts and the clock, the screen effects of
 * the wounds, the bombs on the creepers, the egg sacs, the red eyes, the lasers, the mushroom cloud.
 */
public class LetaleClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Net.RunState.TYPE, (payload, context) -> RunClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.GuideState.TYPE, (payload, context) -> GuideClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Celebrate.TYPE, (payload, context) -> GuideClient.celebrate(payload.route(), payload.step()));
        ClientPlayNetworking.registerGlobalReceiver(Net.Death.TYPE, (payload, context) -> DeathCinematic.start(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Wake.TYPE, (payload, context) -> WakeUp.start(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.HeartUnlock.TYPE, (payload, context) -> RunHud.unlocked(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.Fx.TYPE, (payload, context) -> FxClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(Net.BloodMoon.TYPE, (payload, context) -> Overlays.bloodMoon(payload.until()));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            GuideClient.reset();
            RunClient.reset();
            DeathCinematic.stop();
            WakeUp.stop();
            Overlays.reset();
            Nukes.reset();
            Lasers.reset();
            FxClient.reset();
            Ambience.reset();
            Shake.reset();
            com.letale.client.illness.IllnessClient.reset();
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            GuideClient.tick(mc);
            DeathCinematic.tick(mc);
            WakeUp.tick(mc);
            Overlays.tick(mc);
            Nukes.tick(mc);
            FxClient.tick(mc);
            Ambience.tick(mc);
            Shake.tick();
            com.letale.client.illness.IllnessClient.tick(mc);
            com.letale.client.illness.IllnessHud.tick();
        });

        HudElementRegistry.attachElementAfter(VanillaHudElements.BOSS_BAR, Letale.id("guide"), GuideClient::hud);
        HudElementRegistry.attachElementBefore(VanillaHudElements.TITLE_AND_SUBTITLE, Letale.id("celebration"), GuideClient::celebration);
        HudElementRegistry.attachElementAfter(VanillaHudElements.MOB_EFFECTS, Letale.id("run"), RunHud::draw);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HEALTH_BAR, Letale.id("locked_hearts"), RunHud::hearts);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Letale.id("wounds"), Overlays::hud);

        LevelRenderEvents.COLLECT_SUBMITS.register(GuideClient::submit);
        LevelRenderEvents.COLLECT_SUBMITS.register(Lasers::submit);

        particle(ModParticles.GAS, Kind.GAS);
        particle(ModParticles.DUST, Kind.DUST);
        particle(ModParticles.SPARK, Kind.SPARK);
        particle(ModParticles.FOAM, Kind.FOAM);
        particle(ModParticles.RADIATION, Kind.RADIATION);
        particle(ModParticles.BLOOD, Kind.BLOOD);
        particle(ModParticles.VOMIT, Kind.VOMIT);
        particle(ModParticles.FALLOUT, Kind.FALLOUT);
        particle(ModParticles.MUSHROOM, Kind.MUSHROOM);
        particle(ModParticles.FLY, Kind.FLY);

        EntityRendererRegistry.register(ModEntities.WEB_BALL, ThrownItemRenderer::new);
        EntityRendererRegistry.register(ModEntities.LIGHTNING_FLASK, ThrownItemRenderer::new);
        EntityRendererRegistry.register(ModEntities.LEPER_PIECE, com.letale.client.leprosy.LeperPieceRenderer::new);

        LivingEntityRenderLayerRegistrationCallback.EVENT.register(LetaleClient::layers);
    }

    private static void particle(SimpleParticleType type, Kind kind) {
        ParticleProviderRegistry.getInstance().register(type, sprites -> {
            switch (kind) {
                case MUSHROOM -> Nukes.mushroom = sprites;
                case RADIATION -> Nukes.radiation = sprites;
                case FALLOUT -> Nukes.fallout = sprites;
                default -> {
                }
            }
            return new LetaleParticle.Provider(kind, sprites);
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void layers(net.minecraft.world.entity.EntityType<?> type, net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?, ?> renderer,
                               LivingEntityRenderLayerRegistrationCallback.RegistrationHelper helper,
                               net.minecraft.client.renderer.entity.EntityRendererProvider.Context context) {
        if (renderer instanceof CreeperRenderer creeper) {
            helper.register(new CreeperBombLayer(creeper));
        }
        if (type == EntityTypes.SPIDER && renderer instanceof SpiderRenderer spider) {
            helper.register(new SpiderSacLayer(spider));
        }
        if (type == EntityTypes.PIG || type == EntityTypes.COW || type == EntityTypes.MOOSHROOM || type == EntityTypes.SHEEP
                || type == EntityTypes.CHICKEN) {
            helper.register(new RabidEyesLayer(renderer));
        }
        if (renderer instanceof AvatarRenderer<?> avatar) {
            helper.register(new AfflictionLayer(avatar));
            helper.register(new com.letale.client.leprosy.IllnessLayer(avatar));
        }
        if (renderer instanceof net.minecraft.client.renderer.entity.VillagerRenderer villager) {
            helper.register(new com.letale.client.leprosy.VillagerIllnessLayer(villager));
        }
    }
}
