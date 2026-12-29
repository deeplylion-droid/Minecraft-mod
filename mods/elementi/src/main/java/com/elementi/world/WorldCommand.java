package com.elementi.world;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPlatformFeature;

/** mondo (where the fast world put things) and vai <place> (for the videos and the tests). */
public final class WorldCommand {
    private WorldCommand() {
    }

    private static final List<String> PLACES = List.of("villaggio", "portale", "fortezza", "roccaforte", "end");
    private static final SuggestionProvider<CommandSourceStack> PLACE_NAMES = (c, b) -> SharedSuggestionProvider.suggest(PLACES, b);
    private static final SimpleCommandExceptionType UNKNOWN = new SimpleCommandExceptionType(Component.literal("Posto sconosciuto: villaggio, portale, fortezza, roccaforte, end."));
    private static final SimpleCommandExceptionType NOWHERE = new SimpleCommandExceptionType(Component.literal("Questo posto non c'è (ancora) in questo mondo."));

    /** Adds "mondo" and "vai" to the mod's command. */
    public static void add(com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("mondo").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> world(c.getSource())))
                .then(Commands.literal("vai").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("dove", StringArgumentType.word()).suggests(PLACE_NAMES)
                                .executes(c -> go(c.getSource(), StringArgumentType.getString(c, "dove")))));
    }

    private static int world(CommandSourceStack source) {
        Plan plan = FastWorld.plan(source.getServer());
        if (plan == null) {
            source.sendSuccess(() -> Component.literal("Questo è un mondo normale: i posti del mondo veloce non ci sono.").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Mondo Elementi Veloce:").withStyle(ChatFormatting.GOLD), false);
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
        Plan plan = FastWorld.plan(server);
        String name = where.toLowerCase(Locale.ROOT);
        ServerLevel level = server.overworld();
        long packed;
        switch (name) {
            case "villaggio" -> packed = plan != null ? plan.village() : server.getRespawnData().pos().asLong();
            case "portale" -> packed = plan != null ? plan.portal() : Plan.NONE;
            case "fortezza" -> {
                level = server.getLevel(Level.NETHER);
                packed = plan != null ? plan.throne() : Plan.NONE;
            }
            case "roccaforte" -> packed = plan != null ? plan.portalRoom() : Plan.NONE;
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
        switch (name) {
            case "villaggio", "portale" -> {
                level.getChunk(pos);
                pos = new BlockPos(pos.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()), pos.getZ());
            }
            case "end" -> EndPlatformFeature.createEndPlatform(level, pos, true);
            default -> pos = standNear(level, pos);
        }
        float yaw = player.getYRot();
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Set.of(), yaw, player.getXRot(), true);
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
                    if (floor.isFaceSturdy(level, below, Direction.UP) && floor.getFluidState().isEmpty() && free(level, feet)
                            && free(level, feet.above()) && !burning(level, feet)) {
                        best = feet.immutable();
                        bestDistance = distance;
                    }
                }
            }
        }
        return best == null ? pos : best;
    }

    /** Lava one step away: nobody should land there. */
    private static boolean burning(ServerLevel level, BlockPos feet) {
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 1, 1))) {
            if (level.getFluidState(p).is(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty() && !state.is(BlockTags.FIRE)
                && !state.is(Blocks.END_PORTAL) && !state.is(Blocks.NETHER_PORTAL);
    }
}
