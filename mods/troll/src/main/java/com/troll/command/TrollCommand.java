package com.troll.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.troll.config.TrollConfig;
import com.troll.creature.CreatureBody;
import com.troll.creature.CreatureFile;
import com.troll.creature.CreaturePower;
import com.troll.creature.CreaturePowers;
import com.troll.creature.Creatures;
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
import java.util.stream.Stream;

/**
 * /troll: who is the king, or the creature. For the director (operators), before or after recording: re, creatura,
 * ferma, ricarica; and for trying things: potere, antivirus, forma, ricariche, ripulisci, stadio, cresci.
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
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Stream.concat(Arrays.stream(Power.ALL).map(p -> p.id),
                                        Arrays.stream(CreaturePower.ALL).map(p -> p.id)), b))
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
                .then(Commands.literal("creatura").requires(op)
                        .then(Commands.argument("giocatore", EntityArgument.player())
                                .executes(c -> creature(c.getSource(), EntityArgument.getPlayer(c, "giocatore")))))
                .then(Commands.literal("stadio").requires(op)
                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, CreatureFile.MOST_STAGES))
                                .executes(c -> stage(c.getSource(), IntegerArgumentType.getInteger(c, "numero")))))
                .then(Commands.literal("cresci").requires(op)
                        .then(Commands.argument("punti", IntegerArgumentType.integer(1, 100000))
                                .executes(c -> grow(c.getSource(), IntegerArgumentType.getInteger(c, "punti")))))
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
        List<ServerPlayer> creatures = Creatures.all(src.getServer());
        for (ServerPlayer p : creatures) {
            src.sendSuccess(() -> Component.translatable("troll.cmd.info", p.getName(), CreatureBody.stage(p).name()), false);
        }
        if (!kings.isEmpty()) {
            src.sendSuccess(() -> Component.translatable("troll.cmd.info", kings.get(0).getDisplayName(), name), false);
        } else if (creatures.isEmpty()) {
            src.sendSuccess(() -> Component.translatable("troll.cmd.info_none", name), false);
        }
        return kings.size() + creatures.size();
    }

    private static int crown(CommandSourceStack src, ServerPlayer p) {
        Kings.crown(p);
        src.sendSuccess(() -> Component.translatable("troll.cmd.crowned", p.getDisplayName(), TrollConfig.get().name()), true);
        return 1;
    }

    // ------------------------------------------------------------------ the creature

    private static int creature(CommandSourceStack src, ServerPlayer p) {
        Creatures.become(p);
        src.sendSuccess(() -> Component.translatable("troll.cmd.creature", p.getName(), CreatureFile.server().stage(0).name()), true);
        return 1;
    }

    private static ServerPlayer theCreature(CommandSourceStack src) throws CommandSyntaxException {
        List<ServerPlayer> all = Creatures.all(src.getServer());
        if (all.isEmpty()) {
            throw error("troll.creature.none");
        }
        return src.getPlayer() != null && all.contains(src.getPlayer()) ? src.getPlayer() : all.get(0);
    }

    private static int stage(CommandSourceStack src, int number) throws CommandSyntaxException {
        ServerPlayer p = theCreature(src);
        Creatures.setStage(p, number - 1);
        src.sendSuccess(() -> Component.translatable("troll.cmd.stage", p.getName(), CreatureBody.stage(p).name()), false);
        return 1;
    }

    private static int grow(CommandSourceStack src, int points) throws CommandSyntaxException {
        ServerPlayer p = theCreature(src);
        Creatures.grow(p, points);
        src.sendSuccess(() -> Component.translatable("troll.cmd.grow", p.getName(), points, CreatureBody.stage(p).name()), false);
        return 1;
    }

    private static int stop(CommandSourceStack src, ServerPlayer only) throws CommandSyntaxException {
        int n = 0;
        int creatures = 0;
        for (ServerPlayer p : Creatures.all(src.getServer())) {
            if (only == null || only == p) {
                Creatures.leave(p);
                creatures++;
            }
        }
        if (creatures > 0 && Kings.kings(src.getServer()).isEmpty()) {
            src.sendSuccess(() -> Component.translatable("troll.creature.over"), true);
            return creatures;
        }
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
        String wrong = Creatures.reload(src.getServer(), src.getPlayer());
        if (wrong != null) {
            throw error("troll.cmd.reload_error", wrong);
        }
        src.sendSuccess(() -> Component.translatable("troll.cmd.reloaded", TrollConfig.get().name()), true);
        return 1;
    }

    private static int power(CommandSourceStack src, String id, ServerPlayer target) throws CommandSyntaxException {
        CreaturePower own = CreaturePower.byId(id);
        if (own != null) {
            ServerPlayer p = target != null && CreatureBody.is(target) ? target : theCreature(src);
            Component wrong = CreaturePowers.cast(p, own, true);
            if (wrong != null) {
                throw new SimpleCommandExceptionType(wrong).create();
            }
            src.sendSuccess(() -> Component.translatable("troll.cmd.power", own.id, p.getDisplayName()), false);
            return 1;
        }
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
        List<ServerPlayer> creatures = Creatures.all(src.getServer());
        creatures.forEach(Creatures::resetCooldowns);
        if (creatures.isEmpty() || !Kings.kings(src.getServer()).isEmpty()) {
            Kings.resetCooldowns(theKing(src));
        }
        src.sendSuccess(() -> Component.translatable("troll.cmd.cooldowns"), false);
        return 1;
    }

    private static int clean(CommandSourceStack src) throws CommandSyntaxException {
        Kings.cleaned(theKing(src), null);
        return 1;
    }
}
