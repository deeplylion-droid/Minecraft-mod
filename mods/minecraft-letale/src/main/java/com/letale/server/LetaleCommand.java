package com.letale.server;

import com.letale.effect.ModEffects;
import com.letale.guide.Guide;
import com.letale.hazard.BloodMoon;
import com.letale.hazard.Falls;
import com.letale.hazard.Food;
import com.letale.hazard.Leeches;
import com.letale.hazard.Mines;
import com.letale.hazard.Splinters;
import com.letale.hazard.Storms;
import com.letale.item.ModItems;
import com.letale.mob.Infection;
import com.letale.mob.Rabid;
import com.letale.run.Clock;
import com.letale.run.Hearts;
import com.letale.run.Run;
import com.letale.run.Runs;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * /letale: everybody sees the attempt, the time, the record and the last deaths; operators start again,
 * move the guide and try every danger on a player (for the tests and to show them in the live).
 */
public final class LetaleCommand {
    private LetaleCommand() {
    }

    /** More subcommands added by other parts of the mod (the world). */
    public static final List<Consumer<LiteralArgumentBuilder<CommandSourceStack>>> EXTRA = new ArrayList<>();

    private static final List<String> TRIALS = List.of("nucleare", "cecchino", "infezione", "schegge", "sanguinamento", "fulmine",
            "temporale", "sanguisughe", "crollo", "gas", "gamba", "avvelenamento", "febbre", "radiazioni", "rabbia", "luna", "ragno", "strega",
            "enderman");
    private static final SuggestionProvider<CommandSourceStack> TRIAL_NAMES = (c, b) -> SharedSuggestionProvider.suggest(TRIALS, b);
    private static final SimpleCommandExceptionType UNKNOWN = new SimpleCommandExceptionType(Component.translatable("letale.command.unknown"));
    private static final SimpleCommandExceptionType CANNOT = new SimpleCommandExceptionType(Component.translatable("letale.command.cannot"));

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("letale")
                .executes(c -> info(c.getSource()))
                .then(Commands.literal("morti").executes(c -> history(c.getSource())))
                .then(Commands.literal("ricomincia").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(c -> again(c.getSource(), false))
                        .then(Commands.literal("da_capo").executes(c -> again(c.getSource(), true))))
                .then(Commands.literal("tappa").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, 11))
                                .executes(c -> step(c.getSource(), IntegerArgumentType.getInteger(c, "numero") - 1))))
                .then(Commands.literal("prova").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("cosa", StringArgumentType.word()).suggests(TRIAL_NAMES)
                                .executes(c -> trial(c.getSource(), StringArgumentType.getString(c, "cosa"), List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("giocatori", EntityArgument.players())
                                        .executes(c -> trial(c.getSource(), StringArgumentType.getString(c, "cosa"), EntityArgument.getPlayers(c, "giocatori"))))));
        for (Consumer<LiteralArgumentBuilder<CommandSourceStack>> extra : EXTRA) {
            extra.accept(root);
        }
        dispatcher.register(root);
    }

    private static int info(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        Run run = Run.get(server);
        long now = server.overworld().getGameTime();
        source.sendSuccess(() -> Component.translatable("letale.command.info", run.attempt, Clock.format(run.elapsed(now)), Clock.format(run.best), run.deaths)
                .withStyle(ChatFormatting.GOLD), false);
        if (source.getEntity() instanceof ServerPlayer p) {
            source.sendSuccess(() -> Component.translatable("letale.command.hearts", Hearts.total(p)).withStyle(ChatFormatting.RED), false);
        }
        return run.attempt;
    }

    private static int history(CommandSourceStack source) {
        Run run = Run.get(source.getServer());
        if (run.history.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("letale.command.no_deaths").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        List<Run.Death> last = run.history.subList(Math.max(0, run.history.size() - 10), run.history.size());
        for (Run.Death d : last) {
            source.sendSuccess(() -> Component.translatable("letale.command.death_line", d.attempt(), Clock.format(d.ticks()), d.cause())
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return last.size();
    }

    private static int again(CommandSourceStack source, boolean fromScratch) {
        Runs.startAgain(source.getServer(), fromScratch);
        return 1;
    }

    private static int step(CommandSourceStack source, int index) {
        Guide.setCurrent(source.getServer(), index);
        return index + 1;
    }

    private static Vec3 ahead(ServerPlayer p, double d) {
        Vec3 look = p.getViewVector(1.0F).multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0E-4) {
            look = new Vec3(0, 0, 1);
        }
        return p.position().add(look.normalize().scale(d));
    }

    private static <T extends Mob> T summon(ServerPlayer p, EntityType<T> type, double d) throws CommandSyntaxException {
        ServerLevel level = p.level();
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) {
            throw CANNOT.create();
        }
        Vec3 at = ahead(p, d);
        mob.snapTo(at.x, p.getY(), at.z, p.getYRot() + 180.0F, 0.0F);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.COMMAND, null);
        level.addFreshEntity(mob);
        return mob;
    }

    private static int trial(CommandSourceStack source, String what, Collection<ServerPlayer> players) throws CommandSyntaxException {
        if (!TRIALS.contains(what)) {
            throw UNKNOWN.create();
        }
        MinecraftServer server = source.getServer();
        int done = 0;
        for (ServerPlayer p : players) {
            ServerLevel level = p.level();
            switch (what) {
                case "nucleare" -> {
                    Creeper c = summon(p, EntityTypes.CREEPER, 5.0);
                    c.ignite();
                }
                case "cecchino" -> {
                    AbstractSkeleton s = summon(p, EntityTypes.SKELETON, 22.0);
                    s.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.SNIPER_RIFLE));
                    s.setTarget(p);
                }
                case "infezione" -> Infection.infect(level, p);
                case "schegge" -> Splinters.splinter(level, p);
                case "sanguinamento" -> p.addEffect(ModEffects.quiet(ModEffects.BLEEDING, 400, 0));
                case "fulmine" -> Storms.charge(p);
                case "temporale" -> Storms.start(server, 4000);
                case "sanguisughe" -> {
                    Leeches.attach(level, p);
                    Leeches.attach(level, p);
                }
                case "crollo" -> {
                    if (!Mines.caveIn(p)) {
                        source.sendFailure(Component.translatable("letale.command.no_ceiling"));
                    }
                }
                case "gas" -> Mines.gas(p);
                case "gamba" -> Falls.breakLeg(p);
                case "avvelenamento" -> Food.poison(p, Food.POISON_TICKS, "letale.food.poisoned");
                case "febbre" -> p.addEffect(ModEffects.quiet(ModEffects.FEVER, 1200, 0));
                case "radiazioni" -> p.addEffect(ModEffects.quiet(ModEffects.RADIATION, 600, 1));
                case "rabbia" -> {
                    List<Animal> near = level.getEntitiesOfClass(Animal.class, new AABB(p.blockPosition()).inflate(16), Rabid::canBe);
                    if (near.isEmpty()) {
                        Rabid.make(summon(p, EntityTypes.PIG, 8.0));
                    } else {
                        near.forEach(Rabid::make);
                    }
                }
                case "luna" -> BloodMoon.start(server);
                case "ragno" -> summon(p, EntityTypes.SPIDER, 8.0).setTarget(p);
                case "strega" -> summon(p, EntityTypes.WITCH, 10.0).setTarget(p);
                case "enderman" -> summon(p, EntityTypes.ENDERMAN, 4.0).setTarget(p);
                default -> throw UNKNOWN.create();
            }
            done++;
        }
        int n = done;
        source.sendSuccess(() -> Component.translatable("letale.command.tried", what, n), true);
        return n;
    }
}
