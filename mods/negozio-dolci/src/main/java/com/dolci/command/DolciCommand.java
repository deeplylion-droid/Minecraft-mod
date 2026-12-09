package com.dolci.command;

import com.dolci.director.DirectorAction;
import com.dolci.director.DirectorData;
import com.dolci.director.Scenes;
import com.dolci.npc.Cast;
import com.dolci.sweet.Effects;
import com.dolci.sweet.Sweet;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * /dolci: not needed while recording (everything is in the items), but handy to prepare the set and to test.
 * scena &lt;azione&gt;, regista [giocatore|nessuno], dolce &lt;chi&gt; &lt;dolce&gt;, clienti.
 */
public final class DolciCommand {
    private DolciCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("dolci").requires(s -> s.hasPermission(2))
                .then(Commands.literal("scena").then(Commands.argument("azione", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(DirectorAction.values()).map(a -> a.command), b))
                        .executes(DolciCommand::scene)))
                .then(Commands.literal("regista").executes(DolciCommand::director)
                        .then(Commands.literal("nessuno").executes(c -> setDirector(c, null)))
                        .then(Commands.argument("giocatore", EntityArgument.player())
                                .executes(c -> setDirector(c, EntityArgument.getPlayer(c, "giocatore")))))
                .then(Commands.literal("dolce").then(Commands.argument("chi", EntityArgument.entities())
                        .then(Commands.argument("dolce", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Sweet.values()).map(s -> s.fileKey), b))
                                .executes(DolciCommand::sweet))))
                .then(Commands.literal("clienti").executes(DolciCommand::cast)));
    }

    private static int scene(CommandContext<CommandSourceStack> c) {
        DirectorAction action = DirectorAction.byCommand(StringArgumentType.getString(c, "azione"));
        if (action == null) {
            c.getSource().sendFailure(Component.translatable("dolci.command.no_action"));
            return 0;
        }
        String error = Scenes.start(c.getSource().getLevel(), c.getSource().getPosition(), action);
        if (error != null) {
            c.getSource().sendFailure(Component.translatable(error));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.translatable("dolci.director.started", Component.translatable(action.key())), true);
        return 1;
    }

    private static int director(CommandContext<CommandSourceStack> c) {
        DirectorData data = DirectorData.get(c.getSource().getServer());
        c.getSource().sendSuccess(() -> data.owner() == null ? Component.translatable("dolci.command.no_director")
                : Component.translatable("dolci.command.director", data.ownerName()), false);
        return 1;
    }

    private static int setDirector(CommandContext<CommandSourceStack> c, ServerPlayer player) {
        DirectorData.get(c.getSource().getServer()).setOwner(player);
        c.getSource().sendSuccess(() -> player == null ? Component.translatable("dolci.command.no_director")
                : Component.translatable("dolci.command.director", player.getName().getString()), true);
        return 1;
    }

    private static int sweet(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Sweet sweet = Sweet.byKey(StringArgumentType.getString(c, "dolce"));
        if (sweet == null) {
            c.getSource().sendFailure(Component.translatable("dolci.command.no_sweet"));
            return 0;
        }
        int n = 0;
        Player by = c.getSource().getEntity() instanceof Player p ? p : null;
        for (Entity e : EntityArgument.getEntities(c, "chi")) {
            if (e instanceof LivingEntity living) {
                Effects.start(living, sweet, by);
                n++;
            }
        }
        int count = n;
        c.getSource().sendSuccess(() -> Component.translatable("dolci.command.sweet", count, sweet.nameIt), true);
        return n;
    }

    private static int cast(CommandContext<CommandSourceStack> c) {
        Cast cast = Cast.get();
        c.getSource().sendSuccess(() -> Component.translatable("dolci.command.cast", cast.customers.size(), Cast.FILE), false);
        return 1;
    }
}
