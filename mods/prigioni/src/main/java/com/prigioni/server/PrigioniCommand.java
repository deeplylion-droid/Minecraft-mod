package com.prigioni.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.prigioni.data.ModData;
import com.prigioni.data.Role;
import com.prigioni.data.Side;
import com.prigioni.entity.ModEntities;
import com.prigioni.entity.Nuke;
import com.prigioni.event.Bosses;
import com.prigioni.event.Finale;
import com.prigioni.event.Fires;
import com.prigioni.event.Raids;
import com.prigioni.event.Riots;
import com.prigioni.net.Sync;
import com.prigioni.npc.Prisoner;
import com.prigioni.prison.Census;
import com.prigioni.prison.Complex;
import com.prigioni.prison.Money;
import com.prigioni.prison.Places;
import com.prigioni.prison.Prison;
import com.prigioni.prison.PrisonData;
import com.prigioni.prison.Prisons;
import com.prigioni.prison.Tier;
import com.prigioni.vehicle.Transfers;
import java.util.Collection;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

/**
 * /prigione: everybody sees how the two prisons are doing; operators prepare the complex, give roles, money and
 * levels, and start every event at once (for the video and for the tests).
 */
public final class PrigioniCommand {
    private PrigioniCommand() {
    }

    private static final SimpleCommandExceptionType NOT_BUILT = new SimpleCommandExceptionType(Component.translatable("prigioni.command.not_built"));
    private static final SimpleCommandExceptionType UNKNOWN_SIDE = new SimpleCommandExceptionType(Component.translatable("prigioni.command.unknown_side"));
    private static final SimpleCommandExceptionType UNKNOWN_ROLE = new SimpleCommandExceptionType(Component.translatable("prigioni.command.unknown_role"));
    private static final SimpleCommandExceptionType UNKNOWN_PLACE = new SimpleCommandExceptionType(Component.translatable("prigioni.command.unknown_place"));
    private static final SimpleCommandExceptionType CANNOT = new SimpleCommandExceptionType(Component.translatable("prigioni.command.cannot"));

    private static final List<String> ROLES = List.of("direttore_povero", "direttore_ricco", "detenuto_povero", "detenuto_ricco", "nessuno");
    private static final List<String> PLACES = List.of("povera", "ricca", "market", "strada", "terminale_povera", "terminale_ricca");

    private static final SuggestionProvider<CommandSourceStack> SIDES = (c, b) -> SharedSuggestionProvider.suggest(List.of("povera", "ricca"), b);
    private static final SuggestionProvider<CommandSourceStack> ROLE_NAMES = (c, b) -> SharedSuggestionProvider.suggest(ROLES, b);
    private static final SuggestionProvider<CommandSourceStack> PLACE_NAMES = (c, b) -> SharedSuggestionProvider.suggest(PLACES, b);

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> d) {
        java.util.function.Predicate<CommandSourceStack> op = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
        d.register(Commands.literal("prigione")
                .executes(c -> info(c.getSource()))
                .then(Commands.literal("info").executes(c -> info(c.getSource())))
                .then(Commands.literal("prepara").requires(op).executes(c -> prepare(c.getSource())))
                .then(Commands.literal("ruolo").requires(op)
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .then(Commands.argument("ruolo", StringArgumentType.word()).suggests(ROLE_NAMES)
                                        .executes(c -> role(c.getSource(), EntityArgument.getPlayers(c, "giocatori"), StringArgumentType.getString(c, "ruolo"))))))
                .then(Commands.literal("scegli").requires(op)
                        .executes(c -> choose(c.getSource(), List.of(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("giocatori", EntityArgument.players())
                                .executes(c -> choose(c.getSource(), EntityArgument.getPlayers(c, "giocatori")))))
                .then(sided("soldi", op, a -> a.then(Commands.argument("euro", LongArgumentType.longArg(0L, 1_000_000_000_000L))
                        .executes(c -> money(c.getSource(), side(c), LongArgumentType.getLong(c, "euro"))))))
                .then(sided("livello", op, a -> a.then(Commands.argument("livello", IntegerArgumentType.integer(0, 6))
                        .executes(c -> tier(c.getSource(), side(c), IntegerArgumentType.getInteger(c, "livello"))))))
                .then(sided("bus", op, a -> a
                        .executes(c -> bus(c.getSource(), side(c), Transfers.BUS_SEATS))
                        .then(Commands.argument("quanti", IntegerArgumentType.integer(1, Transfers.BUS_SEATS))
                                .executes(c -> bus(c.getSource(), side(c), IntegerArgumentType.getInteger(c, "quanti"))))))
                .then(sided("aereo", op, a -> a.executes(c -> check(c.getSource(), Finale.plane(c.getSource().getServer(), side(c), null),
                        "prigioni.command.plane"))))
                .then(sided("boss", op, a -> a.executes(c -> check(c.getSource(), Bosses.bring(c.getSource().getServer(), side(c)), "prigioni.command.boss"))))
                .then(sided("chiamata", op, a -> a.executes(c -> check(c.getSource(), Bosses.offer(c.getSource().getServer(), side(c)), "prigioni.command.call"))))
                .then(sided("assalto", op, a -> a.executes(c -> check(c.getSource(), Raids.start(c.getSource().getServer(), side(c)), "prigioni.command.raid"))))
                .then(sided("rivolta", op, a -> a.executes(c -> riot(c.getSource(), side(c)))))
                .then(sided("calma", op, a -> a.executes(c -> calm(c.getSource(), side(c)))))
                .then(sided("fuga", op, a -> a.executes(c -> escape(c.getSource(), side(c)))))
                .then(sided("incendio", op, a -> a.executes(c -> fire(c.getSource(), side(c)))))
                .then(sided("pompieri", op, a -> a.executes(c -> check(c.getSource(), Transfers.fireTruck(c.getSource().getServer(), side(c), null),
                        "prigioni.command.firemen"))))
                .then(sided("patto", op, a -> a.executes(c -> check(c.getSource(), Finale.deal(c.getSource().getServer(), side(c), null),
                        "prigioni.command.deal"))))
                .then(sided("bomba", op, a -> a.executes(c -> nuke(c.getSource(), side(c)))))
                .then(sided("ripara", op, a -> a.executes(c -> repair(c.getSource(), side(c)))))
                .then(Commands.literal("stato").requires(op).executes(c -> state(c.getSource())))
                .then(Commands.literal("vai").requires(op)
                        .then(Commands.argument("posto", StringArgumentType.word()).suggests(PLACE_NAMES)
                                .executes(c -> go(c.getSource(), StringArgumentType.getString(c, "posto"))))));
    }

    /** A literal followed by the side ("povera" or "ricca") and what comes after it. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> sided(String name,
            java.util.function.Predicate<CommandSourceStack> op,
            java.util.function.UnaryOperator<com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String>> body) {
        return Commands.literal(name).requires(op).then(body.apply(Commands.argument("lato", StringArgumentType.word()).suggests(SIDES)));
    }

    private static Side side(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String s;
        try {
            s = StringArgumentType.getString(c, "lato");
        } catch (IllegalArgumentException e) {
            throw UNKNOWN_SIDE.create();
        }
        Side side = parseSide(s);
        if (side == null) {
            throw UNKNOWN_SIDE.create();
        }
        return side;
    }

    public static Side parseSide(String s) {
        return switch (s.toLowerCase(java.util.Locale.ROOT)) {
            case "povera", "povero", "poveri", "poor" -> Side.POOR;
            case "ricca", "ricco", "ricchi", "rich" -> Side.RICH;
            default -> null;
        };
    }

    private static PrisonData built(CommandSourceStack src) throws CommandSyntaxException {
        PrisonData data = PrisonData.get(src.getServer());
        if (!data.built) {
            throw NOT_BUILT.create();
        }
        return data;
    }

    private static int check(CommandSourceStack src, boolean ok, String key) throws CommandSyntaxException {
        if (!ok) {
            throw CANNOT.create();
        }
        src.sendSuccess(() -> Component.translatable(key), true);
        return 1;
    }

    // ------------------------------------------------------------------ for everybody

    private static int info(CommandSourceStack src) {
        MinecraftServer server = src.getServer();
        PrisonData data = PrisonData.get(server);
        if (!data.built) {
            src.sendSuccess(() -> Component.translatable("prigioni.command.info_not_built").withStyle(ChatFormatting.GRAY), false);
        } else {
            for (Side side : Side.ALL) {
                Prison p = data.prison(side);
                MutableComponent line = Component.empty().append(side.prisonName().withStyle(s -> s.withColor(side.colour)))
                        .append(Component.literal(" - ")).append(p.tierEnum().title())
                        .append(Component.translatable("prigioni.command.info_line", Money.format(p.cash), p.occupied() + p.occupiedSupers(),
                                p.cells.size() + p.supers.size(), Census.guards(side)));
                src.sendSuccess(() -> line, false);
            }
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Role r = ModData.role(p);
            Side s = r.side();
            Component what = s == null ? Component.translatable(r.settled() ? "prigioni.command.role_none" : "prigioni.command.role_choosing")
                    : Component.translatable(r.prisoner() ? "prigioni.role.prisoner" : "prigioni.role.director", s.title());
            src.sendSuccess(() -> Component.literal("  ").append(p.getDisplayName()).append(Component.literal(": ")).append(what), false);
        }
        return 1;
    }

    // ------------------------------------------------------------------ operators

    private static int prepare(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer sp = src.getPlayerOrException();
        Prisons.prepare(sp);
        src.sendSuccess(() -> Component.translatable("prigioni.command.prepared"), true);
        return 1;
    }

    private static int role(CommandSourceStack src, Collection<ServerPlayer> players, String name) throws CommandSyntaxException {
        Role role = switch (name.toLowerCase(java.util.Locale.ROOT)) {
            case "direttore_povero" -> Role.director(Side.POOR);
            case "direttore_ricco" -> Role.director(Side.RICH);
            case "detenuto_povero" -> Role.prisoner(Side.POOR);
            case "detenuto_ricco" -> Role.prisoner(Side.RICH);
            case "nessuno" -> Role.nobody();
            default -> null;
        };
        if (role == null) {
            throw UNKNOWN_ROLE.create();
        }
        for (ServerPlayer p : players) {
            Chooser.assign(p, role, true);
        }
        int n = players.size();
        src.sendSuccess(() -> Component.translatable("prigioni.command.role_set", n, name), true);
        return n;
    }

    private static int choose(CommandSourceStack src, Collection<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            Chooser.reopen(p);
        }
        int n = players.size();
        src.sendSuccess(() -> Component.translatable("prigioni.command.choose", n), true);
        return n;
    }

    private static int money(CommandSourceStack src, Side side, long euros) throws CommandSyntaxException {
        PrisonData data = built(src);
        data.prison(side).cash = euros;
        data.changed();
        Sync.dirty();
        src.sendSuccess(() -> Component.translatable("prigioni.command.money", side.prisonName(), Money.format(euros)), true);
        return 1;
    }

    private static int tier(CommandSourceStack src, Side side, int tier) throws CommandSyntaxException {
        built(src);
        MinecraftServer server = src.getServer();
        if (tier == 0) {
            Prisons.ruin(server, side);
        } else if (!Prisons.setTier(server, side, tier, Prisons.BUILD_SECONDS[tier])) {
            throw CANNOT.create();
        }
        src.sendSuccess(() -> Component.translatable("prigioni.command.tier", side.prisonName(), Tier.of(tier).title()), true);
        return 1;
    }

    private static int bus(CommandSourceStack src, Side side, int count) throws CommandSyntaxException {
        built(src);
        return check(src, Transfers.bus(src.getServer(), side, count, null), "prigioni.command.bus");
    }

    private static int riot(CommandSourceStack src, Side side) throws CommandSyntaxException {
        built(src);
        Riots.start(src.getServer(), side);
        src.sendSuccess(() -> Component.translatable("prigioni.command.riot"), true);
        return 1;
    }

    private static int calm(CommandSourceStack src, Side side) throws CommandSyntaxException {
        PrisonData data = built(src);
        Riots.end(src.getServer(), side);
        data.prison(side).anger = 0.0F;
        data.changed();
        Sync.dirty();
        src.sendSuccess(() -> Component.translatable("prigioni.command.calm"), true);
        return 1;
    }

    private static int escape(CommandSourceStack src, Side side) throws CommandSyntaxException {
        built(src);
        MinecraftServer server = src.getServer();
        ServerLevel level = server.overworld();
        Complex c = Places.complex(server);
        List<Prisoner> locked = level.getEntitiesOfClass(Prisoner.class, c.plot(side).inflate(8.0), e -> e.side() == side && e.isLocked()
                && e.kind() != Prisoner.Kind.SUPER);
        if (locked.isEmpty()) {
            throw CANNOT.create();
        }
        Prisoner pr = locked.get(level.getRandom().nextInt(locked.size()));
        pr.breakOut(level, server, Prisoner.State.ESCAPING);
        src.sendSuccess(() -> Component.translatable("prigioni.command.escape", pr.nick()), true);
        return 1;
    }

    private static int fire(CommandSourceStack src, Side side) throws CommandSyntaxException {
        built(src);
        int n = Fires.start(src.getServer(), side);
        if (n == 0) {
            throw CANNOT.create();
        }
        src.sendSuccess(() -> Component.translatable("prigioni.command.fire", n), true);
        return n;
    }

    /** The bomb on {@code side}, at once (no deal, no flyer). */
    private static int nuke(CommandSourceStack src, Side side) throws CommandSyntaxException {
        built(src);
        MinecraftServer server = src.getServer();
        ServerLevel level = server.overworld();
        Complex c = Places.complex(server);
        Nuke nuke = ModEntities.NUKE.create(level, EntitySpawnReason.COMMAND);
        if (nuke == null || c == null) {
            throw CANNOT.create();
        }
        Vec3 at = Places.centre(c, side);
        nuke.setTarget(side);
        nuke.snapTo(at.x, at.y + 60.0, at.z, 0.0F, 0.0F);
        level.addFreshEntity(nuke);
        for (ServerPlayer p : level.players()) {
            com.prigioni.util.Fx.soundTo(p, com.prigioni.ModSounds.NUKE_WHISTLE, net.minecraft.sounds.SoundSource.HOSTILE, 1.0F, 1.0F);
        }
        src.sendSuccess(() -> Component.translatable("prigioni.command.nuke", side.prisonName()), true);
        return 1;
    }

    private static int repair(CommandSourceStack src, Side side) throws CommandSyntaxException {
        built(src);
        int n = Prisons.repairFree(src.getServer(), side);
        src.sendSuccess(() -> Component.translatable("prigioni.command.repair", n), true);
        return n;
    }

    private static int state(CommandSourceStack src) throws CommandSyntaxException {
        PrisonData data = built(src);
        MinecraftServer server = src.getServer();
        long now = server.overworld().getGameTime();
        src.sendSuccess(() -> Component.literal("origin " + data.origin.toShortString() + " facing " + data.facing.getName()), false);
        for (Side side : Side.ALL) {
            Prison p = data.prison(side);
            String s = side.id() + ": tier " + p.tier + (p.building() ? " (building " + p.buildTo + ")" : "") + ", cash " + p.cash + ", earned " + p.earned
                    + ", cells " + p.occupied() + "/" + p.cells.size() + ", supers " + p.occupiedSupers() + "/" + p.supers.size()
                    + ", anger " + Math.round(p.anger) + (p.rioting ? " RIOT" : "") + (p.raidUntil > now ? " RAID(" + p.raidWaves + ")" : "")
                    + (p.alarmUntil > now ? " ALARM" : "") + (p.boss != null ? " boss" : "") + ", guards " + Census.guards(side) + " (armed "
                    + Census.armed(side) + "), turrets " + Census.turrets(side) + ", cameras " + Census.cameras(side) + ", fires " + Census.fires(side)
                    + ", escapes " + p.escapes + ", caught " + p.caught + ", arrivals " + p.arrivals;
            src.sendSuccess(() -> Component.literal(s), false);
        }
        return 1;
    }

    private static int go(CommandSourceStack src, String place) throws CommandSyntaxException {
        ServerPlayer sp = src.getPlayerOrException();
        built(src);
        MinecraftServer server = src.getServer();
        Complex c = Places.complex(server);
        String what = place.toLowerCase(java.util.Locale.ROOT);
        if (what.startsWith("terminale_")) {
            Side side = parseSide(what.substring("terminale_".length()));
            BlockPos t = side == null ? null : Places.terminal(server, side);
            if (t == null) {
                throw UNKNOWN_PLACE.create();
            }
            // in front of the screen, looking at it
            ServerLevel level = server.overworld();
            BlockState ts = level.getBlockState(t);
            Direction front = ts.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING)
                    ? ts.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING) : Direction.SOUTH;
            BlockPos stand = null;
            for (Direction d : new Direction[] {front, front.getOpposite(), front.getClockWise(), front.getCounterClockWise()}) {
                for (int dy = 0; dy >= -2 && stand == null; dy--) {
                    BlockPos p = t.relative(d, 2).above(dy);
                    if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                            && !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) {
                        stand = p;
                    }
                }
                if (stand != null) {
                    break;
                }
            }
            if (stand == null) {
                stand = t.relative(front, 2);
            }
            double dx = t.getX() + 0.5 - (stand.getX() + 0.5);
            double dz = t.getZ() + 0.5 - (stand.getZ() + 0.5);
            float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
            sp.teleportTo(level, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, java.util.Set.of(), yaw, 20.0F, true);
            return 1;
        }
        Vec3 at = switch (what) {
            case "povera" -> Places.spawn(server, Side.POOR);
            case "ricca" -> Places.spawn(server, Side.RICH);
            case "market" -> c == null ? null : c.point(Complex.MARKET_U + Complex.MARKET_W / 2.0, 1.0, -0.5);
            case "strada" -> c == null ? null : c.point(Complex.MARKET_U + Complex.MARKET_W / 2.0, 1.0, -4.0);
            default -> null;
        };
        if (at == null) {
            throw UNKNOWN_PLACE.create();
        }
        float yaw = c == null ? sp.getYRot() : c.yawForward();
        sp.teleportTo(server.overworld(), at.x, at.y, at.z, java.util.Set.of(), yaw, 0.0F, true);
        return 1;
    }
}
