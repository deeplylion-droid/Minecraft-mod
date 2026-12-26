package com.ondate.server;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.ondate.abyss.Abyss;
import com.ondate.abyss.AbyssData;
import com.ondate.scenario.Scenario;
import com.ondate.scenario.Scenarios;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** /ondate abisso: the house that sinks. One command before the video ({@code prepara}), one after ({@code ferma}); the others for the tests. */
final class AbyssCommand {
    private AbyssCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return OndateCommand.op("abisso")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("prepara")
                        .executes(c -> prepare(c.getSource(), -1))
                        .then(Commands.argument("minuti", IntegerArgumentType.integer(0, 120))
                                .executes(c -> prepare(c.getSource(), IntegerArgumentType.getInteger(c, "minuti")))))
                .then(Commands.literal("ferma").executes(c -> only(c.getSource(), Abyss.stop(c.getSource().getServer(), null), "Partita fermata: si torna in superficie.")))
                .then(Commands.literal("tappa").executes(c -> only(c.getSource(), Abyss.next(c.getSource().getServer()), "Avanti.")))
                .then(Commands.literal("boss").executes(c -> only(c.getSource(), Abyss.boss(c.getSource().getServer()), "Si scende dal boss.")))
                .then(Commands.literal("pausa").executes(c -> only(c.getSource(), Abyss.pause(c.getSource().getServer(), true), "In pausa.")))
                .then(Commands.literal("riprendi").executes(c -> only(c.getSource(), Abyss.pause(c.getSource().getServer(), false), "Si riparte.")))
                .then(Commands.literal("vai").then(Commands.argument("tappa", IntegerArgumentType.integer(1, 99))
                        .executes(c -> only(c.getSource(), Abyss.jump(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "tappa")),
                                "Si va alla tappa " + IntegerArgumentType.getInteger(c, "tappa") + "."))))
                .then(Commands.literal("tempo").then(Commands.argument("secondi", IntegerArgumentType.integer(-7200, 7200))
                        .executes(c -> only(c.getSource(), Abyss.addTime(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "secondi")), "Tempo cambiato."))))
                .then(Commands.literal("smonta").executes(c -> only(c.getSource(), Abyss.remove(c.getSource().getServer(), c.getSource().getLevel(), c.getSource().getPosition()),
                        "Piattaforma tolta: il terreno è di nuovo com'era.")))
                .then(Commands.literal("stato").executes(c -> status(c.getSource())))
                .then(Commands.literal("incrina").executes(c -> only(c.getSource(), Abyss.crackNow(c.getSource().getServer(), 3, false), "Crepe!"))
                        .then(Commands.argument("quanti", IntegerArgumentType.integer(1, 200))
                                .executes(c -> only(c.getSource(), Abyss.crackNow(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "quanti"), false), "Crepe!"))))
                .then(Commands.literal("rompi").executes(c -> only(c.getSource(), Abyss.crackNow(c.getSource().getServer(), 1, true), "Un vetro ha ceduto."))
                        .then(Commands.argument("quanti", IntegerArgumentType.integer(1, 200))
                                .executes(c -> only(c.getSource(), Abyss.crackNow(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "quanti"), true), "Vetri rotti."))))
                .then(Commands.literal("aria").then(Commands.argument("secondi", IntegerArgumentType.integer(0, 7200))
                        .executes(c -> only(c.getSource(), Abyss.setAir(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "secondi")), "Aria cambiata."))));
    }

    private static int only(CommandSourceStack source, String error, String done) {
        return OndateCommand.reply(source, error, done);
    }

    private static int prepare(CommandSourceStack source, int minutes) {
        MinecraftServer server = source.getServer();
        // the abyss scenario that was chosen, or the first there is (the one of the mod, if it is still there)
        Scenario sc = Director.scenario(server);
        if (sc == null || sc.abyss() == null) {
            sc = Scenarios.get("abisso");
        }
        if (sc == null || sc.abyss() == null) {
            for (Scenario s : Scenarios.all()) {
                if (s.abyss() != null) {
                    sc = s;
                    break;
                }
            }
        }
        if (sc == null || sc.abyss() == null) {
            source.sendFailure(Component.literal("In config/ondate/ non c'è nessuno scenario con \"tipo\": \"abisso\". Per riavere quello della mod: /ondate ripristina abisso"));
            return 0;
        }
        int m = minutes < 0 ? sc.prepMinutes() : minutes;
        ServerPlayer by = source.getPlayer();
        String error = com.ondate.game.Game.prepare(server, by, source.getLevel(), source.getPosition(), m, sc.id());
        if (error == null) {
            OndateCommand.equip(server, by);
        }
        return OndateCommand.reply(source, error, "Costruite la casa sulla piattaforma: tra " + m + (m == 1 ? " minuto" : " minuti") + " si scende.");
    }

    static int status(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        AbyssData d = AbyssData.get(server);
        if (!d.phase.running()) {
            source.sendSuccess(() -> Component.literal("Abisso: nessuna partita. Si comincia con /ondate abisso prepara <minuti>."), false);
            return 1;
        }
        String line = Abyss.describe(server);
        source.sendSuccess(() -> Component.literal(line), false);
        if (com.ondate.Ondate.DEBUG) {
            com.ondate.Ondate.LOG.info("[abyss] {}", Abyss.status(server));
        }
        return 1;
    }
}
