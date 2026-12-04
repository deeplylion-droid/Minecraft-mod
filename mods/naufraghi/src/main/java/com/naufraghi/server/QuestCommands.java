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

    private static int story(CommandSourceStack source, int which) {
        Tobia t = Tobia.find(source.getLevel());
        if (t == null) {
            source.sendFailure(Component.literal("Tobia non c'è"));
            return 0;
        }
        QuestBook book = QuestBook.get(source.getServer());
        if (which > 0) {
            book.stories = which - 1;
        }
        book.storyDay = -1;
        book.setDirty();
        Quests.sync(source.getServer());
        t.tellStory();
        int next = Math.floorMod(book.stories, com.naufraghi.quest.Stories.COUNT) + 1;
        source.sendSuccess(() -> Component.literal("Tobia racconta la storia " + next + " appena c'è un fuoco acceso con qualcuno vicino"), false);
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
                    t.say(StringArgumentType.getString(c, "chiave"), 100, Tobia.TALK);
                    return 1;
                })))
                // his next story (or the one asked for) as soon as there is a fire near the board with somebody beside it
                .then(Commands.literal("storia").executes(c -> story(c.getSource(), 0))
                        .then(Commands.argument("quale", IntegerArgumentType.integer(1, com.naufraghi.quest.Stories.COUNT))
                                .executes(c -> story(c.getSource(), IntegerArgumentType.getInteger(c, "quale")))))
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
                        t.say(ch != null ? "naufraghi.tobia.ask." + ch.id() : "naufraghi.tobia.ask.none", 130, Tobia.TALK);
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
                .then(Commands.literal("ancora").executes(c -> {
                    // rescued or not, the ships pass again
                    QuestBook book = QuestBook.get(c.getSource().getServer());
                    book.rescued = false;
                    book.shipDay = 0;
                    book.setDirty();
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
