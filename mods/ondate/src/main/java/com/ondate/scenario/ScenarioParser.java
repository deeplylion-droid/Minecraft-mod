package com.ondate.scenario;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import java.io.Reader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * Reads a scenario file. The keys are in Italian (see the README); comments ({@code //}, {@code /* *&#47;})
 * are allowed. Whatever is wrong goes into {@link Scenario#problems()} in plain Italian, for the director:
 * a missing mob is replaced by its {@code riserva}, or its group is skipped.
 */
public final class ScenarioParser {
    /** The dinosaur of Ancient Creature: one creature, the species in its NBT. */
    public static final String ANCIENT = "ancientcreature:ancient_creature";
    /** The species of Ancient Creature 26.3.0.5: a species it does not know becomes a small creature with 20 of life. */
    public static final Set<String> SPECIES = Set.of("allosaurus", "ankylosaurus", "argentinosaurus", "arthropleura", "brachiosaurus",
            "carnotaurus", "compsognathus", "deinonychus", "dilophosaurus", "diplodocus", "dire_wolf", "dunkleosteus", "gallimimus", "megalodon",
            "mosasaurus", "pachycephalosaurus", "parasaurolophus", "plesiosaurus", "pteranodon", "quetzalcoatlus", "smilodon", "spinosaurus",
            "stegoceratops", "stegosaurus", "therizinosaurus", "triceratops", "tyrannoraptor", "tyrannosaurus_rex", "velociraptor",
            "woolly_mammoth", "woolly_rhinoceros");
    /** The species that never attack, even with a target (they only run away). */
    public static final Set<String> HARMLESS = Set.of("gallimimus", "arthropleura");
    /** The species whose cubs never attack. */
    public static final Set<String> HARMLESS_CUBS = Set.of("velociraptor", "tyrannosaurus_rex");
    /** The species that live in the water. */
    public static final Set<String> AQUATIC = Set.of("dunkleosteus", "megalodon", "mosasaurus", "plesiosaurus");

    private final String id;
    private final List<String> problems = new ArrayList<>();
    /** The required mods that are not installed: their mobs are skipped without a message each. */
    private final Set<String> missingMods = new java.util.HashSet<>();

    private ScenarioParser(String id) {
        this.id = id;
    }

    public static Scenario parse(String id, Reader reader) {
        ScenarioParser p = new ScenarioParser(id);
        JsonElement root;
        try {
            JsonReader json = new JsonReader(reader);
            json.setStrictness(Strictness.LENIENT);
            root = JsonParser.parseReader(json);
        } catch (RuntimeException e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            p.problems.add("il file non è un JSON valido: " + msg);
            return p.empty();
        }
        if (!root.isJsonObject()) {
            p.problems.add("il file deve contenere un oggetto { ... }");
            return p.empty();
        }
        return p.scenario(root.getAsJsonObject());
    }

    public static Scenario parse(String id, String text) {
        return parse(id, new StringReader(text));
    }

    private Scenario empty() {
        return new Scenario(this.id, this.id, "", 5, 45, 12, 40.0, 30.0, 16.0, true, false, 1, List.of(), List.of(), null,
                List.copyOf(this.problems));
    }

    private static final Set<String> SCENARIO_KEYS = Set.of("nome", "descrizione", "formato", "minuti_preparazione", "costruzione_secondi",
            "pausa_secondi", "allarme_secondi", "distanza", "raggio_bunker", "inseguono_entro", "rompono_blocchi", "lascia_oggetti",
            "blocchi_deboli", "ondate", "boss", "giocatori_base", "mod_richieste");
    private static final Set<String> WAVE_KEYS = Set.of("nome", "descrizione", "lato", "allarme", "pausa_dopo", "pausa_prima_secondi",
            "pausa_prima", "durata_massima", "durata_max_secondi", "ora", "notte", "gruppi");
    private static final Set<String> GROUP_KEYS = Set.of("mob", "riserva", "quanti", "in_piu_per_giocatore", "per_giocatore", "lato", "ogni",
            "ogni_secondi", "insieme", "ritardo", "ritardo_secondi", "vita", "vita_x", "danno", "danno_x", "velocita", "velocita_x", "scala",
            "attacco", "vola", "altezza", "bambino", "piccolo", "nbt", "specie", "nome", "scasso", "passi_pesanti", "descrizione");
    private static final Set<String> BOSS_KEYS = Set.of("mob", "riserva", "nome", "descrizione", "scala", "vita", "vita_per_giocatore",
            "vita_in_piu_per_giocatore", "danno", "velocita", "lato", "nbt", "specie", "barra", "allarme", "scorta", "armatura", "resistenza_spinta",
            "pausa_prima_secondi", "pausa_prima", "ora", "notte");

    /** Keys nobody reads are probably typing mistakes: the director is told (keys starting with "_" are notes). */
    private void unknownKeys(JsonObject o, Set<String> known, @Nullable Set<String> also, String where) {
        for (String k : o.keySet()) {
            if (k.startsWith("_") || k.startsWith("commento") || k.startsWith("nota") || known.contains(k) || also != null && also.contains(k)) {
                continue;
            }
            this.problems.add(where + ": la chiave '" + k + "' non la conosco (la ignoro)");
        }
    }

    /** The first of these keys that the object has (or the first one). */
    private static String key(JsonObject o, String... keys) {
        for (String k : keys) {
            if (o.has(k)) {
                return k;
            }
        }
        return keys[0];
    }

    private Scenario scenario(JsonObject o) {
        this.unknownKeys(o, SCENARIO_KEYS, null, "scenario");
        String name = str(o, "nome", this.id);
        String description = str(o, "descrizione", "");
        int prep;
        if (o.has("costruzione_secondi") && !o.has("minuti_preparazione")) {
            double secs = clampD(dbl(o, "costruzione_secondi", 300.0, "costruzione_secondi"), 60.0, 7200.0, "costruzione_secondi");
            prep = (int) Math.max(1, Math.round(secs / 60.0));
        } else {
            prep = clampInt(intOf(o, "minuti_preparazione", 5, "minuti_preparazione"), 1, 120, "minuti_preparazione");
        }
        int pause = clampInt(intOf(o, "pausa_secondi", 45, "pausa_secondi"), 0, 3600, "pausa_secondi");
        int alarm = clampInt(intOf(o, "allarme_secondi", 12, "allarme_secondi"), 0, 120, "allarme_secondi");
        double distance = clampD(dbl(o, "distanza", 40.0, "distanza"), 8.0, 120.0, "distanza");
        double radius = clampD(dbl(o, "raggio_bunker", 30.0, "raggio_bunker"), 0.0, 200.0, "raggio_bunker");
        double aggro = clampD(dbl(o, "inseguono_entro", 16.0, "inseguono_entro"), 2.0, 128.0, "inseguono_entro");
        boolean breakBlocks = bool(o, "rompono_blocchi", true);
        boolean drop = bool(o, "lascia_oggetti", false);
        int base = clampInt(intOf(o, "giocatori_base", 1, "giocatori_base"), 1, 100, "giocatori_base");
        JsonElement mods = o.get("mod_richieste");
        if (mods != null && mods.isJsonArray()) {
            for (JsonElement m : mods.getAsJsonArray()) {
                String mod = m.isJsonPrimitive() ? m.getAsString().trim() : "";
                if (!mod.isEmpty() && !FabricLoader.getInstance().isModLoaded(mod)) {
                    this.missingMods.add(mod);
                    this.problems.add("questo scenario vuole la mod '" + mod + "', che non è installata: i suoi mob usano la riserva o vengono saltati"
                            + (mod.equals("ancientcreature") ? " (Ancient Creature, vedi il README)" : ""));
                }
            }
        }
        List<WeakBlock> weak = new ArrayList<>();
        JsonElement wb = o.get("blocchi_deboli");
        if (wb == null) {
            weak.addAll(defaultWeak());
        } else if (!wb.isJsonArray()) {
            this.problems.add("'blocchi_deboli' deve essere una lista [ ... ]: uso quella di base");
            weak.addAll(defaultWeak());
        } else {
            int i = 0;
            for (JsonElement e : wb.getAsJsonArray()) {
                i++;
                WeakBlock w = this.weakBlock(e, i);
                if (w != null) {
                    weak.add(w);
                }
            }
        }
        List<Wave> waves = new ArrayList<>();
        JsonElement ow = o.get("ondate");
        if (ow == null || !ow.isJsonArray() || ow.getAsJsonArray().isEmpty()) {
            this.problems.add("manca la lista 'ondate' (almeno un'ondata)");
        } else {
            int i = 0;
            for (JsonElement e : ow.getAsJsonArray()) {
                i++;
                if (!e.isJsonObject()) {
                    this.problems.add("ondata " + i + ": deve essere un oggetto { ... }");
                    continue;
                }
                Wave w = this.wave(e.getAsJsonObject(), i);
                if (w != null) {
                    waves.add(w);
                }
            }
        }
        BossSpec boss = null;
        JsonElement ob = o.get("boss");
        if (ob != null && ob.isJsonObject()) {
            boss = this.boss(ob.getAsJsonObject());
        } else if (ob != null && !ob.isJsonNull()) {
            this.problems.add("'boss' deve essere un oggetto { ... }");
        }
        return new Scenario(this.id, name, description, prep, pause, alarm, distance, radius, aggro, breakBlocks, drop, base, List.copyOf(weak),
                List.copyOf(waves), boss, List.copyOf(this.problems));
    }

    // ------------------------------------------------------------------ the weak blocks

    /** The weak blocks when the file does not list them: wood, glass, wool, earth and plants; never stone or metal. */
    public static List<WeakBlock> defaultWeak() {
        List<WeakBlock> out = new ArrayList<>();
        String[][] list = {
                {"#minecraft:wooden_doors", "3"}, {"#minecraft:wooden_trapdoors", "2.5"}, {"#minecraft:fence_gates", "2.5"},
                {"#minecraft:wooden_fences", "3"}, {"#minecraft:planks", "4"}, {"#minecraft:wooden_slabs", "3"},
                {"#minecraft:wooden_stairs", "4"}, {"#minecraft:logs", "6"}, {"#minecraft:wool", "1.5"},
                {"#minecraft:wool_carpets", "0.5"}, {"#minecraft:leaves", "0.5"}, {"#minecraft:impermeable", "1.5"},
                {"minecraft:glass_pane", "1"}, {"#minecraft:dirt", "2"}, {"minecraft:sand", "2"}, {"minecraft:red_sand", "2"},
                {"minecraft:gravel", "2"}, {"minecraft:hay_block", "1.5"}, {"minecraft:bookshelf", "3"}, {"minecraft:crafting_table", "3"},
                {"#minecraft:beds", "1.5"}, {"minecraft:dirt_path", "2"}, {"minecraft:farmland", "2"}, {"minecraft:snow_block", "1"},
                {"minecraft:pumpkin", "1.5"}, {"minecraft:melon", "1.5"}, {"minecraft:cactus", "1"}, {"minecraft:bamboo_block", "4"},
        };
        for (String[] w : list) {
            WeakBlock b = resolveBlock(w[0], Float.parseFloat(w[1]), null);
            if (b != null) {
                out.add(b);
            }
        }
        return out;
    }

    private @Nullable WeakBlock weakBlock(JsonElement e, int index) {
        String where = "blocchi_deboli, riga " + index;
        String id;
        float seconds = 3.0F;
        if (e.isJsonPrimitive()) {
            id = e.getAsString();
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            id = str(o, "blocco", "");
            seconds = (float) dbl(o, "secondi", 3.0, where);
        } else {
            this.problems.add(where + ": scrivi {\"blocco\": \"minecraft:oak_planks\", \"secondi\": 4}");
            return null;
        }
        if (id.isBlank()) {
            this.problems.add(where + ": manca 'blocco'");
            return null;
        }
        seconds = Math.max(0.0F, Math.min(600.0F, seconds));
        return resolveBlock(id.trim(), seconds, msg -> this.problems.add(where + ": " + msg));
    }

    private static @Nullable WeakBlock resolveBlock(String id, float seconds, java.util.function.@Nullable Consumer<String> problem) {
        boolean tag = id.startsWith("#");
        Identifier key = Identifier.tryParse(tag ? id.substring(1) : id);
        if (key == null) {
            if (problem != null) {
                problem.accept("'" + id + "' non è un id valido");
            }
            return null;
        }
        if (tag) {
            return new WeakBlock(id, null, TagKey.create(Registries.BLOCK, key), seconds);
        }
        java.util.Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(key);
        if (block.isEmpty()) {
            if (problem != null) {
                problem.accept("il blocco '" + id + "' non esiste");
            }
            return null;
        }
        return new WeakBlock(id, block.get(), null, seconds);
    }

    // ------------------------------------------------------------------ the waves

    private @Nullable Wave wave(JsonObject o, int index) {
        String where = "ondata " + index;
        JsonElement gs = o.has("gruppi") ? o.get("gruppi") : o.get("mob");
        boolean single = gs != null && gs.isJsonPrimitive();
        this.unknownKeys(o, WAVE_KEYS, single ? GROUP_KEYS : null, where);
        String name = str(o, "nome", "");
        String description = str(o, "descrizione", "");
        Side defSide = side(o, "lato", Side.CASUALE, where);
        Wave.Alarm alarm = alarm(o, "allarme", Wave.Alarm.NORMALE, where);
        int pause = o.has("pausa_dopo") ? clampInt(intOf(o, "pausa_dopo", -1, where + ", pausa_dopo"), 0, 3600, where + ", pausa_dopo") : -1;
        String pb = key(o, "pausa_prima_secondi", "pausa_prima");
        int pauseBefore = o.has(pb) ? clampInt(intOf(o, pb, -1, where + ", " + pb), 0, 3600, where + ", " + pb) : -1;
        String dm = key(o, "durata_massima", "durata_max_secondi");
        int max = clampInt(intOf(o, dm, 0, where + ", " + dm), 0, 7200, where + ", " + dm);
        Long time = this.timeOf(o, where);
        List<Group> groups = new ArrayList<>();
        if (single) {
            // a wave written as a single group: {"mob": "minecraft:zombie", "quanti": 5}
            Group g = this.group(o, where, defSide, false);
            if (g != null) {
                groups.add(g);
            }
        } else if (gs == null || !gs.isJsonArray() || gs.getAsJsonArray().isEmpty()) {
            this.problems.add(where + ": manca la lista 'gruppi'");
            return null;
        } else {
            int i = 0;
            for (JsonElement e : gs.getAsJsonArray()) {
                i++;
                if (!e.isJsonObject()) {
                    this.problems.add(where + ", gruppo " + i + ": deve essere un oggetto { ... }");
                    continue;
                }
                Group g = this.group(e.getAsJsonObject(), where + ", gruppo " + i, defSide, true);
                if (g != null) {
                    groups.add(g);
                }
            }
        }
        if (groups.isEmpty()) {
            this.problems.add(where + ": nessun gruppo valido, l'ondata viene saltata");
            return null;
        }
        return new Wave(name, List.copyOf(groups), alarm, pause, pauseBefore, time, max, description);
    }

    private @Nullable Group group(JsonObject o, String where, Side defSide, boolean checkKeys) {
        if (checkKeys) {
            this.unknownKeys(o, GROUP_KEYS, null, where);
        }
        String mob = str(o, "mob", "").trim();
        String fallback = o.has("riserva") ? str(o, "riserva", "").trim() : null;
        if (fallback != null && fallback.isEmpty()) {
            fallback = null;
        }
        if (mob.isEmpty()) {
            this.problems.add(where + ": manca 'mob' (per esempio \"minecraft:zombie\")");
            return null;
        }
        String resolved = this.resolveMob(mob, fallback, where);
        if (resolved == null) {
            return null;
        }
        // with the fallback, the NBT of the mob (a species, an age...) is not for it
        boolean usingFallback = !resolved.equals(normalise(mob));
        int count = clampInt(intOf(o, "quanti", 1, where + ", quanti"), 1, 500, where + ", quanti");
        String pp = key(o, "in_piu_per_giocatore", "per_giocatore");
        float perPlayer = (float) clampD(dbl(o, pp, 0.0, where + ", " + pp), 0.0, 100.0, where + ", " + pp);
        Side side = side(o, "lato", defSide, where);
        String ev = key(o, "ogni", "ogni_secondi");
        float every = (float) clampD(dbl(o, ev, 1.0, where + ", " + ev), 0.0, 600.0, where + ", " + ev);
        int batch = clampInt(intOf(o, "insieme", 1, where + ", insieme"), 1, 100, where + ", insieme");
        String dl = key(o, "ritardo", "ritardo_secondi");
        float delay = (float) clampD(dbl(o, dl, 0.0, where + ", " + dl), 0.0, 3600.0, where + ", " + dl);
        String hk = key(o, "vita", "vita_x");
        float health = (float) clampD(dbl(o, hk, 1.0, where + ", " + hk), 0.05, 100.0, where + ", " + hk);
        String dk = key(o, "danno", "danno_x");
        float damage = (float) clampD(dbl(o, dk, 1.0, where + ", " + dk), 0.0, 100.0, where + ", " + dk);
        String sk = key(o, "velocita", "velocita_x");
        float speed = (float) clampD(dbl(o, sk, 1.0, where + ", " + sk), 0.1, 5.0, where + ", " + sk);
        float scale = (float) clampD(dbl(o, "scala", 1.0, where + ", scala"), 0.1, 16.0, where + ", scala");
        float attack = (float) clampD(dbl(o, "attacco", 4.0, where + ", attacco"), 0.0, 1000.0, where + ", attacco");
        Boolean flying = o.has("vola") ? bool(o, "vola", false) : null;
        float height = (float) clampD(dbl(o, "altezza", 14.0, where + ", altezza"), 2.0, 80.0, where + ", altezza");
        boolean baby = bool(o, "bambino", false) || bool(o, "piccolo", false);
        String nbt = usingFallback ? null : this.withSpecies(o, this.nbtOf(o, where), where);
        if (!usingFallback) {
            this.checkSpecies(resolved, nbt, baby, where);
        }
        String name = o.has("nome") ? str(o, "nome", null) : null;
        float breakSpeed = (float) clampD(dbl(o, "scasso", 1.0, where + ", scasso"), 0.0, 50.0, where + ", scasso");
        Boolean heavy = o.has("passi_pesanti") ? bool(o, "passi_pesanti", false) : null;
        return new Group(resolved, null, count, side, every, batch, delay, health, damage, speed, scale, attack, flying, height, baby, nbt, name,
                breakSpeed, heavy, perPlayer);
    }

    private @Nullable BossSpec boss(JsonObject o) {
        String where = "boss";
        this.unknownKeys(o, BOSS_KEYS, null, where);
        String mob = str(o, "mob", "").trim();
        String fallback = o.has("riserva") ? str(o, "riserva", "").trim() : null;
        if (mob.isEmpty()) {
            this.problems.add("boss: manca 'mob'");
            return null;
        }
        String resolved = this.resolveMob(mob, fallback == null || fallback.isEmpty() ? null : fallback, where);
        if (resolved == null) {
            return null;
        }
        boolean usingFallback = !resolved.equals(normalise(mob));
        String name = str(o, "nome", "Il Boss");
        float scale = (float) clampD(dbl(o, "scala", 4.0, "boss, scala"), 0.1, 16.0, "boss, scala");
        float health = (float) clampD(dbl(o, "vita", 300.0, "boss, vita"), 1.0, 100000.0, "boss, vita");
        String pp = key(o, "vita_per_giocatore", "vita_in_piu_per_giocatore");
        float perPlayer = (float) clampD(dbl(o, pp, 0.0, "boss, " + pp), 0.0, 100000.0, "boss, " + pp);
        float damage = (float) clampD(dbl(o, "danno", 12.0, "boss, danno"), 0.0, 1000.0, "boss, danno");
        float speed = (float) clampD(dbl(o, "velocita", 1.0, "boss, velocita"), 0.1, 5.0, "boss, velocita");
        Side side = side(o, "lato", Side.NORD, where);
        if (!side.fixed()) {
            this.problems.add("boss: il lato deve essere uno solo (nord, sud, est, ovest...): uso nord");
            side = Side.NORD;
        }
        String nbt = usingFallback ? null : this.withSpecies(o, this.nbtOf(o, where), where);
        if (!usingFallback) {
            this.checkSpecies(resolved, nbt, false, where);
        }
        String bar = str(o, "barra", "rosso");
        Wave.Alarm alarm = alarm(o, "allarme", Wave.Alarm.MASSIMO, where);
        Float armor = o.has("armatura") ? (float) clampD(dbl(o, "armatura", 0.0, "boss, armatura"), 0.0, 30.0, "boss, armatura") : null;
        Float knockback = o.has("resistenza_spinta")
                ? (float) clampD(dbl(o, "resistenza_spinta", 0.85, "boss, resistenza_spinta"), 0.0, 1.0, "boss, resistenza_spinta") : null;
        String pb = key(o, "pausa_prima_secondi", "pausa_prima");
        int pauseBefore = o.has(pb) ? clampInt(intOf(o, pb, -1, "boss, " + pb), 0, 3600, "boss, " + pb) : -1;
        Long time = this.timeOf(o, where);
        List<Group> escort = new ArrayList<>();
        JsonElement es = o.get("scorta");
        if (es != null && es.isJsonArray()) {
            int i = 0;
            for (JsonElement e : es.getAsJsonArray()) {
                i++;
                if (e.isJsonObject()) {
                    Group g = this.group(e.getAsJsonObject(), "boss, scorta " + i, side, true);
                    if (g != null) {
                        escort.add(g);
                    }
                }
            }
        }
        return new BossSpec(resolved, null, name, scale, health, perPlayer, damage, speed, side, nbt, List.copyOf(escort), bar, alarm, armor,
                knockback, pauseBefore, time);
    }

    /** An Ancient Creature dinosaur needs a species it knows (without one it is a triceratops, with a wrong one a small blob). */
    private void checkSpecies(String mob, @Nullable String nbt, boolean baby, String where) {
        if (!mob.equals(ANCIENT)) {
            return;
        }
        String species = null;
        if (nbt != null) {
            try {
                net.minecraft.nbt.CompoundTag tag = net.minecraft.nbt.TagParser.parseCompoundFully(nbt);
                species = tag.getStringOr("Species", null);
                baby |= tag.getIntOr("Age", 0) < 0;
            } catch (Exception ignored) {
                species = null;
            }
        }
        if (species == null || species.isBlank()) {
            this.problems.add(where + ": manca la specie del dinosauro (per esempio \"specie\": \"velociraptor\"): senza viene un triceratopo");
            return;
        }
        String bare = species.startsWith("ancientcreature:") ? species.substring("ancientcreature:".length()) : species;
        if (!SPECIES.contains(bare)) {
            this.problems.add(where + ": la specie '" + species + "' non la conosco: Ancient Creature la trasforma in un mostriciattolo da 20 di vita"
                    + " (le specie: tyrannosaurus_rex, velociraptor, triceratops, spinosaurus... vedi il README)");
        } else if (HARMLESS.contains(bare)) {
            this.problems.add(where + ": la specie '" + bare + "' non attacca mai da sola: la mod la fa colpire lo stesso, ma senza la sua animazione");
        } else if (baby && HARMLESS_CUBS.contains(bare)) {
            this.problems.add(where + ": i cuccioli di '" + bare + "' non attaccano mai da soli: la mod li fa colpire lo stesso, ma senza la loro animazione");
        } else if (AQUATIC.contains(bare)) {
            this.problems.add(where + ": la specie '" + bare + "' vive nell'acqua: sulla terra non si muove");
        }
    }

    /** The mob to use: itself if installed, else its fallback (with a note), else null (with a note). */
    private @Nullable String resolveMob(String mob, @Nullable String fallback, String where) {
        if (installed(mob)) {
            return normalise(mob);
        }
        Identifier key = Identifier.tryParse(mob.trim());
        if (key != null && this.missingMods.contains(key.getNamespace())) {
            // already said once for the whole file
            return fallback != null && installed(fallback) ? normalise(fallback) : null;
        }
        if (fallback != null && installed(fallback)) {
            this.problems.add(where + ": il mob '" + mob + "' non è installato, uso la riserva '" + fallback + "'");
            return normalise(fallback);
        }
        if (fallback != null) {
            this.problems.add(where + ": né '" + mob + "' né la riserva '" + fallback + "' sono installati: gruppo saltato");
        } else {
            this.problems.add(where + ": il mob '" + mob + "' non è installato: gruppo saltato (aggiungi una \"riserva\")");
        }
        return null;
    }

    public static boolean installed(String mob) {
        Identifier key = Identifier.tryParse(mob.trim());
        return key != null && BuiltInRegistries.ENTITY_TYPE.containsKey(key);
    }

    private static String normalise(String mob) {
        Identifier key = Identifier.tryParse(mob.trim());
        return key == null ? mob : key.toString();
    }

    private @Nullable String nbtOf(JsonObject o, String where) {
        JsonElement e = o.get("nbt");
        if (e == null || e.isJsonNull()) {
            return null;
        }
        String s = e.isJsonPrimitive() ? e.getAsString() : e.toString();
        if (s.isBlank()) {
            return null;
        }
        try {
            net.minecraft.nbt.TagParser.parseCompoundFully(s);
            return s;
        } catch (Exception ex) {
            this.problems.add(where + ": 'nbt' non valido (" + ex.getMessage() + "), lo ignoro");
            return null;
        }
    }

    /** {@code "specie": "velociraptor"}: the species of an Ancient Creature dinosaur, added to its NBT. */
    private @Nullable String withSpecies(JsonObject o, @Nullable String nbt, String where) {
        if (!o.has("specie")) {
            return nbt;
        }
        String sp = str(o, "specie", "").trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (sp.isEmpty()) {
            return nbt;
        }
        if (!sp.contains(":")) {
            sp = "ancientcreature:" + sp;
        }
        try {
            net.minecraft.nbt.CompoundTag tag = nbt == null ? new net.minecraft.nbt.CompoundTag() : net.minecraft.nbt.TagParser.parseCompoundFully(nbt);
            tag.putString("Species", sp);
            return tag.toString();
        } catch (Exception ex) {
            this.problems.add(where + ": 'specie' non valida (" + ex.getMessage() + ")");
            return nbt;
        }
    }

    /** The time of day of a wave or of the boss: {@code "ora"}, or {@code "notte": true}. */
    private @Nullable Long timeOf(JsonObject o, String where) {
        if (o.has("ora")) {
            return this.timeOf(o.get("ora"), where);
        }
        if (o.has("notte") && bool(o, "notte", false)) {
            return 14000L;
        }
        return null;
    }

    private @Nullable Long timeOf(JsonElement e, String where) {
        if (e.isJsonPrimitive() && ((JsonPrimitive) e).isNumber()) {
            return Math.floorMod(e.getAsLong(), 24000L);
        }
        String s = e.getAsString().toLowerCase(Locale.ROOT).trim();
        return switch (s) {
            case "giorno", "mattina", "day" -> 1000L;
            case "mezzogiorno", "noon" -> 6000L;
            case "tramonto", "sera", "sunset" -> 12000L;
            case "notte", "night" -> 14000L;
            case "mezzanotte", "midnight" -> 18000L;
            case "alba", "sunrise" -> 23000L;
            default -> {
                this.problems.add(where + ": 'ora' sconosciuta '" + s + "' (giorno, tramonto, notte, mezzanotte, alba o un numero)");
                yield null;
            }
        };
    }

    private Side side(JsonObject o, String key, Side def, String where) {
        if (!o.has(key)) {
            return def;
        }
        String s = str(o, key, "");
        Side side = Side.byName(s);
        if (side == null) {
            this.problems.add(where + ": lato sconosciuto '" + s + "' (nord, sud, est, ovest, nordest..., casuale, tutti): uso " + def.id);
            return def;
        }
        return side;
    }

    private Wave.Alarm alarm(JsonObject o, String key, Wave.Alarm def, String where) {
        if (!o.has(key)) {
            return def;
        }
        Wave.Alarm a = Wave.Alarm.byName(str(o, key, ""));
        if (a == null) {
            this.problems.add(where + ": 'allarme' deve essere normale, massimo o nessuno");
            return def;
        }
        return a;
    }

    // ------------------------------------------------------------------ small readers

    private static String str(JsonObject o, String key, @Nullable String def) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull()) {
            return def;
        }
        return e.isJsonPrimitive() ? e.getAsString() : e.toString();
    }

    private boolean bool(JsonObject o, String key, boolean def) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull()) {
            return def;
        }
        if (e.isJsonPrimitive()) {
            JsonPrimitive p = e.getAsJsonPrimitive();
            if (p.isBoolean()) {
                return p.getAsBoolean();
            }
            String s = p.getAsString().toLowerCase(Locale.ROOT);
            if (s.equals("si") || s.equals("sì") || s.equals("true") || s.equals("1")) {
                return true;
            }
            if (s.equals("no") || s.equals("false") || s.equals("0")) {
                return false;
            }
        }
        this.problems.add("'" + key + "' deve essere true o false");
        return def;
    }

    private int intOf(JsonObject o, String key, int def, String where) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull()) {
            return def;
        }
        try {
            return (int) Math.round(e.getAsDouble());
        } catch (RuntimeException ex) {
            this.problems.add(where + ": deve essere un numero");
            return def;
        }
    }

    private double dbl(JsonObject o, String key, double def, String where) {
        JsonElement e = o.get(key);
        if (e == null || e.isJsonNull()) {
            return def;
        }
        try {
            return e.getAsDouble();
        } catch (RuntimeException ex) {
            this.problems.add(where + ": deve essere un numero");
            return def;
        }
    }

    private int clampInt(int v, int min, int max, String where) {
        if (v < min || v > max) {
            this.problems.add(where + ": " + v + " fuori dai limiti (" + min + "-" + max + ")");
            return Math.max(min, Math.min(max, v));
        }
        return v;
    }

    private double clampD(double v, double min, double max, String where) {
        if (v < min || v > max) {
            this.problems.add(where + ": " + fmt(v) + " fuori dai limiti (" + fmt(min) + "-" + fmt(max) + ")");
            return Math.max(min, Math.min(max, v));
        }
        return v;
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
