package com.poliziotti.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.poliziotti.crime.CrimeKind;
import com.poliziotti.crime.Director;
import com.poliziotti.data.ModData;
import com.poliziotti.entity.Crook;
import com.poliziotti.role.Tier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import org.jspecify.annotations.Nullable;

/**
 * /polizia: everybody can see who is which cop; the operators can set the cop of a player, reopen the choice,
 * give the kit again, start a crime right now (for the video), turn a villager into a crook, see the crooks and
 * let them all go.
 */
public final class PoliziaCommand {
    private PoliziaCommand() {
    }

    private static final List<String> TIERS = List.of("povero", "ricco", "nessuno");
    private static final SuggestionProvider<CommandSourceStack> TIER_NAMES = (c, b) -> SharedSuggestionProvider.suggest(TIERS, b);
    private static final SuggestionProvider<CommandSourceStack> CRIME_NAMES = (c, b) -> {
        List<String> names = new ArrayList<>();
        for (CrimeKind k : CrimeKind.values()) {
            names.add(k.id);
        }
        names.add("casuale");
        return SharedSuggestionProvider.suggest(names, b);
    };
    private static final SimpleCommandExceptionType UNKNOWN = new SimpleCommandExceptionType(Component.translatable("poliziotti.command.unknown"));

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("polizia")
                .executes(c -> info(c.getSource()))
                .then(Commands.literal("info").executes(c -> info(c.getSource())))
                .then(Commands.literal("ruolo").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .then(Commands.argument("poliziotto", StringArgumentType.word()).suggests(TIER_NAMES)
                                        .executes(c -> role(c.getSource(), EntityArgument.getPlayers(c, "giocatori"),
                                                StringArgumentType.getString(c, "poliziotto"))))))
                .then(Commands.literal("scegli").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> reopen(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> reopen(c.getSource(), EntityArgument.getPlayers(c, "giocatori")))))
                .then(Commands.literal("kit").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> kit(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> kit(c.getSource(), EntityArgument.getPlayers(c, "giocatori")))))
                .then(Commands.literal("crimine").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> crime(c.getSource(), "casuale"))
                        .then(Commands.argument("tipo", StringArgumentType.word()).suggests(CRIME_NAMES)
                                .executes(c -> crime(c.getSource(), StringArgumentType.getString(c, "tipo")))))
                .then(Commands.literal("criminale").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> crook(c.getSource())))
                .then(Commands.literal("stato").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> state(c.getSource())))
                .then(Commands.literal("libera").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> freeAll(c.getSource()))));
    }

    private static int info(CommandSourceStack src) {
        List<ServerPlayer> players = src.getServer().getPlayerList().getPlayers();
        MutableComponent poor = Component.empty();
        MutableComponent rich = Component.empty();
        int nPoor = 0;
        int nRich = 0;
        for (ServerPlayer p : players) {
            Tier t = ModData.role(p).get();
            if (t == Tier.POOR) {
                poor.append(nPoor++ == 0 ? Component.empty() : Component.literal(", ")).append(p.getDisplayName());
            } else if (t == Tier.RICH) {
                rich.append(nRich++ == 0 ? Component.empty() : Component.literal(", ")).append(p.getDisplayName());
            }
        }
        Component poorList = nPoor == 0 ? Component.literal("-") : poor;
        Component richList = nRich == 0 ? Component.literal("-") : rich;
        src.sendSuccess(() -> Component.translatable("poliziotti.command.info", Tier.POOR.coloured(), poorList), false);
        int fnPoor = nPoor;
        src.sendSuccess(() -> Component.translatable("poliziotti.command.info", Tier.RICH.coloured(), richList), false);
        int free = 0;
        int jailed = 0;
        for (ServerLevel level : src.getServer().getAllLevels()) {
            for (Crook c : Director.crooks(level)) {
                if (c.phase() == Crook.Phase.JAILED) {
                    jailed++;
                } else if (!c.isCaught()) {
                    free++;
                }
            }
        }
        int f = free;
        int j = jailed;
        src.sendSuccess(() -> Component.translatable("poliziotti.command.crooks", f, j).withStyle(ChatFormatting.GRAY), false);
        return fnPoor + nRich;
    }

    private static int role(CommandSourceStack src, Collection<ServerPlayer> players, String name) throws CommandSyntaxException {
        Tier tier;
        if (name.equals("nessuno")) {
            tier = null;
        } else {
            tier = Tier.byId(name);
            if (tier == null) {
                throw UNKNOWN.create();
            }
        }
        for (ServerPlayer p : players) {
            Chooser.assign(p, tier, true);
        }
        src.sendSuccess(() -> Component.translatable("poliziotti.command.role", players.size(),
                tier == null ? Component.translatable("poliziotti.tier.none") : tier.coloured()), true);
        return players.size();
    }

    private static int reopen(CommandSourceStack src, Collection<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            Chooser.clear(p, true);
        }
        src.sendSuccess(() -> Component.translatable("poliziotti.command.reopen", players.size()), true);
        return players.size();
    }

    private static int kit(CommandSourceStack src, Collection<ServerPlayer> players) {
        int n = 0;
        for (ServerPlayer p : players) {
            Tier t = ModData.role(p).get();
            if (t != null) {
                Kit.give(p, t);
                n++;
            }
        }
        int fn = n;
        src.sendSuccess(() -> Component.translatable("poliziotti.command.kit", fn), true);
        return n;
    }

    private static @Nullable CrimeKind kind(String name) throws CommandSyntaxException {
        if (name.equals("casuale")) {
            return null;
        }
        CrimeKind k = CrimeKind.byId(name);
        if (k == null) {
            throw UNKNOWN.create();
        }
        return k;
    }

    private static int crime(CommandSourceStack src, String name) throws CommandSyntaxException {
        ServerPlayer cop = src.getPlayerOrException();
        CrimeKind kind = kind(name);
        Crook c = Director.start(src.getLevel(), cop, kind);
        if (c == null) {
            src.sendFailure(Component.translatable("poliziotti.command.no_crime"));
            return 0;
        }
        src.sendSuccess(() -> Component.translatable("poliziotti.command.crime", c.crime().title(), c.nicknameText()), true);
        return 1;
    }

    /** The villager closest to you (within 24 blocks) turns bad and does a crime now. */
    private static int crook(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer cop = src.getPlayerOrException();
        ServerLevel level = src.getLevel();
        Villager best = null;
        double bestD = 24 * 24;
        for (Villager v : level.getEntitiesOfClass(Villager.class, cop.getBoundingBox().inflate(24), v -> !(v instanceof Crook) && !v.isBaby())) {
            double d = v.distanceToSqr(cop);
            if (d < bestD) {
                best = v;
                bestD = d;
            }
        }
        if (best == null) {
            src.sendFailure(Component.translatable("poliziotti.command.no_villager"));
            return 0;
        }
        Crook c = Crook.fromVillager(level, best);
        if (c == null) {
            src.sendFailure(Component.translatable("poliziotti.command.no_villager"));
            return 0;
        }
        for (CrimeKind k : CrimeKind.values()) {
            Director.Target t = Director.find(level, c.position(), k);
            if (t != null && !c.getUUID().equals(t.entity())) {
                c.plan(t.kind(), t.pos(), t.entity(), t.face());
                break;
            }
        }
        src.sendSuccess(() -> Component.translatable("poliziotti.command.crook", c.nicknameText(), c.crime().title()), true);
        return 1;
    }

    private static int state(CommandSourceStack src) {
        int n = 0;
        for (ServerLevel level : src.getServer().getAllLevels()) {
            for (Crook c : Director.crooks(level)) {
                BlockPos p = c.blockPosition();
                // the nickname stays translatable: each player reads it in their own language
                Component line = c.nicknameText().copy().append(" " + p.toShortString() + " " + c.describe());
                src.sendSuccess(() -> line, false);
                n++;
            }
        }
        if (n == 0) {
            src.sendSuccess(() -> Component.translatable("poliziotti.command.no_crooks"), false);
        }
        return n;
    }

    private static int freeAll(CommandSourceStack src) {
        int n = 0;
        for (ServerLevel level : src.getServer().getAllLevels()) {
            for (Crook c : Director.crooks(level)) {
                c.redeem(level, null, true);
                n++;
            }
        }
        int fn = n;
        src.sendSuccess(() -> Component.translatable("poliziotti.command.free", fn), true);
        return n;
    }
}
