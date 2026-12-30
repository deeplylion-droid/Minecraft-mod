package com.canta.server;

import com.canta.config.Settings;
import com.canta.game.Calibration;
import com.canta.game.Member;
import com.canta.game.Show;
import com.canta.game.ShowData;
import com.canta.guide.Guide;
import com.canta.voice.Microphone;
import com.canta.world.WorldCommand;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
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
 * /canta: "avvia <singer>" before recording and "ferma" at the end are enough; the rest is for setting up and for the tests.
 * Everybody can ask how it is going.
 */
public final class CantaCommand {
    private CantaCommand() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("canta")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("stato").executes(c -> status(c.getSource())))
                .then(op("avvia").then(Commands.argument("cantante", EntityArgument.player()).executes(c -> {
                    ServerPlayer singer = EntityArgument.getPlayer(c, "cantante");
                    return reply(c.getSource(), Show.start(c.getSource().getServer(), c.getSource().getPlayer(), singer),
                            "Si comincia: canta " + singer.getGameProfile().name() + ". " + (Microphone.present() ? "Verde quando canta, rosso quando tace." : "Simple Voice Chat non c'è: canta tenendo premuto Z."));
                })))
                .then(op("ferma").executes(c -> reply(c.getSource(), Show.stop(c.getSource().getServer()), "Spettacolo finito: potete muovervi.")))
                .then(op("cantante").then(Commands.argument("cantante", EntityArgument.player()).executes(c -> {
                    ServerPlayer singer = EntityArgument.getPlayer(c, "cantante");
                    return reply(c.getSource(), Show.change(c.getSource().getServer(), singer), "Ora canta " + singer.getGameProfile().name() + ".");
                })))
                .then(op("pausa").executes(c -> reply(c.getSource(), Show.pause(c.getSource().getServer(), true), "In pausa: ci si muove liberamente finché non scrivi /canta riprendi.")))
                .then(op("riprendi").executes(c -> reply(c.getSource(), Show.pause(c.getSource().getServer(), false), "Si riparte.")))
                .then(op("soglia").executes(c -> level(c.getSource(), null))
                        .then(Commands.argument("numero", IntegerArgumentType.integer(0, 100)).executes(c -> byHand(c.getSource(), IntegerArgumentType.getInteger(c, "numero"))))
                        .then(Commands.argument("cantante", EntityArgument.player()).executes(c -> level(c.getSource(), EntityArgument.getPlayer(c, "cantante")))))
                .then(op("luce")
                        .then(Commands.literal("verde").executes(c -> light(c.getSource(), true, "Luce verde a mano (per tornare alla voce: /canta luce voce).")))
                        .then(Commands.literal("rosso").executes(c -> light(c.getSource(), false, "Luce rossa a mano (per tornare alla voce: /canta luce voce).")))
                        .then(Commands.literal("voce").executes(c -> light(c.getSource(), null, "La luce segue di nuovo la voce."))))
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

    private static int light(CommandSourceStack source, @Nullable Boolean green, String done) {
        Show.hold(green);
        return reply(source, null, done);
    }

    private static int level(CommandSourceStack source, @Nullable ServerPlayer singer) {
        ServerPlayer p = singer != null ? singer : Show.singer(source.getServer(), ShowData.get(source.getServer()));
        p = p != null ? p : source.getPlayer();
        if (p == null) {
            return reply(source, "Chi canta? /canta soglia <cantante>", "");
        }
        return reply(source, Calibration.start(source.getServer(), source.getPlayer(), p), "Ascolto " + p.getGameProfile().name() + ": prima un po' di silenzio, poi canta.");
    }

    private static int byHand(CommandSourceStack source, int value) {
        try {
            return reply(source, Settings.saveThreshold(value) ? null : "Nel file canta.json non trovo la voce \"soglia\".", "Soglia: " + value + " (salvata in canta.json).");
        } catch (IOException e) {
            return reply(source, "Non riesco a scrivere il file: " + e.getMessage(), "");
        }
    }

    private static int step(CommandSourceStack source, int n, boolean relative) {
        MinecraftServer server = source.getServer();
        if (ShowData.get(server).phase == ShowData.Phase.IDLE) {
            return reply(source, "La guida si vede solo a spettacolo iniziato (/canta avvia <cantante>).", "");
        }
        int index = relative ? Guide.journey(server).current(Guide.route(server)) + n : n;
        Guide.setCurrent(server, index);
        return reply(source, null, "Tappa " + (Guide.journey(server).current(Guide.route(server)) + 1) + ".");
    }

    private static int reload(CommandSourceStack source) {
        Settings.load();
        Show.settingsChanged(source.getServer());
        return afterReload(source, "File riletto.");
    }

    private static int restore(CommandSourceStack source) {
        try {
            Settings.restore();
        } catch (IOException e) {
            return reply(source, "Non riesco a scrivere il file: " + e.getMessage(), "");
        }
        Show.settingsChanged(source.getServer());
        return afterReload(source, "File rimesso com'era (il tuo è in canta.json.vecchio).");
    }

    private static int afterReload(CommandSourceStack source, String done) {
        source.sendSuccess(() -> Component.literal(done).withStyle(ChatFormatting.GREEN), false);
        for (String p : Settings.get().problems) {
            source.sendSuccess(() -> Component.literal("⚠ " + p).withStyle(ChatFormatting.GOLD), false);
        }
        return 1;
    }

    private static int status(CommandSourceStack source) {
        ShowData d = ShowData.get(source.getServer());
        Settings s = Settings.get();
        String text = switch (d.phase) {
            case IDLE -> "Canta e Cammina: nessuno spettacolo (per cominciare: /canta avvia <cantante>).";
            case OPENING -> "Canta e Cammina: si alza il sipario.";
            case RUNNING -> "Canta e Cammina: in scena da " + Show.clock(d.elapsed) + (d.paused ? " (in pausa)" : d.green ? ", luce VERDE" : ", luce ROSSA") + ".";
            case FINISHED -> "Canta e Cammina: drago battuto in " + Show.clock(d.elapsed) + " (per chiudere: /canta ferma).";
        };
        source.sendSuccess(() -> Component.literal(text), false);
        if (d.phase == ShowData.Phase.IDLE) {
            return 1;
        }
        source.sendSuccess(() -> Component.literal(" ♪ " + d.singerName + ": ha cantato " + Show.clock(d.sung) + ", la volta più lunga " + Show.clock(d.longest) + ", si è fermata " + d.stops
                + (d.stops == 1 ? " volta" : " volte") + " (soglia " + Math.round(s.threshold) + ", ora volume " + Microphone.level() + ")").withStyle(ChatFormatting.LIGHT_PURPLE), false);
        for (Member m : Show.ranking(d)) {
            source.sendSuccess(() -> Component.literal(" ♥ " + m.name + ": " + hearts(m.hearts) + " persi, " + m.deaths + (m.deaths == 1 ? " morte" : " morti")).withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }

    public static String hearts(float h) {
        String n = h == Math.rint(h) ? String.valueOf((int) h) : String.valueOf(Math.round(h * 10.0F) / 10.0F).replace('.', ',');
        return n + (h == 1.0F ? " cuore" : " cuori");
    }
}
