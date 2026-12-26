package com.soldi.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.soldi.block.Counters;
import com.soldi.config.EventSpec;
import com.soldi.config.PriceList;
import com.soldi.game.Directing;
import com.soldi.game.Match;
import com.soldi.game.MatchData;
import com.soldi.game.Wallet;
import com.soldi.guide.Guide;
import com.soldi.item.ModItems;
import com.soldi.net.Net;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * /soldi: "avvia" before recording and "ferma" at the end are enough; the rest is for setting up and for what the
 * remote does too. Everybody can see where the match is and the ranking.
 */
public final class SoldiCommand {
    private SoldiCommand() {
    }

    /** Subcommands added by other classes (mondo, vai). */
    public static final List<Consumer<LiteralArgumentBuilder<CommandSourceStack>>> EXTRA = new ArrayList<>();

    private static final SuggestionProvider<CommandSourceStack> EVENTS = (c, b) ->
            SharedSuggestionProvider.suggest(PriceList.get().events.stream().map(EventSpec::id), b);

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("soldi")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("stato").executes(c -> status(c.getSource())))
                .then(Commands.literal("classifica").executes(c -> ranking(c.getSource())))
                .then(op("avvia")
                        .executes(c -> start(c.getSource(), 0))
                        .then(Commands.argument("importo", IntegerArgumentType.integer(1, 1_000_000))
                                .executes(c -> start(c.getSource(), IntegerArgumentType.getInteger(c, "importo")))))
                .then(op("ferma").executes(c -> reply(c.getSource(), Match.stop(c.getSource().getServer()), "Partita chiusa.")))
                .then(op("dai").then(Commands.argument("giocatori", EntityArgument.players())
                        .then(Commands.argument("importo", IntegerArgumentType.integer(-1_000_000, 1_000_000))
                                .executes(c -> give(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), IntegerArgumentType.getInteger(c, "importo"))))))
                .then(op("pausa").executes(c -> reply(c.getSource(), Match.pause(c.getSource().getServer(), true), "In pausa: niente costa niente.")))
                .then(op("riprendi").executes(c -> reply(c.getSource(), Match.pause(c.getSource().getServer(), false), "Si riparte.")))
                .then(op("evento").then(Commands.argument("quale", StringArgumentType.word()).suggests(EVENTS)
                        .executes(c -> event(c.getSource(), StringArgumentType.getString(c, "quale")))))
                .then(op("elimina").then(Commands.argument("giocatore", EntityArgument.player())
                        .executes(c -> eliminate(c.getSource(), EntityArgument.getPlayer(c, "giocatore")))))
                .then(op("riammetti").then(Commands.argument("giocatori", EntityArgument.players())
                        .executes(c -> readmit(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), 0))
                        .then(Commands.argument("importo", IntegerArgumentType.integer(1, 1_000_000))
                                .executes(c -> readmit(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), IntegerArgumentType.getInteger(c, "importo"))))))
                .then(op("telecomando")
                        .executes(c -> remote(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> remote(c.getSource(), EntityArgument.getPlayers(c, "giocatori")))))
                .then(op("regista").then(Commands.argument("giocatore", EntityArgument.player())
                        .executes(c -> director(c.getSource(), EntityArgument.getPlayer(c, "giocatore")))))
                .then(op("banco").executes(c -> counter(c.getSource())))
                .then(op("ricarica").executes(c -> reload(c.getSource())))
                .then(op("ripristina").executes(c -> restore(c.getSource())))
                .then(op("tappa")
                        .then(Commands.literal("avanti").executes(c -> step(c.getSource(), 1, true)))
                        .then(Commands.literal("indietro").executes(c -> step(c.getSource(), -1, true)))
                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, 12))
                                .executes(c -> step(c.getSource(), IntegerArgumentType.getInteger(c, "numero") - 1, false))));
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

    private static int start(CommandSourceStack source, int amount) {
        MinecraftServer server = source.getServer();
        int each = amount > 0 ? amount : PriceList.get().startAmount;
        String error = Match.start(server, source.getPlayer(), each);
        int n = MatchData.get(server).wallets.size();
        return reply(source, error, "Si parte: " + n + (n == 1 ? " giocatore" : " giocatori") + ", € " + each + " a testa.");
    }

    private static int give(CommandSourceStack source, Collection<ServerPlayer> players, int amount) {
        MinecraftServer server = source.getServer();
        boolean running = MatchData.get(server).running();
        int ok = 0;
        for (ServerPlayer p : players) {
            String error = Match.give(server, p, amount);
            if (error != null) {
                source.sendFailure(Component.literal(error));
                continue;
            }
            ok++;
            String name = p.getGameProfile().name();
            String done = !running ? name + " partirà con € " + amount + "." : amount >= 0 ? name + " riceve € " + amount + "." : name + " perde € " + -amount + ".";
            source.sendSuccess(() -> Component.literal(done).withStyle(ChatFormatting.GREEN), false);
        }
        return ok;
    }

    private static int event(CommandSourceStack source, String id) {
        EventSpec e = PriceList.get().event(id);
        if (e == null) {
            source.sendFailure(Component.literal("Non c'è un evento '" + id + "'. Ci sono: "
                    + String.join(", ", PriceList.get().events.stream().map(EventSpec::id).toList())));
            return 0;
        }
        return reply(source, Directing.run(source.getServer(), e), e.name() + "!");
    }

    private static int eliminate(CommandSourceStack source, ServerPlayer p) {
        MatchData d = MatchData.get(source.getServer());
        Wallet w = d.wallets.get(p.getUUID());
        if (!d.running() || w == null || w.out) {
            source.sendFailure(Component.literal(p.getGameProfile().name() + " non è in partita."));
            return 0;
        }
        Match.eliminate(source.getServer(), w, p, null);
        return 1;
    }

    private static int readmit(CommandSourceStack source, Collection<ServerPlayer> players, int amount) {
        int ok = 0;
        for (ServerPlayer p : players) {
            ok += reply(source, Match.readmit(source.getServer(), p, amount), p.getGameProfile().name() + " rientra in partita.");
        }
        return ok;
    }

    private static int remote(CommandSourceStack source, Collection<ServerPlayer> players) {
        players.forEach(ModItems::giveRemote);
        int n = players.size();
        source.sendSuccess(() -> Component.literal("Telecomando dato" + (n == 1 ? "." : " a " + n + " giocatori.")).withStyle(ChatFormatting.GREEN), false);
        return n;
    }

    private static int director(CommandSourceStack source, ServerPlayer p) {
        Remote.direct(source.getServer(), p);
        ModItems.giveRemote(p);
        return reply(source, null, "Il regista è " + p.getGameProfile().name() + ".");
    }

    private static int counter(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BlockPos pos = Counters.place(source.getPlayerOrException(), 3);
        return reply(source, pos == null ? "Qui davanti non c'è posto per il banco." : null, pos == null ? "" : "Banco messo a " + pos.toShortString() + ".");
    }

    private static int reload(CommandSourceStack source) {
        PriceList.load(source.getServer());
        return afterReload(source, "Listino riletto.");
    }

    private static int restore(CommandSourceStack source) {
        try {
            PriceList.restore(source.getServer());
        } catch (IOException e) {
            source.sendFailure(Component.literal("Non riesco a scrivere il file: " + e.getMessage()));
            return 0;
        }
        return afterReload(source, "Listino rimesso com'era (il tuo è in listino.json.vecchio).");
    }

    private static int afterReload(CommandSourceStack source, String done) {
        Net.sendAll(source.getServer(), Net.Prices.of(PriceList.get()));
        Match.syncSoon();
        source.sendSuccess(() -> Component.literal(done).withStyle(ChatFormatting.GREEN), false);
        for (String p : PriceList.get().problems) {
            source.sendSuccess(() -> Component.literal("⚠ " + p).withStyle(ChatFormatting.GOLD), false);
        }
        return 1;
    }

    private static int step(CommandSourceStack source, int n, boolean relative) {
        MinecraftServer server = source.getServer();
        int index = relative ? Guide.journey(server).current(Guide.route(server)) + n : n;
        Guide.setCurrent(server, index);
        int now = Guide.journey(server).current(Guide.route(server)) + 1;
        return reply(source, null, "Tappa " + now + ".");
    }

    private static int status(CommandSourceStack source) {
        MatchData d = MatchData.get(source.getServer());
        String text = switch (d.phase) {
            case IDLE -> "Soldi: nessuna partita (per cominciare: /soldi avvia).";
            case RUNNING -> "Soldi: partita in corso" + (d.paused ? " (in pausa)" : "") + ", " + d.alive().size() + " giocatori su " + d.players()
                    + (d.taxLeft >= 0 ? ", tassa tra " + clock(d.taxLeft) : "") + (d.eventName.isEmpty() ? "" : ", " + d.eventName + " ancora per " + clock(d.eventLeft))
                    + ", da " + clock(d.elapsed) + ".";
            case FINISHED -> "Soldi: partita finita (per chiuderla: /soldi ferma).";
        };
        source.sendSuccess(() -> Component.literal(text), false);
        if (!d.directorName.isEmpty()) {
            source.sendSuccess(() -> Component.literal("Regista: " + d.directorName).withStyle(ChatFormatting.GRAY), false);
        }
        if (d.phase == MatchData.Phase.IDLE && !d.starts.isEmpty()) {
            StringBuilder b = new StringBuilder();
            d.starts.forEach((id, amount) -> {
                ServerPlayer p = source.getServer().getPlayerList().getPlayer(id);
                b.append(b.isEmpty() ? "" : ", ").append(p == null ? id.toString().substring(0, 8) : p.getGameProfile().name()).append(" € ").append(amount);
            });
            source.sendSuccess(() -> Component.literal("Partenze diverse: " + b).withStyle(ChatFormatting.GRAY), false);
        }
        return d.phase == MatchData.Phase.IDLE ? 1 : ranking(source);
    }

    private static int ranking(CommandSourceStack source) {
        MatchData d = MatchData.get(source.getServer());
        if (d.phase == MatchData.Phase.IDLE) {
            source.sendFailure(Component.literal("Non c'è nessuna partita."));
            return 0;
        }
        int i = 0;
        for (Wallet w : Match.ranking(d)) {
            i++;
            String line = " " + i + ". " + w.name + (w.out ? ": eliminato" : ": € " + w.total()) + (w.winner ? " (ha vinto)" : "")
                    + "  [guadagnati " + w.earned + ", spesi " + w.spent + "]";
            source.sendSuccess(() -> Component.literal(line).withStyle(w.winner ? ChatFormatting.GOLD : w.out ? ChatFormatting.GRAY : ChatFormatting.WHITE), false);
        }
        return i;
    }

    private static String clock(long ticks) {
        long s = Math.max(0, ticks / 20);
        return s / 60 + ":" + String.format("%02d", s % 60);
    }
}
