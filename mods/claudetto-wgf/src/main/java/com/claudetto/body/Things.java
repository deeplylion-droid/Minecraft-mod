package com.claudetto.body;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** Turns the words the brain uses ("legno", "minecraft:iron_ore", "#minecraft:logs") into blocks, items, mobs. */
public final class Things {
    private Things() {}

    /** Italian names of mobs (singular and plural), for combatti. */
    private static final Map<String, String> MOB_WORDS = Map.ofEntries(
            Map.entry("maiale", "pig"), Map.entry("maiali", "pig"), Map.entry("porco", "pig"), Map.entry("porci", "pig"),
            Map.entry("maialino", "pig"), Map.entry("maialini", "pig"), Map.entry("mucca", "cow"), Map.entry("mucche", "cow"),
            Map.entry("vacca", "cow"), Map.entry("vacche", "cow"), Map.entry("mucchina", "cow"), Map.entry("pecora", "sheep"),
            Map.entry("pecore", "sheep"), Map.entry("pollo", "chicken"), Map.entry("polli", "chicken"),
            Map.entry("gallina", "chicken"), Map.entry("galline", "chicken"), Map.entry("coniglio", "rabbit"),
            Map.entry("conigli", "rabbit"), Map.entry("cavallo", "horse"), Map.entry("cavalli", "horse"),
            Map.entry("asino", "donkey"), Map.entry("asini", "donkey"), Map.entry("mulo", "mule"), Map.entry("muli", "mule"),
            Map.entry("lupo", "wolf"), Map.entry("lupi", "wolf"), Map.entry("volpe", "fox"), Map.entry("volpi", "fox"),
            Map.entry("gatto", "cat"), Map.entry("gatti", "cat"), Map.entry("capra", "goat"), Map.entry("capre", "goat"),
            Map.entry("orso", "polar_bear"), Map.entry("orsi", "polar_bear"), Map.entry("orso_polare", "polar_bear"),
            Map.entry("orsi_polari", "polar_bear"), Map.entry("tartaruga", "turtle"), Map.entry("tartarughe", "turtle"),
            Map.entry("calamaro", "squid"), Map.entry("calamari", "squid"), Map.entry("delfino", "dolphin"),
            Map.entry("delfini", "dolphin"), Map.entry("pesce", "cod"), Map.entry("pesci", "cod"), Map.entry("merluzzo", "cod"),
            Map.entry("merluzzi", "cod"), Map.entry("salmone", "salmon"), Map.entry("salmoni", "salmon"),
            Map.entry("pesce_palla", "pufferfish"), Map.entry("rana", "frog"), Map.entry("rane", "frog"),
            Map.entry("ape", "bee"), Map.entry("api", "bee"), Map.entry("pipistrello", "bat"), Map.entry("pipistrelli", "bat"),
            Map.entry("zombi", "zombie"), Map.entry("scheletro", "skeleton"), Map.entry("scheletri", "skeleton"),
            Map.entry("ragno", "spider"), Map.entry("ragni", "spider"), Map.entry("ragno_delle_caverne", "cave_spider"),
            Map.entry("ragni_delle_caverne", "cave_spider"), Map.entry("strega", "witch"), Map.entry("streghe", "witch"),
            Map.entry("annegato", "drowned"), Map.entry("annegati", "drowned"), Map.entry("zombie_del_deserto", "husk"),
            Map.entry("fantasma", "phantom"), Map.entry("fantasmi", "phantom"), Map.entry("predone", "pillager"),
            Map.entry("predoni", "pillager"), Map.entry("vendicatore", "vindicator"), Map.entry("vendicatori", "vindicator"),
            Map.entry("evocatore", "evoker"), Map.entry("evocatori", "evoker"), Map.entry("devastatore", "ravager"),
            Map.entry("devastatori", "ravager"), Map.entry("cubo_di_magma", "magma_cube"),
            Map.entry("cubi_di_magma", "magma_cube"), Map.entry("scheletro_wither", "wither_skeleton"),
            Map.entry("scheletri_wither", "wither_skeleton"), Map.entry("guardiano", "guardian"),
            Map.entry("guardiani", "guardian"), Map.entry("guardiano_anziano", "elder_guardian"),
            Map.entry("pesciolino_d'argento", "silverfish"), Map.entry("pesciolini_d'argento", "silverfish"),
            Map.entry("abitante", "villager"), Map.entry("abitanti", "villager"), Map.entry("paesano", "villager"),
            Map.entry("paesani", "villager"), Map.entry("villico", "villager"), Map.entry("villici", "villager"),
            Map.entry("golem", "iron_golem"), Map.entry("golem_di_ferro", "iron_golem"),
            Map.entry("pupazzo_di_neve", "snow_golem"), Map.entry("pupazzi_di_neve", "snow_golem"),
            Map.entry("drago", "ender_dragon"), Map.entry("drago_dell'end", "ender_dragon"), Map.entry("slimes", "slime"),
            Map.entry("creepers", "creeper"), Map.entry("endermen", "enderman"));

    /** Italian words for the blocks he gathers most, as block tags or ids. */
    private static final Map<String, String> BLOCK_WORDS = Map.ofEntries(
            Map.entry("legno", "#minecraft:logs"), Map.entry("tronchi", "#minecraft:logs"), Map.entry("tronco", "#minecraft:logs"),
            Map.entry("alberi", "#minecraft:logs"), Map.entry("albero", "#minecraft:logs"),
            Map.entry("pietra", "#minecraft:base_stone_overworld"), Map.entry("roccia", "#minecraft:base_stone_overworld"),
            Map.entry("ciottoli", "minecraft:cobblestone"),
            Map.entry("carbone", "#minecraft:coal_ores"), Map.entry("ferro", "#minecraft:iron_ores"),
            Map.entry("rame", "#minecraft:copper_ores"), Map.entry("oro", "#minecraft:gold_ores"),
            Map.entry("diamanti", "#minecraft:diamond_ores"), Map.entry("diamante", "#minecraft:diamond_ores"),
            Map.entry("redstone", "#minecraft:redstone_ores"), Map.entry("lapislazzuli", "#minecraft:lapis_ores"),
            Map.entry("lapis", "#minecraft:lapis_ores"), Map.entry("smeraldi", "#minecraft:emerald_ores"),
            Map.entry("terra", "#minecraft:dirt"), Map.entry("sabbia", "#minecraft:sand"),
            Map.entry("ghiaia", "minecraft:gravel"), Map.entry("foglie", "#minecraft:leaves"),
            Map.entry("argilla", "minecraft:clay"), Map.entry("neve", "minecraft:snow_block"),
            Map.entry("lana", "#minecraft:wool"), Map.entry("fiori", "#minecraft:flowers"),
            Map.entry("quarzo", "minecraft:nether_quartz_ore"), Map.entry("ossidiana", "minecraft:obsidian"),
            Map.entry("baule", "minecraft:chest"), Map.entry("bauli", "minecraft:chest"), Map.entry("cassa", "minecraft:chest"),
            Map.entry("barile", "minecraft:barrel"), Map.entry("letto", "#minecraft:beds"), Map.entry("letti", "#minecraft:beds"),
            Map.entry("fornace", "minecraft:furnace"), Map.entry("forno", "minecraft:furnace"), Map.entry("banco", "minecraft:crafting_table"),
            Map.entry("banco_da_lavoro", "minecraft:crafting_table"), Map.entry("acqua", "minecraft:water"), Map.entry("lava", "minecraft:lava"),
            Map.entry("porta", "#minecraft:doors"), Map.entry("porte", "#minecraft:doors"), Map.entry("generatore", "minecraft:spawner"),
            Map.entry("spawner", "minecraft:spawner"), Map.entry("portale", "minecraft:nether_portal"), Map.entry("grano", "minecraft:wheat"),
            Map.entry("canna_da_zucchero", "minecraft:sugar_cane"), Map.entry("zucca", "minecraft:pumpkin"), Map.entry("anguria", "minecraft:melon"),
            Map.entry("incudine", "#minecraft:anvil"), Map.entry("tavolo_da_incantesimi", "minecraft:enchanting_table"));

    /** Blocks matching a word, an id or a #tag; null if the words mean nothing. */
    public static @Nullable Predicate<BlockState> blocks(String what) {
        String key = clean(what);
        String spec = BLOCK_WORDS.getOrDefault(key, key);
        if (spec.startsWith("#")) {
            Identifier id = Identifier.tryParse(spec.substring(1));
            if (id == null) return null;
            TagKey<Block> tag = TagKey.create(Registries.BLOCK, id);
            return state -> state.is(tag);
        }
        Identifier id = Identifier.tryParse(spec.contains(":") ? spec : "minecraft:" + spec);
        if (id == null) return null;
        Optional<Holder.Reference<Block>> block = BuiltInRegistries.BLOCK.get(id);
        if (block.isEmpty()) return null;
        Block b = block.get().value();
        return state -> state.is(b);
    }

    /** Items matching an id or #tag (or a few Italian words); null if unknown. */
    public static @Nullable Predicate<ItemStack> items(String what) {
        String key = clean(what);
        String spec = switch (key) {
            case "legno", "tronchi" -> "#minecraft:logs";
            case "assi", "tavole" -> "#minecraft:planks";
            case "cibo" -> "*food";
            case "blocchi" -> "*blocks";
            default -> key;
        };
        if (spec.equals("*food")) return s -> s.has(net.minecraft.core.component.DataComponents.FOOD);
        if (spec.equals("*blocks")) return s -> s.getItem() instanceof net.minecraft.world.item.BlockItem;
        if (spec.startsWith("#")) {
            Identifier id = Identifier.tryParse(spec.substring(1));
            if (id == null) return null;
            TagKey<Item> tag = TagKey.create(Registries.ITEM, id);
            return s -> s.is(tag);
        }
        Item item = item(spec);
        return item == null ? null : s -> s.is(item);
    }

    public static @Nullable Item item(String what) {
        String key = clean(what);
        Identifier id = Identifier.tryParse(key.contains(":") ? key : "minecraft:" + key);
        if (id == null) return null;
        return BuiltInRegistries.ITEM.get(id).map(Holder.Reference::value).orElse(null);
    }

    private static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak",
            "bamboo", "crimson", "warped"};

    /**
     * The item and the same thing in the other woods (oak_planks: then birch_planks, spruce_planks...), so that he
     * makes planks, doors or slabs from the logs he actually has.
     */
    public static java.util.List<Item> woodVariants(Item item) {
        java.util.List<Item> out = new java.util.ArrayList<>();
        out.add(item);
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        if (!"minecraft".equals(id.getNamespace())) return out;
        String path = id.getPath();
        String rest = null;
        // Longest prefix first: "dark_oak_planks" is dark oak, not oak
        String[] byLength = WOODS.clone();
        java.util.Arrays.sort(byLength, (x, y) -> y.length() - x.length());
        for (String wood : byLength) {
            if (path.startsWith(wood + "_")) {
                rest = path.substring(wood.length() + 1);
                break;
            }
        }
        if (rest == null) return out;
        for (String wood : WOODS) {
            Item other = item(wood + "_" + rest);
            if (other != null && other != net.minecraft.world.item.Items.AIR && !out.contains(other)) out.add(other);
        }
        return out;
    }

    public static @Nullable EntityType<?> entity(String what) {
        String key = clean(what);
        key = MOB_WORDS.getOrDefault(key, key);
        Identifier id = Identifier.tryParse(key.contains(":") ? key : "minecraft:" + key);
        if (id == null) return null;
        return BuiltInRegistries.ENTITY_TYPE.get(id).map(Holder.Reference::value).orElse(null);
    }

    private static String clean(String what) {
        return what == null ? "" : what.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    /** The item's id without "minecraft:", the way he writes it. */
    public static String id(ItemStack stack) {
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
    }
}
