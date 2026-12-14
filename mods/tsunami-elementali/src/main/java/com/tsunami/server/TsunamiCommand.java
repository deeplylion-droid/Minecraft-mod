package com.tsunami.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.tsunami.bunker.Bunker;
import com.tsunami.bunker.Upgrade;
import com.tsunami.element.Element;
import com.tsunami.entity.ElementalBoss;
import com.tsunami.game.Game;
import com.tsunami.game.Phase;
import com.tsunami.game.TsunamiData;
import com.tsunami.power.Power;
import com.tsunami.siege.Bosses;
import com.tsunami.siege.Siege;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * /tsunami: everybody sees where the game is; operators move it on (for the tests and for the video):
 * the next tsunami now, the next phase, the element, the essences, the bunker's upgrades for free, the
 * boss and its attacks.
 */
public final class TsunamiCommand {
    private TsunamiCommand() {
    }

    private static final SimpleCommandExceptionType NO_BUNKER = new SimpleCommandExceptionType(Component.translatable("tsunami.command.no_bunker"));
    private static final SimpleCommandExceptionType UNKNOWN = new SimpleCommandExceptionType(Component.translatable("tsunami.command.unknown"));
    private static final SimpleCommandExceptionType CANNOT = new SimpleCommandExceptionType(Component.translatable("tsunami.command.cannot"));

    private static final SuggestionProvider<CommandSourceStack> ELEMENTS = (c, b) -> {
        List<String> names = new ArrayList<>();
        for (Element e : Element.ALL) {
            names.add(e.id);
        }
        return SharedSuggestionProvider.suggest(names, b);
    };
    private static final SuggestionProvider<CommandSourceStack> ELEMENTS_ALL = (c, b) -> {
        List<String> names = new ArrayList<>();
        for (Element e : Element.ALL) {
            names.add(e.id);
        }
        names.add("tutte");
        return SharedSuggestionProvider.suggest(names, b);
    };
    private static final SuggestionProvider<CommandSourceStack> UPGRADES = (c, b) -> {
        List<String> names = new ArrayList<>();
        for (Upgrade u : Upgrade.values()) {
            names.add(u.id);
        }
        names.add("tutto");
        return SharedSuggestionProvider.suggest(names, b);
    };

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tsunami")
                .executes(c -> info(c.getSource()))
                .then(Commands.literal("stato").executes(c -> info(c.getSource())))
                .then(Commands.literal("prossimo").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> next(c.getSource())))
                .then(Commands.literal("salta").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> skip(c.getSource())))
                .then(Commands.literal("elemento").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("elemento", StringArgumentType.word()).suggests(ELEMENTS)
                                .executes(c -> element(c.getSource(), StringArgumentType.getString(c, "elemento")))))
                .then(Commands.literal("ricomincia").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> restart(c.getSource(), false))
                        .then(Commands.literal("tutto").executes(c -> restart(c.getSource(), true))))
                .then(Commands.literal("essenze").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("elemento", StringArgumentType.word()).suggests(ELEMENTS_ALL)
                                .then(Commands.argument("quante", IntegerArgumentType.integer(-9999, 9999))
                                        .executes(c -> essences(c.getSource(), StringArgumentType.getString(c, "elemento"),
                                                IntegerArgumentType.getInteger(c, "quante"))))))
                .then(Commands.literal("compra").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("cosa", StringArgumentType.word()).suggests(UPGRADES)
                                .executes(c -> grant(c.getSource(), StringArgumentType.getString(c, "cosa")))))
                .then(Commands.literal("bunker").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> bunker(c.getSource())))
                .then(Commands.literal("poteri").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> powers(c.getSource())))
                .then(Commands.literal("cupola").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("integrita", IntegerArgumentType.integer(0, 100))
                                .executes(c -> dome(c.getSource(), IntegerArgumentType.getInteger(c, "integrita")))))
                .then(Commands.literal("assedio").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> siege(c.getSource())))
                .then(Commands.literal("boss").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> boss(c.getSource()))
                        .then(Commands.literal("attacco")
                                .then(Commands.argument("quale", IntegerArgumentType.integer(0, 4))
                                        .executes(c -> attack(c.getSource(), IntegerArgumentType.getInteger(c, "quale")))))
                        .then(Commands.literal("muori").executes(c -> bossDies(c.getSource())))));
    }

    private static TsunamiData data(CommandSourceStack src) {
        return TsunamiData.get(src.getServer());
    }

    private static TsunamiData bunkerData(CommandSourceStack src) throws CommandSyntaxException {
        TsunamiData d = data(src);
        if (!d.bunker) {
            throw NO_BUNKER.create();
        }
        return d;
    }

    private static int info(CommandSourceStack src) {
        MinecraftServer server = src.getServer();
        TsunamiData d = data(src);
        if (!d.bunker) {
            src.sendSuccess(() -> Component.translatable("tsunami.command.info.none").withStyle(ChatFormatting.YELLOW), false);
            return 0;
        }
        long now = server.overworld().getGameTime();
        Element e = d.element();
        MutableComponent bank = Component.empty();
        for (Element x : Element.ALL) {
            bank.append(x.amount(d.bank[x.ordinal()])).append("  ");
        }
        int bought = Long.bitCount(d.upgrades);
        Component phase = Component.translatable("tsunami.phase." + d.phase.name().toLowerCase(java.util.Locale.ROOT));
        long left = d.phaseEnd > now ? (d.phaseEnd - now) / 20 : -1;
        src.sendSuccess(() -> Component.translatable("tsunami.command.info", e == null ? Component.translatable("tsunami.command.info.won") : e.title(),
                phase, left < 0 ? Component.literal("-") : Component.literal(left + " s"), Math.round(d.integrity), d.tsunamis), false);
        src.sendSuccess(() -> Component.translatable("tsunami.command.info.bank", bank, bought, Upgrade.values().length,
                Siege.alive()), false);
        return 1;
    }

    private static int next(CommandSourceStack src) throws CommandSyntaxException {
        bunkerData(src);
        if (!Game.callNow(src.getServer())) {
            throw CANNOT.create();
        }
        src.sendSuccess(() -> Component.translatable("tsunami.command.next"), true);
        return 1;
    }

    private static int skip(CommandSourceStack src) throws CommandSyntaxException {
        TsunamiData d = bunkerData(src);
        Phase before = d.phase;
        Game.skip(src.getServer());
        src.sendSuccess(() -> Component.translatable("tsunami.command.skip", Component.translatable("tsunami.phase." + before.name().toLowerCase(
                java.util.Locale.ROOT))), true);
        return 1;
    }

    private static int element(CommandSourceStack src, String name) throws CommandSyntaxException {
        Element e = Element.byId(name);
        if (e == null) {
            throw UNKNOWN.create();
        }
        bunkerData(src);
        Game.setElement(src.getServer(), e);
        src.sendSuccess(() -> Component.translatable("tsunami.command.element", e.title()), true);
        return 1;
    }

    private static int restart(CommandSourceStack src, boolean wipe) {
        Game.restart(src.getServer(), wipe);
        src.sendSuccess(() -> Component.translatable(wipe ? "tsunami.command.restart_all" : "tsunami.command.restart"), true);
        return 1;
    }

    private static int essences(CommandSourceStack src, String name, int amount) throws CommandSyntaxException {
        TsunamiData d = data(src);
        List<Element> which = new ArrayList<>();
        if (name.equals("tutte") || name.equals("all")) {
            which.addAll(List.of(Element.ALL));
        } else {
            Element e = Element.byId(name);
            if (e == null) {
                throw UNKNOWN.create();
            }
            which.add(e);
        }
        for (Element e : which) {
            d.bank[e.ordinal()] = Math.max(0, d.bank[e.ordinal()] + amount);
        }
        d.changed();
        Game.syncTeam(src.getServer());
        src.sendSuccess(() -> Component.translatable("tsunami.command.essences", amount), true);
        return which.size();
    }

    private static int grant(CommandSourceStack src, String name) throws CommandSyntaxException {
        bunkerData(src);
        ServerLevel level = src.getServer().overworld();
        int n = 0;
        if (name.equals("tutto") || name.equals("all")) {
            for (Upgrade u : Upgrade.values()) {
                n += Bunker.grant(level, u);
            }
        } else {
            Upgrade u = Upgrade.byId(name);
            if (u == null) {
                throw UNKNOWN.create();
            }
            n = Bunker.grant(level, u);
        }
        int count = n;
        src.sendSuccess(() -> Component.translatable("tsunami.command.grant", count), true);
        return n;
    }

    private static int bunker(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        if (p.level() != src.getServer().overworld()) {
            throw CANNOT.create();
        }
        Bunker.create(src.getServer().overworld(), p.blockPosition(), p.getDirection());
        src.sendSuccess(() -> Component.translatable("tsunami.command.bunker"), true);
        return 1;
    }

    private static int powers(CommandSourceStack src) {
        TsunamiData d = data(src);
        for (Power p : Power.values()) {
            d.powers |= p.bit();
        }
        d.changed();
        Game.syncTeam(src.getServer());
        src.sendSuccess(() -> Component.translatable("tsunami.command.powers"), true);
        return 1;
    }

    private static int dome(CommandSourceStack src, int value) throws CommandSyntaxException {
        TsunamiData d = bunkerData(src);
        d.integrity = value;
        d.changed();
        Bunker.cracks(src.getServer().overworld(), d);
        Game.sync(src.getServer());
        src.sendSuccess(() -> Component.translatable("tsunami.command.dome", value), true);
        return 1;
    }

    private static int siege(CommandSourceStack src) throws CommandSyntaxException {
        TsunamiData d = bunkerData(src);
        if (d.element() == null) {
            throw CANNOT.create();
        }
        Game.forceSiege(src.getServer());
        src.sendSuccess(() -> Component.translatable("tsunami.command.siege"), true);
        return 1;
    }

    private static int boss(CommandSourceStack src) throws CommandSyntaxException {
        TsunamiData d = bunkerData(src);
        if (d.element() == null) {
            throw CANNOT.create();
        }
        Game.forceBoss(src.getServer());
        src.sendSuccess(() -> Component.translatable("tsunami.command.boss"), true);
        return 1;
    }

    private static int attack(CommandSourceStack src, int which) throws CommandSyntaxException {
        TsunamiData d = bunkerData(src);
        ElementalBoss b = Bosses.find(src.getServer().overworld(), d);
        if (b == null) {
            throw CANNOT.create();
        }
        int action = which == 0 ? ElementalBoss.ATTACK : ElementalBoss.SPECIAL + which - 1;
        if (!b.force(action)) {
            throw CANNOT.create();
        }
        src.sendSuccess(() -> Component.translatable("tsunami.command.attack", which), true);
        return 1;
    }

    private static int bossDies(CommandSourceStack src) throws CommandSyntaxException {
        TsunamiData d = bunkerData(src);
        Bosses.kill(src.getServer().overworld(), d);
        src.sendSuccess(() -> Component.translatable("tsunami.command.boss_dies"), true);
        return 1;
    }
}
