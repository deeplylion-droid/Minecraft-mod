package com.natale.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.natale.entity.Gift;
import com.natale.entity.ModEntities;
import com.natale.entity.Reindeer;
import com.natale.item.GiftSackItem;
import com.natale.item.ModComponents;
import com.natale.item.ModItems;
import com.natale.role.ModData;
import com.natale.role.Naughty;
import com.natale.role.Role;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * /natale: everybody sees who is who; operators give roles, reopen the choice, drop gifts, write elves in
 * the naughty list, refill the sack, call a herd of reindeer (and, see the other classes, test the boss
 * and reach the places of the Christmas world).
 */
public final class NataleCommand {
    private NataleCommand() {
    }

    private static final List<String> ROLES;
    static {
        List<String> r = new ArrayList<>();
        for (Role role : Role.values()) {
            r.add(role.id());
        }
        r.add("nessuno");
        ROLES = List.copyOf(r);
    }
    private static final SuggestionProvider<CommandSourceStack> ROLE_NAMES = (c, b) -> SharedSuggestionProvider.suggest(ROLES, b);
    private static final SimpleCommandExceptionType UNKNOWN = new SimpleCommandExceptionType(Component.translatable("natale.command.unknown"));

    /** More subcommands added by other parts of the mod (boss, world). */
    public static final List<Consumer<LiteralArgumentBuilder<CommandSourceStack>>> EXTRA = new ArrayList<>();

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("natale")
                .executes(c -> list(c.getSource()))
                .then(Commands.literal("ruolo").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .then(Commands.argument("ruolo", StringArgumentType.word()).suggests(ROLE_NAMES)
                                        .executes(c -> give(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), StringArgumentType.getString(c, "ruolo"))))))
                .then(Commands.literal("scegli").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> reopen(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> reopen(c.getSource(), EntityArgument.getPlayers(c, "giocatori")))))
                .then(Commands.literal("regalo").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> gift(c.getSource(), List.of(c.getSource().getPlayerOrException()), false))
                        .then(Commands.literal("bomba").executes(c -> gift(c.getSource(), List.of(c.getSource().getPlayerOrException()), true)))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> gift(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), false))
                                .then(Commands.literal("bomba").executes(c -> gift(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), true)))))
                .then(Commands.literal("cattivo").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> naughty(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), 10))
                                .then(Commands.argument("minuti", IntegerArgumentType.integer(0, 600))
                                        .executes(c -> naughty(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), IntegerArgumentType.getInteger(c, "minuti"))))))
                .then(Commands.literal("buono").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> naughty(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), 0))))
                .then(Commands.literal("sacco").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> refill(c.getSource())))
                .then(Commands.literal("renne").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> herd(c.getSource(), 4, false))
                        .then(Commands.argument("quante", IntegerArgumentType.integer(1, 12))
                                .executes(c -> herd(c.getSource(), IntegerArgumentType.getInteger(c, "quante"), false))
                                .then(Commands.literal("domate").executes(c -> herd(c.getSource(), IntegerArgumentType.getInteger(c, "quante"), true)))));
        for (Consumer<LiteralArgumentBuilder<CommandSourceStack>> extra : EXTRA) {
            extra.accept(root);
        }
        dispatcher.register(root);
    }

    private static int list(CommandSourceStack source) {
        source.sendSuccess(() -> Component.translatable("natale.command.list").withStyle(ChatFormatting.GOLD), false);
        long now = source.getLevel().getGameTime();
        for (ServerPlayer p : source.getServer().getPlayerList().getPlayers()) {
            Role role = ModData.role(p);
            MutableComponent line = Component.literal(" ").append(p.getDisplayName()).append(Component.literal(": "));
            line.append(role == null ? Component.translatable("natale.command.none").withStyle(ChatFormatting.GRAY) : Chooser.describe(role));
            if (p.getAttachedOrElse(ModData.NAUGHTY, Naughty.NONE).is(now)) {
                line.append(Component.literal(" ")).append(Component.translatable("natale.command.naughty").withStyle(ChatFormatting.DARK_GRAY));
            }
            source.sendSuccess(() -> line, false);
        }
        return 1;
    }

    private static int give(CommandSourceStack source, Collection<ServerPlayer> players, String name) throws CommandSyntaxException {
        String n = name.toLowerCase(Locale.ROOT);
        Role role = n.equals("nessuno") ? null : Role.byId(n);
        if (role == null && !n.equals("nessuno")) {
            throw UNKNOWN.create();
        }
        for (ServerPlayer p : players) {
            if (role == null) {
                Chooser.clear(p, false);
            } else {
                // only one Santa: whoever had the role loses it
                if (role.isSanta()) {
                    for (ServerPlayer other : source.getServer().getPlayerList().getPlayers()) {
                        if (other != p && ModData.isSanta(other)) {
                            Chooser.clear(other, true);
                        }
                    }
                }
                Chooser.assign(p, role, true);
            }
        }
        source.sendSuccess(() -> Component.translatable("natale.command.given", players.size()), true);
        return players.size();
    }

    private static int reopen(CommandSourceStack source, Collection<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            Chooser.clear(p, true);
        }
        source.sendSuccess(() -> Component.translatable("natale.command.reopened", players.size()), true);
        return players.size();
    }

    private static int gift(CommandSourceStack source, Collection<ServerPlayer> players, boolean bomb) {
        for (ServerPlayer p : players) {
            ServerLevel level = p.level();
            Vec3 front = p.position().add(p.getLookAngle().multiply(1.0, 0.0, 1.0).normalize().scale(2.0)).add(0.0, 1.5, 0.0);
            Gift g = bomb ? Gift.bomb(level, front, Vec3.ZERO, null) : Gift.dropped(level, front);
            level.addFreshEntity(g);
        }
        source.sendSuccess(() -> Component.translatable(bomb ? "natale.command.bombs" : "natale.command.gifts", players.size()), true);
        return players.size();
    }

    private static int naughty(CommandSourceStack source, Collection<ServerPlayer> players, int minutes) {
        long now = source.getLevel().getGameTime();
        for (ServerPlayer p : players) {
            p.setAttached(ModData.NAUGHTY, minutes <= 0 ? Naughty.NONE : new Naughty(now + minutes * 1200L));
        }
        source.sendSuccess(() -> Component.translatable(minutes <= 0 ? "natale.command.good" : "natale.command.naughty_set", players.size(), minutes), true);
        return players.size();
    }

    private static int refill(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        int filled = 0;
        for (ItemStack s : p.getInventory()) {
            if (s.is(ModItems.GIFT_SACK)) {
                s.set(ModComponents.CHARGES, GiftSackItem.MAX);
                filled++;
            }
        }
        int f = filled;
        source.sendSuccess(() -> Component.translatable("natale.command.refilled", f), true);
        return filled;
    }

    private static int herd(CommandSourceStack source, int count, boolean tamed) throws CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        ServerLevel level = p.level();
        for (int i = 0; i < count; i++) {
            Reindeer r = ModEntities.REINDEER.create(level, EntitySpawnReason.COMMAND);
            if (r == null) {
                continue;
            }
            double a = Mth.TWO_PI * i / count;
            double x = p.getX() + Math.cos(a) * 3.5;
            double z = p.getZ() + Math.sin(a) * 3.5;
            r.snapTo(x, p.getY(), z, level.getRandom().nextFloat() * 360.0F, 0.0F);
            r.finalizeSpawn(level, level.getCurrentDifficultyAt(r.blockPosition()), EntitySpawnReason.COMMAND, null);
            if (tamed) {
                r.tameWithName(p);
            }
            level.addFreshEntity(r);
        }
        source.sendSuccess(() -> Component.translatable("natale.command.herd", count), true);
        return count;
    }
}
