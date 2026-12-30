package com.vincoli.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.vincoli.config.Settings;
import com.vincoli.game.Match;
import com.vincoli.game.MatchData;
import com.vincoli.game.Member;
import com.vincoli.guide.Guide;
import com.vincoli.vincolo.Vincolo;
import com.vincoli.world.WorldCommand;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * /vincoli: "avvia ruoli" (or "avvia caso") before recording and "ferma" at the end are enough; the rest is for setting up
 * and for the tests. Everybody can ask how it is going.
 */
public final class VincoliCommand {
    private VincoliCommand() {
    }

    private static final SuggestionProvider<CommandSourceStack> ALL = (c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Vincolo.values()).map(v -> v.id), b);
    private static final SuggestionProvider<CommandSourceStack> ALL_OR = (c, b) ->
            SharedSuggestionProvider.suggest(Stream.concat(Stream.of("tutti"), Arrays.stream(Vincolo.values()).map(v -> v.id)), b);

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> mode(String name, boolean jobs) {
        return Commands.literal(name).executes(c -> start(c.getSource(), jobs, -1.0))
                .then(Commands.argument("minuti", DoubleArgumentType.doubleArg(0.0, 1440.0)).executes(c -> start(c.getSource(), jobs, DoubleArgumentType.getDouble(c, "minuti"))));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("vincoli")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("stato").executes(c -> status(c.getSource())))
                .then(op("avvia").executes(c -> start(c.getSource(), true, -1.0)).then(mode("ruoli", true)).then(mode("caso", false)))
                .then(op("ferma").executes(c -> reply(c.getSource(), Match.stop(c.getSource().getServer()), "Tutto finito: siete di nuovo normali.")))
                .then(op("dai").then(Commands.argument("giocatori", EntityArgument.players())
                        .then(Commands.argument("vincolo", StringArgumentType.word()).suggests(ALL)
                                .executes(c -> give(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), StringArgumentType.getString(c, "vincolo"))))))
                .then(op("togli").then(Commands.argument("giocatori", EntityArgument.players())
                        .then(Commands.argument("vincolo", StringArgumentType.word()).suggests(ALL_OR)
                                .executes(c -> take(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), StringArgumentType.getString(c, "vincolo"))))))
                .then(op("cambio").executes(c -> reply(c.getSource(), Match.change(c.getSource().getServer(), MatchData.get(c.getSource().getServer())), "Si cambia!")))
                .then(op("pausa").executes(c -> reply(c.getSource(), Match.pause(c.getSource().getServer(), true), "In pausa: potete fare tutto finché non scrivi /vincoli riprendi.")))
                .then(op("riprendi").executes(c -> reply(c.getSource(), Match.pause(c.getSource().getServer(), false), "Si riparte.")))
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

    private static int reply(CommandSourceStack source, String error, String done) {
        if (error != null) {
            source.sendFailure(Component.literal(error));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(done).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int start(CommandSourceStack source, boolean jobs, double minutes) {
        MinecraftServer server = source.getServer();
        String error = Match.start(server, source.getPlayer(), jobs, minutes);
        MatchData d = MatchData.get(server);
        int n = d.members.size();
        int every = error == null ? Match.changeEvery(d) : 0;
        return reply(source, error, "Si parte in " + n + (jobs ? ": ognuno sa fare una cosa sola" : ": un vincolo a caso per uno")
                + (every > 0 ? ", e si cambia ogni " + Match.clock(every) + " minuti." : "."));
    }

    private static Vincolo find(CommandSourceStack source, String name) {
        Vincolo v = Vincolo.byId(name);
        if (v == null) {
            source.sendFailure(Component.literal("Non c'è un vincolo '" + name + "'. Ci sono: " + String.join(", ", Arrays.stream(Vincolo.values()).map(o -> o.id).toList()) + "."));
        }
        return v;
    }

    private static int give(CommandSourceStack source, Collection<ServerPlayer> players, String name) {
        Vincolo v = find(source, name);
        if (v == null) {
            return 0;
        }
        int n = 0;
        for (ServerPlayer p : List.copyOf(players)) {
            n += reply(source, Match.give(source.getServer(), p, v), p.getGameProfile().name() + ": " + Match.has(MatchData.get(source.getServer()), p.getUUID()) + ".");
        }
        if (n > 0 && v == Vincolo.LEGATI && MatchData.get(source.getServer()).ties.isEmpty()) {
            source.sendSuccess(() -> Component.literal("Per la corda serve un secondo giocatore: dai \"legati\" anche a lui.").withStyle(ChatFormatting.GOLD), false);
        }
        return n;
    }

    private static int take(CommandSourceStack source, Collection<ServerPlayer> players, String name) {
        boolean all = name.equalsIgnoreCase("tutti");
        Vincolo v = all ? null : find(source, name);
        if (!all && v == null) {
            return 0;
        }
        int n = 0;
        for (ServerPlayer p : List.copyOf(players)) {
            String error = Match.take(source.getServer(), p, all ? -1 : v.bit());
            n += reply(source, error, p.getGameProfile().name() + ": " + Match.has(MatchData.get(source.getServer()), p.getUUID()) + ".");
        }
        return n;
    }

    private static int step(CommandSourceStack source, int n, boolean relative) {
        MinecraftServer server = source.getServer();
        if (MatchData.get(server).phase == MatchData.Phase.IDLE) {
            return reply(source, "La guida si vede solo a partita iniziata (/vincoli avvia ruoli).", "");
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
        return afterReload(source, "File rimesso com'era (il tuo è in vincoli.json.vecchio).");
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
        int every = Match.changeEvery(d);
        String text = switch (d.phase) {
            case IDLE -> d.hand.isEmpty() ? "Vincoli: nessuna partita (per cominciare: /vincoli avvia ruoli)." : "Vincoli: nessuna partita, ma qualcuno ha dei vincoli dati a mano.";
            case DEAL -> "Vincoli: si danno le carte.";
            case RUNNING -> "Vincoli: in partita da " + Match.clock(d.elapsed) + (d.paused ? " (in pausa)" : "") + (every > 0 ? ", prossimo cambio tra " + Match.clock(d.next) : "") + ".";
            case FINISHED -> "Vincoli: drago battuto in " + Match.clock(d.elapsed) + " (per chiudere: /vincoli ferma).";
        };
        source.sendSuccess(() -> Component.literal(text), false);
        if (d.phase == MatchData.Phase.DEAL) {
            return 1;
        }
        for (Member m : d.members) {
            source.sendSuccess(() -> line(m.name, d.mask(m.id)).append(Component.literal(" · " + m.total() + " lavori, " + m.denied + " volte \"non puoi\", " + m.deaths
                    + (m.deaths == 1 ? " morte" : " morti")).withStyle(ChatFormatting.GRAY)), false);
        }
        for (ServerPlayer p : source.getServer().getPlayerList().getPlayers()) {
            if (d.member(p.getUUID()) == null && d.mask(p.getUUID()) != 0) {
                source.sendSuccess(() -> line(p.getGameProfile().name(), d.mask(p.getUUID())), false);
            }
        }
        return 1;
    }

    private static MutableComponent line(String name, int mask) {
        MutableComponent c = Component.literal(" ").append(Vincolo.glyphs(mask)).append(" ").append(Component.literal(name + ": ").withStyle(ChatFormatting.WHITE));
        boolean first = true;
        for (Vincolo v : Vincolo.list(mask)) {
            c.append(first ? Component.empty() : Component.literal(" + ").withStyle(ChatFormatting.GRAY)).append(v.title());
            first = false;
        }
        return mask == 0 ? c.append(Component.literal("libero").withStyle(ChatFormatting.GRAY)) : c;
    }
}
