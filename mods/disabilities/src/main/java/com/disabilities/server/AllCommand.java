package com.disabilities.server;

import com.disabilities.condition.AllClock;
import com.disabilities.condition.AllHand;
import com.disabilities.condition.Condition;
import com.disabilities.condition.ModData;
import com.disabilities.config.AllFile;
import com.disabilities.guide.Guide;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;

/**
 * {@code /disabilita tutte} (also {@code /vincoli tutte}, the name the ideas document uses): start, stop, pause, the
 * turns, what a player takes off, the file.
 */
final class AllCommand {
    private AllCommand() {
    }

    private static final SuggestionProvider<CommandSourceStack> CONDITIONS = (c, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Condition.values()).map(x -> x.command), b);

    static LiteralArgumentBuilder<CommandSourceStack> tutte() {
        return Commands.literal("tutte").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(c -> start(c.getSource()))
                .then(Commands.literal("avvia").executes(c -> start(c.getSource())))
                .then(Commands.literal("ferma").executes(c -> stop(c.getSource())))
                .then(Commands.literal("pausa").executes(c -> pause(c.getSource(), true)))
                .then(Commands.literal("riprendi").executes(c -> pause(c.getSource(), false)))
                .then(Commands.literal("turno").executes(c -> turn(c.getSource(), 0))
                        .then(Commands.literal("tra").then(Commands.argument("secondi", IntegerArgumentType.integer(1, 86400))
                                .executes(c -> turn(c.getSource(), IntegerArgumentType.getInteger(c, "secondi"))))))
                .then(Commands.literal("togli").then(Commands.argument("giocatori", EntityArgument.players())
                        .then(Commands.argument("quale", StringArgumentType.word()).suggests(CONDITIONS)
                                .executes(c -> change(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), StringArgumentType.getString(c, "quale"), false)))))
                .then(Commands.literal("rimetti").then(Commands.argument("giocatori", EntityArgument.players())
                        .then(Commands.argument("quale", StringArgumentType.word()).suggests(CONDITIONS)
                                .executes(c -> change(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), StringArgumentType.getString(c, "quale"), true)))))
                .then(Commands.literal("tappa")
                        .then(Commands.literal("avanti").executes(c -> step(c.getSource(), 1, true)))
                        .then(Commands.literal("indietro").executes(c -> step(c.getSource(), -1, true)))
                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, 12))
                                .executes(c -> step(c.getSource(), IntegerArgumentType.getInteger(c, "numero") - 1, false))))
                .then(Commands.literal("ricarica").executes(c -> file(c.getSource(), false)))
                .then(Commands.literal("ripristina").executes(c -> file(c.getSource(), true)))
                .then(Commands.literal("stato").executes(c -> status(c.getSource())));
    }

    /** {@code /vincoli tutte}, and {@code /vincoli ferma} when no other mod has that command. */
    static void alias(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("vincoli").then(tutte());
        if (!FabricLoader.getInstance().isModLoaded("vincoli")) {
            root.then(Commands.literal("ferma").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> stop(c.getSource())));
        }
        dispatcher.register(root);
    }

    private static int say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int start(CommandSourceStack source) {
        int n = AllAtOnce.start(source.getServer());
        for (String p : AllFile.get().problems) {
            source.sendSuccess(() -> Component.literal("⚠ tutte.json: " + p).withStyle(ChatFormatting.GOLD), false);
        }
        return say(source, "Tutte le disabilità a tutti (" + n + (n == 1 ? " giocatore" : " giocatori") + "). A ogni morte se ne toglie una. Per finire: /disabilita tutte ferma");
    }

    private static boolean off(CommandSourceStack source) {
        if (AllAtOnce.on(source.getServer())) {
            return false;
        }
        source.sendFailure(Component.literal("La modalità Tutte non è accesa: /disabilita tutte"));
        return true;
    }

    private static int stop(CommandSourceStack source) {
        if (off(source)) {
            return 0;
        }
        AllAtOnce.stop(source.getServer());
        return say(source, "Fine: nessuno ha più niente. (Per quelle a caso: /disabilita casuale @a)");
    }

    private static int pause(CommandSourceStack source, boolean paused) {
        if (off(source)) {
            return 0;
        }
        AllAtOnce.pause(source.getServer(), paused);
        return say(source, paused ? "In pausa: tempo e turni fermi." : "Si riparte.");
    }

    private static int turn(CommandSourceStack source, int seconds) {
        if (off(source)) {
            return 0;
        }
        AllAtOnce.setLeft(source.getServer(), seconds * 20);
        return say(source, seconds == 0 ? "Cambio turno." : "Prossimo turno tra " + Reroll.time(seconds * 20) + ".");
    }

    private static int change(CommandSourceStack source, Collection<ServerPlayer> players, String name, boolean back) {
        if (off(source)) {
            return 0;
        }
        Condition c = Condition.byId(name);
        if (c == null) {
            source.sendFailure(Component.translatable("disabilities.command.unknown", name));
            return 0;
        }
        int n = 0;
        for (ServerPlayer p : players) {
            AllHand hand = ModData.hand(p);
            boolean has = (hand.pool() & c.bit()) != 0;
            if (hand.in() && has != back) {
                if (back) {
                    AllAtOnce.putBack(p, c);
                } else {
                    AllAtOnce.takeOff(p, c);
                }
                n++;
            }
        }
        return say(source, (back ? "Rimessa a " : "Tolta a ") + n + (n == 1 ? " giocatore." : " giocatori."));
    }

    private static int step(CommandSourceStack source, int n, boolean relative) {
        MinecraftServer server = source.getServer();
        int index = relative ? Guide.journey(server).current(Guide.route(server)) + n : n;
        Guide.setCurrent(server, index);
        return say(source, "Tappa " + (Guide.journey(server).current(Guide.route(server)) + 1) + ".");
    }

    private static int file(CommandSourceStack source, boolean restore) {
        try {
            if (restore) {
                AllFile.restore();
            } else {
                AllFile.load();
            }
        } catch (IOException e) {
            source.sendFailure(Component.literal("Il file non si può scrivere: " + e.getMessage()));
            return 0;
        }
        AllAtOnce.fileChanged(source.getServer());
        for (String p : AllFile.get().problems) {
            source.sendSuccess(() -> Component.literal("⚠ tutte.json: " + p).withStyle(ChatFormatting.GOLD), false);
        }
        return say(source, restore ? "File rimesso com'era (il tuo è in tutte.json.vecchio)." : "File riletto.");
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        if (off(source)) {
            return 0;
        }
        MinecraftServer server = source.getServer();
        AllClock clock = AllAtOnce.clock(server);
        say(source, "Tutte le disabilità, da " + time(clock.time()) + (clock.paused() ? " (in pausa)" : "") + ". Prossimo turno tra " + Reroll.time(clock.left()) + ".");
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            AllHand hand = ModData.hand(p);
            if (!hand.in()) {
                continue;
            }
            long active = ModData.picks(p).mask();
            source.sendSuccess(() -> Component.literal(p.getGameProfile().name() + ": " + hand.left() + " rimaste, " + hand.deaths()
                    + (hand.deaths() == 1 ? " morte" : " morti")).withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal("\n  al lavoro: " + AllAtOnce.names(active)).withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("\n  a riposo: " + AllAtOnce.names(hand.paused(active))).withStyle(ChatFormatting.DARK_GRAY)), false);
        }
        return 1;
    }

    /** "1:02:03" or "2:03" */
    static String time(long ticks) {
        long s = ticks / 20;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }
}
