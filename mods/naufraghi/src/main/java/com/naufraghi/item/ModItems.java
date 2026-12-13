package com.naufraghi.item;

import com.naufraghi.Naufraghi;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.survival.ThirstEffect;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class ModItems {
    private ModItems() {
    }

    public static final List<Item> ALL = new ArrayList<>();

    // ------------------------------------------------------------------ materials
    public static final Item PALM_FROND = register("palm_frond", Item::new, new Item.Properties());
    public static final Item FIBER = register("fiber", Item::new, new Item.Properties());
    public static final Item ROPE = register("rope", Item::new, new Item.Properties());
    public static final Item SHARP_STONE = register("sharp_stone", Item::new, new Item.Properties());
    public static final Item RAGS = register("rags", Item::new, new Item.Properties());
    public static final Item SALT = register("salt", Item::new, new Item.Properties());
    public static final Item SHARK_TOOTH = register("shark_tooth", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));

    // ------------------------------------------------------------------ coconuts and water
    /** The empty half shell: a cup for fresh water. */
    public static final Item COCONUT_SHELL = register("coconut_shell", Item::new, new Item.Properties());
    /** Half a coconut with its flesh: eat it, the shell stays. */
    public static final Item COCONUT_FLESH = register("coconut_flesh", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.5F).build(), Consumables.DEFAULT_FOOD)
            .usingConvertsTo(COCONUT_SHELL));
    /** Half a coconut still full of its water: drink it, the flesh stays. */
    public static final Item COCONUT_HALF = register("coconut_half", Item::new, new Item.Properties().stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, Consumables.defaultDrink().onConsume(new ThirstEffect(4)).build())
            .usingConvertsTo(COCONUT_FLESH));
    /** A coconut shell full of fresh water. */
    public static final Item SHELL_OF_WATER = register("shell_of_water", Item::new, new Item.Properties().stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, Consumables.defaultDrink().onConsume(new ThirstEffect(6)).build())
            .usingConvertsTo(COCONUT_SHELL));
    /** Sea water: makes thirst worse and the stomach sick. Pour it in a filter instead. */
    public static final Item SALT_WATER_BOTTLE = register("salt_water_bottle", Item::new, new Item.Properties().stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, Consumables.defaultDrink().onConsume(new ThirstEffect(-3)).build())
            .usingConvertsTo(Items.GLASS_BOTTLE));

    // ------------------------------------------------------------------ sun
    /** A cut aloe leaf: rub it on burnt skin (cools it at once, then heals faster and burns less for a minute and a half). */
    public static final Item ALOE_LEAF = register("aloe_leaf", Item::new, new Item.Properties()
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.0F)
                    .animation(net.minecraft.world.item.ItemUseAnimation.BRUSH).sound(net.minecraft.sounds.SoundEvents.HONEY_DRINK)
                    .hasConsumeParticles(false).onConsume(new com.naufraghi.survival.SkinCareEffect(35, 1800, 0)).build()));
    /** Coconut oil in half a shell: rub it on and the sun burns much less for eight minutes. */
    public static final Item COCONUT_OIL = register("coconut_oil", Item::new, new Item.Properties().stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.2F)
                    .animation(net.minecraft.world.item.ItemUseAnimation.BRUSH).sound(net.minecraft.sounds.SoundEvents.HONEY_DRINK)
                    .hasConsumeParticles(false).onConsume(new com.naufraghi.survival.SkinCareEffect(5, 0, 9600)).build())
            .usingConvertsTo(COCONUT_SHELL));

    // ------------------------------------------------------------------ food
    public static final Item RAW_CRAB = register("raw_crab", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.2F).build(), Consumables.defaultFood()
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.HUNGER, 300, 0), 0.4F)).build()));
    public static final Item COOKED_CRAB = register("cooked_crab", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build()));
    public static final Item RAW_SHARK = register("raw_shark", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).build(), Consumables.defaultFood()
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.HUNGER, 400, 0), 0.6F)).build()));
    public static final Item COOKED_SHARK = register("cooked_shark", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(9).saturationModifier(0.9F).build()));
    public static final Item SALTED_FISH = register("salted_fish", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(7).saturationModifier(0.8F).build(), Consumables.defaultFood()
                    .onConsume(new ThirstEffect(-1)).build()));

    // ------------------------------------------------------------------ tools (made by throwing their pieces in a pile)
    public static final Item STONE_HATCHET = register("stone_hatchet", Item::new, new Item.Properties().axe(ToolMaterial.STONE, 6.0F, -3.2F));
    public static final Item STONE_KNIFE = register("stone_knife", Item::new, new Item.Properties().sword(ToolMaterial.STONE, 1.5F, -1.8F));
    /**
     * A stone-tipped spear: left click stabs at 4.5 blocks like the vanilla spears (5 damage); hold right
     * click and let go to throw it (8 damage). Hits hard enough to scare off the shark.
     */
    public static final Item SPEAR = register("spear", SpearItem::new, new Item.Properties()
            .durability(ToolMaterial.STONE.durability()).repairable(ToolMaterial.STONE.repairItems()).enchantable(ToolMaterial.STONE.enchantmentValue())
            .delayedHolderComponent(net.minecraft.core.component.DataComponents.DAMAGE_TYPE, net.minecraft.world.damagesource.DamageTypes.SPEAR)
            .component(net.minecraft.core.component.DataComponents.PIERCING_WEAPON, new net.minecraft.world.item.component.PiercingWeapon(true, false,
                    java.util.Optional.of(net.minecraft.sounds.SoundEvents.SPEAR_ATTACK), java.util.Optional.of(net.minecraft.sounds.SoundEvents.SPEAR_HIT)))
            .component(net.minecraft.core.component.DataComponents.ATTACK_RANGE,
                    new net.minecraft.world.item.component.AttackRange(2.0F, 4.5F, 2.0F, 6.5F, 0.125F, 0.5F))
            .component(net.minecraft.core.component.DataComponents.MINIMUM_ATTACK_CHARGE, 1.0F)
            .component(net.minecraft.core.component.DataComponents.ATTACK_ANIMATION,
                    new net.minecraft.world.item.component.SwingAnimation(net.minecraft.world.item.SwingAnimationType.STAB, 15))
            .attributes(net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                    .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            Item.BASE_ATTACK_DAMAGE_ID, 5.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                    .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            Item.BASE_ATTACK_SPEED_ID, 1.0 / 0.75 - 4.0, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                    .build()));
    /** A bow bent from a branch, strung with rope: shoots ordinary arrows. */
    public static final Item BRANCH_BOW = register("branch_bow", net.minecraft.world.item.BowItem::new,
            new Item.Properties().durability(192).enchantable(1));
    /** Throw it and it comes back: hits everything on its loop, knocks coconuts down, brings back what it touches. */
    public static final Item BOOMERANG = register("boomerang", BoomerangItem::new, new Item.Properties().stacksTo(1).durability(150).enchantable(5));
    /** A heavy club with shark teeth: 8 damage, slow, and the target bleeds. */
    public static final ToolMaterial CLUB_MATERIAL = new ToolMaterial(net.minecraft.tags.BlockTags.INCORRECT_FOR_STONE_TOOL, 260, 4.0F, 1.0F, 8,
            com.naufraghi.world.ModTags.REPAIRS_CLUB);
    public static final Item SHARK_TOOTH_CLUB = register("shark_tooth_club", ClubItem::new, new Item.Properties().sword(CLUB_MATERIAL, 6.0F, -3.0F));

    public static final Item HAMMER = register("hammer", RaftItems.Hammer::new, new Item.Properties().stacksTo(1).durability(250));
    public static final Item PADDLE = register("paddle", RaftItems.Paddle::new, new Item.Properties().stacksTo(1).durability(400));
    public static final Item HOOK = register("hook", HookItem::new, new Item.Properties().stacksTo(1).durability(300));

    // ------------------------------------------------------------------ raft
    public static final Item BOUND_LOGS = register("bound_logs", RaftItems.BoundLogs::new, new Item.Properties().stacksTo(16));
    public static final Item DECK_PLANKS = register("deck_planks", RaftItems.DeckPlanks::new, new Item.Properties().stacksTo(16));

    // ------------------------------------------------------------------ structures (set down where you want them; crouch and hit twice to take them back)
    public static final Item WATER_FILTER = register("water_filter", p -> new StructureItem("water_filter", p), new Item.Properties().stacksTo(1));
    public static final Item RAIN_CATCHER = register("rain_catcher", p -> new StructureItem("rain_catcher", p), new Item.Properties().stacksTo(1));
    public static final Item SAIL = register("sail", p -> new StructureItem("sail", p), new Item.Properties().stacksTo(1));
    public static final Item ANCHOR = register("anchor", p -> new StructureItem("anchor", p), new Item.Properties().stacksTo(1));
    public static final Item CRATE = register("crate", p -> new StructureItem("crate", p), new Item.Properties().stacksTo(1));
    public static final Item GRILL = register("grill", p -> new StructureItem("grill", p), new Item.Properties().stacksTo(1));
    public static final Item FISH_TRAP = register("fish_trap", p -> new StructureItem("fish_trap", p), new Item.Properties().stacksTo(1));
    /** A parasol of palm fronds: shade from the sun wherever you set it down (also on the raft). */
    public static final Item PARASOL = register("parasol", p -> new StructureItem("parasol", p), new Item.Properties().stacksTo(1));

    // ------------------------------------------------------------------ clothes
    /**
     * The castaway's clothes: worn like armour, drawn by the mod in 3D (the equipment asset has
     * transparent layers). Light protection; the hat keeps the sun off (less thirst), the sandals
     * are quicker on sand, shirt and trousers keep you a little cooler.
     */
    public static final ResourceKey<net.minecraft.world.item.equipment.EquipmentAsset> CASTAWAY_ASSET = ResourceKey.create(
            net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID, Naufraghi.id("castaway"));
    public static final net.minecraft.world.item.equipment.ArmorMaterial CASTAWAY = new net.minecraft.world.item.equipment.ArmorMaterial(6,
            java.util.Map.of(net.minecraft.world.item.equipment.ArmorType.BOOTS, 1, net.minecraft.world.item.equipment.ArmorType.LEGGINGS, 1,
                    net.minecraft.world.item.equipment.ArmorType.CHESTPLATE, 2, net.minecraft.world.item.equipment.ArmorType.HELMET, 1,
                    net.minecraft.world.item.equipment.ArmorType.BODY, 2),
            12, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, com.naufraghi.world.ModTags.REPAIRS_CASTAWAY, CASTAWAY_ASSET);
    public static final Item STRAW_HAT = register("straw_hat", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.HELMET));
    public static final Item CASTAWAY_SHIRT = register("castaway_shirt", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE));
    public static final Item CASTAWAY_TROUSERS = register("castaway_trousers", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.LEGGINGS));
    public static final Item FIBER_SANDALS = register("fiber_sandals", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.BOOTS));

    // ------------------------------------------------------------------ Tobia: the collection, his rewards, the camp, the rescue
    /** The fifteen shells of the collection (index = ShellKind): pin them on the board, or lay them down as decoration. */
    public static final Item[] SHELLS = new Item[com.naufraghi.shell.ShellKind.COUNT];

    static {
        for (com.naufraghi.shell.ShellKind kind : com.naufraghi.shell.ShellKind.ALL) {
            SHELLS[kind.ordinal()] = register("shell_" + kind.id, p -> new com.naufraghi.shell.ShellItem(ModBlocks.SHELL, kind, p),
                    new Item.Properties().rarity(kind.tier.rarity));
        }
    }

    /** From the giant clams on the sea bed. */
    public static final Item PEARL = register("pearl", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** What a whale leaves on the sea when it breaches: worth more than gold to Tobia. */
    public static final Item AMBERGRIS = register("ambergris", Item::new, new Item.Properties().rarity(Rarity.RARE));
    /** A crown of shells: for whoever completes Tobia's collection. */
    public static final Item SHELL_CROWN = register("shell_crown", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.HELMET).rarity(Rarity.EPIC));
    /** Hold right click on the signal pyre or on an unlit campfire: smoke, then fire. */
    public static final Item FIRE_DRILL = register("fire_drill", FireDrillItem::new, new Item.Properties().stacksTo(1).durability(48));
    public static final Item BOARD = register("board", p -> new StructureItem("board", p), new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final Item HAMMOCK = register("hammock", p -> new StructureItem("hammock", p), new Item.Properties().stacksTo(1));
    public static final Item CRAB_TRACK = register("crab_track", p -> new StructureItem("crab_track", p), new Item.Properties().stacksTo(1));
    public static final Item VOLLEY_NET = register("volley_net", p -> new StructureItem("volley_net", p), new Item.Properties().stacksTo(1));
    /** Ugo, the rag ball: right click throws it (the serve). */
    public static final Item VOLLEY_BALL = register("volley_ball", VolleyBallItem::new, new Item.Properties().stacksTo(1));
    public static final Item PYRE = register("pyre", p -> new StructureItem("pyre", p), new Item.Properties().stacksTo(1));
    /** Blow it: everybody hears it from far away and sees where you are. */
    public static final Item CONCH_HORN = register("conch_horn", ConchHornItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    /** Goggles and a snorkel: three times the breath, clear water. */
    public static final Item DIVING_MASK = register("diving_mask", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.HELMET)
                    .attributes(CASTAWAY.createAttributes(net.minecraft.world.item.equipment.ArmorType.HELMET).withModifierAdded(
                            net.minecraft.world.entity.ai.attributes.Attributes.OXYGEN_BONUS,
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(Naufraghi.id("diving_mask"), 2.0,
                                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.HEAD)).rarity(Rarity.UNCOMMON));
    /** A broad blade: a good weapon (6 damage) that goes through leaves, vines, bamboo and webs like butter. */
    public static final Item MACHETE = register("machete", Item::new, new Item.Properties().sword(ToolMaterial.IRON, 3.0F, -2.0F)
            .component(net.minecraft.core.component.DataComponents.TOOL, macheteTool()).rarity(Rarity.UNCOMMON));
    public static final Item FLARE_GUN = register("flare_gun", FlareGunItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final Item FLARE = register("flare", Item::new, new Item.Properties().stacksTo(16));
    /** What is left of a banana: put it (or drop it) on the ground and somebody will slip on it. */
    public static final Item BANANA_PEEL = register("banana_peel", p -> new net.minecraft.world.item.BlockItem(ModBlocks.BANANA_PEEL, p),
            new Item.Properties());
    public static final Item BANANA = register("banana", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.4F).build()).usingConvertsTo(BANANA_PEEL));
    /** Plant it on sand or earth: in a day it is a banana plant. */
    public static final Item BANANA_SHOOT = register("banana_shoot", p -> new net.minecraft.world.item.BlockItem(ModBlocks.BANANA_PLANT, p),
            new Item.Properties());
    public static final Item SEA_URCHIN = register("sea_urchin", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.6F).build()));

    // ------------------------------------------------------------------ the wreck
    /** A ship's crowbar: pries open what the wreck keeps jammed shut; a heavy weapon too (5 damage). */
    public static final Item CROWBAR = register("crowbar", Item::new, new Item.Properties().sword(ToolMaterial.IRON, 2.0F, -2.8F)
            .rarity(Rarity.UNCOMMON));
    /** The key of the captain's cabin. */
    public static final Item BRASS_KEY = register("brass_key", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    /** The handle of the bilge pump. */
    public static final Item PUMP_HANDLE = register("pump_handle", Item::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    /** Natural tar from the mangrove pits: what keeps the sea out of a patched hull. */
    public static final Item TAR = register("tar", Item::new, new Item.Properties().stacksTo(16));
    /** Iron rivets from the ship's stores. */
    public static final Item RIVETS = register("rivets", Item::new, new Item.Properties());
    /** Rusty plating torn off the wreck: melt it down for iron. */
    public static final Item SCRAP = register("scrap", Item::new, new Item.Properties());
    /** Planks, tar and rivets: press it on a hole in the hull. */
    public static final Item HULL_PATCH = register("hull_patch", Item::new, new Item.Properties().stacksTo(16));
    /** Yellow crystals from the volcano. */
    public static final Item SULFUR = register("sulfur", Item::new, new Item.Properties());
    /** What the sea birds leave on the cliffs: grows crops like bone meal. */
    public static final Item GUANO = register("guano", net.minecraft.world.item.BoneMealItem::new, new Item.Properties());
    /** A tin from the ship's galley: still good, if you don't look at the date. */
    public static final Item TINNED_FOOD = register("tinned_food", Item::new, new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(7).saturationModifier(0.8F).build()));
    /** The captain's rum: a little water, a lot of courage, and the world spins. */
    public static final Item RUM = register("rum", Item::new, new Item.Properties().stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, Consumables.defaultDrink()
                    .onConsume(new ThirstEffect(2))
                    .onConsume(new ApplyStatusEffectsConsumeEffect(List.of(new MobEffectInstance(MobEffects.STRENGTH, 900, 0),
                            new MobEffectInstance(MobEffects.NAUSEA, 240, 0))))
                    .build())
            .usingConvertsTo(Items.GLASS_BOTTLE));
    /** A clean bandage from the ship's medicine chest: stops bleeding and poison, heals a little. */
    public static final Item BANDAGE = register("bandage", Item::new, new Item.Properties().stacksTo(16)
            .component(net.minecraft.core.component.DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.6F)
                    .animation(net.minecraft.world.item.ItemUseAnimation.BRUSH).sound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER)
                    .hasConsumeParticles(false)
                    .onConsume(new net.minecraft.world.item.consume_effects.RemoveStatusEffectsConsumeEffect(
                            net.minecraft.core.HolderSet.direct(MobEffects.POISON, com.naufraghi.effect.ModEffects.BLEEDING)))
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1)))
                    .build()));

    // ------------------------------------------------------------------ 2.1: the sea floor and the pirates
    /** Coconut shells, tar and a bit of the wreck: an improvised air tank (on the chest), three minutes under water. */
    public static final Item SCUBA_TANK = register("scuba_tank", ScubaTankItem::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE).stacksTo(1)
                    .rarity(Rarity.UNCOMMON));
    /** The relic of the sunken temple: 12 damage; hold right click and let go for a wave. */
    public static final Item TIDE_BLADE = register("tide_blade", TideBladeItem::new, new Item.Properties().sword(ToolMaterial.NETHERITE, 7.0F, -2.4F)
            .component(net.minecraft.core.component.DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE).fireResistant().rarity(Rarity.EPIC));
    /** A pirate's cutlass: a good sword (7 damage). */
    public static final Item CUTLASS = register("cutlass", Item::new, new Item.Properties().sword(ToolMaterial.IRON, 4.0F, -2.2F)
            .rarity(Rarity.UNCOMMON));
    /** A pirate's pistol: 9 damage a shot, one musket ball each. */
    public static final Item FLINTLOCK = register("flintlock", FlintlockItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final Item MUSKET_BALL = register("musket_ball", Item::new, new Item.Properties());
    /** The pirate captain's key: it opens the powder room of his ship. */
    public static final Item CAPTAIN_KEY = register("captain_key", Item::new, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE));
    /** The pirate captain's hat. */
    public static final Item CAPTAIN_HAT = register("captain_hat", Item::new,
            new Item.Properties().humanoidArmor(CASTAWAY, net.minecraft.world.item.equipment.ArmorType.HELMET).rarity(Rarity.RARE));
    /** Spanish gold. */
    public static final Item DOUBLOON = register("doubloon", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** A spare blade for a ship's propeller (the wreck's has one missing). */
    public static final Item PROPELLER_BLADE = register("propeller_blade", Item::new, new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE));
    /** What the pirates' guns fire (not to be had: only the projectile's look). */
    public static final Item CANNONBALL = register("cannonball", Item::new, new Item.Properties().stacksTo(16));

    // ------------------------------------------------------------------ others
    public static final Item JOURNAL = register("journal", Item::new, new Item.Properties().stacksTo(1));
    public static final Item MESSAGE_BOTTLE = register("message_bottle", MessageBottleItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final Item SHARK_SPAWN_EGG = register("shark_spawn_egg", net.minecraft.world.item.SpawnEggItem::new,
            new Item.Properties().spawnEgg(com.naufraghi.entity.ModEntities.SHARK));
    public static final Item CRAB_SPAWN_EGG = register("crab_spawn_egg", net.minecraft.world.item.SpawnEggItem::new,
            new Item.Properties().spawnEgg(com.naufraghi.entity.ModEntities.CRAB));
    public static final Item ANACONDA_SPAWN_EGG = register("anaconda_spawn_egg", net.minecraft.world.item.SpawnEggItem::new,
            new Item.Properties().spawnEgg(com.naufraghi.entity.ModEntities.ANACONDA));
    /** The anaconda's skin: a trophy (and good leather for the castaway's clothes). */
    public static final Item ANACONDA_SKIN = register("anaconda_skin", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final Item JELLYFISH_SPAWN_EGG = register("jellyfish_spawn_egg", net.minecraft.world.item.SpawnEggItem::new,
            new Item.Properties().spawnEgg(com.naufraghi.entity.ModEntities.JELLYFISH));
    public static final Item SEAGULL_SPAWN_EGG = register("seagull_spawn_egg", net.minecraft.world.item.SpawnEggItem::new,
            new Item.Properties().spawnEgg(com.naufraghi.entity.ModEntities.SEAGULL));

    private static net.minecraft.world.item.component.Tool macheteTool() {
        net.minecraft.core.HolderGetter<net.minecraft.world.level.block.Block> blocks = BuiltInRegistries.acquireBootstrapRegistrationLookup(
                BuiltInRegistries.BLOCK);
        return new net.minecraft.world.item.component.Tool(List.of(
                net.minecraft.world.item.component.Tool.Rule.minesAndDrops(net.minecraft.core.HolderSet.direct(
                        net.minecraft.world.level.block.Blocks.COBWEB.builtInRegistryHolder()), 15.0F),
                net.minecraft.world.item.component.Tool.Rule.overrideSpeed(blocks.getOrThrow(net.minecraft.tags.BlockTags.LEAVES), 15.0F),
                net.minecraft.world.item.component.Tool.Rule.overrideSpeed(net.minecraft.core.HolderSet.direct(
                        net.minecraft.world.level.block.Blocks.VINE.builtInRegistryHolder(),
                        net.minecraft.world.level.block.Blocks.BAMBOO.builtInRegistryHolder(),
                        net.minecraft.world.level.block.Blocks.SUGAR_CANE.builtInRegistryHolder(),
                        net.minecraft.world.level.block.Blocks.MELON.builtInRegistryHolder(),
                        ModBlocks.BANANA_PLANT.builtInRegistryHolder(), ModBlocks.THATCH.builtInRegistryHolder()), 12.0F),
                net.minecraft.world.item.component.Tool.Rule.overrideSpeed(blocks.getOrThrow(net.minecraft.tags.BlockTags.SWORD_INSTANTLY_MINES),
                        Float.MAX_VALUE),
                net.minecraft.world.item.component.Tool.Rule.overrideSpeed(blocks.getOrThrow(net.minecraft.tags.BlockTags.SWORD_EFFICIENT), 1.5F)),
                1.0F, 1, false);
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Naufraghi.id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
        ALL.add(item);
        return item;
    }

    public static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Naufraghi.id("main"));

    public static void init() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB, net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.naufraghi"))
                .icon(() -> new ItemStack(ModBlocks.COCONUT))
                .displayItems((params, output) -> {
                    for (Item i : ModBlocks.BLOCK_ITEMS) {
                        output.accept(i);
                    }
                    for (Item i : ALL) {
                        output.accept(i);
                    }
                })
                .build());
    }
}
