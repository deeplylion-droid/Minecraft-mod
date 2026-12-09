package com.dolci.client;

import com.dolci.DolciMod;
import com.dolci.client.particle.PaperParticle;
import com.dolci.client.render.CandyMachineRenderer;
import com.dolci.client.render.CustomerRenderer;
import com.dolci.client.render.Models;
import com.dolci.client.render.RegisterRenderer;
import com.dolci.client.render.SealRenderer;
import com.dolci.client.render.ShopSignRenderer;
import com.dolci.client.render.ShowcaseRenderer;
import com.dolci.client.render.StallRenderer;
import com.dolci.registry.ModBlockEntities;
import com.dolci.registry.ModEntities;
import com.dolci.registry.ModParticles;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Client registrations on the mod bus. */
@Mod.EventBusSubscriber(modid = DolciMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void onSetup(FMLClientSetupEvent event) {
        ClientEffects.init();
        event.enqueueWork(EffectRender::init);
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.CUSTOMER.get(), CustomerRenderer::new);
        event.registerEntityRenderer(ModEntities.RIVAL_STALL.get(), StallRenderer::new);
        event.registerEntityRenderer(ModEntities.SEAL.get(), SealRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CASH_REGISTER.get(), RegisterRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SHOWCASE.get(), ShowcaseRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CANDY_MACHINE.get(), CandyMachineRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SHOP_SIGN.get(), ShopSignRenderer::new);
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void onLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> r = event.getSkin(skin);
            if (r != null) {
                r.addLayer(new FaceLayer<>(r, m -> m.head, false));
            }
        }
        LivingEntityRenderer<Villager, VillagerModel<Villager>> villager = event.getRenderer(EntityType.VILLAGER);
        if (villager != null) {
            villager.addLayer(new FaceLayer<>(villager, VillagerModel::getHead, true));
        }
    }

    @SubscribeEvent
    public static void onParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.BANKNOTE.get(), sprites -> new PaperParticle.Provider(sprites, false));
        event.registerSpriteSet(ModParticles.CONFETTI.get(), sprites -> new PaperParticle.Provider(sprites, true));
    }

    @SubscribeEvent
    public static void onModels(ModelEvent.RegisterAdditional event) {
        Models.ALL.forEach(event::register);
    }
}
