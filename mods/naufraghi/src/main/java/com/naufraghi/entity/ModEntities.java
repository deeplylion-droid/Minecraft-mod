package com.naufraghi.entity;

import com.naufraghi.Naufraghi;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    private ModEntities() {
    }

    public static final EntityType<Assembly> ASSEMBLY = register("assembly",
            EntityType.Builder.<Assembly>of(Assembly::new, MobCategory.MISC).sized(0.8F, 1.2F).clientTrackingRange(8).updateInterval(5));
    public static final EntityType<WaterFilter> WATER_FILTER = register("water_filter",
            EntityType.Builder.<WaterFilter>of(WaterFilter::new, MobCategory.MISC).sized(1.3F, 1.3F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Sail> SAIL = register("sail",
            EntityType.Builder.<Sail>of(Sail::new, MobCategory.MISC).sized(0.9F, 3.0F).clientTrackingRange(16).updateInterval(5));
    public static final EntityType<Anchor> ANCHOR = register("anchor",
            EntityType.Builder.<Anchor>of(Anchor::new, MobCategory.MISC).sized(0.9F, 0.8F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<RainCatcher> RAIN_CATCHER = register("rain_catcher",
            EntityType.Builder.<RainCatcher>of(RainCatcher::new, MobCategory.MISC).sized(1.1F, 1.5F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Crate> CRATE = register("crate",
            EntityType.Builder.<Crate>of(Crate::new, MobCategory.MISC).sized(0.95F, 0.8F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Grill> GRILL = register("grill",
            EntityType.Builder.<Grill>of(Grill::new, MobCategory.MISC).sized(1.0F, 0.7F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<FishTrap> FISH_TRAP = register("fish_trap",
            EntityType.Builder.<FishTrap>of(FishTrap::new, MobCategory.MISC).sized(0.9F, 0.7F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Parasol> PARASOL = register("parasol",
            EntityType.Builder.<Parasol>of(Parasol::new, MobCategory.MISC).sized(0.35F, 2.6F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Board> BOARD = register("board",
            EntityType.Builder.<Board>of(Board::new, MobCategory.MISC).sized(1.0F, 2.9F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<Hammock> HAMMOCK = register("hammock",
            EntityType.Builder.<Hammock>of(Hammock::new, MobCategory.MISC).sized(1.0F, 1.0F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<CrabTrack> CRAB_TRACK = register("crab_track",
            EntityType.Builder.<CrabTrack>of(CrabTrack::new, MobCategory.MISC).sized(2.9F, 0.55F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<VolleyNet> VOLLEY_NET = register("volley_net",
            EntityType.Builder.<VolleyNet>of(VolleyNet::new, MobCategory.MISC).sized(1.0F, 2.5F).clientTrackingRange(10).updateInterval(5));
    public static final EntityType<VolleyBall> VOLLEY_BALL = register("volley_ball",
            EntityType.Builder.<VolleyBall>of(VolleyBall::new, MobCategory.MISC).noLootTable().sized(0.5F, 0.5F).clientTrackingRange(10).updateInterval(1));
    public static final EntityType<SignalPyre> PYRE = register("pyre",
            EntityType.Builder.<SignalPyre>of(SignalPyre::new, MobCategory.MISC).sized(2.0F, 1.2F).clientTrackingRange(16).updateInterval(5).fireImmune());
    public static final EntityType<Tobia> TOBIA = register("tobia",
            EntityType.Builder.<Tobia>of(Tobia::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(10).fireImmune());
    public static final EntityType<Flare> FLARE = register("flare",
            EntityType.Builder.<Flare>of(Flare::new, MobCategory.MISC).noLootTable().sized(0.3F, 0.3F).clientTrackingRange(16).updateInterval(2).fireImmune());
    public static final EntityType<Whale> WHALE = register("whale",
            EntityType.Builder.<Whale>of(Whale::new, MobCategory.MISC).noLootTable().sized(3.2F, 3.1F).clientTrackingRange(20).updateInterval(2).fireImmune());
    public static final EntityType<Debris> DEBRIS = register("debris",
            EntityType.Builder.<Debris>of(Debris::new, MobCategory.MISC).sized(0.8F, 0.5F).clientTrackingRange(10).updateInterval(2));
    public static final EntityType<HookEntity> HOOK = register("hook",
            EntityType.Builder.<HookEntity>of(HookEntity::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1));
    public static final EntityType<ThrownSpear> THROWN_SPEAR = register("thrown_spear",
            EntityType.Builder.<ThrownSpear>of(ThrownSpear::new, MobCategory.MISC).noLootTable().sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4)
                    .updateInterval(20));
    public static final EntityType<Boomerang> BOOMERANG = register("boomerang",
            EntityType.Builder.<Boomerang>of(Boomerang::new, MobCategory.MISC).noLootTable().sized(0.6F, 0.3F).clientTrackingRange(8).updateInterval(1));
    public static final EntityType<Raft> RAFT = register("raft",
            EntityType.Builder.<Raft>of(Raft::new, MobCategory.MISC).sized(1.0F, 0.5F).clientTrackingRange(16).updateInterval(1));

    public static final EntityType<Shark> SHARK = register("shark",
            EntityType.Builder.<Shark>of(Shark::new, MobCategory.WATER_CREATURE).sized(2.4F, 1.35F).eyeHeight(0.8F).clientTrackingRange(12).notInPeaceful()
                    .updateInterval(2));

    public static final EntityType<Anaconda> ANACONDA = register("anaconda",
            EntityType.Builder.<Anaconda>of(Anaconda::new, MobCategory.MONSTER).sized(1.0F, 0.62F).eyeHeight(0.4F).clientTrackingRange(10)
                    .notInPeaceful().updateInterval(1));

    public static final EntityType<Jellyfish> JELLYFISH = register("jellyfish",
            EntityType.Builder.<Jellyfish>of(Jellyfish::new, MobCategory.WATER_AMBIENT).sized(0.65F, 0.85F).eyeHeight(0.5F).clientTrackingRange(10));

    public static final EntityType<GiantClam> GIANT_CLAM = register("giant_clam",
            EntityType.Builder.<GiantClam>of(GiantClam::new, MobCategory.MISC).sized(1.5F, 0.85F).clientTrackingRange(8).updateInterval(10).fireImmune());
    public static final EntityType<Grave> GRAVE = register("grave",
            EntityType.Builder.<Grave>of(Grave::new, MobCategory.MISC).sized(0.8F, 1.45F).clientTrackingRange(10).updateInterval(10).fireImmune());

    public static final EntityType<Hatchling> HATCHLING = register("hatchling",
            EntityType.Builder.<Hatchling>of(Hatchling::new, MobCategory.CREATURE).noLootTable().sized(1.2F, 0.4F).clientTrackingRange(10));

    public static final EntityType<Crab> CRAB = register("crab",
            EntityType.Builder.<Crab>of(Crab::new, MobCategory.CREATURE).sized(0.8F, 0.45F).eyeHeight(0.4F).clientTrackingRange(8));
    public static final EntityType<Seagull> SEAGULL = register("seagull",
            EntityType.Builder.<Seagull>of(Seagull::new, MobCategory.CREATURE).sized(0.6F, 0.6F).eyeHeight(0.5F).clientTrackingRange(10));

    public static final EntityType<Monkey> MONKEY = register("monkey",
            EntityType.Builder.<Monkey>of(Monkey::new, MobCategory.CREATURE).sized(0.55F, 0.78F).eyeHeight(0.6F).clientTrackingRange(10).noLootTable());
    public static final EntityType<ThrownCoconut> THROWN_COCONUT = register("thrown_coconut",
            EntityType.Builder.<ThrownCoconut>of(ThrownCoconut::new, MobCategory.MISC).noLootTable().sized(0.3F, 0.3F).clientTrackingRange(4)
                    .updateInterval(10));

    /** The wreck's bilge pump, bolted to the deck. */
    public static final EntityType<BilgePump> BILGE_PUMP = register("bilge_pump",
            EntityType.Builder.<BilgePump>of(BilgePump::new, MobCategory.MISC).noLootTable().sized(0.9F, 1.5F).clientTrackingRange(10)
                    .updateInterval(20).fireImmune());

    /** A powder keg with its fuse burning. */
    public static final EntityType<PrimedKeg> PRIMED_KEG = register("primed_keg",
            EntityType.Builder.<PrimedKeg>of(PrimedKeg::new, MobCategory.MISC).noLootTable().fireImmune().sized(0.98F, 0.98F).eyeHeight(0.15F)
                    .clientTrackingRange(10).updateInterval(10));
    /** The tide blade floating over the temple's altar. */
    public static final EntityType<Relic> RELIC = register("relic",
            EntityType.Builder.<Relic>of(Relic::new, MobCategory.MISC).noLootTable().fireImmune().sized(0.7F, 1.5F).clientTrackingRange(8)
                    .updateInterval(40));
    /** The wave of the tide blade. */
    public static final EntityType<TideWave> TIDE_WAVE = register("tide_wave",
            EntityType.Builder.<TideWave>of(TideWave::new, MobCategory.MISC).noLootTable().fireImmune().noSave().sized(3.4F, 2.2F)
                    .clientTrackingRange(8).updateInterval(4));

    public static final EntityType<MusketBall> MUSKET_BALL = register("musket_ball",
            EntityType.Builder.<MusketBall>of(MusketBall::new, MobCategory.MISC).noLootTable().sized(0.2F, 0.2F).clientTrackingRange(6)
                    .updateInterval(10));

    /** The cannonballs of the pirates' guns. */
    public static final EntityType<Cannonball> CANNONBALL = register("cannonball",
            EntityType.Builder.<Cannonball>of(Cannonball::new, MobCategory.MISC).noLootTable().sized(0.4F, 0.4F).clientTrackingRange(10)
                    .updateInterval(2));
    /** Tobia's old crew (sailors, gunners, the captain). */
    public static final EntityType<Pirate> PIRATE = register("pirate",
            EntityType.Builder.<Pirate>of(Pirate::new, MobCategory.MONSTER).noLootTable().sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(12));
    /** One of the pirate brig's six guns. */
    public static final EntityType<PirateCannon> PIRATE_CANNON = register("pirate_cannon",
            EntityType.Builder.<PirateCannon>of(PirateCannon::new, MobCategory.MISC).noLootTable().fireImmune().sized(1.0F, 0.9F)
                    .clientTrackingRange(12).updateInterval(10));

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Naufraghi.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SHARK, Shark.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(CRAB, Crab.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(HATCHLING, Hatchling.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(ANACONDA, Anaconda.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(JELLYFISH, Jellyfish.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(SEAGULL, Seagull.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(TOBIA, Tobia.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(MONKEY, Monkey.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(PIRATE, Pirate.createAttributes());
        com.naufraghi.server.Slips.SURE_FOOTED.add(MONKEY);
    }
}
