package com.elementi.server;

import com.elementi.config.Settings;
import com.elementi.element.Element;
import com.elementi.game.Match;
import com.elementi.game.MatchData;
import com.elementi.game.Member;
import com.elementi.guide.Guide;
import com.elementi.power.Powers;
import com.elementi.rule.Relics;
import com.elementi.world.WorldCommand;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * /elementi: "avvia" before recording and "ferma" at the end are enough ("dai" before "avvia" to choose who is what, "ruota"
 * for the episode where they are swapped); the rest is for setting up and for the tests. Everybody can ask how it is going.
 */
public final class ElementiCommand {
    private ElementiCommand() {
    }

    private static final SuggestionProvider<CommandSourceStack> ELEMENTS = (c, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Element.values()).map(e -> e == Element.PUZZA ? "gas" : e.id), b);
    private static final SuggestionProvider<CommandSourceStack> BASE = (c, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Element.values()).filter(Element::base).map(e -> e.id), b);

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("elementi")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("stato").executes(c -> status(c.getSource())))
                .then(op("avvia").executes(c -> start(c.getSource())))
                .then(op("ferma").executes(c -> reply(c.getSource(), Match.stop(c.getSource().getServer()), "Partita chiusa: niente più elementi.")))
                .then(op("dai").then(Commands.argument("giocatore", EntityArgument.player())
                        .then(Commands.argument("elemento", StringArgumentType.word()).suggests(ELEMENTS)
                                .executes(c -> give(c.getSource(), EntityArgument.getPlayer(c, "giocatore"), StringArgumentType.getString(c, "elemento"))))))
                .then(op("ruota")
                        .executes(c -> reply(c.getSource(), Match.swap(c.getSource().getServer(), MatchData.get(c.getSource().getServer())), "Si scambiano gli elementi."))
                        .then(Commands.argument("minuti", DoubleArgumentType.doubleArg(0.0, 1440.0))
                                .executes(c -> rotate(c.getSource(), DoubleArgumentType.getDouble(c, "minuti")))))
                .then(op("pausa").executes(c -> reply(c.getSource(), Match.pause(c.getSource().getServer(), true), "In pausa: niente poteri e niente prezzi finché non scrivi /elementi riprendi.")))
                .then(op("riprendi").executes(c -> reply(c.getSource(), Match.pause(c.getSource().getServer(), false), "Si riparte.")))
                .then(op("reliquia")
                        .then(Commands.argument("elemento", StringArgumentType.word()).suggests(BASE)
                                .executes(c -> relic(c.getSource(), c.getSource().getPlayer(), StringArgumentType.getString(c, "elemento")))
                                .then(Commands.argument("giocatore", EntityArgument.player())
                                        .executes(c -> relic(c.getSource(), EntityArgument.getPlayer(c, "giocatore"), StringArgumentType.getString(c, "elemento"))))))
                .then(op("ricariche").executes(c -> recharge(c.getSource())))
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

    private static int start(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        String error = Match.start(server, source.getPlayer());
        int n = MatchData.get(server).members.size();
        return reply(source, error, "Si parte: " + n + (n == 1 ? " giocatore." : " giocatori."));
    }

    private static int give(CommandSourceStack source, ServerPlayer p, String name) {
        Element e = Element.byId(name);
        if (e == null) {
            return reply(source, "Non c'è un elemento '" + name + "'. Ci sono: fuoco, acqua, terra, aria, fulmine, gas.", "");
        }
        boolean playing = MatchData.get(source.getServer()).playing();
        return reply(source, Match.give(source.getServer(), p, e), p.getGameProfile().name() + (playing ? " adesso è " : " sarà ") + (e == Element.PUZZA ? "gas" : e.id)
                + (playing ? "." : " (si parte con /elementi avvia)."));
    }

    private static int rotate(CommandSourceStack source, double minutes) {
        String text = minutes <= 0.0 ? "Gli elementi non si scambiano più." : "Gli elementi si scambiano ogni " + number(minutes) + (minutes == 1.0 ? " minuto." : " minuti.");
        return reply(source, Match.rotate(source.getServer(), minutes), text);
    }

    private static String number(double v) {
        return v == Math.rint(v) ? String.valueOf((int) v) : String.format(Locale.ITALY, "%.1f", v);
    }

    private static int relic(CommandSourceStack source, ServerPlayer p, String name) {
        Element e = Element.byId(name);
        if (e == null || !e.base() || p == null) {
            return reply(source, "Le reliquie sono quattro: fuoco, acqua, terra, aria (/elementi reliquia <elemento> [giocatore]).", "");
        }
        Relics.give(p, e);
        return reply(source, null, "Reliquia data a " + p.getGameProfile().name() + ".");
    }

    private static int recharge(CommandSourceStack source) {
        for (ServerPlayer p : source.getServer().getPlayerList().getPlayers()) {
            Powers.ready(p);
        }
        return reply(source, null, "Poteri pronti per tutti.");
    }

    private static int step(CommandSourceStack source, int n, boolean relative) {
        MinecraftServer server = source.getServer();
        if (MatchData.get(server).phase == MatchData.Phase.IDLE) {
            return reply(source, "La guida si vede solo a partita iniziata (/elementi avvia).", "");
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
        return afterReload(source, "File rimesso com'era (il tuo è in elementi.json.vecchio).");
    }

    private static int afterReload(CommandSourceStack source, String done) {
        source.sendSuccess(() -> Component.literal(done).withStyle(ChatFormatting.GREEN), false);
        for (String p : Settings.get().problems) {
            source.sendSuccess(() -> Component.literal("⚠ " + p).withStyle(ChatFormatting.GOLD), false);
        }
        return 1;
    }

    private static int status(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        MatchData d = MatchData.get(server);
        int swap = Match.swapEvery(d);
        String text = switch (d.phase) {
            case IDLE -> "Elementi: nessuna partita (per cominciare: /elementi avvia).";
            case DEAL -> "Elementi: si danno le carte.";
            case RUNNING -> "Elementi: in partita da " + Match.clock(d.elapsed) + (d.paused ? " (in pausa)" : "")
                    + (swap > 0 ? ", prossimo scambio tra " + Match.clock(d.nextSwap) : "") + ".";
            case FINISHED -> "Elementi: drago battuto in " + Match.clock(d.elapsed) + " (per chiudere: /elementi ferma).";
        };
        source.sendSuccess(() -> Component.literal(text), false);
        if (d.phase != MatchData.Phase.DEAL) {
            for (Member m : d.members) {
                source.sendSuccess(() -> Component.empty().append(" ").append(m.element.glyph()).append(" ").append(Component.literal(m.name).withColor(m.element.colour))
                        .append(Component.literal(": " + m.powers + " poteri usati, " + m.denied + " volte \"non puoi\", " + m.deaths + (m.deaths == 1 ? " morte" : " morti")).withStyle(ChatFormatting.GRAY)), false);
            }
        }
        for (Map.Entry<UUID, Element> e : d.prepared.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            String name = p == null ? "?" : p.getGameProfile().name();
            source.sendSuccess(() -> Component.literal(" Pronto: " + name + " sarà ").withStyle(ChatFormatting.GRAY).append(e.getValue().title()), false);
        }
        List<Element> missing = Arrays.stream(Element.values()).filter(e -> e.base() && d.missing(e)).toList();
        if (d.phase == MatchData.Phase.RUNNING && !missing.isEmpty()) {
            Component line = Component.literal(" Manca: " + String.join(", ", missing.stream().map(e -> e.id + (d.relics.contains(e) ? " (reliquia uscita)" : " (reliquia nei bauli)")).toList()))
                    .withStyle(ChatFormatting.GOLD);
            source.sendSuccess(() -> line, false);
        }
        return 1;
    }
}
