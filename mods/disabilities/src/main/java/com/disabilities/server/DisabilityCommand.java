package com.disabilities.server;

import com.disabilities.condition.Condition;
import com.disabilities.condition.HandAction;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.condition.Taken;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * /disabilita: everybody can list conditions and read what they do; operators can reopen the
 * chooser, assign, randomize, remove, and trigger episodes (handy for testing and for the video).
 */
public final class DisabilityCommand {
    private DisabilityCommand() {
    }

    private static final SuggestionProvider<CommandSourceStack> CONDITIONS = (c, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Condition.values()).map(x -> x.command), b);
    private static final List<String> EVENTS = List.of("sonno", "tic", "starnuto", "inciampo", "blocco", "dimenticanza", "ferita",
            "sveglia", "fiato", "botta", "tonfo", "dolore", "schiena", "mano", "schiaffo", "lancio", "pugno", "furto", "saluto",
            "strattone", "occhi",
            // 1.2.0
            "frattura", "frattura_gamba", "frattura_braccio", "gesso_via", "zucchero_basso", "zucchero_alto", "svenimento", "insulina",
            "panico", "aura", "mal_di_testa", "nausea", "vomito", "sonnambulo", "risveglio");
    /** Argument names of /disabilita assegna, one per condition. */
    private static final String[] SLOTS = {"prima", "seconda", "terza", "quarta", "quinta", "sesta"};
    private static final SuggestionProvider<CommandSourceStack> EVENT_NAMES = (c, b) -> SharedSuggestionProvider.suggest(EVENTS, b);

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("disabilita");
        root
                .executes(c -> mine(c.getSource()))
                .then(Commands.literal("lista").executes(c -> list(c.getSource())))
                .then(Commands.literal("info")
                        .then(Commands.argument("condizione", StringArgumentType.word()).suggests(CONDITIONS)
                                .executes(c -> info(c.getSource(), condition(c, "condizione")))))
                .then(Commands.literal("scegli").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> reopen(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> reopen(c.getSource(), EntityArgument.getPlayers(c, "giocatori")))))
                .then(Commands.literal("assegna").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .then(assignChain(0))))
                .then(Commands.literal("casuale").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> random(c.getSource(), List.of(c.getSource().getPlayerOrException()), 0))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> random(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), 0))
                                .then(Commands.argument("quante", IntegerArgumentType.integer(1, Condition.MOST))
                                        .executes(c -> random(c.getSource(), EntityArgument.getPlayers(c, "giocatori"),
                                                IntegerArgumentType.getInteger(c, "quante"))))))
                .then(Commands.literal("togli").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> remove(c.getSource(), EntityArgument.getPlayers(c, "giocatori")))))
                .then(Commands.literal("cambio").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> rerollNow(c.getSource()))
                        .then(Commands.literal("ora").executes(c -> rerollNow(c.getSource())))
                        .then(Commands.literal("pausa").executes(c -> pause(c.getSource(), true)))
                        .then(Commands.literal("riprendi").executes(c -> pause(c.getSource(), false)))
                        .then(Commands.literal("tra").then(Commands.argument("secondi", IntegerArgumentType.integer(1, 86400))
                                .executes(c -> rerollIn(c.getSource(), IntegerArgumentType.getInteger(c, "secondi")))))
                        .then(Commands.literal("stato").executes(c -> rerollStatus(c.getSource()))))
                .then(Commands.literal("evento").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("tipo", StringArgumentType.word()).suggests(EVENT_NAMES)
                                .executes(c -> event(c.getSource(), StringArgumentType.getString(c, "tipo"),
                                        List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("giocatori", EntityArgument.players())
                                        .executes(c -> event(c.getSource(), StringArgumentType.getString(c, "tipo"),
                                                EntityArgument.getPlayers(c, "giocatori"))))));
        root.then(AllCommand.tutte());
        com.disabilities.world.WorldCommand.add(root);
        dispatcher.register(root);
        AllCommand.alias(dispatcher);
    }

    /** prima [seconda [terza ...]]: any number of conditions from 1 to {@link Condition#MOST}. */
    private static RequiredArgumentBuilder<CommandSourceStack, String> assignChain(int index) {
        RequiredArgumentBuilder<CommandSourceStack, String> arg = Commands.argument(SLOTS[index], StringArgumentType.word()).suggests(CONDITIONS)
                .executes(c -> assign(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), conditions(c, index + 1)));
        if (index + 1 < SLOTS.length) {
            arg.then(assignChain(index + 1));
        }
        return arg;
    }

    private static List<Condition> conditions(CommandContext<CommandSourceStack> c, int count) throws CommandSyntaxException {
        List<Condition> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(condition(c, SLOTS[i]));
        }
        return out;
    }

    private static Condition condition(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        String id = StringArgumentType.getString(c, name);
        Condition condition = Condition.byId(id);
        if (condition == null) {
            throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                    Component.translatable("disabilities.command.unknown", id)).create();
        }
        return condition;
    }

    private static MutableComponent describeAll(long mask) {
        MutableComponent out = Component.empty();
        List<Condition> list = Picks.list(mask);
        if (list.isEmpty()) {
            return Component.translatable("disabilities.command.none").withStyle(ChatFormatting.DARK_GRAY);
        }
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) {
                out.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
            }
            out.append(Chooser.describe(list.get(i)));
        }
        return out;
    }

    private static int mine(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Picks picks = ModData.picks(player);
        source.sendSuccess(() -> Component.translatable("disabilities.command.yours", describeAll(picks.mask())), false);
        for (Condition c : picks.list()) {
            source.sendSuccess(() -> Component.literal(" - ").append(c.displayName().withStyle(s -> s.withColor(c.color)))
                    .append(Component.literal(": ")).append(c.forYou().withStyle(ChatFormatting.GRAY)), false);
        }
        source.sendSuccess(() -> rerollLine(source.getServer()), false);
        return picks.list().size();
    }

    private static int list(CommandSourceStack source) {
        Taken taken = Chooser.taken(source.getServer());
        List<Map.Entry<UUID, Taken.Entry>> entries = new ArrayList<>(taken.entries().entrySet());
        entries.sort((a, b) -> a.getValue().name().compareToIgnoreCase(b.getValue().name()));
        source.sendSuccess(() -> Component.translatable("disabilities.command.list_header", entries.size()).withStyle(ChatFormatting.GOLD), false);
        for (Map.Entry<UUID, Taken.Entry> e : entries) {
            ServerPlayer online = source.getServer().getPlayerList().getPlayer(e.getKey());
            Component name = online != null ? online.getDisplayName()
                    : Component.literal(e.getValue().name()).withStyle(ChatFormatting.DARK_GRAY);
            source.sendSuccess(() -> Component.empty().append(name).append(Component.literal(": ")).append(describeAll(e.getValue().mask())), false);
        }
        for (ServerPlayer player : source.getServer().getPlayerList().getPlayers()) {
            if (Chooser.isChoosing(player)) {
                source.sendSuccess(() -> Component.translatable("disabilities.command.choosing", player.getDisplayName())
                        .withStyle(ChatFormatting.GRAY), false);
            }
        }
        int free = 0;
        long used = 0;
        for (Map.Entry<UUID, Taken.Entry> e : entries) {
            used |= e.getValue().mask();
        }
        for (Condition c : Condition.values()) {
            if ((used & c.bit()) == 0) {
                free++;
            }
        }
        int freeCount = free;
        source.sendSuccess(() -> Component.translatable("disabilities.command.free", freeCount).withStyle(ChatFormatting.GRAY), false);
        return entries.size();
    }

    private static int info(CommandSourceStack source, Condition c) {
        source.sendSuccess(() -> Chooser.describe(c), false);
        source.sendSuccess(() -> Component.translatable("disabilities.command.for_you", c.forYou()).withStyle(ChatFormatting.GRAY), false);
        source.sendSuccess(() -> Component.translatable("disabilities.command.for_others", c.forOthers()).withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int reopen(CommandSourceStack source, Collection<ServerPlayer> players) {
        if (AllAtOnce.on(source.getServer())) {
            source.sendFailure(Component.translatable("disabilities.command.all_on"));
            return 0;
        }
        for (ServerPlayer player : players) {
            Chooser.clear(player, true);
        }
        source.sendSuccess(() -> Component.translatable("disabilities.command.reopened", players.size()), true);
        return players.size();
    }

    private static int assign(CommandSourceStack source, Collection<ServerPlayer> players, List<Condition> list) throws CommandSyntaxException {
        if (AllAtOnce.on(source.getServer())) {
            source.sendFailure(Component.translatable("disabilities.command.all_on"));
            return 0;
        }
        long mask = 0;
        for (int i = 0; i < list.size(); i++) {
            Condition a = list.get(i);
            for (int j = 0; j < i; j++) {
                Condition b = list.get(j);
                if (a == b) {
                    throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                            Component.translatable("disabilities.command.twice", a.displayName())).create();
                }
                if (!a.compatibleWith(b)) {
                    throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                            Component.translatable("disabilities.command.incompatible", b.displayName(), a.displayName())).create();
                }
            }
            mask |= a.bit();
        }
        for (ServerPlayer player : players) {
            Chooser.assign(player, mask, true);
        }
        return players.size();
    }

    /** {@code count} 0 = the smallest number the rules allow. */
    private static int random(CommandSourceStack source, Collection<ServerPlayer> players, int count) {
        if (AllAtOnce.on(source.getServer())) {
            source.sendFailure(Component.translatable("disabilities.command.all_on"));
            return 0;
        }
        int done = 0;
        net.minecraft.server.MinecraftServer server = source.getServer();
        int n = count > 0 ? count : Reroll.randomMode(server) ? Reroll.perPlayer(server) : ModRules.minPicks(server);
        for (ServerPlayer player : players) {
            long before = ModData.picks(player).mask();
            long mask = Reroll.randomHand(server, player, n, before);
            if (mask < 0) {
                source.sendFailure(Component.translatable("disabilities.command.no_free", player.getDisplayName()));
                continue;
            }
            Reroll.sendDealt(player, 0, before, mask, null);
            Chooser.assign(player, mask, true);
            done++;
        }
        return done;
    }

    private static int remove(CommandSourceStack source, Collection<ServerPlayer> players) {
        if (AllAtOnce.on(source.getServer())) {
            source.sendFailure(Component.translatable("disabilities.command.all_on"));
            return 0;
        }
        for (ServerPlayer player : players) {
            Chooser.clear(player, false);
        }
        source.sendSuccess(() -> Component.translatable("disabilities.command.removed", players.size()), true);
        return players.size();
    }

    /** "New conditions in 9:41" (or why it is not counting). */
    private static Component rerollLine(net.minecraft.server.MinecraftServer server) {
        int mode = Reroll.mode(server);
        String time = Reroll.time(Reroll.left(server));
        return switch (mode) {
            case Reroll.MODE_OFF -> Component.translatable("disabilities.command.reroll_off").withStyle(ChatFormatting.GRAY);
            case Reroll.MODE_PAUSED -> Component.translatable("disabilities.command.reroll_paused", time).withStyle(ChatFormatting.GOLD);
            case Reroll.MODE_CHOOSING -> Component.translatable("disabilities.command.reroll_choosing", time).withStyle(ChatFormatting.GOLD);
            case Reroll.MODE_NOBODY, Reroll.MODE_HELD -> Component.translatable("disabilities.command.reroll_waiting", time).withStyle(ChatFormatting.GOLD);
            default -> Component.translatable("disabilities.command.reroll_in", time).withStyle(ChatFormatting.GOLD);
        };
    }

    private static int rerollNow(CommandSourceStack source) {
        if (AllAtOnce.on(source.getServer())) {
            source.sendFailure(Component.translatable("disabilities.command.all_on"));
            return 0;
        }
        if (!Reroll.rerollNow(source.getServer())) {
            source.sendFailure(Component.translatable("disabilities.command.reroll_nobody"));
            return 0;
        }
        return 1;
    }

    private static int pause(CommandSourceStack source, boolean paused) {
        Reroll.pause(source.getServer(), paused);
        source.sendSuccess(() -> Component.translatable(paused ? "disabilities.command.reroll_pause" : "disabilities.command.reroll_resume",
                Reroll.time(Reroll.left(source.getServer()))), true);
        return 1;
    }

    private static int rerollIn(CommandSourceStack source, int seconds) {
        Reroll.setLeft(source.getServer(), seconds * 20);
        source.sendSuccess(() -> Component.translatable("disabilities.command.reroll_set", Reroll.time(seconds * 20)), true);
        return seconds;
    }

    private static int rerollStatus(CommandSourceStack source) {
        net.minecraft.server.MinecraftServer server = source.getServer();
        source.sendSuccess(() -> rerollLine(server), false);
        source.sendSuccess(() -> Component.translatable("disabilities.command.reroll_round", Reroll.clock(server).round(),
                Reroll.period(server) / 1200).withStyle(ChatFormatting.GRAY), false);
        return Reroll.clock(server).round();
    }

    private static int event(CommandSourceStack source, String type, Collection<ServerPlayer> players) throws CommandSyntaxException {
        if (!EVENTS.contains(type)) {
            throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
                    Component.translatable("disabilities.command.unknown_event", type, String.join(", ", EVENTS))).create();
        }
        for (ServerPlayer player : players) {
            switch (type) {
                case "sonno" -> Ailments.fallAsleep(player, 140, false);
                case "sveglia" -> Ailments.wake(player, null);
                case "tic" -> Ailments.tic(player, -1);
                case "starnuto" -> Ailments.sneeze(player);
                case "inciampo" -> Ailments.stumble(player);
                case "blocco" -> Ailments.freeze(player, 60);
                case "dimenticanza" -> Ailments.forgetInventory(player);
                case "ferita" -> player.hurtServer(player.level(), player.level().damageSources().generic(), 2.0F);
                case "fiato" -> player.setAirSupply(0);
                case "botta" -> Ailments.bonkNow(player);
                case "tonfo" -> Ailments.land(player, 3.0);
                case "dolore" -> Ailments.earPainNow(player);
                case "schiena" -> Ailments.spasm(player, 70);
                case "mano" -> Ailments.alienHand(player, null);
                case "schiaffo" -> Ailments.alienHand(player, HandAction.SLAP);
                case "lancio" -> Ailments.alienHand(player, HandAction.THROW);
                case "pugno" -> Ailments.alienHand(player, HandAction.PUNCH);
                case "furto" -> Ailments.alienHand(player, HandAction.STEAL);
                case "saluto" -> Ailments.alienHand(player, HandAction.WAVE);
                case "strattone" -> Ailments.alienHand(player, HandAction.PULL);
                case "occhi" -> Ailments.alienHand(player, HandAction.COVER);
                case "frattura" -> MoreAilments.breakBone(player, player.getRandom().nextInt(4));
                case "frattura_gamba" -> MoreAilments.breakBone(player, player.getRandom().nextBoolean()
                        ? com.disabilities.condition.Symptoms.LEG_R : com.disabilities.condition.Symptoms.LEG_L);
                case "frattura_braccio" -> MoreAilments.breakBone(player, MoreAilments.mainArm(player));
                case "gesso_via" -> MoreAilments.set(player, ModData.symptoms(player).withCast(0, 0).withCast(1, 0).withCast(2, 0).withCast(3, 0));
                case "zucchero_basso" -> MoreAilments.setSugar(player, MoreAilments.SUGAR_FAINT + 4);
                case "zucchero_alto" -> MoreAilments.setSugar(player, MoreAilments.SUGAR_VERY_HIGH + 10);
                case "svenimento" -> MoreAilments.faint(player);
                case "insulina" -> MoreAilments.insulin(player);
                case "panico" -> MoreAilments.panicAttack(player);
                case "aura" -> MoreAilments.aura(player);
                case "mal_di_testa" -> MoreAilments.startHeadache(player);
                case "nausea" -> MoreAilments.set(player, ModData.symptoms(player).withQueasy(80));
                case "vomito" -> MoreAilments.vomit(player);
                case "sonnambulo" -> MoreAilments.sleepwalk(player, 260);
                case "risveglio" -> MoreAilments.wakeWalker(player, null);
                default -> {
                }
            }
        }
        return players.size();
    }
}
