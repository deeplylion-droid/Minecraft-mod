package com.tsunami.entity;

import com.tsunami.Tsunami;
import com.tsunami.element.Element;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The mod's entities. */
public final class ModEntities {
    private ModEntities() {
    }

    // the five monsters
    public static final EntityType<WaterElemental> ELEMENTALE_ACQUA = register("elementale_acqua",
            EntityType.Builder.<WaterElemental>of(WaterElemental::new, MobCategory.MONSTER).sized(0.9F, 2.2F).eyeHeight(1.9F).clientTrackingRange(10));
    public static final EntityType<MagmaElemental> ELEMENTALE_MAGMA = register("elementale_magma",
            EntityType.Builder.<MagmaElemental>of(MagmaElemental::new, MobCategory.MONSTER).sized(1.0F, 2.3F).eyeHeight(2.0F).fireImmune()
                    .clientTrackingRange(10));
    public static final EntityType<AcidSlime> SLIME_ACIDO = register("slime_acido",
            EntityType.Builder.<AcidSlime>of(AcidSlime::new, MobCategory.MONSTER).sized(0.75F, 0.75F).eyeHeight(0.47F).clientTrackingRange(10));
    public static final EntityType<AngryTree> ALBERO_FURIOSO = register("albero_furioso",
            EntityType.Builder.<AngryTree>of(AngryTree::new, MobCategory.MONSTER).sized(1.3F, 3.0F).eyeHeight(2.5F).clientTrackingRange(10));
    public static final EntityType<VoidShade> OMBRA_VUOTO = register("ombra_vuoto",
            EntityType.Builder.<VoidShade>of(VoidShade::new, MobCategory.MONSTER).sized(0.8F, 2.6F).eyeHeight(2.35F).clientTrackingRange(10));

    // the monsters of version 1.1
    public static final EntityType<StormSpirit> SPIRITO_TEMPESTA = register("spirito_tempesta",
            EntityType.Builder.<StormSpirit>of(StormSpirit::new, MobCategory.MONSTER).sized(0.9F, 2.4F).eyeHeight(2.1F).clientTrackingRange(10));
    public static final EntityType<SandScorpion> SCORPIONE_SABBIA = register("scorpione_sabbia",
            EntityType.Builder.<SandScorpion>of(SandScorpion::new, MobCategory.MONSTER).sized(1.6F, 1.2F).eyeHeight(0.8F).clientTrackingRange(10));
    public static final EntityType<GoldStatue> STATUA_ORO = register("statua_oro",
            EntityType.Builder.<GoldStatue>of(GoldStatue::new, MobCategory.MONSTER).sized(0.9F, 2.4F).eyeHeight(2.15F).fireImmune().clientTrackingRange(10));
    public static final EntityType<GlitchFragment> FRAMMENTO_GLITCH = register("frammento_glitch",
            EntityType.Builder.<GlitchFragment>of(GlitchFragment::new, MobCategory.MONSTER).sized(0.8F, 2.0F).eyeHeight(1.75F).clientTrackingRange(10));
    public static final EntityType<ErrorClone> ERRORE_CLONE = register("errore_clone",
            EntityType.Builder.<ErrorClone>of(ErrorClone::new, MobCategory.MONSTER).sized(3.6F, 9.5F).eyeHeight(8.3F).fireImmune().clientTrackingRange(16));

    // the five bosses
    public static final EntityType<IceGolem> GOLEM_GHIACCIO = register("golem_ghiaccio",
            EntityType.Builder.<IceGolem>of(IceGolem::new, MobCategory.MONSTER).sized(3.0F, 5.5F).eyeHeight(4.7F).clientTrackingRange(16));
    public static final EntityType<MagmaDemon> DEMONE_MAGMA = register("demone_magma",
            EntityType.Builder.<MagmaDemon>of(MagmaDemon::new, MobCategory.MONSTER).sized(3.4F, 6.5F).eyeHeight(5.6F).fireImmune().clientTrackingRange(16));
    public static final EntityType<SlimeKing> RE_MELMA = register("re_melma",
            EntityType.Builder.<SlimeKing>of(SlimeKing::new, MobCategory.MONSTER).sized(4.6F, 5.0F).eyeHeight(3.2F).clientTrackingRange(16));
    public static final EntityType<AncientGolem> GOLEM_ANCESTRALE = register("golem_ancestrale",
            EntityType.Builder.<AncientGolem>of(AncientGolem::new, MobCategory.MONSTER).sized(4.0F, 8.0F).eyeHeight(6.9F).clientTrackingRange(16));
    public static final EntityType<VoidGod> DIO_VUOTO = register("dio_vuoto",
            EntityType.Builder.<VoidGod>of(VoidGod::new, MobCategory.MONSTER).sized(3.6F, 9.0F).eyeHeight(7.8F).fireImmune().clientTrackingRange(16));

    // the bosses of version 1.1
    public static final EntityType<StormLord> SIGNORE_TEMPESTA = register("signore_tempesta",
            EntityType.Builder.<StormLord>of(StormLord::new, MobCategory.MONSTER).sized(3.6F, 8.0F).eyeHeight(7.0F).fireImmune().clientTrackingRange(16));
    public static final EntityType<Sandworm> VERME_SABBIE = register("verme_sabbie",
            EntityType.Builder.<Sandworm>of(Sandworm::new, MobCategory.MONSTER).sized(4.0F, 10.5F).eyeHeight(9.5F).clientTrackingRange(16));
    public static final EntityType<GoldKing> RE_ORO = register("re_oro",
            EntityType.Builder.<GoldKing>of(GoldKing::new, MobCategory.MONSTER).sized(3.8F, 7.0F).eyeHeight(6.0F).fireImmune().clientTrackingRange(16));
    public static final EntityType<ErrorBoss> ERRORE = register("errore",
            EntityType.Builder.<ErrorBoss>of(ErrorBoss::new, MobCategory.MONSTER).sized(3.6F, 9.5F).eyeHeight(8.3F).fireImmune().clientTrackingRange(16));

    // the bunker
    public static final EntityType<Turret> TORRETTA = register("torretta",
            EntityType.Builder.<Turret>of(Turret::new, MobCategory.MISC).sized(1.0F, 1.3F).clientTrackingRange(10).updateInterval(2));
    public static final EntityType<Reactor> REATTORE = register("reattore",
            EntityType.Builder.<Reactor>of(Reactor::new, MobCategory.MISC).sized(4.0F, 7.0F).clientTrackingRange(10).updateInterval(20));

    // shots, drops, debris
    public static final EntityType<ElementBolt> ELEMENT_BOLT = register("proiettile_elementale",
            EntityType.Builder.<ElementBolt>of(ElementBolt::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(2));
    public static final EntityType<EssenceOrb> ESSENCE_ORB = register("sfera_essenza",
            EntityType.Builder.<EssenceOrb>of(EssenceOrb::new, MobCategory.MISC).sized(0.35F, 0.35F).clientTrackingRange(8).updateInterval(2));
    public static final EntityType<StormSpearEntity> LANCIA_TEMPESTA = register("lancia_tempesta",
            EntityType.Builder.<StormSpearEntity>of(StormSpearEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(20));
    public static final EntityType<Debris> DEBRIS = register("detrito",
            EntityType.Builder.<Debris>of(Debris::new, MobCategory.MISC).sized(0.98F, 0.98F).clientTrackingRange(10).updateInterval(2));

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Tsunami.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    /** The monster of an element. */
    public static EntityType<? extends net.minecraft.world.entity.Mob> monster(Element e) {
        return switch (e) {
            case ACQUA -> ELEMENTALE_ACQUA;
            case LAVA -> ELEMENTALE_MAGMA;
            case ACIDO -> SLIME_ACIDO;
            case NATURA -> ALBERO_FURIOSO;
            case VUOTO -> OMBRA_VUOTO;
            case TEMPESTA -> SPIRITO_TEMPESTA;
            case SABBIA -> SCORPIONE_SABBIA;
            case ORO -> STATUA_ORO;
            case GLITCH -> FRAMMENTO_GLITCH;
        };
    }

    /** The boss of an element. */
    public static EntityType<? extends ElementalBoss> boss(Element e) {
        return switch (e) {
            case ACQUA -> GOLEM_GHIACCIO;
            case LAVA -> DEMONE_MAGMA;
            case ACIDO -> RE_MELMA;
            case NATURA -> GOLEM_ANCESTRALE;
            case VUOTO -> DIO_VUOTO;
            case TEMPESTA -> SIGNORE_TEMPESTA;
            case SABBIA -> VERME_SABBIE;
            case ORO -> RE_ORO;
            case GLITCH -> ERRORE;
        };
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(ELEMENTALE_ACQUA, WaterElemental.createAttributes());
        FabricDefaultAttributeRegistry.register(ELEMENTALE_MAGMA, MagmaElemental.createAttributes());
        FabricDefaultAttributeRegistry.register(SLIME_ACIDO, AcidSlime.createAttributes());
        FabricDefaultAttributeRegistry.register(ALBERO_FURIOSO, AngryTree.createAttributes());
        FabricDefaultAttributeRegistry.register(OMBRA_VUOTO, VoidShade.createAttributes());
        FabricDefaultAttributeRegistry.register(GOLEM_GHIACCIO, IceGolem.createAttributes());
        FabricDefaultAttributeRegistry.register(DEMONE_MAGMA, MagmaDemon.createAttributes());
        FabricDefaultAttributeRegistry.register(RE_MELMA, SlimeKing.createAttributes());
        FabricDefaultAttributeRegistry.register(GOLEM_ANCESTRALE, AncientGolem.createAttributes());
        FabricDefaultAttributeRegistry.register(DIO_VUOTO, VoidGod.createAttributes());
        FabricDefaultAttributeRegistry.register(SPIRITO_TEMPESTA, StormSpirit.createAttributes());
        FabricDefaultAttributeRegistry.register(SCORPIONE_SABBIA, SandScorpion.createAttributes());
        FabricDefaultAttributeRegistry.register(STATUA_ORO, GoldStatue.createAttributes());
        FabricDefaultAttributeRegistry.register(FRAMMENTO_GLITCH, GlitchFragment.createAttributes());
        FabricDefaultAttributeRegistry.register(ERRORE_CLONE, ErrorClone.createAttributes());
        FabricDefaultAttributeRegistry.register(SIGNORE_TEMPESTA, StormLord.createAttributes());
        FabricDefaultAttributeRegistry.register(VERME_SABBIE, Sandworm.createAttributes());
        FabricDefaultAttributeRegistry.register(RE_ORO, GoldKing.createAttributes());
        FabricDefaultAttributeRegistry.register(ERRORE, ErrorBoss.createAttributes());
    }
}
