package com.chiride.server;

import com.chiride.config.Settings;
import com.chiride.game.Match;
import com.chiride.game.MatchData;
import com.chiride.game.Member;
import com.chiride.game.Temptation;
import com.chiride.game.Temptations;
import com.chiride.game.Trial;
import com.chiride.game.Var;
import com.chiride.guide.Guide;
import com.chiride.voice.Severity;
import com.chiride.voice.Voices;
import com.chiride.world.WorldCommand;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.util.Collection;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * /risate: "prova" and "avvia" before recording and "ferma" at the end are enough; the rest is for setting up, for mending a
 * mistake and for the tests. Everybody can ask how it is going.
 */
public final class RisateCommand {
    private RisateCommand() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> tempt = op("tentazione")
                .executes(c -> tempt(c.getSource(), null))
                .then(Commands.literal("basta").executes(c -> {
                    Temptations.end(c.getSource().getServer(), MatchData.get(c.getSource().getServer()), true);
                    return reply(c.getSource(), null, "Tentazione finita.");
                }));
        for (Temptation t : Temptation.values()) {
            tempt.then(Commands.literal(t.id).executes(c -> tempt(c.getSource(), t)));
        }
        LiteralArgumentBuilder<CommandSourceStack> severity = op("severita").executes(c -> status(c.getSource()));
        for (Severity s : Severity.values()) {
            severity.then(Commands.literal(s.id).executes(c -> severity(c.getSource(), s))
                    .then(Commands.argument("giocatore", EntityArgument.player()).executes(c -> severity(c.getSource(), s, EntityArgument.getPlayer(c, "giocatore")))));
        }
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("risate")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("stato").executes(c -> status(c.getSource())))
                .then(op("prova").executes(c -> reply(c.getSource(), Trial.start(c.getSource().getServer(), c.getSource().getPlayer()),
                        "Prova per " + Trial.SECONDS + " secondi: parlate, poi ridete. Non costa niente.")))
                .then(op("avvia").executes(c -> reply(c.getSource(), Match.start(c.getSource().getServer(), c.getSource().getPlayer()),
                        "Si comincia: chi ride perde un cuore. " + (Voices.hears() ? "Vi ascolto tutti." : "Simple Voice Chat non c'è: si può solo accusare con Z."))))
                .then(op("ferma").executes(c -> reply(c.getSource(), Match.stop(c.getSource().getServer()), "Partita finita: potete ridere.")))
                .then(op("pausa").executes(c -> reply(c.getSource(), Match.pause(c.getSource().getServer(), true), "In pausa: si può ridere, finché non scrivi /risate riprendi.")))
                .then(op("riprendi").executes(c -> reply(c.getSource(), Match.pause(c.getSource().getServer(), false), "Si riparte: seri!")))
                .then(severity)
                .then(tempt)
                .then(op("cuori").then(Commands.argument("giocatori", EntityArgument.players()).then(Commands.argument("quanti", IntegerArgumentType.integer(0, 20)).executes(RisateCommand::hearts))))
                .then(op("perdona").then(Commands.argument("giocatore", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "giocatore");
                    Member m = MatchData.get(c.getSource().getServer()).member(p.getUUID());
                    if (Var.pardon(c.getSource().getServer(), p.getUUID())) {
                        return reply(c.getSource(), null, p.getGameProfile().name() + " non aveva riso: cuore ridato.");
                    }
                    return reply(c.getSource(), Match.setHearts(c.getSource().getServer(), p, m == null ? 1 : m.hearts + 1), "Un cuore ridato a " + p.getGameProfile().name() + ".");
                })))
                .then(op("condanna").then(Commands.argument("giocatore", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "giocatore");
                    return reply(c.getSource(), Match.condemn(c.getSource().getServer(), p), p.getGameProfile().name() + " ha riso.");
                })))
                .then(op("ricarica").executes(c -> reload(c.getSource())))
                .then(op("ripristina").executes(c -> restore(c.getSource())))
                .then(op("tappa")
                        .then(Commands.literal("avanti").executes(c -> step(c.getSource(), 1, true)))
                        .then(Commands.literal("indietro").executes(c -> step(c.getSource(), -1, true)))
                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, 12))
                                .executes(c -> step(c.getSource(), IntegerArgumentType.getInteger(c, "numero") - 1, false))));
        WorldCommand.add(root);
        dispatcher.register(root);
    }

    private static int reply(CommandSourceStack source, @Nullable String error, String done) {
        if (error != null) {
            source.sendFailure(Component.literal(error));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(done).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int tempt(CommandSourceStack source, @Nullable Temptation which) {
        MinecraftServer server = source.getServer();
        MatchData d = MatchData.get(server);
        if (!d.running()) {
            return reply(source, "Le tentazioni arrivano a partita iniziata (/risate avvia).", "");
        }
        Temptation t = which != null ? which : Temptation.values()[(int) (Math.random() * Temptation.values().length)];
        if (t.voice && !Voices.present()) {
            return reply(source, "Senza Simple Voice Chat «" + t.id + "» non si può fare.", "");
        }
        Temptations.start(server, d, t, null);
        return reply(source, null, "Tentazione: " + t.id + ".");
    }

    private static int severity(CommandSourceStack source, Severity s) {
        try {
            boolean ok = Settings.saveSeverity(s);
            Match.syncSoon();
            return reply(source, ok ? null : "Nel file chiride.json non trovo la voce \"severita\".", "Severità: " + s.id + " (salvata in chiride.json).");
        } catch (IOException e) {
            return reply(source, "Non riesco a scrivere il file: " + e.getMessage(), "");
        }
    }

    private static int severity(CommandSourceStack source, Severity s, ServerPlayer p) {
        MatchData d = MatchData.get(source.getServer());
        Member m = d.member(p.getUUID());
        if (m == null) {
            return reply(source, "La severità di un giocatore si cambia a partita iniziata (/risate avvia).", "");
        }
        m.severity = s;
        d.changed();
        return reply(source, null, "Con " + p.getGameProfile().name() + " da adesso sono " + s.id + ".");
    }

    private static int hearts(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Collection<ServerPlayer> who = EntityArgument.getPlayers(c, "giocatori");
        int n = IntegerArgumentType.getInteger(c, "quanti");
        int done = 0;
        for (ServerPlayer p : who) {
            done += reply(c.getSource(), Match.setHearts(c.getSource().getServer(), p, n), p.getGameProfile().name() + ": " + n + (n == 1 ? " cuore." : " cuori."));
        }
        return done;
    }

    private static int step(CommandSourceStack source, int n, boolean relative) {
        MinecraftServer server = source.getServer();
        if (MatchData.get(server).phase == MatchData.Phase.IDLE) {
            return reply(source, "La guida si vede solo a partita iniziata (/risate avvia).", "");
        }
        int index = relative ? Guide.journey(server).current(Guide.route(server)) + n : n;
        Guide.setCurrent(server, index);
        return reply(source, null, "Tappa " + (Guide.journey(server).current(Guide.route(server)) + 1) + ".");
    }

    private static int reload(CommandSourceStack source) {
        Settings.load();
        Match.settingsChanged(source.getServer());
        return afterReload(source, "File riletto.");
    }

    private static int restore(CommandSourceStack source) {
        try {
            Settings.restore();
        } catch (IOException e) {
            return reply(source, "Non riesco a scrivere il file: " + e.getMessage(), "");
        }
        Match.settingsChanged(source.getServer());
        return afterReload(source, "File rimesso com'era (il tuo è in chiride.json.vecchio).");
    }

    private static int afterReload(CommandSourceStack source, String done) {
        source.sendSuccess(() -> Component.literal(done).withStyle(ChatFormatting.GREEN), false);
        for (String p : Settings.get().problems) {
            source.sendSuccess(() -> Component.literal("⚠ " + p).withStyle(ChatFormatting.GOLD), false);
        }
        return 1;
    }

    private static int status(CommandSourceStack source) {
        MatchData d = MatchData.get(source.getServer());
        String text = switch (d.phase) {
            case IDLE -> "Chi Ride Perde: nessuna partita (per cominciare: /risate avvia; prima, per vedere se vi sento: /risate prova).";
            case OPENING -> "Chi Ride Perde: silenzio in sala.";
            case RUNNING -> "Chi Ride Perde: si gioca da " + Match.clock(d.elapsed) + (d.paused ? " (in pausa)" : "") + ", severità " + Settings.get().severity.id + ".";
            case FINISHED -> "Chi Ride Perde: finita in " + Match.clock(d.elapsed) + " (per chiudere: /risate ferma).";
        };
        source.sendSuccess(() -> Component.literal(text), false);
        for (Member m : Match.ranking(d)) {
            String how = m.out ? "fuori dopo " + Match.clock(m.outAt) : m.hearts + (m.hearts == 1 ? " cuore" : " cuori");
            source.sendSuccess(() -> Component.literal(" ♥ " + m.name + ": " + how + ", " + m.laughs + (m.laughs == 1 ? " risata" : " risate")
                    + (m.forgiven > 0 ? " (" + m.forgiven + " perdonate)" : "") + (m.severity != null ? ", severità " + m.severity.id : "")).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }
}
