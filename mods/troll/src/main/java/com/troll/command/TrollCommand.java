package com.troll.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.troll.config.TrollConfig;
import com.troll.data.ModData;
import com.troll.power.Power;
import com.troll.server.Joining;
import com.troll.server.Kings;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

/**
 * /troll: who is the king. For the director (operators), before or after recording: re, ferma,
 * ricarica; and for trying things: potere, antivirus, forma, ricariche, ripulisci.
 */
public final class TrollCommand {
    private TrollCommand() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, ctx, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> d) {
        Predicate<CommandSourceStack> op = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
        d.register(Commands.literal("troll")
                .executes(c -> info(c.getSource()))
                .then(Commands.literal("re").requires(op)
                        .then(Commands.argument("giocatore", EntityArgument.player())
                                .executes(c -> crown(c.getSource(), EntityArgument.getPlayer(c, "giocatore")))))
                .then(Commands.literal("ferma").requires(op)
                        .executes(c -> stop(c.getSource(), null))
                        .then(Commands.argument("giocatore", EntityArgument.player())
                                .executes(c -> stop(c.getSource(), EntityArgument.getPlayer(c, "giocatore")))))
                .then(Commands.literal("ricarica").requires(op).executes(c -> reload(c.getSource())))
                .then(Commands.literal("potere").requires(op)
                        .then(Commands.argument("potere", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Power.ALL).map(p -> p.id), b))
                                .executes(c -> power(c.getSource(), StringArgumentType.getString(c, "potere"), null))
                                .then(Commands.argument("bersaglio", EntityArgument.player())
                                        .executes(c -> power(c.getSource(), StringArgumentType.getString(c, "potere"),
                                                EntityArgument.getPlayer(c, "bersaglio"))))))
                .then(Commands.literal("antivirus").requires(op)
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> antivirus(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), TrollConfig.get().antivirusSeconds()))
                                .then(Commands.argument("secondi", IntegerArgumentType.integer(1, 3600))
                                        .executes(c -> antivirus(c.getSource(), EntityArgument.getPlayers(c, "giocatori"),
                                                IntegerArgumentType.getInteger(c, "secondi"))))))
                .then(Commands.literal("forma").requires(op).executes(c -> form(c.getSource())))
                .then(Commands.literal("ricariche").requires(op).executes(c -> cooldowns(c.getSource())))
                .then(Commands.literal("ripulisci").requires(op).executes(c -> clean(c.getSource()))));
    }

    private static CommandSyntaxException error(String key, Object... args) {
        return new SimpleCommandExceptionType(Component.translatable(key, args)).create();
    }

    private static ServerPlayer theKing(CommandSourceStack src) throws CommandSyntaxException {
        List<ServerPlayer> kings = Kings.kings(src.getServer());
        if (kings.isEmpty()) {
            throw error("troll.cmd.no_king", TrollConfig.get().name());
        }
        return kings.get(0);
    }

    private static int info(CommandSourceStack src) {
        List<ServerPlayer> kings = Kings.kings(src.getServer());
        String name = TrollConfig.get().name();
        if (kings.isEmpty()) {
            src.sendSuccess(() -> Component.translatable("troll.cmd.info_none", name), false);
        } else {
            src.sendSuccess(() -> Component.translatable("troll.cmd.info", kings.get(0).getDisplayName(), name), false);
        }
        return kings.size();
    }

    private static int crown(CommandSourceStack src, ServerPlayer p) {
        Kings.crown(p);
        src.sendSuccess(() -> Component.translatable("troll.cmd.crowned", p.getDisplayName(), TrollConfig.get().name()), true);
        return 1;
    }

    private static int stop(CommandSourceStack src, ServerPlayer only) throws CommandSyntaxException {
        int n = 0;
        for (ServerPlayer k : Kings.kings(src.getServer())) {
            if (only == null || only == k) {
                Kings.uncrown(k, false);
                n++;
            }
        }
        if (n == 0) {
            throw error("troll.cmd.no_king", TrollConfig.get().name());
        }
        src.sendSuccess(() -> Component.translatable("troll.cmd.stopped", TrollConfig.get().name()), true);
        return n;
    }

    private static int reload(CommandSourceStack src) throws CommandSyntaxException {
        String err = TrollConfig.load();
        if (err != null) {
            throw error("troll.cmd.reload_error", err);
        }
        Joining.sendConfigToAll(src.getServer());
        src.sendSuccess(() -> Component.translatable("troll.cmd.reloaded", TrollConfig.get().name()), true);
        return 1;
    }

    private static int power(CommandSourceStack src, String id, ServerPlayer target) throws CommandSyntaxException {
        Power p = Power.byId(id);
        if (p == null) {
            throw error("troll.cmd.no_power", id);
        }
        ServerPlayer king = theKing(src);
        if (p.needsTarget && target == null) {
            throw error("troll.cmd.need_target", p.id);
        }
        Component err = Kings.cast(king, p, target == null ? null : target.getUUID(), true);
        if (err != null) {
            throw new SimpleCommandExceptionType(err).create();
        }
        src.sendSuccess(() -> Component.translatable("troll.cmd.power", p.id, target == null ? king.getDisplayName() : target.getDisplayName()), false);
        return 1;
    }

    private static int antivirus(CommandSourceStack src, Collection<ServerPlayer> players, int seconds) {
        for (ServerPlayer p : players) {
            Kings.protect(p, seconds * 20);
        }
        src.sendSuccess(() -> Component.translatable("troll.cmd.antivirus", players.size(), seconds), false);
        return players.size();
    }

    private static int form(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer king = theKing(src);
        Kings.toggleForm(king);
        boolean on = ModData.king(king).form();
        src.sendSuccess(() -> Component.translatable(on ? "troll.cmd.form_on" : "troll.cmd.form_off"), false);
        return 1;
    }

    private static int cooldowns(CommandSourceStack src) throws CommandSyntaxException {
        Kings.resetCooldowns(theKing(src));
        src.sendSuccess(() -> Component.translatable("troll.cmd.cooldowns"), false);
        return 1;
    }

    private static int clean(CommandSourceStack src) throws CommandSyntaxException {
        Kings.cleaned(theKing(src), null);
        return 1;
    }
}
