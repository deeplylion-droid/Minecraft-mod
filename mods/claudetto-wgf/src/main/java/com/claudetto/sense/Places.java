package com.claudetto.sense;

import com.claudetto.Claudetto;
import com.claudetto.bot.Bots;
import com.claudetto.mixin.BaseSpawnerAccessor;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import it.unimi.dsi.fastutil.longs.LongSet;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * "cerca": finds a place for the others, like a friend who knows the game would (or like /locate, but only what makes
 * sense to share): villages, temples, ruined portals, mines, dungeons with their spawner, biomes, someone's bed, where
 * someone died, the world spawn, the slime chunks. Not the stronghold and not the buried treasures: those are the
 * game. The last thing found is kept, so that "portaci" can take them there.
 */
public final class Places {
    private Places() {}

    /** What was found: the text for the brain and, if there is one, where it is (for "portaci"). */
    public record Found(String text, @Nullable BlockPos pos, String label, boolean underground, @Nullable ResourceKey<Level> dimension) {
        static Found nothing(String text) {
            return new Found(text, null, "", false, null);
        }
    }

    private static volatile @Nullable Found last;
    private static volatile long lastAt;

    /** The last place found in this dimension, if it is from the last 20 minutes. */
    public static @Nullable Found last(ServerLevel level) {
        Found f = last;
        if (f == null || f.pos() == null || f.dimension() != level.dimension()) return null;
        return System.currentTimeMillis() - lastAt < 20 * 60_000L ? f : null;
    }

    // ---- what the words mean

    private enum Kind { STRUCTURE, BIOME, SPAWNER, HOME, DEATH, SPAWN, SLIME, REFUSE }

    private enum Where { SURFACE, UNDER, SEA }

    /** One thing he can look for: the words that ask for it, and the ids (with # for a tag) of what it is. */
    private record Entry(Kind kind, String label, List<String> words, List<String> ids, int spacing, Where where, ResourceKey<Level> dim, String refusal) {}

    /**
     * Little words that change nothing in what to look for. Written before ENTRIES: static fields are set in the order they
     * are written, and the entries use it (it was null in the first test, and the server crashed). A HashSet: Set.of
     * throws if a word is in it twice.
     */
    private static final java.util.Set<String> FILLERS = new java.util.HashSet<>(List.of("il", "lo", "la", "i", "gli", "le", "un", "uno",
            "una", "l", "del", "dello", "della", "dell", "dei", "degli", "delle", "di", "da", "dal", "dall", "al", "allo", "alla", "all", "ai",
            "agli", "alle", "nel", "nell", "nella", "nei", "sul", "sull", "piu", "vicino", "vicina", "vicini", "vicine", "qui", "qua", "nostro",
            "nostra", "nostri", "mio", "mia", "miei", "tuo", "tua", "c", "e", "ci", "cerca", "cercami", "trova", "trovami", "dove", "dov", "sta",
            "stanno", "the", "a", "paraggi", "intorno", "prossimo", "prossima", "c'e"));

    private static final List<Entry> ENTRIES = new ArrayList<>();

    private static void structure(String label, int spacing, Where where, ResourceKey<Level> dim, List<String> ids, String... words) {
        ENTRIES.add(new Entry(Kind.STRUCTURE, label, words(words), ids, spacing, where, dim, ""));
    }

    private static void biome(String label, Where where, ResourceKey<Level> dim, List<String> ids, String... words) {
        ENTRIES.add(new Entry(Kind.BIOME, label, words(words), ids, 0, where, dim, ""));
    }

    private static void special(Kind kind, String label, String... words) {
        ENTRIES.add(new Entry(kind, label, words(words), List.of(), 0, Where.SURFACE, Level.OVERWORLD, ""));
    }

    private static void refuse(String text, String... words) {
        ENTRIES.add(new Entry(Kind.REFUSE, "", words(words), List.of(), 0, Where.SURFACE, Level.OVERWORLD, text));
    }

    private static List<String> words(String... w) {
        List<String> out = new ArrayList<>();
        for (String s : w) out.add(normalize(s));
        return out;
    }

    static {
        ResourceKey<Level> o = Level.OVERWORLD, n = Level.NETHER, e = Level.END;
        structure("un villaggio", 34, Where.SURFACE, o, List.of("#minecraft:village"), "villaggio", "villaggi", "paese", "paesino", "villici", "abitanti");
        structure("un portale in rovina", 40, Where.SURFACE, o, List.of("#minecraft:ruined_portal"), "portale in rovina", "portali in rovina",
                "portale rotto", "portale distrutto", "portale", "portali", "ossidiana");
        structure("un tempio del deserto", 32, Where.SURFACE, o, List.of("minecraft:desert_pyramid"), "tempio del deserto", "piramide",
                "piramide del deserto", "templi del deserto");
        structure("un tempio della giungla", 32, Where.SURFACE, o, List.of("minecraft:jungle_pyramid"), "tempio della giungla", "templi della giungla");
        structure("un tempio", 32, Where.SURFACE, o, List.of("minecraft:desert_pyramid", "minecraft:jungle_pyramid"), "tempio", "templi");
        structure("un avamposto dei predoni", 32, Where.SURFACE, o, List.of("minecraft:pillager_outpost"), "avamposto", "avamposti",
                "avamposto dei predoni", "torre dei predoni", "predoni");
        structure("un relitto", 24, Where.SEA, o, List.of("#minecraft:shipwreck"), "relitto", "relitti", "nave", "nave affondata", "navi affondate");
        structure("delle rovine sottomarine", 20, Where.SEA, o, List.of("#minecraft:ocean_ruin"), "rovine sottomarine", "rovine oceaniche",
                "rovine in mare", "rovine sott'acqua");
        structure("un iglù", 32, Where.SURFACE, o, List.of("minecraft:igloo"), "iglu", "igloo");
        structure("la capanna della strega", 32, Where.SURFACE, o, List.of("minecraft:swamp_hut"), "capanna della strega", "casa della strega",
                "capanna", "strega");
        structure("una miniera abbandonata", 1, Where.UNDER, o, List.of("#minecraft:mineshaft"), "miniera", "miniere", "miniera abbandonata",
                "miniere abbandonate", "binari");
        structure("le camere della prova", 34, Where.UNDER, o, List.of("minecraft:trial_chambers"), "camere della prova", "camera della prova",
                "sale della prova", "prova", "trial");
        structure("delle rovine antiche", 34, Where.UNDER, o, List.of("minecraft:trail_ruins"), "rovine", "rovine antiche", "rovine della pista",
                "archeologia", "sabbia sospetta");
        structure("un monumento oceanico", 32, Where.SEA, o, List.of("minecraft:monument"), "monumento", "monumento oceanico", "tempio sottomarino",
                "guardiani");
        structure("una villa nel bosco", 80, Where.SURFACE, o, List.of("minecraft:mansion"), "villa", "villa nel bosco", "magione", "casa degli illager");
        structure("una città antica", 24, Where.UNDER, o, List.of("minecraft:ancient_city"), "citta antica", "citta antiche", "citta del warden");
        structure("un accampamento abbandonato", 37, Where.SURFACE, o, List.of("#minecraft:abandoned_camp"), "accampamento",
                "accampamento abbandonato", "campo abbandonato", "accampamenti");
        structure("una fortezza del Nether", 27, Where.SURFACE, n, List.of("minecraft:fortress"), "fortezza", "fortezza del nether", "blaze",
                "verruche");
        structure("un bastione", 27, Where.SURFACE, n, List.of("minecraft:bastion_remnant"), "bastione", "bastione in rovina", "piglin");
        structure("una città dell'End", 20, Where.SURFACE, e, List.of("minecraft:end_city"), "citta dell end", "citta end", "end city",
                "nave dell end", "shulker", "elitre");
        refuse("La roccaforte (il portale dell'End) non te la trovo io: si trova con gli occhi di ender, è il bello del gioco.",
                "roccaforte", "stronghold", "portale dell end", "fortezza dell end", "occhi di ender", "occhio di ender");
        refuse("I tesori sepolti si trovano con le mappe del tesoro: niente aiutini lì.", "tesoro", "tesori", "tesoro sepolto", "tesori sepolti");

        special(Kind.SPAWNER, "un dungeon", "dungeon", "dungeons", "generatore", "generatori", "generatore di mostri", "spawner", "sotterraneo",
                "cripta", "stanza dei mostri", "mob spawner");
        special(Kind.HOME, "il letto", "casa", "letto", "letti", "base", "punto di rinascita", "dove rinasco", "spawn point");
        special(Kind.DEATH, "dove è morto", "dove sono morto", "dove e morto", "morte", "morto", "oggetti persi", "mie cose", "miei oggetti",
                "roba persa", "dove sono morta");
        special(Kind.SPAWN, "il punto di partenza", "punto di partenza", "spawn", "inizio", "partenza", "spawn del mondo", "centro del mondo");
        special(Kind.SLIME, "un chunk degli slime", "slime", "chunk degli slime", "chunk slime", "palle di slime", "gelatina");

        biome("un deserto", Where.SURFACE, o, List.of("minecraft:desert"), "deserto", "deserti", "sabbia", "cactus");
        biome("una giungla", Where.SURFACE, o, List.of("#minecraft:is_jungle"), "giungla", "giungle", "cacao", "pappagalli");
        biome("una giungla di bambù", Where.SURFACE, o, List.of("minecraft:bamboo_jungle"), "bambu", "panda", "giungla di bambu");
        biome("una foresta", Where.SURFACE, o, List.of("#minecraft:is_forest"), "foresta", "foreste", "bosco", "boschi");
        biome("una foresta di betulle", Where.SURFACE, o, List.of("minecraft:birch_forest", "minecraft:old_growth_birch_forest"),
                "betulle", "foresta di betulle", "bosco di betulle");
        biome("una foresta oscura", Where.SURFACE, o, List.of("minecraft:dark_forest"), "foresta oscura", "bosco scuro", "quercia scura");
        biome("il giardino pallido", Where.SURFACE, o, List.of("minecraft:pale_garden"), "giardino pallido", "creaking", "scricchiolante");
        biome("un'isola dei funghi", Where.SURFACE, o, List.of("minecraft:mushroom_fields"), "funghi", "isola dei funghi", "mooshroom",
                "mucche fungo", "micelio");
        biome("una palude", Where.SURFACE, o, List.of("minecraft:swamp", "minecraft:mangrove_swamp"), "palude", "paludi");
        biome("una palude di mangrovie", Where.SURFACE, o, List.of("minecraft:mangrove_swamp"), "mangrovie", "mangrovia");
        biome("una zona innevata", Where.SURFACE, o, List.of("minecraft:snowy_plains", "minecraft:ice_spikes", "minecraft:snowy_taiga",
                "minecraft:snowy_slopes", "minecraft:snowy_beach", "minecraft:frozen_river", "minecraft:grove"), "neve", "innevato", "innevata",
                "tundra", "freddo", "ghiaccio");
        biome("gli spuntoni di ghiaccio", Where.SURFACE, o, List.of("minecraft:ice_spikes"), "spuntoni di ghiaccio", "punte di ghiaccio",
                "ghiaccio compatto");
        biome("una taiga", Where.SURFACE, o, List.of("#minecraft:is_taiga"), "taiga", "abeti", "volpi");
        biome("una savana", Where.SURFACE, o, List.of("#minecraft:is_savanna"), "savana", "acacie", "acacia");
        biome("le badlands", Where.SURFACE, o, List.of("#minecraft:is_badlands"), "badlands", "mesa", "canyon", "terracotta", "argilla colorata");
        biome("un boschetto di ciliegi", Where.SURFACE, o, List.of("minecraft:cherry_grove"), "ciliegi", "ciliegio", "fiori di ciliegio");
        biome("le montagne", Where.SURFACE, o, List.of("#minecraft:is_mountain"), "montagna", "montagne", "picchi", "capre");
        biome("una pianura", Where.SURFACE, o, List.of("minecraft:plains", "minecraft:sunflower_plains"), "pianura", "pianure", "prateria", "cavalli");
        biome("una pianura di girasoli", Where.SURFACE, o, List.of("minecraft:sunflower_plains"), "girasoli", "girasole");
        biome("un prato fiorito", Where.SURFACE, o, List.of("minecraft:flower_forest", "minecraft:meadow"), "fiori", "prato", "foresta fiorita",
                "prato fiorito", "api");
        biome("l'oceano", Where.SEA, o, List.of("#minecraft:is_ocean"), "oceano", "mare", "oceani");
        biome("un oceano caldo (coralli)", Where.SEA, o, List.of("minecraft:warm_ocean"), "coralli", "barriera corallina", "oceano caldo");
        biome("un fiume", Where.SURFACE, o, List.of("#minecraft:is_river"), "fiume", "fiumi");
        biome("una spiaggia", Where.SURFACE, o, List.of("#minecraft:is_beach"), "spiaggia", "spiagge");
        biome("le grotte rigogliose", Where.UNDER, o, List.of("minecraft:lush_caves"), "grotte rigogliose", "grotta rigogliosa", "grotta verde",
                "axolotl", "bacche luminose");
        biome("le grotte di stalattiti", Where.UNDER, o, List.of("minecraft:dripstone_caves"), "stalattiti", "stalagmiti", "grotte di stalattiti",
                "speleotemi", "dripstone");
        biome("l'oscurità profonda", Where.UNDER, o, List.of("minecraft:deep_dark"), "oscurita profonda", "deep dark", "sculk");
        biome("le grotte di zolfo", Where.UNDER, o, List.of("minecraft:sulfur_caves"), "zolfo", "grotte di zolfo");
        biome("la valle delle anime", Where.SURFACE, n, List.of("minecraft:soul_sand_valley"), "valle delle anime", "sabbia delle anime", "anime");
        biome("la foresta cremisi", Where.SURFACE, n, List.of("minecraft:crimson_forest"), "foresta cremisi", "cremisi", "hoglin");
        biome("la foresta distorta", Where.SURFACE, n, List.of("minecraft:warped_forest"), "foresta distorta", "distorta");
        biome("i delta di basalto", Where.SURFACE, n, List.of("minecraft:basalt_deltas"), "basalto", "delta di basalto");
    }

    // ---- searching

    public static Found find(ServerPlayer bot, String query, @Nullable ServerPlayer of) {
        String q = normalize(query);
        if (q.isEmpty()) return Found.nothing("Dimmi cosa cercare.");
        ServerLevel level = (ServerLevel) bot.level();
        // "casa di Luigi", "dove è morto Mario": the player can be in the words
        if (of == null) of = playerIn(level, bot, q);
        Entry e = match(q);
        long t0 = System.nanoTime();
        Found f;
        try {
            if (e == null) {
                f = byId(bot, level, query);
            } else {
                f = switch (e.kind()) {
                    case STRUCTURE -> structure(bot, level, e);
                    case BIOME -> biome(bot, level, e);
                    case SPAWNER -> spawners(bot, level);
                    case HOME -> home(bot, level, of);
                    case DEATH -> death(bot, level, of);
                    case SPAWN -> spawn(bot, level);
                    case SLIME -> slime(bot, level);
                    case REFUSE -> Found.nothing(e.refusal());
                };
            }
        } catch (RuntimeException ex) {
            Claudetto.LOG.warn("Search for \"{}\" failed", query, ex);
            f = Found.nothing("Non ci sono riuscito a cercarlo (errore: " + ex.getClass().getSimpleName() + ").");
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;
        if (Claudetto.DEBUG || ms > 200) Claudetto.LOG.info("[sense] cerca \"{}\" took {} ms -> {}", query, ms, f.pos());
        if (f.pos() != null) {
            last = f;
            lastAt = System.currentTimeMillis();
        }
        return f;
    }

    private static @Nullable Entry match(String q) {
        String padded = " " + q + " ";
        Entry best = null;
        int bestLength = 0;
        for (Entry e : ENTRIES) {
            for (String w : e.words()) {
                if (w.isEmpty()) continue;
                if ((q.equals(w) || padded.contains(" " + w + " ")) && w.length() > bestLength) {
                    best = e;
                    bestLength = w.length();
                }
            }
        }
        return best;
    }

    private static @Nullable ServerPlayer playerIn(ServerLevel level, ServerPlayer bot, String q) {
        String padded = " " + q + " ";
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p == bot || Bots.isBot(p)) continue;
            String name = normalize(p.getPlainTextName());
            if (!name.isEmpty() && padded.contains(" " + name + " ")) return p;
        }
        return null;
    }

    /** An id of the game ("minecraft:igloo", "badlands") when the words are not in the list. */
    private static Found byId(ServerPlayer bot, ServerLevel level, String query) {
        String id = query.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        Identifier key = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
        if (key != null) {
            if (key.getPath().equals("stronghold")) return Found.nothing(ENTRIES.stream().filter(x -> x.kind() == Kind.REFUSE).findFirst().orElseThrow().refusal());
            if (key.getPath().equals("buried_treasure")) return Found.nothing("I tesori sepolti si trovano con le mappe del tesoro: niente aiutini lì.");
            Registry<Structure> structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            if (structures.get(ResourceKey.create(Registries.STRUCTURE, key)).isPresent()) {
                return structure(bot, level, new Entry(Kind.STRUCTURE, key.getPath(), List.of(), List.of(key.toString()), 32, Where.SURFACE,
                        level.dimension(), ""));
            }
            Registry<Biome> biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
            if (biomes.get(ResourceKey.create(Registries.BIOME, key)).isPresent()) {
                return biome(bot, level, new Entry(Kind.BIOME, key.getPath(), List.of(), List.of(key.toString()), 0, Where.SURFACE, level.dimension(), ""));
            }
        }
        return Found.nothing("Non so cosa sia \"" + query + "\". Posso cercare: villaggi, portali in rovina, templi, avamposti, relitti, iglù, "
                + "la capanna della strega, miniere, dungeon (generatori di mostri), camere della prova, rovine, città antiche, biomi "
                + "(deserto, giungla, funghi, neve...), il letto di qualcuno, dove qualcuno è morto, il punto di partenza, i chunk degli slime.");
    }

    // ---- structures

    private static int maxBlocks(ServerLevel level) {
        if (level.dimension() == Level.NETHER) return 600;
        if (level.dimension() == Level.END) return 1500;
        return 1200;
    }

    private static Found structure(ServerPlayer bot, ServerLevel level, Entry e) {
        if (level.dimension() != e.dim()) return Found.nothing(cap(e.label()) + " si trova " + dimName(e.dim()) + ": da qui non si può cercare, solo quando siamo lì.");
        if (!level.getServer().getWorldGenSettings().options().generateStructures()) {
            return Found.nothing("In questo mondo le strutture sono spente: niente " + e.label().replaceFirst("^(un|una|uno|un'|delle|le|la|il) ", "") + ".");
        }
        Registry<Structure> reg = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        List<Holder<Structure>> holders = new ArrayList<>();
        for (String id : e.ids()) {
            if (id.startsWith("#")) {
                Identifier tag = Identifier.tryParse(id.substring(1));
                if (tag != null) reg.get(TagKey.create(Registries.STRUCTURE, tag)).ifPresent(set -> set.forEach(holders::add));
            } else {
                Identifier key = Identifier.tryParse(id);
                if (key != null) reg.get(ResourceKey.create(Registries.STRUCTURE, key)).ifPresent(holders::add);
            }
        }
        // Only the ones this world makes: a flat world, or one of some mod, may have none
        holders.removeIf(h -> level.getChunkSource().getGeneratorState().getPlacementsForStructure(h).isEmpty());
        if (holders.isEmpty()) return Found.nothing("In questo mondo non si generano: " + e.label() + ".");
        BlockPos from = bot.blockPosition();
        BlockPos at;
        if (e.spacing() <= 1) {
            at = nearLoaded(level, from, holders, 10);
            if (at == null) return Found.nothing("Qui intorno (fino a circa 150 blocchi) non c'è " + e.label() + ".");
        } else {
            int cells = Math.max(1, (int) Math.ceil(maxBlocks(level) / (e.spacing() * 16.0)));
            Pair<BlockPos, Holder<Structure>> r = level.getChunkSource().getGenerator()
                    .findNearestMapStructure(level, HolderSet.direct(holders), from, cells, false);
            if (r == null) return Found.nothing("Non ho trovato " + e.label() + " entro circa " + maxBlocks(level) + " blocchi.");
            at = shape(level, r.getFirst(), r.getSecond().value(), from);
        }
        boolean under = e.where() == Where.UNDER;
        if (!under) at = onTop(level, at);
        String text = cap(e.label()) + ": " + where(bot, level, at, under) + "." + (e.where() == Where.SEA ? " È in mare (sott'acqua)." : "");
        double dist = Math.sqrt(sqr(at.getX() - from.getX()) + sqr(at.getZ() - from.getZ()));
        if (dist > maxBlocks(level)) text += " È parecchio lontano.";
        return new Found(text, at, e.label(), under, level.dimension());
    }

    /** The nearest piece of a structure (the nearest house of a village, the nearest corridor of a mine). */
    private static BlockPos shape(ServerLevel level, BlockPos locate, Structure structure, BlockPos from) {
        ChunkAccess chunk = level.getChunk(locate.getX() >> 4, locate.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS);
        StructureStart start = chunk.getStartForStructure(structure);
        if (start == null || !start.isValid()) return new BlockPos(locate.getX() + 8, from.getY(), locate.getZ() + 8);
        return nearestPiece(start, from);
    }

    private static BlockPos nearestPiece(StructureStart start, BlockPos from) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (StructurePiece piece : start.getPieces()) {
            BoundingBox b = piece.getBoundingBox();
            BlockPos c = new BlockPos((b.minX() + b.maxX()) / 2, Math.min(b.maxY(), b.minY() + 1), (b.minZ() + b.maxZ()) / 2);
            double d = c.distSqr(from);
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        return best != null ? best : start.getBoundingBox().getCenter();
    }

    /** Structures that are everywhere (mines): only in the chunks already loaded around, which is cheap. */
    private static @Nullable BlockPos nearLoaded(ServerLevel level, BlockPos from, List<Holder<Structure>> holders, int radius) {
        List<Structure> wanted = new ArrayList<>();
        for (Holder<Structure> h : holders) wanted.add(h.value());
        Map<Long, Structure> starts = new LinkedHashMap<>();
        int cx = from.getX() >> 4, cz = from.getZ() >> 4;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) continue;
                for (Map.Entry<Structure, LongSet> ref : chunk.getAllReferences().entrySet()) {
                    if (!wanted.contains(ref.getKey())) continue;
                    for (long key : ref.getValue()) starts.putIfAbsent(key, ref.getKey());
                }
            }
        }
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        int resolved = 0;
        for (Map.Entry<Long, Structure> s : starts.entrySet()) {
            if (resolved++ >= 12) break;
            ChunkPos cp = ChunkPos.unpack(s.getKey());
            StructureStart start = level.getChunk(cp.x(), cp.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(s.getValue());
            if (start == null || !start.isValid()) continue;
            BlockPos c = nearestPiece(start, from);
            double d = c.distSqr(from);
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        return best;
    }

    // ---- dungeons

    private record Spot(BlockPos pos, String mob, boolean trial, boolean caveSpider) {}

    private static Found spawners(ServerPlayer bot, ServerLevel level) {
        BlockPos from = bot.blockPosition();
        List<Spot> spots = new ArrayList<>();
        int cx = from.getX() >> 4, cz = from.getZ() >> 4, r = 7;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof SpawnerBlockEntity sp) {
                        String id = idOf(sp);
                        spots.add(new Spot(be.getBlockPos(), mobName(id), false, id.equals("minecraft:cave_spider")));
                    } else if (be instanceof TrialSpawnerBlockEntity) {
                        spots.add(new Spot(be.getBlockPos(), "", true, false));
                    }
                }
            }
        }
        if (spots.isEmpty()) {
            return Found.nothing("Qui intorno (fino a circa 110 blocchi) non sento generatori di mostri. I dungeon sono sotto terra e ce n'è "
                    + "più o meno uno ogni qualche chunk: spostiamoci un po' e riprovo.");
        }
        // The real dungeons first (zombies, skeletons, spiders); the cave spiders' ones are in the mines, the trial ones in the chambers
        spots.sort((a, b) -> Double.compare(a.pos().distSqr(from) + (mine(a) ? 1e7 : 0), b.pos().distSqr(from) + (mine(b) ? 1e7 : 0)));
        StringBuilder sb = new StringBuilder("Generatori di mostri qui intorno: ");
        for (int i = 0; i < Math.min(3, spots.size()); i++) {
            Spot s = spots.get(i);
            if (i > 0) sb.append("; ");
            sb.append(name(s)).append(' ').append(where(bot, level, s.pos(), Senses.underground(level, s.pos())));
        }
        if (spots.size() > 3) sb.append("; e altri ").append(spots.size() - 3);
        sb.append(". I dungeon hanno quasi sempre uno o due bauli accanto al generatore.");
        Spot first = spots.getFirst();
        return new Found(sb.toString(), first.pos(), first.trial() ? "il generatore della prova" : "il dungeon " + name(first).replaceFirst("^generatore ", "col generatore "),
                Senses.underground(level, first.pos()), level.dimension());
    }

    private static String name(Spot s) {
        if (s.trial()) return "generatore della prova (nelle camere della prova)";
        String n = s.mob().isEmpty() ? "generatore di mostri" : "generatore di " + s.mob();
        return s.caveSpider() ? n + " (in una miniera abbandonata)" : n;
    }

    /** Spawners that are not a dungeon of their own (the ones of the mines and of the trial chambers). */
    private static boolean mine(Spot s) {
        return s.trial() || s.caveSpider();
    }

    private static String idOf(SpawnerBlockEntity spawner) {
        SpawnData data = ((BaseSpawnerAccessor) spawner.getSpawner()).claudetto$nextSpawnData();
        if (data == null) return "";
        Identifier key = Identifier.tryParse(data.getEntityToSpawn().getString("id").orElse(""));
        return key == null ? "" : key.toString();
    }

    private static String mobName(String id) {
        Identifier key = Identifier.tryParse(id);
        if (key == null || id.isEmpty()) return "";
        return BuiltInRegistries.ENTITY_TYPE.get(key).map(h -> h.value().getDescription().getString()).orElse(key.getPath());
    }

    // ---- biomes

    private static Found biome(ServerPlayer bot, ServerLevel level, Entry e) {
        if (level.dimension() != e.dim()) return Found.nothing(cap(e.label()) + " c'è solo " + dimName(e.dim()) + ".");
        List<TagKey<Biome>> tags = new ArrayList<>();
        List<ResourceKey<Biome>> keys = new ArrayList<>();
        for (String id : e.ids()) {
            Identifier key = Identifier.tryParse(id.startsWith("#") ? id.substring(1) : id);
            if (key == null) continue;
            if (id.startsWith("#")) tags.add(TagKey.create(Registries.BIOME, key));
            else keys.add(ResourceKey.create(Registries.BIOME, key));
        }
        Predicate<Holder<Biome>> test = h -> {
            for (TagKey<Biome> t : tags) if (h.is(t)) return true;
            for (ResourceKey<Biome> k : keys) if (h.is(k)) return true;
            return false;
        };
        BlockPos from = bot.blockPosition();
        if (e.where() != Where.UNDER && test.test(level.getBiome(from))) return Found.nothing("Ci siamo già dentro: qui è " + e.label().replaceFirst("^(un|una|uno|un'|le|la|il|l') ?", "") + ".");
        Pair<BlockPos, Holder<Biome>> r = level.findClosestBiome3d(test, from, 3200, 32, 64);
        if (r == null) return Found.nothing("Non trovo " + e.label() + " entro 3000 blocchi da qui.");
        boolean under = e.where() == Where.UNDER;
        BlockPos at = under ? r.getFirst() : onTop(level, r.getFirst());
        String id = r.getSecond().unwrapKey().map(k -> k.identifier().getPath()).orElse("");
        return new Found(cap(e.label()) + (id.isEmpty() ? "" : " (" + id + ")") + ": " + where(bot, level, at, under) + ".", at, e.label(), under,
                level.dimension());
    }

    // ---- beds, deaths, spawn, slimes

    private static List<ServerPlayer> people(ServerLevel level, @Nullable ServerPlayer of) {
        if (of != null) return List.of(of);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) if (!Bots.isBot(p) && !p.isSpectator()) out.add(p);
        return out;
    }

    private static Found home(ServerPlayer bot, ServerLevel level, @Nullable ServerPlayer of) {
        StringBuilder sb = new StringBuilder();
        BlockPos first = null;
        String label = "il letto";
        for (ServerPlayer p : people(level, of)) {
            if (!sb.isEmpty()) sb.append(' ');
            ServerPlayer.RespawnConfig config = p.getRespawnConfig();
            if (config == null) {
                sb.append(p.getPlainTextName()).append(" non ha un letto: rinasce al punto di partenza del mondo.");
                continue;
            }
            GlobalPos at = config.respawnData().globalPos();
            if (at.dimension() != level.dimension()) {
                sb.append(p.getPlainTextName()).append(" rinasce ").append(dimName(at.dimension())).append('.');
                continue;
            }
            sb.append(p.getPlainTextName()).append(" rinasce ").append(where(bot, level, at.pos(), false)).append('.');
            if (first == null) {
                first = at.pos();
                label = "il letto di " + p.getPlainTextName();
            }
        }
        if (sb.isEmpty()) sb.append("Non c'è nessun altro in partita.");
        return new Found(sb.toString(), first, label, false, level.dimension());
    }

    private static Found death(ServerPlayer bot, ServerLevel level, @Nullable ServerPlayer of) {
        StringBuilder sb = new StringBuilder();
        BlockPos first = null;
        String label = "il posto dove è morto";
        for (ServerPlayer p : people(level, of)) {
            if (!sb.isEmpty()) sb.append(' ');
            GlobalPos at = p.getLastDeathLocation().orElse(null);
            if (at == null) {
                sb.append(p.getPlainTextName()).append(" non è mai morto (da quando gioca qui).");
                continue;
            }
            if (at.dimension() != level.dimension()) {
                sb.append(p.getPlainTextName()).append(" è morto l'ultima volta ").append(dimName(at.dimension())).append('.');
                continue;
            }
            sb.append(p.getPlainTextName()).append(" è morto l'ultima volta ").append(where(bot, level, at.pos(), false)).append('.');
            if (first == null) {
                first = at.pos();
                label = "il posto dove è morto " + p.getPlainTextName();
            }
        }
        if (first != null) sb.append(" Gli oggetti per terra spariscono dopo 5 minuti, ma solo mentre lì c'è qualcuno vicino.");
        if (sb.isEmpty()) sb.append("Non c'è nessun altro in partita.");
        return new Found(sb.toString(), first, label, false, level.dimension());
    }

    private static Found spawn(ServerPlayer bot, ServerLevel level) {
        var data = level.getRespawnData();
        if (data.dimension() != level.dimension()) return Found.nothing("Il punto di partenza è " + dimName(data.dimension()) + ".");
        BlockPos at = onTop(level, data.pos());
        return new Found("Il punto di partenza del mondo: " + where(bot, level, at, false) + ".", at, "il punto di partenza", false, level.dimension());
    }

    private static Found slime(ServerPlayer bot, ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return Found.nothing("I chunk degli slime ci sono solo nel mondo normale.");
        long seed = level.getSeed();
        BlockPos from = bot.blockPosition();
        int cx = from.getX() >> 4, cz = from.getZ() >> 4;
        ChunkPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int r = 0; r <= 10; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = cx + dx, z = cz + dz;
                    if (WorldgenRandom.seedSlimeChunk(x, z, seed, 987234911L).nextInt(10) != 0) continue;
                    double d = sqr(x * 16 + 8 - from.getX()) + sqr(z * 16 + 8 - from.getZ());
                    if (d < bestD) {
                        bestD = d;
                        best = new ChunkPos(x, z);
                    }
                }
            }
            if (best != null && Math.sqrt(bestD) < r * 16) break;
        }
        if (best == null) return Found.nothing("Non trovo chunk degli slime qui intorno.");
        int x0 = best.x() * 16, z0 = best.z() * 16;
        int top = level.getChunkSource().getChunkNow(best.x(), best.z()) != null
                ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0 + 8, z0 + 8) : 64;
        BlockPos at = new BlockPos(x0 + 8, Math.min(30, top - 6), z0 + 8);
        String text = "Il chunk degli slime più vicino va da x " + x0 + " a " + (x0 + 15) + " e da z " + z0 + " a " + (z0 + 15) + " ("
                + where(bot, level, new BlockPos(x0 + 8, from.getY(), z0 + 8), false).replaceFirst(" \\(coordinate .*\\)$", "")
                + "). Lì, sotto y 40, gli slime nascono anche con la luce (non in pacifico).";
        return new Found(text, at, "il chunk degli slime", at.getY() < top - 4, level.dimension());
    }

    // ---- words for places

    /** "a 312 blocchi verso nord-est, 18 blocchi sotto terra (coordinate 512 50 -230)", from where he is. */
    static String where(ServerPlayer bot, ServerLevel level, BlockPos pos, boolean underground) {
        double dx = pos.getX() + 0.5 - bot.getX(), dz = pos.getZ() + 0.5 - bot.getZ();
        long d = Math.round(Math.sqrt(dx * dx + dz * dz));
        StringBuilder sb = new StringBuilder(d < 3 ? "proprio qui" : "a " + d + " blocchi verso " + Senses.compass(dx, dz));
        if (underground && level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null) {
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
            if (top - pos.getY() > 2) {
                sb.append(", ").append(top - pos.getY()).append(" blocchi sotto terra");
                // Under a mountain (or a deep valley) the depth from where we stand is what matters for digging
                int below = (int) Math.floor(bot.getY()) - pos.getY();
                if (Math.abs(below - (top - pos.getY())) > 10) {
                    sb.append(below > 0 ? " (" + below + " più in basso di dove siamo)" : " (ma più in alto di dove siamo)");
                }
            }
        } else if (underground) {
            sb.append(", sotto terra");
        } else if (Math.abs(pos.getY() - bot.getY()) > 8) {
            sb.append(pos.getY() > bot.getY() ? ", più in alto" : ", più in basso");
        }
        sb.append(" (coordinate ").append(pos.getX()).append(' ').append(pos.getY()).append(' ').append(pos.getZ()).append(')');
        return sb.toString();
    }

    /** The same column, standing on its top block (when the chunk is there; otherwise as it is). */
    private static BlockPos onTop(ServerLevel level, BlockPos pos) {
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return pos;
        if (!level.dimensionType().hasSkyLight()) return pos;
        return new BlockPos(pos.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()), pos.getZ());
    }

    static String dimName(ResourceKey<Level> dim) {
        if (dim == Level.NETHER) return "nel Nether";
        if (dim == Level.END) return "nell'End";
        if (dim == Level.OVERWORLD) return "nel mondo normale";
        return "in un'altra dimensione (" + dim.identifier().getPath() + ")";
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static double sqr(double v) {
        return v * v;
    }



    /** Lower case, no accents, no punctuation, without the little words ("il villaggio più vicino" = "villaggio"). */
    static String normalize(String s) {
        if (s == null) return "";
        String t = java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        t = t.replaceAll("[^a-z0-9]+", " ").trim();
        StringBuilder sb = new StringBuilder();
        for (String w : t.split(" ")) {
            if (w.isEmpty() || FILLERS.contains(w)) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(w);
        }
        return sb.toString();
    }
}
