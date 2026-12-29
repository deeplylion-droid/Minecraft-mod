package com.catena.server;

import com.catena.chain.Chains;
import com.catena.config.Settings;
import com.catena.game.Couple;
import com.catena.game.Match;
import com.catena.game.MatchData;
import com.catena.game.Member;
import com.catena.guide.Guide;
import com.catena.mishap.Mishap;
import com.catena.mishap.Mishaps;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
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
 * /catena: "avvia" before recording and "ferma" at the end are enough ("coppia" before "avvia" to choose who goes with
 * whom); the rest is for setting up and for the tests. Everybody can ask how the race is going.
 */
public final class CatenaCommand {
    private CatenaCommand() {
    }

    /** Subcommands added by other classes (mondo, vai). */
    public static final List<Consumer<LiteralArgumentBuilder<CommandSourceStack>>> EXTRA = new ArrayList<>();

    private static final SuggestionProvider<CommandSourceStack> MISHAPS = (c, b) -> {
        List<String> names = new ArrayList<>(Arrays.stream(Mishap.values()).map(m -> m.id).toList());
        names.add("basta");
        return SharedSuggestionProvider.suggest(names, b);
    };

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("catena")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("stato").executes(c -> status(c.getSource())))
                .then(op("coppia").then(Commands.argument("primo", EntityArgument.player())
                        .then(Commands.argument("secondo", EntityArgument.player())
                                .executes(c -> pair(c, "primo", "secondo"))
                                .then(Commands.argument("terzo", EntityArgument.player())
                                        .executes(c -> pair(c, "primo", "secondo", "terzo"))))))
                .then(op("sciogli").then(Commands.argument("giocatore", EntityArgument.player())
                        .executes(c -> loose(c.getSource(), EntityArgument.getPlayer(c, "giocatore")))))
                .then(op("lunghezza")
                        .executes(c -> length(c.getSource(), 0.0))
                        .then(Commands.argument("blocchi", DoubleArgumentType.doubleArg(2.0, 32.0))
                                .executes(c -> length(c.getSource(), DoubleArgumentType.getDouble(c, "blocchi")))))
                .then(op("avvia").executes(c -> start(c.getSource())))
                .then(op("ferma").executes(c -> reply(c.getSource(), Match.stop(c.getSource().getServer()), "Catene sciolte: gara chiusa.")))
                .then(op("pausa").executes(c -> reply(c.getSource(), Match.pause(c.getSource().getServer(), true), "In pausa: niente catene finché non scrivi /catena riprendi.")))
                .then(op("riprendi").executes(c -> reply(c.getSource(), Match.pause(c.getSource().getServer(), false), "Si riparte.")))
                .then(op("imprevisto")
                        .executes(c -> mishap(c.getSource(), ""))
                        .then(Commands.argument("quale", StringArgumentType.word()).suggests(MISHAPS)
                                .executes(c -> mishap(c.getSource(), StringArgumentType.getString(c, "quale")))))
                .then(op("ricarica").executes(c -> reload(c.getSource())))
                .then(op("ripristina").executes(c -> restore(c.getSource())))
                .then(op("tappa")
                        .then(Commands.literal("avanti").executes(c -> step(c.getSource(), c.getSource().getPlayer(), 1, true))
                                .then(Commands.argument("giocatore", EntityArgument.player())
                                        .executes(c -> step(c.getSource(), EntityArgument.getPlayer(c, "giocatore"), 1, true))))
                        .then(Commands.literal("indietro").executes(c -> step(c.getSource(), c.getSource().getPlayer(), -1, true))
                                .then(Commands.argument("giocatore", EntityArgument.player())
                                        .executes(c -> step(c.getSource(), EntityArgument.getPlayer(c, "giocatore"), -1, true))))
                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, 11))
                                .executes(c -> step(c.getSource(), c.getSource().getPlayer(), IntegerArgumentType.getInteger(c, "numero") - 1, false))
                                .then(Commands.argument("giocatore", EntityArgument.player())
                                        .executes(c -> step(c.getSource(), EntityArgument.getPlayer(c, "giocatore"),
                                                IntegerArgumentType.getInteger(c, "numero") - 1, false)))));
        for (Consumer<LiteralArgumentBuilder<CommandSourceStack>> extra : EXTRA) {
            extra.accept(root);
        }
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

    private static int pair(CommandContext<CommandSourceStack> c, String... names) throws CommandSyntaxException {
        List<ServerPlayer> players = new ArrayList<>();
        List<String> who = new ArrayList<>();
        for (String n : names) {
            ServerPlayer p = EntityArgument.getPlayer(c, n);
            players.add(p);
            who.add(p.getGameProfile().name());
        }
        MinecraftServer server = c.getSource().getServer();
        boolean running = MatchData.get(server).running();
        String what = who.size() == 2 ? who.get(0) + " e " + who.get(1) : who.get(0) + ", " + who.get(1) + " e " + who.get(2);
        return reply(c.getSource(), Match.pair(server, players), running ? what + " sono incatenati." : "Coppia fatta: " + what
                + ". La catena si chiude con /catena avvia.");
    }

    private static int loose(CommandSourceStack source, ServerPlayer p) {
        return reply(source, Match.loose(source.getServer(), p), p.getGameProfile().name() + " non è più in coppia.");
    }

    private static int length(CommandSourceStack source, double blocks) {
        MinecraftServer server = source.getServer();
        MatchData d = MatchData.get(server);
        if (blocks <= 0.0) {
            return reply(source, null, "La catena è lunga " + number(Chains.normalLength(d)) + " blocchi.");
        }
        d.length = blocks;
        d.changed();
        Chains.sync(server);
        return reply(source, null, "Catena lunga " + number(blocks) + (blocks == 1.0 ? " blocco." : " blocchi."));
    }

    private static String number(double v) {
        return v == Math.rint(v) ? String.valueOf((int) v) : String.format(Locale.ITALY, "%.1f", v);
    }

    private static int start(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        String error = Match.start(server, source.getPlayer());
        List<Couple> couples = MatchData.get(server).couples;
        return reply(source, error, "Si parte: " + couples.size() + (couples.size() == 1 ? " coppia." : " coppie."));
    }

    private static int mishap(CommandSourceStack source, String name) {
        MinecraftServer server = source.getServer();
        MatchData d = MatchData.get(server);
        if (!d.running() || d.paused) {
            return reply(source, "Non c'è una gara in corso.", "");
        }
        if (name.equals("basta")) {
            if (d.mishap < 0) {
                return reply(source, "Non c'è nessun imprevisto in corso.", "");
            }
            Mishaps.stop(server, d, true);
            return reply(source, null, "Imprevisto finito.");
        }
        Mishap m = null;
        if (name.isEmpty()) {
            List<Mishap> can = new ArrayList<>(Arrays.stream(Mishap.values()).filter(x -> Mishaps.cannot(server, d, x) == null).toList());
            if (!can.isEmpty()) {
                m = can.get(server.overworld().getRandom().nextInt(can.size()));
            }
        } else {
            m = Mishap.byId(name);
            if (m == null) {
                return reply(source, "Non c'è un imprevisto '" + name + "'. Ci sono: " + String.join(", ", Arrays.stream(Mishap.values()).map(x -> x.id).toList()) + ".", "");
            }
        }
        if (d.mishap >= 0) {
            Mishaps.stop(server, d, false);
        }
        String no = m == null ? "Adesso non può succedere niente: serve almeno una coppia al completo." : Mishaps.cannot(server, d, m);
        if (no != null) {
            return reply(source, no, "");
        }
        Mishaps.spin(server, d, m);
        return reply(source, null, "Imprevisto: " + m.id + ".");
    }

    private static int step(CommandSourceStack source, ServerPlayer p, int n, boolean relative) {
        MinecraftServer server = source.getServer();
        MatchData d = MatchData.get(server);
        Couple c = p == null ? null : d.coupleOf(p.getUUID());
        if (!d.running() || c == null) {
            return reply(source, "Serve una gara in corso e un giocatore in coppia (/catena tappa <numero> <giocatore>).", "");
        }
        int index = relative ? c.journey.current(Guide.route(server)) + n : n;
        Guide.setCurrent(server, c, index);
        return reply(source, null, c.people() + ": tappa " + (c.journey.current(Guide.route(server)) + 1) + ".");
    }

    private static int reload(CommandSourceStack source) {
        Settings.load();
        return afterReload(source, "File riletto.");
    }

    private static int restore(CommandSourceStack source) {
        try {
            Settings.restore();
        } catch (IOException e) {
            return reply(source, "Non riesco a scrivere il file: " + e.getMessage(), "");
        }
        return afterReload(source, "File rimesso com'era (il tuo è in catena.json.vecchio).");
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
        String text = switch (d.phase) {
            case IDLE -> "Catena: nessuna gara (per cominciare: /catena avvia).";
            case DRAW -> "Catena: si estraggono le coppie.";
            case RUNNING -> "Catena: in gara da " + Match.clock(d.elapsed) + (d.paused ? " (in pausa)" : "") + ", catena di " + number(Chains.normalLength(d)) + " blocchi"
                    + (d.active() != null ? ", imprevisto: " + d.active().id + " ancora per " + Match.clock(d.mishapLeft)
                    : Settings.get().mishaps && d.mishap < 0 ? ", prossimo imprevisto tra " + Match.clock(d.nextMishap) : "") + ".";
            case FINISHED -> "Catena: gara finita in " + Match.clock(d.elapsed) + " (per sciogliere chi ha perso: /catena ferma).";
        };
        source.sendSuccess(() -> Component.literal(text), false);
        for (Couple c : d.couples) {
            StringBuilder b = new StringBuilder(" " + (c.ship().isEmpty() ? "" : c.ship() + ": ") + c.people());
            b.append(c.winner ? " (hanno vinto)" : ", tappa " + (c.current + 1)).append(", ").append(c.deaths).append(c.deaths == 1 ? " morte" : " morti");
            for (Member m : c.members) {
                if (m.faults > 0) {
                    b.append(", ").append(m.faults).append(" per colpa di ").append(m.name);
                }
            }
            source.sendSuccess(() -> Component.literal(b.toString()).withStyle(c.colour().chat), false);
        }
        for (java.util.Map<java.util.UUID, String> one : d.prepared) {
            source.sendSuccess(() -> Component.literal(" Coppia pronta: " + String.join(" e ", one.values())).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }
}
