package com.naufraghi.server;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.naufraghi.entity.Structures;
import com.naufraghi.entity.Tobia;
import com.naufraghi.quest.Chapters;
import com.naufraghi.quest.QuestBook;
import com.naufraghi.quest.Quests;
import com.naufraghi.shell.ShellKind;
import com.naufraghi.shell.Tide;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The /naufraghi sub-commands for Tobia, the missions, the shells (tests and videos). */
public final class QuestCommands {
    private QuestCommands() {
    }

    /** Tobia draws (the next drawing, or the one asked for) as soon as there is a fire near the board with somebody beside it. */
    private static int drawing(CommandSourceStack source, String which) {
        Tobia t = Tobia.find(source.getLevel());
        if (t == null) {
            source.sendFailure(Component.literal("Tobia non c'è"));
            return 0;
        }
        QuestBook book = QuestBook.get(source.getServer());
        int i = -1;
        if (which != null) {
            i = com.naufraghi.quest.Drawings.byId(which);
            if (i < 0) {
                source.sendFailure(Component.literal("I disegni sono: " + String.join(", ", com.naufraghi.quest.Drawings.IDS)));
                return 0;
            }
        }
        book.storyDay = -1;
        book.setDirty();
        t.tellStory(i);
        int next = i >= 0 ? i : com.naufraghi.quest.Drawings.next(book);
        String what = next >= 0 ? com.naufraghi.quest.Drawings.IDS[next] : "niente (per ora li ha fatti tutti)";
        source.sendSuccess(() -> Component.literal("Tobia disegna: " + what + ", appena c'è un fuoco acceso con qualcuno vicino ("
                + com.naufraghi.quest.Drawings.givenCount(book) + " disegni su " + com.naufraghi.quest.Drawings.count() + " già fatti)"), false);
        return 1;
    }

    public static void add(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("tobia")
                // he comes here now (walking in from the trees if he is not on the island yet)
                .executes(c -> tobia(c.getSource(), false))
                // the first meeting again: he introduces himself and plants a new board here
                .then(Commands.literal("nuovo").executes(c -> tobia(c.getSource(), true)))
                .then(Commands.literal("di").then(Commands.argument("chiave", StringArgumentType.greedyString()).executes(c -> {
                    Tobia t = Tobia.find(c.getSource().getLevel());
                    if (t == null) {
                        return 0;
                    }
                    // a bubble of pictograms: the text as it is (glyphs and numbers)
                    t.sign(StringArgumentType.getString(c, "chiave"), 100, Tobia.TALK);
                    return 1;
                })))
                // his next drawing (or the one asked for) as soon as there is a fire near the board with somebody beside it
                .then(Commands.literal("disegno").executes(c -> drawing(c.getSource(), null))
                        .then(Commands.argument("quale", StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(com.naufraghi.quest.Drawings.IDS, b))
                                .executes(c -> drawing(c.getSource(), StringArgumentType.getString(c, "quale")))))
                .then(Commands.literal("storia").executes(c -> drawing(c.getSource(), null)))
                // the drawings again from the first (the maps already given stay as they are)
                .then(Commands.literal("disegni").then(Commands.literal("azzera").executes(c -> {
                    QuestBook book = QuestBook.get(c.getSource().getServer());
                    book.drawings = 0;
                    book.setDirty();
                    c.getSource().sendSuccess(() -> Component.literal("Tobia ricomincia dal primo disegno"), false);
                    return 1;
                })))
                .then(Commands.literal("festa").executes(c -> {
                    Tobia t = Tobia.find(c.getSource().getLevel());
                    if (t == null) {
                        return 0;
                    }
                    t.cheer(100);
                    return 1;
                })));
        root.then(Commands.literal("missione")
                .executes(c -> {
                    QuestBook book = QuestBook.get(c.getSource().getServer());
                    Chapters.Chapter ch = Chapters.current(book);
                    c.getSource().sendSuccess(() -> Component.literal("Capitolo " + book.chapter + " (" + (ch == null ? "finiti" : ch.id()) + "): "
                            + book.progress + "/" + (ch == null ? 0 : ch.count()) + ", conchiglie " + book.shellCount() + "/" + ShellKind.COUNT
                            + ", richiesta del giorno " + (Chapters.daily(book) == null ? "nessuna" : Chapters.daily(book).id() + " " + book.dailyProgress)), false);
                    return 1;
                })
                .then(Commands.argument("capitolo", IntegerArgumentType.integer(0, 20)).executes(c -> {
                    QuestBook book = QuestBook.get(c.getSource().getServer());
                    book.chapter = Math.min(IntegerArgumentType.getInteger(c, "capitolo"), Chapters.ALL.size());
                    book.progress = 0;
                    book.completedAt = -1;
                    book.setDirty();
                    Quests.sync(c.getSource().getServer());
                    Tobia t = Tobia.find(c.getSource().getLevel());
                    Chapters.Chapter ch = Chapters.current(book);
                    if (t != null) {
                        t.sign(com.naufraghi.tobia.Pictos.ask(ch), 110, Tobia.TALK);
                    }
                    return 1;
                }))
                .then(Commands.literal("giorno").executes(c -> {
                    QuestBook book = QuestBook.get(c.getSource().getServer());
                    book.dailyDay = -1;
                    book.setDirty();
                    return 1;
                })));
        root.then(Commands.literal("conchiglie")
                // gives every shell
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    for (ShellKind k : ShellKind.ALL) {
                        p.getInventory().placeItemBackInInventory(new ItemStack(k.item()), net.minecraft.util.Prediction.SERVER_ONLY);
                    }
                    return ShellKind.COUNT;
                })
                .then(Commands.literal("marea").executes(c -> {
                    ServerLevel level = c.getSource().getLevel();
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = Tide.wash(level, QuestBook.get(level.getServer()), p, 7, 3, false);
                    c.getSource().sendSuccess(() -> Component.literal("La marea ha lasciato " + n + " conchiglie"), false);
                    return n;
                }))
                .then(Commands.literal("tempesta").executes(c -> {
                    ServerLevel level = c.getSource().getLevel();
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = Tide.wash(level, QuestBook.get(level.getServer()), p, 14, 5, true);
                    c.getSource().sendSuccess(() -> Component.literal("La tempesta ha lasciato " + n + " conchiglie"), false);
                    return n;
                }))
                .then(Commands.literal("azzera").executes(c -> {
                    QuestBook book = QuestBook.get(c.getSource().getServer());
                    book.shells = 0;
                    book.rows = 0;
                    book.setDirty();
                    Quests.sync(c.getSource().getServer());
                    return 1;
                }))
                .then(Commands.literal("appendi").then(Commands.argument("quante", IntegerArgumentType.integer(1, ShellKind.COUNT)).executes(c -> {
                    QuestBook book = QuestBook.get(c.getSource().getServer());
                    int n = IntegerArgumentType.getInteger(c, "quante");
                    book.shells = (1 << n) - 1;
                    book.setDirty();
                    Quests.sync(c.getSource().getServer());
                    return n;
                }))));
        root.then(Commands.literal("nave")
                // a ship appears on the horizon now
                .executes(c -> {
                    ServerLevel level = c.getSource().getLevel();
                    boolean ok = com.naufraghi.rescue.Ships.start(level, QuestBook.get(level.getServer()));
                    c.getSource().sendSuccess(() -> Component.literal(ok ? "Una nave all'orizzonte" : "C'è già una nave (o nessun giocatore)"), false);
                    return ok ? 1 : 0;
                })
                .then(Commands.literal("via").executes(c -> {
                    com.naufraghi.rescue.Ships.stop(c.getSource().getLevel());
                    return 1;
                }))
                .then(Commands.literal("stato").executes(c -> {
                    QuestBook book = QuestBook.get(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("Nave: fase " + com.naufraghi.rescue.Ships.phase() + ", segnale "
                            + String.format(java.util.Locale.ROOT, "%.2f", com.naufraghi.rescue.Ships.signal()) + ", prossima il giorno " + book.shipDay
                            + " alle " + book.shipTime + ", salvati " + book.rescued + ", posizione "
                            + String.format(java.util.Locale.ROOT, "%.0f %.0f %.0f", com.naufraghi.rescue.Ships.position(c.getSource().getLevel().getGameTime(), 0.0F).x,
                            (double) c.getSource().getLevel().getSeaLevel() + 4.0, com.naufraghi.rescue.Ships.position(c.getSource().getLevel().getGameTime(), 0.0F).z)), false);
                    return 1;
                }))
                .then(Commands.literal("vista").executes(c -> {
                    // the ship passing now sees the signal (and runs aground)
                    boolean ok = com.naufraghi.rescue.Ships.seeNow(c.getSource().getLevel());
                    c.getSource().sendSuccess(() -> Component.literal(ok ? "La nave vi ha visti" : "Nessuna nave che passa"), false);
                    return ok ? 1 : 0;
                }))
                .then(Commands.literal("ancora").executes(c -> {
                    // rescued or not, the ships pass again
                    QuestBook book = QuestBook.get(c.getSource().getServer());
                    book.rescued = false;
                    book.shipDay = 0;
                    book.setDirty();
                    return 1;
                })));
        root.then(Commands.literal("relitto")
                .then(Commands.literal("qui").then(Commands.argument("distanza", IntegerArgumentType.integer(0, 300)).executes(c -> {
                    // the wreck with its middle this far in front, its bow pointing back at you
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    ServerLevel level = c.getSource().getLevel();
                    com.naufraghi.wreck.WreckData d = com.naufraghi.wreck.WreckData.get(level.getServer());
                    if (d.placed) {
                        c.getSource().sendFailure(Component.literal("Il relitto c'è già, a " + d.origin().toShortString()));
                        return 0;
                    }
                    Vec3 look = p.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
                    Vec3 at = p.position().add(look.scale(IntegerArgumentType.getInteger(c, "distanza")));
                    net.minecraft.world.level.block.Rotation rot = com.naufraghi.wreck.Wreck.rotationFor(
                            net.minecraft.core.Direction.getApproximateNearest(-look.x, 0.0, -look.z));
                    double score = com.naufraghi.wreck.Wreck.score(level, at, rot);
                    boolean ok = com.naufraghi.wreck.Wreck.place(level, at, rot);
                    c.getSource().sendSuccess(() -> Component.literal(ok ? "Relitto messo (punteggio del posto "
                            + String.format(java.util.Locale.ROOT, "%.1f", score) + ")" : "Manca la struttura del relitto"), false);
                    return ok ? 1 : 0;
                })))
                .then(Commands.literal("vai").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (!com.naufraghi.wreck.WreckData.get(c.getSource().getServer()).placed) {
                        c.getSource().sendFailure(Component.literal("Non c'è nessun relitto"));
                        return 0;
                    }
                    Vec3 at = com.naufraghi.wreck.Wreck.deck(c.getSource().getLevel());
                    p.teleportTo(at.x, at.y, at.z);
                    return 1;
                }))
                .then(Commands.literal("toppe").executes(c -> {
                    com.naufraghi.wreck.Wreck.patchAll(c.getSource().getLevel());
                    return 1;
                }))
                .then(Commands.literal("svuota").executes(c -> {
                    com.naufraghi.wreck.Wreck.drainAll(c.getSource().getLevel());
                    return 1;
                }))
                .then(Commands.literal("a").then(Commands.argument("posto", StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(WRECK_SPOTS, b))
                        .executes(c -> wreckSpot(c.getSource(), StringArgumentType.getString(c, "posto")))))
                .then(Commands.literal("stato").executes(c -> {
                    com.naufraghi.wreck.WreckData d = com.naufraghi.wreck.WreckData.get(c.getSource().getServer());
                    int[] in = com.naufraghi.wreck.Wreck.integrity(c.getSource().getServer().overworld());
                    c.getSource().sendSuccess(() -> Component.literal(!d.placed ? "Nessun relitto" + (d.crashRot >= 0 ? " (una nave sta arrivando)" : "")
                            : "Relitto: origine " + d.origin().toShortString() + ", rotazione " + d.rot() + ", giorno " + d.placedDay
                            + ", a bordo " + d.boarded + ", cabina " + d.cabinOpen + ", bloccati " + Integer.toBinaryString(d.jammed)
                            + ", toppe " + d.patchedCount() + "/" + com.naufraghi.wreck.WreckLayout.BREACH.length + ", leva " + d.handleFitted
                            + ", acqua tolta " + d.drained + "/" + com.naufraghi.wreck.Wreck.LAYERS + " (+" + d.strokes + " colpi), luci spente " + d.lightsOff + ", scafo " + in[0] + "/" + in[1] + ", celle bagnate " + in[2]), false);
                    return 1;
                })));
        root.then(Commands.literal("isole")
                .executes(c -> {
                    for (String line : com.naufraghi.world.Islands.get(c.getSource().getServer()).status()) {
                        c.getSource().sendSuccess(() -> Component.literal(line), false);
                    }
                    return 1;
                })
                .then(Commands.literal("vai").then(Commands.argument("isola", StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                java.util.Arrays.stream(com.naufraghi.world.Islands.Kind.values()).map(k -> k.id), b))
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            com.naufraghi.world.Islands.Kind k = com.naufraghi.world.Islands.Kind.byId(StringArgumentType.getString(c, "isola"));
                            if (k == null) {
                                c.getSource().sendFailure(Component.literal("Le isole sono: mangrovie, scogliera, vulcano, atollo, faro, cimitero, giungla"));
                                return 0;
                            }
                            Vec3 at = com.naufraghi.world.Islands.get(c.getSource().getServer()).visit(c.getSource().getServer().overworld(), k);
                            if (at == null) {
                                c.getSource().sendFailure(Component.literal("Il posto di quell'isola non è ancora deciso"));
                                return 0;
                            }
                            p.teleportTo(at.x, at.y, at.z);
                            return 1;
                        })))
                .then(Commands.literal("grotta").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Vec3 at = com.naufraghi.world.Islands.get(c.getSource().getServer()).caveMouth(c.getSource().getServer().overworld());
                    if (at == null) {
                        c.getSource().sendFailure(Component.literal("La scogliera non c'è ancora"));
                        return 0;
                    }
                    p.teleportTo(at.x, at.y, at.z);
                    return 1;
                }))
                .then(Commands.literal("gola").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Vec3[] g = com.naufraghi.world.Islands.get(c.getSource().getServer()).gully(c.getSource().getServer().overworld());
                    if (g == null) {
                        c.getSource().sendFailure(Component.literal("La scogliera non c'è ancora"));
                        return 0;
                    }
                    // at the foot, looking up the gully
                    float yaw = (float) (net.minecraft.util.Mth.atan2(g[1].z - g[0].z, g[1].x - g[0].x) * net.minecraft.util.Mth.RAD_TO_DEG) - 90.0F;
                    p.teleportTo(c.getSource().getLevel(), g[0].x, g[0].y, g[0].z, java.util.Set.of(), yaw, -10.0F, false);
                    c.getSource().sendSuccess(() -> Component.literal("Gola: piede " + (int) g[0].x + " " + (int) g[0].y + " " + (int) g[0].z
                            + ", cima " + (int) g[1].x + " " + (int) g[1].y + " " + (int) g[1].z), false);
                    return 1;
                }))
                .then(Commands.literal("carta").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    ItemStack chart = com.naufraghi.world.Islands.chart(c.getSource().getServer().overworld());
                    if (chart.isEmpty()) {
                        c.getSource().sendFailure(Component.literal("La carta nautica non c'è ancora"));
                        return 0;
                    }
                    p.getInventory().placeItemBackInInventory(chart, net.minecraft.util.Prediction.SERVER_ONLY);
                    return 1;
                }))
                .then(Commands.literal("costruisci").executes(c -> {
                    com.naufraghi.world.Islands.get(c.getSource().getServer()).hurry();
                    c.getSource().sendSuccess(() -> Component.literal("Le isole si alzano anche con qualcuno vicino"), false);
                    return 1;
                })));
        root.then(Commands.literal("intro").then(Commands.argument("chi", net.minecraft.commands.arguments.EntityArgument.players()).executes(c -> {
            int n = 0;
            for (ServerPlayer p : net.minecraft.commands.arguments.EntityArgument.getPlayers(c, "chi")) {
                Intros.start(p);
                n++;
            }
            return n;
        })));
        root.then(Commands.literal("ostrica")
                // a giant clam on the sea bed (or the ground) three blocks in front
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    ServerLevel level = c.getSource().getLevel();
                    Vec3 look = p.getLookAngle();
                    net.minecraft.core.BlockPos.MutableBlockPos m = new net.minecraft.core.BlockPos.MutableBlockPos();
                    m.set(p.getX() + look.x * 3.0, p.getY() + 1.0, p.getZ() + look.z * 3.0);
                    while (m.getY() > level.getMinY() + 1 && level.getBlockState(m.below()).getCollisionShape(level, m.below()).isEmpty()) {
                        m.move(0, -1, 0);
                    }
                    com.naufraghi.entity.GiantClam clam = com.naufraghi.raft.ClamSpawner.spawn(level, Vec3.atBottomCenterOf(m), p.getYRot() + 180.0F);
                    return clam != null ? 1 : 0;
                })
                .then(Commands.literal("perla").executes(c -> {
                    int n = 0;
                    for (com.naufraghi.entity.GiantClam clam : c.getSource().getLevel().getEntitiesOfClass(com.naufraghi.entity.GiantClam.class,
                            new net.minecraft.world.phys.AABB(c.getSource().getPosition(), c.getSource().getPosition()).inflate(64.0))) {
                        clam.setPearl(true);
                        n++;
                    }
                    int count = n;
                    c.getSource().sendSuccess(() -> Component.literal("Ostriche con la perla: " + count), false);
                    return n;
                })));
        root.then(Commands.literal("ricci").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            int n = com.naufraghi.raft.ClamSpawner.urchins(c.getSource().getLevel(), p, 6);
            c.getSource().sendSuccess(() -> Component.literal("Ricci di mare: " + n), false);
            return n;
        }));
        root.then(Commands.literal("tempesta")
                // the storm now (five minutes)
                .executes(c -> {
                    Storm.start(c.getSource().getServer().overworld(), Storm.LENGTH);
                    return 1;
                })
                .then(Commands.argument("secondi", IntegerArgumentType.integer(10, 3600)).executes(c -> {
                    Storm.start(c.getSource().getServer().overworld(), IntegerArgumentType.getInteger(c, "secondi") * 20);
                    return 1;
                }))
                .then(Commands.literal("avviso").executes(c -> {
                    Storm.warn(c.getSource().getServer().overworld());
                    return 1;
                }))
                .then(Commands.literal("fine").executes(c -> {
                    Storm.stop(c.getSource().getServer().overworld(), true);
                    return 1;
                }))
                .then(Commands.literal("mattina").executes(c -> {
                    ServerLevel level = c.getSource().getServer().overworld();
                    boolean first = true;
                    for (ServerPlayer p : level.players()) {
                        Storm.morning(level, QuestBook.get(level.getServer()), p, first);
                        first = false;
                    }
                    return 1;
                }))
                .then(Commands.literal("stato").executes(c -> {
                    ServerLevel level = c.getSource().getServer().overworld();
                    QuestBook book = QuestBook.get(level.getServer());
                    c.getSource().sendSuccess(() -> Component.literal("Tempesta: " + (Storm.raging(level) ? "in corso, forza "
                            + String.format(java.util.Locale.ROOT, "%.2f", Storm.strength(level)) + (Storm.gusting(level) ? " (raffica)" : "") + ", ancora "
                            + Storm.left(level) / 20 + " s" : "no") + ", prossima il giorno " + book.stormDay + ", oggi è il giorno " + Days.day(level)
                            + (book.stormWash > 0 ? ", relitti la mattina del giorno " + book.stormWash : "")), false);
                    return 1;
                })));
        root.then(Commands.literal("balena")
                // the whale passes now, in front of who asks
                .executes(c -> whale(c.getSource(), false))
                .then(Commands.literal("piccolo").executes(c -> whale(c.getSource(), true)))
                .then(Commands.literal("qui").then(Commands.argument("distanza", IntegerArgumentType.integer(4, 200))
                        .executes(c -> whaleHere(c.getSource(), IntegerArgumentType.getInteger(c, "distanza"), false))
                        .then(Commands.literal("piccolo").executes(c -> whaleHere(c.getSource(), IntegerArgumentType.getInteger(c, "distanza"), true)))))
                .then(Commands.literal("salto").executes(c -> whaleAct(c.getSource(), com.naufraghi.whale.WhaleMotion.BREACH)))
                .then(Commands.literal("soffio").executes(c -> whaleAct(c.getSource(), com.naufraghi.whale.WhaleMotion.BLOW)))
                .then(Commands.literal("pinna").executes(c -> whaleAct(c.getSource(), com.naufraghi.whale.WhaleMotion.SLAP)))
                .then(Commands.literal("coda").executes(c -> whaleAct(c.getSource(), com.naufraghi.whale.WhaleMotion.FLUKE)))
                .then(Commands.literal("calma").executes(c -> {
                    // for the videos and the tests: it only swims, until told what to do
                    com.naufraghi.entity.Whale w = com.naufraghi.whale.Whales.passing();
                    if (w != null) {
                        w.calm();
                    }
                    c.getSource().sendSuccess(() -> Component.literal(w != null ? "La balena aspetta i tuoi comandi" : "Nessuna balena"), false);
                    return w != null ? 1 : 0;
                }))
                .then(Commands.literal("sali").executes(c -> {
                    com.naufraghi.entity.Whale w = com.naufraghi.whale.Whales.passing();
                    boolean ok = w != null && w.grab(c.getSource().getPlayerOrException(), true);
                    c.getSource().sendSuccess(() -> Component.literal(ok ? "Sei in groppa alla balena" : "Non ora (nessuna balena, o non è a galla)"), false);
                    return ok ? 1 : 0;
                }))
                .then(Commands.literal("via").executes(c -> {
                    com.naufraghi.entity.Whale w = com.naufraghi.whale.Whales.passing();
                    if (w != null) {
                        w.leave();
                    }
                    c.getSource().sendSuccess(() -> Component.literal(w != null ? "La balena se ne va" : "Nessuna balena"), false);
                    return w != null ? 1 : 0;
                }))
                .then(Commands.literal("stato").executes(c -> {
                    QuestBook book = QuestBook.get(c.getSource().getServer());
                    com.naufraghi.entity.Whale w = com.naufraghi.whale.Whales.passing();
                    String now = w == null ? "nessuna" : String.format(java.util.Locale.ROOT, "atto %d da %d tick, a %.0f %.0f %.0f, fatti %.0f blocchi su %.0f, in groppa %d%s",
                            w.act(), (long) w.actAge(0.0F), w.getX(), w.getY(), w.getZ(), w.travelled, w.total, w.getPassengers().size(),
                            w.calf() != null ? ", col piccolo" : "");
                    c.getSource().sendSuccess(() -> Component.literal("Balena: " + now + "; prossima il giorno " + book.whaleDay + " alle " + book.whaleTime
                            + ", viste " + book.whalesSeen), false);
                    return 1;
                })));
        root.then(Commands.literal("tartarughe")
                // a nest near who asks, and the eggs open at once
                .executes(c -> turtles(c.getSource(), true))
                // only the nest, as the turtle leaves it in the morning
                .then(Commands.literal("nido").executes(c -> turtles(c.getSource(), false)))
                .then(Commands.literal("stato").executes(c -> {
                    String s = com.naufraghi.turtle.Hatching.status(c.getSource().getLevel());
                    c.getSource().sendSuccess(() -> Component.literal(s), false);
                    return 1;
                })));
        root.then(Commands.literal("tabellone").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            Vec3 look = p.getLookAngle();
            Vec3 at = p.position().add(look.x * 3.0, 0, look.z * 3.0);
            float yaw = Math.round((p.getYRot() + 180.0F) / 90.0F) * 90.0F;
            return Structures.create("board", c.getSource().getLevel(), new Vec3(Math.floor(at.x) + 0.5, p.getY(), Math.floor(at.z) + 0.5), yaw) != null ? 1 : 0;
        }));
    }

    private static int turtles(CommandSourceStack source, boolean open) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.core.BlockPos nest = com.naufraghi.turtle.Hatching.force(source.getLevel(), source.getPlayerOrException(), open);
        source.sendSuccess(() -> Component.literal(nest == null ? "Niente nido (una schiusa è già in corso, o qui vicino non c'è sabbia a pochi passi dal mare)"
                : (open ? "Il nido si schiude a " : "Un nido a ") + nest.toShortString()), false);
        return nest != null ? 1 : 0;
    }

    private static int whale(CommandSourceStack source, boolean calf) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerLevel level = source.getLevel();
        boolean ok = com.naufraghi.whale.Whales.start(level, QuestBook.get(level.getServer()), calf, source.getPlayerOrException());
        source.sendSuccess(() -> Component.literal(ok ? "Una balena passa al largo" : "C'è già una balena, o qui davanti non c'è abbastanza mare aperto"), false);
        return ok ? 1 : 0;
    }

    private static int whaleHere(CommandSourceStack source, int distance, boolean calf) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerLevel level = source.getLevel();
        boolean ok = com.naufraghi.whale.Whales.startHere(level, QuestBook.get(level.getServer()), source.getPlayerOrException(), distance, calf);
        source.sendSuccess(() -> Component.literal(ok ? "Una balena passa a " + distance + " blocchi" : "C'è già una balena"), false);
        return ok ? 1 : 0;
    }

    private static int whaleAct(CommandSourceStack source, int act) {
        com.naufraghi.entity.Whale w = com.naufraghi.whale.Whales.passing();
        boolean ok = w != null && w.perform(act);
        source.sendSuccess(() -> Component.literal(ok ? "Fatto" : "Non ora (nessuna balena, o non sta nuotando a galla)"), false);
        return ok ? 1 : 0;
    }

    private static final String[] WRECK_SPOTS = {"falla", "chiave", "maniglia", "porta", "cabina", "pompa", "baule", "carta", "piede", "timone", "radio",
            "caldaia", "elica", "telegrafo", "prua"};

    /** For the tests: next to one of the wreck's special places, looking at it. */
    private static int wreckSpot(CommandSourceStack source, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        ServerLevel level = source.getServer().overworld();
        int[] t = switch (name) {
            case "falla" -> com.naufraghi.wreck.WreckLayout.BREACH[0];
            case "chiave" -> com.naufraghi.wreck.WreckLayout.KEY_LOCKER[0];
            case "maniglia" -> com.naufraghi.wreck.WreckLayout.HANDLE_LOCKER[0];
            case "porta" -> com.naufraghi.wreck.WreckLayout.BREAK_DOOR[0];
            case "cabina" -> com.naufraghi.wreck.WreckLayout.CABIN_DOOR[0];
            case "pompa" -> com.naufraghi.wreck.WreckLayout.PUMP[0];
            case "baule" -> com.naufraghi.wreck.WreckLayout.CAPTAIN_CHEST[0];
            case "carta" -> com.naufraghi.wreck.WreckLayout.CHART_FRAME[0];
            case "piede" -> com.naufraghi.wreck.WreckLayout.CROWBAR_FRAME[0];
            case "timone" -> com.naufraghi.wreck.WreckLayout.WHEEL[0];
            case "radio" -> com.naufraghi.wreck.WreckLayout.RADIO[0];
            // 2.1: the boiler's middle fire door, the propeller, the telegraph, the deck at the bow (for the kegs)
            case "caldaia" -> com.naufraghi.escape.Engine.FIRE_DOORS[1];
            case "elica" -> new int[]{com.naufraghi.escape.Engine.BLADE[0], com.naufraghi.escape.Engine.BLADE[1], com.naufraghi.wreck.WreckLayout.CENTRE_Z};
            case "telegrafo" -> com.naufraghi.escape.Engine.TELEGRAPH;
            case "prua" -> new int[]{com.naufraghi.wreck.WreckLayout.STEM_X - 4, com.naufraghi.wreck.WreckLayout.DECK, com.naufraghi.wreck.WreckLayout.CENTRE_Z};
            default -> {
                // a hole of the bow by its number (falla0..falla5)
                if (name.startsWith("falla")) {
                    try {
                        int i = Integer.parseInt(name.substring(5));
                        yield i >= 0 && i < com.naufraghi.wreck.WreckLayout.BREACH.length ? com.naufraghi.wreck.WreckLayout.BREACH[i] : null;
                    } catch (NumberFormatException e) {
                        yield null;
                    }
                }
                yield null;
            }
        };
        if (t == null) {
            source.sendFailure(Component.literal("Posti: " + String.join(", ", WRECK_SPOTS) + ", falla0..falla5"));
            return 0;
        }
        if (name.equals("prua") && com.naufraghi.wreck.WreckData.get(source.getServer()).placed) {
            // in the forecastle, facing the stem and looking down at the floor in front (a keg goes there, not under the feet)
            com.naufraghi.wreck.WreckData wd = com.naufraghi.wreck.WreckData.get(source.getServer());
            net.minecraft.world.phys.Vec3 bow = com.naufraghi.wreck.WreckMask.toWorld(wd.origin(), wd.rot(),
                    com.naufraghi.wreck.WreckLayout.STEM_X - 5 + 0.5, com.naufraghi.wreck.WreckLayout.DECK + 1, com.naufraghi.wreck.WreckLayout.CENTRE_Z + 0.5);
            float yaw = com.naufraghi.wreck.WreckMask.toWorld(wd.rot(), net.minecraft.core.Direction.EAST).toYRot();
            p.teleportTo(level, bow.x, bow.y, bow.z, java.util.Set.of(), yaw, 50.0F, false);
            source.sendSuccess(() -> Component.literal("Relitto prua: " + (int) Math.floor(bow.x) + " " + (int) bow.y + " " + (int) Math.floor(bow.z)), false);
            return 1;
        }
        double[] at = com.naufraghi.wreck.Wreck.standNear(level, t);
        if (at == null) {
            source.sendFailure(Component.literal(com.naufraghi.wreck.WreckData.get(source.getServer()).placed ? "Nessun posto libero vicino a " + name
                    : "Non c'è nessun relitto"));
            return 0;
        }
        p.teleportTo(level, at[0], at[1], at[2], java.util.Set.of(), (float) at[3], (float) at[4], false);
        net.minecraft.core.BlockPos look = com.naufraghi.wreck.Wreck.view(level).world(t);
        source.sendSuccess(() -> Component.literal("Relitto " + name + ": " + (int) Math.floor(at[0]) + " " + (int) at[1] + " " + (int) Math.floor(at[2])
                + "; guarda: " + look.getX() + " " + look.getY() + " " + look.getZ() + ";" + com.naufraghi.wreck.Wreck.aimText(at)), false);
        return 1;
    }

    private static int tobia(CommandSourceStack source, boolean again) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerLevel level = source.getLevel();
        ServerPlayer p = source.getPlayerOrException();
        QuestBook book = QuestBook.get(level.getServer());
        if (again) {
            for (com.naufraghi.entity.Board b : level.getEntitiesOfClass(com.naufraghi.entity.Board.class, p.getBoundingBox().inflate(96.0))) {
                b.discard();
            }
            Tobia old = Tobia.find(level);
            if (old != null) {
                old.discard();
            }
            book.met = false;
            book.setCamp(null, 0.0F);
        }
        Tobia t = Tobia.summon(level, book, p);
        boolean ok = t != null;
        source.sendSuccess(() -> Component.literal(ok ? "Tobia arriva" : "Non c'è posto per Tobia qui vicino"), false);
        return ok ? 1 : 0;
    }
}
