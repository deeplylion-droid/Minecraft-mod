package com.troll.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.troll.arena.Arena;
import com.troll.arena.ArenaData;
import com.troll.arena.ArenaFile;
import com.troll.guide.Guide;
import com.troll.guide.Route;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * /chunk: the one-chunk arena. avvia (in the chunk where who writes it stands), acqua, asciuga, ferma; ricarica for the
 * file; tappa and dove for trying things.
 */
public final class ChunkCommand {
    private ChunkCommand() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, ctx, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> d) {
        Predicate<CommandSourceStack> op = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
        d.register(Commands.literal("chunk").requires(op)
                .executes(c -> info(c.getSource()))
                .then(Commands.literal("avvia").executes(c -> say(c.getSource(), Arena.start(c.getSource().getLevel(), c.getSource().getPosition()), "troll.arena.cmd.on")))
                .then(Commands.literal("acqua").executes(c -> say(c.getSource(), Arena.flood(c.getSource().getLevel(), c.getSource().getPosition()), "troll.arena.cmd.water")))
                .then(Commands.literal("asciuga").executes(c -> say(c.getSource(), Arena.dry(c.getSource().getServer()), "troll.arena.cmd.dry")))
                .then(Commands.literal("ferma").executes(c -> say(c.getSource(), Arena.stop(c.getSource().getServer()), "troll.arena.cmd.off")))
                .then(Commands.literal("ricarica").executes(c -> reload(c.getSource())))
                .then(Commands.literal("dove").executes(c -> where(c.getSource())))
                .then(Commands.literal("tappa")
                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, Route.DRAGON.size() + 1)).executes(c -> {
                            Guide.setCurrent(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "numero") - 1);
                            return 1;
                        }))));
    }

    private static int say(CommandSourceStack src, @Nullable Component wrong, String done) throws CommandSyntaxException {
        if (wrong != null) {
            throw new SimpleCommandExceptionType(wrong).create();
        }
        src.sendSuccess(() -> Component.translatable(done).withStyle(ChatFormatting.AQUA), true);
        return 1;
    }

    private static int info(CommandSourceStack src) {
        ArenaData d = ArenaData.get(src.getServer());
        src.sendSuccess(() -> d.on ? Component.translatable(d.water ? "troll.arena.cmd.info_water" : "troll.arena.cmd.info") : Component.translatable("troll.arena.none"), false);
        return d.on ? 1 : 0;
    }

    private static int reload(CommandSourceStack src) throws CommandSyntaxException {
        String wrong = Arena.reload(src.getServer(), src.getPlayer());
        if (wrong != null) {
            throw new SimpleCommandExceptionType(Component.literal(wrong)).create();
        }
        src.sendSuccess(() -> Component.translatable("troll.arena.cmd.reloaded", ArenaFile.get().problems.size()), false);
        return 1;
    }

    /** Where the arena's squares and rooms are. */
    private static int where(CommandSourceStack src) {
        ArenaData d = ArenaData.get(src.getServer());
        for (var e : d.squares.entrySet()) {
            ArenaData.Square s = e.getValue();
            Long room = e.getKey() == Level.NETHER ? d.blazeRooms.get(ArenaData.key(s)) : e.getKey() == Level.OVERWORLD ? d.endPortals.get(ArenaData.key(s)) : null;
            Long chest = e.getKey() == Level.OVERWORLD ? d.chests.get(ArenaData.key(s)) : null;
            src.sendSuccess(() -> Component.literal(e.getKey().identifier().getPath() + ": x " + s.minX() + "/" + (s.minX() + 15) + ", z " + s.minZ() + "/" + (s.minZ() + 15)
                    + (room == null ? "" : ", stanza " + BlockPos.of(room).toShortString()) + (chest == null ? "" : ", baule " + BlockPos.of(chest).toShortString())), false);
        }
        return d.squares.size();
    }
}
