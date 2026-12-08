package com.limiti.server;

import com.limiti.guide.Guide;
import com.limiti.guide.Journey;
import com.limiti.guide.Route;
import com.limiti.limit.Limit;
import com.limiti.limit.ModData;
import com.limiti.world.Challenge;
import com.limiti.world.Descent;
import com.limiti.world.Plan;
import com.limiti.world.WardenPlan;
import com.limiti.world.WardenWorld;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPlatformFeature;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * /limiti: everybody can see who has which limit; operators can give a limit, reopen the choice,
 * move the guide to another step, and (special world) see and reach the planned places.
 */
public final class LimitiCommand {
    private LimitiCommand() {
    }

    private static final List<String> LIMITS = List.of("cieco", "sordo", "muto", "legato", "nessuno");
    private static final List<String> PLACES = List.of("villaggio", "portale", "fortezza", "roccaforte", "end");
    private static final List<String> WARDEN_PLACES = List.of("villaggio", "discesa", "campo", "breccia", "citta");
    private static final SuggestionProvider<CommandSourceStack> LIMIT_NAMES = (c, b) -> SharedSuggestionProvider.suggest(LIMITS, b);
    private static final SuggestionProvider<CommandSourceStack> PLACE_NAMES = (c, b) -> SharedSuggestionProvider.suggest(
            WardenWorld.isWarden(c.getSource().getServer()) ? WARDEN_PLACES : PLACES, b);
    private static final SimpleCommandExceptionType UNKNOWN = new SimpleCommandExceptionType(Component.translatable("limiti.command.unknown"));
    private static final SimpleCommandExceptionType NOWHERE = new SimpleCommandExceptionType(Component.translatable("limiti.command.nowhere"));

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("limiti")
                .executes(c -> list(c.getSource()))
                .then(Commands.literal("info").executes(c -> list(c.getSource())))
                .then(Commands.literal("dai").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .then(Commands.argument("limite", StringArgumentType.word()).suggests(LIMIT_NAMES)
                                        .executes(c -> give(c.getSource(), EntityArgument.getPlayers(c, "giocatori"),
                                                StringArgumentType.getString(c, "limite"))))))
                .then(Commands.literal("scegli").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> reopen(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> reopen(c.getSource(), EntityArgument.getPlayers(c, "giocatori")))))
                .then(Commands.literal("tappa").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> step(c.getSource(), Integer.MIN_VALUE))
                        .then(Commands.literal("avanti").executes(c -> step(c.getSource(), current(c.getSource().getServer()) + 1)))
                        .then(Commands.literal("indietro").executes(c -> step(c.getSource(), current(c.getSource().getServer()) - 1)))
                        .then(Commands.argument("numero", IntegerArgumentType.integer(0, Route.DRAGON.victory()))
                                .executes(c -> step(c.getSource(), IntegerArgumentType.getInteger(c, "numero")))))
                .then(Commands.literal("mondo").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> world(c.getSource())))
                .then(Commands.literal("vai").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("dove", StringArgumentType.word()).suggests(PLACE_NAMES)
                                .executes(c -> go(c.getSource(), StringArgumentType.getString(c, "dove"))))));
    }

    private static int list(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        source.sendSuccess(() -> Component.translatable("limiti.command.list").withStyle(ChatFormatting.GOLD), false);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Limit limit = ModData.limit(p);
            MutableComponent line = Component.literal(" ").append(p.getDisplayName()).append(Component.literal(": "));
            line.append(limit == null ? Component.translatable("limiti.command.none").withStyle(ChatFormatting.GRAY) : Chooser.describe(limit));
            source.sendSuccess(() -> line, false);
        }
        return 1;
    }

    private static int give(CommandSourceStack source, Collection<ServerPlayer> players, String name) throws CommandSyntaxException {
        String n = name.toLowerCase(Locale.ROOT);
        Limit limit = n.equals("nessuno") ? null : Limit.byId(n);
        if (limit == null && !n.equals("nessuno")) {
            throw UNKNOWN.create();
        }
        for (ServerPlayer p : players) {
            if (limit == null) {
                Chooser.clear(p, false);
            } else {
                Chooser.assign(p, limit, true);
            }
        }
        source.sendSuccess(() -> Component.translatable("limiti.command.given", players.size()), true);
        return players.size();
    }

    private static int reopen(CommandSourceStack source, Collection<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            Chooser.clear(p, true);
        }
        source.sendSuccess(() -> Component.translatable("limiti.command.reopened", players.size()), true);
        return players.size();
    }

    private static int current(MinecraftServer server) {
        return Guide.journey(server).current(Guide.route(server));
    }

    private static int step(CommandSourceStack source, int step) {
        MinecraftServer server = source.getServer();
        if (step != Integer.MIN_VALUE) {
            Guide.setCurrent(server, step);
        }
        int current = current(server);
        int victory = Guide.route(server).victory();
        source.sendSuccess(() -> Component.translatable("limiti.command.step", current, victory), true);
        return current;
    }

    private static int world(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        WardenPlan warden = WardenWorld.plan(server);
        if (warden != null) {
            Descent d = WardenWorld.descent(server);
            source.sendSuccess(() -> Component.translatable("limiti.command.world.warden").withStyle(ChatFormatting.GOLD), false);
            line(source, "villaggio", warden.village());
            line(source, "discesa", d == null ? Plan.NONE : d.entrance().asLong());
            line(source, "campo", d == null ? Plan.NONE : d.campCenter().asLong());
            line(source, "breccia", d == null ? Plan.NONE : d.at(warden.breachEnd(), 0, Descent.FLOOR + 1).asLong());
            line(source, "citta", warden.city());
            return 1;
        }
        Plan plan = Challenge.plan(server);
        if (plan == null) {
            source.sendSuccess(() -> Component.translatable("limiti.command.normal_world").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("limiti.command.world").withStyle(ChatFormatting.GOLD), false);
        line(source, "villaggio", plan.village());
        line(source, "portale", plan.portal());
        line(source, "fortezza", plan.throne());
        line(source, "roccaforte", plan.portalRoom());
        return 1;
    }

    private static void line(CommandSourceStack source, String name, long packed) {
        String where = packed == Plan.NONE ? "-" : BlockPos.of(packed).toShortString();
        source.sendSuccess(() -> Component.literal(" " + name + ": " + where), false);
    }

    private static int go(CommandSourceStack source, String where) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        MinecraftServer server = source.getServer();
        if (WardenWorld.isWarden(server)) {
            return goWarden(player, server, where.toLowerCase(Locale.ROOT));
        }
        Plan plan = Challenge.plan(server);
        Journey journey = Guide.journey(server);
        ServerLevel level;
        long packed;
        switch (where.toLowerCase(Locale.ROOT)) {
            case "villaggio" -> {
                level = server.overworld();
                packed = plan != null ? plan.village() : server.getRespawnData().pos().asLong();
            }
            case "portale" -> {
                level = server.overworld();
                packed = plan != null && plan.portal() != Plan.NONE ? plan.portal() : journey.overPortal();
            }
            case "fortezza" -> {
                level = server.getLevel(Level.NETHER);
                packed = plan != null && plan.throne() != Plan.NONE ? plan.throne() : journey.fortress();
            }
            case "roccaforte" -> {
                level = server.overworld();
                packed = plan != null && plan.portalRoom() != Plan.NONE ? plan.portalRoom() : journey.stronghold();
            }
            case "end" -> {
                level = server.getLevel(Level.END);
                packed = new BlockPos(100, 49, 0).asLong();
            }
            default -> throw UNKNOWN.create();
        }
        if (level == null || packed == Plan.NONE) {
            throw NOWHERE.create();
        }
        BlockPos pos = BlockPos.of(packed);
        if (where.equals("villaggio") || where.equals("portale")) {
            level.getChunk(pos);
            pos = new BlockPos(pos.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()), pos.getZ());
        } else if (where.equals("end")) {
            // the obsidian platform vanilla builds when you arrive through the portal
            EndPlatformFeature.createEndPlatform(level, pos, true);
        } else {
            // fortress and stronghold are the middle of the blaze spawner room and of the portal room: stand there or close by
            pos = standNear(level, pos);
        }
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, java.util.Set.of(), player.getYRot(), player.getXRot(), true);
        return 1;
    }

    /** {@code vai} in the "Fino al Warden" world: the village, the top of the stairs, the camp, the breach, the city. */
    private static int goWarden(ServerPlayer player, MinecraftServer server, String where) throws CommandSyntaxException {
        WardenPlan plan = WardenWorld.plan(server);
        Descent d = WardenWorld.descent(server);
        ServerLevel level = server.overworld();
        BlockPos pos;
        float yaw = player.getYRot();
        switch (where) {
            case "villaggio" -> {
                BlockPos home = BlockPos.of(plan.village());
                level.getChunk(home);
                pos = new BlockPos(home.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, home.getX(), home.getZ()), home.getZ());
            }
            case "discesa" -> {
                if (d == null) {
                    throw NOWHERE.create();
                }
                pos = d.at(-2, 0, d.top + 1);
                yaw = d.forward().toYRot();
            }
            case "campo" -> {
                if (d == null) {
                    throw NOWHERE.create();
                }
                pos = d.at(d.campStart + 1, 0, Descent.FLOOR + 1);
                yaw = d.forward().toYRot();
            }
            case "breccia" -> {
                if (d == null) {
                    throw NOWHERE.create();
                }
                pos = standNear(level, d.at(plan.breachEnd() - 1, 0, Descent.FLOOR + 1));
                yaw = d.forward().toYRot();
            }
            case "citta" -> {
                if (plan.city() == WardenPlan.NONE) {
                    throw NOWHERE.create();
                }
                pos = standNear(level, BlockPos.of(plan.city()));
            }
            default -> throw UNKNOWN.create();
        }
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, java.util.Set.of(), yaw, player.getXRot(), true);
        return 1;
    }

    /** The closest spot near {@code pos} with a floor and room for a player, or {@code pos} itself. */
    private static BlockPos standNear(ServerLevel level, BlockPos pos) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockPos.MutableBlockPos feet = new BlockPos.MutableBlockPos();
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    double distance = dx * dx + dz * dz + 2.0 * dy * dy;
                    if (distance >= bestDistance) {
                        continue;
                    }
                    feet.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    BlockPos below = feet.below();
                    BlockState floor = level.getBlockState(below);
                    if (!floor.getCollisionShape(level, below).isEmpty() && floor.getFluidState().isEmpty() && free(level, feet)
                            && free(level, feet.above())) {
                        best = feet.immutable();
                        bestDistance = distance;
                    }
                }
            }
        }
        return best == null ? pos : best;
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty() && !state.is(BlockTags.FIRE)
                && !state.is(Blocks.END_PORTAL) && !state.is(Blocks.NETHER_PORTAL);
    }
}
