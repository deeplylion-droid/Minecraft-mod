package com.ondate.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.ondate.ai.Horde;
import com.ondate.ai.Raider;
import com.ondate.game.Game;
import com.ondate.game.GameData;
import com.ondate.game.Phase;
import com.ondate.item.ModItems;
import com.ondate.scenario.BossSpec;
import com.ondate.scenario.Group;
import com.ondate.scenario.Scenario;
import com.ondate.scenario.Scenarios;
import com.ondate.scenario.Wave;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * /ondate: everybody can see where the game is ({@code stato}); the operators can do from here everything the
 * remote does, and a few things more (for setting up and for the tests).
 */
public final class OndateCommand {
    private OndateCommand() {
    }

    private static final SuggestionProvider<CommandSourceStack> SCENARIOS = (c, b) -> SharedSuggestionProvider.suggest(Scenarios.ids(), b);

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    static LiteralArgumentBuilder<CommandSourceStack> op(String name) {
        return Commands.literal(name).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ondate")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("stato").executes(c -> status(c.getSource())))
                .then(op("prepara")
                        .executes(c -> prepare(c.getSource(), -1, null))
                        .then(Commands.argument("minuti", IntegerArgumentType.integer(0, 120))
                                .executes(c -> prepare(c.getSource(), IntegerArgumentType.getInteger(c, "minuti"), null))
                                .then(Commands.argument("scenario", StringArgumentType.word()).suggests(SCENARIOS)
                                        .executes(c -> prepare(c.getSource(), IntegerArgumentType.getInteger(c, "minuti"),
                                                StringArgumentType.getString(c, "scenario"))))))
                .then(op("ferma").executes(c -> reply(c.getSource(), Director.stop(c.getSource().getServer()), "Partita fermata.")))
                .then(op("prossima").executes(c -> reply(c.getSource(), Director.next(c.getSource().getServer()), "Avanti.")))
                .then(op("pausa").executes(c -> reply(c.getSource(), Director.pause(c.getSource().getServer(), true), "In pausa.")))
                .then(op("riprendi").executes(c -> reply(c.getSource(), Director.pause(c.getSource().getServer(), false), "Si riparte.")))
                .then(op("boss").executes(c -> reply(c.getSource(), Director.boss(c.getSource().getServer()), "Arriva il boss.")))
                .then(op("ondata").then(Commands.argument("numero", IntegerArgumentType.integer(1, 999))
                        .executes(c -> reply(c.getSource(), Director.jump(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "numero")),
                                "Ondata " + IntegerArgumentType.getInteger(c, "numero") + "."))))
                .then(op("tempo").then(Commands.argument("secondi", IntegerArgumentType.integer(-7200, 7200))
                        .executes(c -> reply(c.getSource(), Director.addTime(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "secondi")),
                                "Tempo cambiato."))))
                .then(op("centro")
                        .executes(c -> centre(c.getSource(), BlockPos.containing(c.getSource().getPosition())))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> centre(c.getSource(), BlockPosArgument.getBlockPos(c, "pos")))))
                .then(op("ricarica").executes(c -> reload(c.getSource())))
                .then(op("scenari").executes(c -> list(c.getSource())))
                .then(op("scenario").then(Commands.argument("nome", StringArgumentType.word()).suggests(SCENARIOS)
                        .executes(c -> reply(c.getSource(), Game.choose(c.getSource().getServer(), StringArgumentType.getString(c, "nome")),
                                "Prossima partita: " + StringArgumentType.getString(c, "nome") + "."))))
                .then(op("ripristina").then(Commands.argument("nome", StringArgumentType.word()).suggests((c, b) ->
                                SharedSuggestionProvider.suggest(List.of(Scenarios.DEFAULTS), b))
                        .executes(c -> restore(c.getSource(), StringArgumentType.getString(c, "nome")))))
                .then(op("regista").then(Commands.argument("giocatore", EntityArgument.player())
                        .executes(c -> director(c.getSource(), EntityArgument.getPlayer(c, "giocatore")))))
                .then(op("telecomando")
                        .executes(c -> give(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> give(c.getSource(), EntityArgument.getPlayers(c, "giocatori")))))
                .then(op("fuori").then(Commands.argument("giocatore", EntityArgument.player())
                        .executes(c -> out(c.getSource(), EntityArgument.getPlayer(c, "giocatore")))))
                .then(op("mob").executes(c -> mobs(c.getSource())))
                .then(AbyssCommand.node()));
    }

    static int reply(CommandSourceStack source, String error, String done) {
        if (error != null) {
            source.sendFailure(Component.literal(error));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(done).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int prepare(CommandSourceStack source, int minutes, String scenario) {
        MinecraftServer server = source.getServer();
        GameData d = GameData.get(server);
        if (scenario != null && Scenarios.get(scenario) == null) {
            source.sendFailure(Component.literal("Non c'è uno scenario '" + scenario + "'. Ci sono: " + String.join(", ", Scenarios.ids())));
            return 0;
        }
        int m = minutes;
        if (m < 0) {
            Scenario sc = Scenarios.get(scenario != null ? scenario : d.selected);
            if (sc == null) {
                sc = Scenarios.preferred();
            }
            m = sc == null ? d.minutes : sc.prepMinutes();
        }
        ServerPlayer by = source.getPlayer();
        String error = Game.prepare(server, by, source.getLevel(), source.getPosition(), m, scenario);
        if (error == null) {
            equip(server, by);
        }
        return reply(source, error, "Preparazione: " + m + " minuti.");
    }

    /** One command is enough: who prepares gets the remote (and is the director, if there is none yet). */
    static void equip(MinecraftServer server, ServerPlayer by) {
        GameData d = GameData.get(server);
        if (by != null) {
            if (d.director == null) {
                d.director = by.getUUID();
                d.directorName = by.getGameProfile().name();
                d.changed();
                Game.syncSoon();
            }
            if (!by.getInventory().contains(st -> st.is(ModItems.TELECOMANDO))) {
                ItemStack stack = new ItemStack(ModItems.TELECOMANDO);
                if (!by.getInventory().add(stack)) {
                    by.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
                }
            }
        }
    }

    private static int centre(CommandSourceStack source, BlockPos pos) {
        return reply(source, Director.centre(source.getServer(), source.getLevel(), pos), "Centro del bunker: " + pos.toShortString() + ".");
    }

    private static int reload(CommandSourceStack source) {
        List<String> news = new ArrayList<>();
        String report = Scenarios.reload(source.getServer(), news);
        source.sendSuccess(() -> Component.literal("Ondate: " + report).withStyle(ChatFormatting.GREEN), false);
        for (String n : news) {
            source.sendSuccess(() -> Component.literal("⚠ " + n).withStyle(ChatFormatting.GOLD), false);
        }
        return 1;
    }

    private static int restore(CommandSourceStack source, String name) {
        try {
            if (!Scenarios.restore(name)) {
                source.sendFailure(Component.literal("'" + name + "' non è uno scenario della mod (" + String.join(", ", Scenarios.DEFAULTS) + ")."));
                return 0;
            }
        } catch (java.io.IOException e) {
            source.sendFailure(Component.literal("Non riesco a scrivere il file: " + e.getMessage()));
            return 0;
        }
        Scenarios.reload(source.getServer(), null);
        source.sendSuccess(() -> Component.literal("Scenario '" + name + "' rimesso com'era (il vecchio è in " + name + ".json.vecchio).")
                .withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int list(CommandSourceStack source) {
        for (Scenario s : Scenarios.all()) {
            MutableComponent line = Component.literal("• " + s.id()).withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal(" " + s.name() + ": " + s.waveCount() + " ondate, boss " + (s.boss() == null ? "nessuno" : s.boss().name()))
                            .withStyle(ChatFormatting.WHITE));
            if (!s.problems().isEmpty()) {
                line.append(Component.literal(" (" + s.problems().size() + " avvisi)").withStyle(ChatFormatting.GOLD));
            }
            source.sendSuccess(() -> line, false);
            for (String pr : s.problems()) {
                source.sendSuccess(() -> Component.literal("   ⚠ " + pr).withStyle(ChatFormatting.GOLD), false);
            }
            int i = 0;
            for (Wave w : s.waves()) {
                i++;
                StringBuilder b = new StringBuilder();
                for (Group g : w.groups()) {
                    if (!b.isEmpty()) {
                        b.append(", ");
                    }
                    b.append(g.count(0)).append(g.perPlayer() > 0 ? "+" : "").append(" ").append(g.mob()).append(" (").append(g.side().id).append(")");
                }
                int n = i;
                source.sendSuccess(() -> Component.literal("   " + n + ". " + w.name() + ": " + b).withStyle(ChatFormatting.GRAY), false);
            }
            BossSpec boss = s.boss();
            if (boss != null) {
                source.sendSuccess(() -> Component.literal("   boss: " + boss.name() + " = " + boss.mob() + " ×" + boss.scale() + ", vita " + boss.health())
                        .withStyle(ChatFormatting.GRAY), false);
            }
        }
        return 1;
    }

    private static int status(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        GameData d = GameData.get(server);
        if (com.ondate.abyss.Abyss.running(server)) {
            return AbyssCommand.status(source);
        }
        Scenario sc = Scenarios.get(d.phase.running() ? d.scenario : d.selected);
        if (sc == null) {
            sc = Scenarios.preferred();
        }
        String scenario = sc == null ? "-" : sc.id();
        StringBuilder b = new StringBuilder();
        b.append("Ondate: ").append(phaseName(d.phase));
        if (d.paused) {
            b.append(" (in pausa)");
        }
        b.append(", scenario ").append(scenario);
        if (d.phase.running() && sc != null) {
            b.append(", ondata ").append(Math.min(d.wave + 1, sc.waveCount() + 1)).append("/").append(sc.waveCount());
            if (d.phase == Phase.PREPARING || d.phase == Phase.ALARM || d.phase == Phase.PAUSE) {
                b.append(", ").append(d.remaining / 20).append(" s");
            }
            b.append(", mob ").append(Horde.count(d.gameId));
            b.append(", vivi ").append(d.alive()).append("/").append(d.members.size());
        }
        b.append(", centro ").append(d.hasCentre ? d.centre.toShortString() : "-");
        b.append(", regista ").append(d.directorName.isEmpty() ? "-" : d.directorName);
        String text = b.toString();
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static String phaseName(Phase p) {
        return switch (p) {
            case IDLE -> "nessuna partita";
            case PREPARING -> "costruzione";
            case ALARM -> "allarme";
            case WAVE -> "ondata";
            case PAUSE -> "pausa tra le ondate";
            case BOSS -> "boss";
            case VICTORY -> "vittoria";
            case DEFEAT -> "sconfitta";
        };
    }

    private static int director(CommandSourceStack source, ServerPlayer p) {
        GameData d = GameData.get(source.getServer());
        d.director = p.getUUID();
        d.directorName = p.getGameProfile().name();
        d.changed();
        Game.syncSoon();
        source.sendSuccess(() -> Component.literal("Il regista è " + d.directorName + ".").withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int give(CommandSourceStack source, Collection<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            ItemStack stack = new ItemStack(ModItems.TELECOMANDO);
            if (!p.getInventory().add(stack)) {
                p.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
        int n = players.size();
        source.sendSuccess(() -> Component.literal("Telecomando dato a " + n + " giocatori.").withStyle(ChatFormatting.GREEN), false);
        return n;
    }

    private static int out(CommandSourceStack source, ServerPlayer p) {
        GameData d = GameData.get(source.getServer());
        if (!d.members.containsKey(p.getUUID())) {
            source.sendFailure(Component.literal(p.getGameProfile().name() + " non è in partita."));
            return 0;
        }
        p.kill((ServerLevel) p.level());
        return 1;
    }

    /** Where the creatures of the game are and what they do (for the tests). */
    private static int mobs(CommandSourceStack source) {
        GameData d = GameData.get(source.getServer());
        List<Raider> all = Horde.all();
        source.sendSuccess(() -> Component.literal("Mob della partita: " + all.size()), false);
        int shown = 0;
        for (Raider r : all) {
            if (shown++ >= 30) {
                break;
            }
            String line = String.format(java.util.Locale.ROOT, "%s %s %.1f %.1f %.1f vita %.0f/%.0f%s%s%s ondata %d", r.mob.getType().toShortString(),
                    r.mob.getUUID().toString().substring(0, 8), r.mob.getX(), r.mob.getY(), r.mob.getZ(), r.mob.getHealth(), r.mob.getMaxHealth(),
                    r.engaged() ? " attacca" : "", r.breaking() != null ? " rompe " + r.breaking().toShortString() : "",
                    r.mob.getTarget() != null ? " -> " + r.mob.getTarget().getName().getString() : "", r.info.wave() + 1);
            source.sendSuccess(() -> Component.literal(line).withStyle(ChatFormatting.GRAY), false);
        }
        return all.size();
    }
}
