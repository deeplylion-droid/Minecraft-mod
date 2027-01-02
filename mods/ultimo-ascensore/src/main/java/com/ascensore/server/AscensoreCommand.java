package com.ascensore.server;

import com.ascensore.config.Settings;
import com.ascensore.game.Auto;
import com.ascensore.game.Director;
import com.ascensore.game.Run;
import com.ascensore.people.Kind;
import com.ascensore.people.Skins;
import com.ascensore.world.Theme;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.io.IOException;
import java.util.Arrays;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** /ascensore: "avvia" before recording is enough; the rest is for breaks, for choosing what comes, and for the tests. */
public final class AscensoreCommand {
    private AscensoreCommand() {
    }

    private static final SuggestionProvider<CommandSourceStack> MONSTERS = (c, b) -> SharedSuggestionProvider.suggest(Kind.all().stream().map(Kind::id), b);
    private static final SuggestionProvider<CommandSourceStack> SCENES = (c, b) -> SharedSuggestionProvider.suggest(Director.sceneNames(), b);
    private static final SuggestionProvider<CommandSourceStack> THEMES = (c, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Theme.values()).filter(t -> t != Theme.HALL).map(t -> t.id), b);

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ascensore")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("stato").executes(c -> status(c.getSource())))
                .then(op("avvia").executes(c -> start(c.getSource(), 0, 0.0))
                        .then(Commands.argument("piani", IntegerArgumentType.integer(3, 99)).executes(c -> start(c.getSource(), IntegerArgumentType.getInteger(c, "piani"), 0.0))
                                .then(Commands.argument("minuti", DoubleArgumentType.doubleArg(1.0, 240.0))
                                        .executes(c -> start(c.getSource(), IntegerArgumentType.getInteger(c, "piani"), DoubleArgumentType.getDouble(c, "minuti"))))))
                .then(op("ferma").executes(c -> with(c.getSource(), r -> {
                    r.end(true);
                    return null;
                }, "Ascensore fermo: siete di nuovo dove eravate, con le vostre cose.")))
                .then(op("pausa").executes(c -> with(c.getSource(), r -> r.pause(true), "In pausa: al prossimo viaggio l'ascensore continua a scendere finché non scrivi /ascensore riprendi.")))
                .then(op("riprendi").executes(c -> with(c.getSource(), r -> r.pause(false), "Si riparte.")))
                .then(op("piano").then(Commands.argument("numero", IntegerArgumentType.integer(1, 99)).executes(c -> {
                    int n = IntegerArgumentType.getInteger(c, "numero");
                    return with(c.getSource(), r -> {
                        if (n > r.floors) {
                            return "I piani sono " + r.floors + ".";
                        }
                        r.want(n);
                        return null;
                    }, "Prossima fermata: piano " + n + ".");
                })))
                .then(op("mostro").then(Commands.argument("quale", StringArgumentType.word()).suggests(MONSTERS)
                        .executes(c -> next(c.getSource(), StringArgumentType.getString(c, "quale"), null, null))
                        .then(Commands.argument("scena", StringArgumentType.word()).suggests(SCENES)
                                .executes(c -> next(c.getSource(), StringArgumentType.getString(c, "quale"), StringArgumentType.getString(c, "scena"), null)))))
                .then(op("scena").then(Commands.argument("quale", StringArgumentType.word()).suggests(SCENES)
                        .executes(c -> next(c.getSource(), null, StringArgumentType.getString(c, "quale"), null))))
                .then(op("corridoio").then(Commands.argument("quale", StringArgumentType.word()).suggests(THEMES)
                        .executes(c -> next(c.getSource(), null, null, StringArgumentType.getString(c, "quale")))))
                .then(op("leva").executes(c -> with(c.getSource(), r -> {
                    r.lever(null);
                    return null;
                }, "Leva tirata.")))
                .then(op("skin").executes(c -> {
                    CommandSourceStack s = c.getSource();
                    Skins.reload(s.getServer(), line -> s.sendSuccess(() -> Component.literal("Skin rilette: " + line + ".").withStyle(ChatFormatting.GREEN), false));
                    return 1;
                }))
                .then(op("ricarica").executes(c -> {
                    Settings.load();
                    return told(c.getSource(), "Regole rilette.");
                }))
                .then(op("ripristina").executes(c -> {
                    try {
                        Settings.restore();
                    } catch (IOException e) {
                        c.getSource().sendFailure(Component.literal("Non riesco a scrivere il file: " + e.getMessage()));
                        return 0;
                    }
                    return told(c.getSource(), "Regole di partenza rimesse (le vostre sono in ascensore.json.vecchio).");
                }))
                .then(op("prova")
                        .then(Commands.literal("auto").executes(c -> auto(c.getSource(), 8, 18))
                                .then(Commands.argument("da", IntegerArgumentType.integer(0, 200)).then(Commands.argument("a", IntegerArgumentType.integer(0, 200))
                                        .executes(c -> auto(c.getSource(), IntegerArgumentType.getInteger(c, "da"), IntegerArgumentType.getInteger(c, "a"))))))
                        .then(Commands.literal("mostra").then(Commands.argument("quale", StringArgumentType.word()).suggests(MONSTERS)
                                .executes(c -> show(c.getSource(), StringArgumentType.getString(c, "quale"), com.ascensore.people.Persona.STARE))
                                .then(Commands.argument("atto", IntegerArgumentType.integer(0, 25))
                                        .executes(c -> show(c.getSource(), StringArgumentType.getString(c, "quale"), IntegerArgumentType.getInteger(c, "atto"))))))
                        .then(Commands.literal("mano").executes(c -> with(c.getSource(), r -> {
                            r.auto(null);
                            return null;
                        }, "La leva è di nuovo vostra.")))));
    }

    private interface Do {
        @Nullable String on(Run run);
    }

    private static int with(CommandSourceStack source, Do what, String done) {
        Run r = Run.get();
        if (r == null) {
            source.sendFailure(Component.literal("L'ascensore è fermo: /ascensore avvia"));
            return 0;
        }
        String error = what.on(r);
        if (error != null) {
            source.sendFailure(Component.literal(error));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(done).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int told(CommandSourceStack source, String done) {
        for (String p : Settings.get().problems) {
            source.sendSuccess(() -> Component.literal("ascensore.json: " + p).withStyle(ChatFormatting.GOLD), false);
        }
        source.sendSuccess(() -> Component.literal(done).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int start(CommandSourceStack source, int floors, double minutes) {
        Settings s = Settings.get();
        int f = floors > 0 ? floors : s.floors;
        // fewer floors, less time, if nobody says how long
        double m = minutes > 0.0 ? minutes : floors > 0 ? s.minutes * f / s.floors : s.minutes;
        for (String p : s.problems) {
            source.sendSuccess(() -> Component.literal("ascensore.json: " + p).withStyle(ChatFormatting.GOLD), false);
        }
        String error = Run.start(source.getServer(), f, m);
        if (error != null) {
            source.sendFailure(Component.literal(error));
            return 0;
        }
        return 1;
    }

    private static int next(CommandSourceStack source, @Nullable String kind, @Nullable String scene, @Nullable String theme) {
        if (kind != null && Kind.byId(kind) == null) {
            source.sendFailure(Component.literal("Non c'è un mostro \"" + kind + "\". Ci sono: " + String.join(", ", Kind.all().stream().map(Kind::id).toList()) + "."));
            return 0;
        }
        if (scene != null && !Director.sceneNames().contains(scene)) {
            source.sendFailure(Component.literal("Non c'è una scena \"" + scene + "\". Ci sono: " + String.join(", ", Director.sceneNames()) + "."));
            return 0;
        }
        Theme t = theme == null ? null : Theme.byId(theme);
        if (theme != null && t == null) {
            source.sendFailure(Component.literal("Non c'è un corridoio \"" + theme + "\"."));
            return 0;
        }
        return with(source, r -> {
            r.want(kind, scene, t);
            return null;
        }, "Al prossimo piano: " + String.join(", ", java.util.stream.Stream.of(kind, scene, theme).filter(java.util.Objects::nonNull).toList()) + ".");
    }

    private static int show(CommandSourceStack source, String kind, int act) {
        net.minecraft.server.level.ServerLevel level = com.ascensore.world.Tower.level(source.getServer());
        String error = Kind.byId(kind) == null ? "Non c'è un mostro \"" + kind + "\"." : level == null ? "Manca la dimensione dell'ascensore." : com.ascensore.game.Show.start(level, kind, act);
        if (error != null) {
            source.sendFailure(Component.literal(error));
            return 0;
        }
        return told(source, "Ecco " + Kind.byId(kind).name() + " nella hall: /execute in ascensore:torre run tp @s 0.5 64 3 0 0");
    }

    private static int auto(CommandSourceStack source, int from, int to) {
        return with(source, r -> {
            r.auto(new Auto(from, to));
            return null;
        }, "La leva si tira da sola.");
    }

    private static int status(CommandSourceStack source) {
        Run r = Run.get();
        source.sendSuccess(() -> Component.literal(r == null ? "L'ascensore è fermo. Per partire: /ascensore avvia" : r.status()), false);
        return 1;
    }
}
