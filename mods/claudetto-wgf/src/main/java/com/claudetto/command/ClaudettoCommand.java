package com.claudetto.command;

import com.claudetto.body.Actions;
import com.claudetto.body.Body;
import com.claudetto.body.Task;
import com.claudetto.bot.BotSkin;
import com.claudetto.bot.Bots;
import com.claudetto.brain.Brain;
import com.claudetto.brain.Keys;
import com.claudetto.config.Config;
import com.claudetto.config.Secrets;
import com.claudetto.voice.Voice;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;


/** /claudetto: bring him in or out, see what he is doing and spending, and make him do things by hand. */
public final class ClaudettoCommand {
    private ClaudettoCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("claudetto")
                .executes(ctx -> status(ctx.getSource()));
        root.then(Commands.literal("stato").executes(ctx -> status(ctx.getSource())));
        root.then(Commands.literal("spesa").executes(ctx -> say(ctx.getSource(), Brain.spendingLine())));
        LiteralArgumentBuilder<CommandSourceStack> admin = Commands.literal("entra");
        root.then(admin.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ClaudettoCommand::join));
        root.then(Commands.literal("esci").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
            boolean ok = Bots.leave(ctx.getSource().getServer(), Component.literal("Ciao a tutti!"));
            return say(ctx.getSource(), ok ? "ClaudettoWGF è uscito (ha salvato quello che ricorda)." : "ClaudettoWGF non è in gioco.");
        }));
        root.then(Commands.literal("qui").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
            ServerPlayer me = ctx.getSource().getPlayerOrException();
            ServerPlayer bot = needBot(ctx.getSource());
            if (bot == null) return 0;
            bot.teleportTo(me.level(), me.getX(), me.getY(), me.getZ(), java.util.Set.of(), me.getYRot() + 180f, 0f, true);
            return say(ctx.getSource(), "ClaudettoWGF è qui.");
        }));
        root.then(Commands.literal("ricarica").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
            Config.load();
            Voice.configReloaded();
            BotSkin.load();
            BotSkin.sendToAll(ctx.getSource().getServer());
            Brain.reloadSheet();
            return say(ctx.getSource(), "Impostazioni, scheda e skin ricaricate.");
        }));
        root.then(chiave());
        root.then(Commands.literal("pausa").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
            Brain.setPaused(true);
            return say(ctx.getSource(), "ClaudettoWGF non pensa più (resta in gioco, non costa niente).");
        }));
        root.then(Commands.literal("riprendi").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
            Brain.setPaused(false);
            return say(ctx.getSource(), "ClaudettoWGF torna a pensare.");
        }));
        root.then(Commands.literal("memoria").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
            String m = Config.read("memoria.md").trim();
            return say(ctx.getSource(), m.isEmpty() ? "Non ricorda ancora niente delle partite passate." : m);
        }));
        root.then(Commands.literal("dimentica").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(ctx -> {
            Brain.forget();
            return say(ctx.getSource(), "Ha dimenticato le partite passate (memoria.md svuotato) e la conversazione di adesso.");
        }));
        root.then(Commands.literal("di").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("testo", StringArgumentType.greedyString()).executes(ctx -> {
                    ServerPlayer bot = needBot(ctx.getSource());
                    if (bot == null) return 0;
                    Brain.speak(ctx.getSource().getServer(), bot, StringArgumentType.getString(ctx, "testo"));
                    return 1;
                })));
        root.then(fai());
        dispatcher.register(root);
    }

    /**
     * /claudetto chiave [claude|elevenlabs <chiave>] (1.0.3): the API keys given from the game, see {@link Keys}. Only
     * operators; the key is never written back, only its last 4 characters.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> chiave() {
        // Open to everyone, the check is inside: if Brigadier refused it, vanilla would write the rest of the line
        // (the key) back to whoever typed it, in red
        LiteralArgumentBuilder<CommandSourceStack> chiave = Commands.literal("chiave")
                .executes(ctx -> Keys.showStatus(ctx.getSource()));
        String[][] words = {{"claude", "CLAUDE"}, {"anthropic", "CLAUDE"}, {"elevenlabs", "ELEVENLABS"}, {"11labs", "ELEVENLABS"}, {"voce", "ELEVENLABS"}};
        for (String[] w : words) {
            Secrets.Service service = Secrets.Service.valueOf(w[1]);
            chiave.then(Commands.literal(w[0])
                    .executes(ctx -> Keys.tell(ctx.getSource(), "Incolla la chiave dopo: /claudetto chiave " + w[0] + " <chiave>"))
                    .then(Commands.argument("chiave", StringArgumentType.greedyString()).executes(ctx -> {
                        Keys.give(ctx.getSource(), service, StringArgumentType.getString(ctx, "chiave"));
                        return 1;
                    })));
        }
        return chiave;
    }

    /** /claudetto fai ...: the same actions the brain can choose, to try them or to drive him by hand. */
    private static LiteralArgumentBuilder<CommandSourceStack> fai() {
        LiteralArgumentBuilder<CommandSourceStack> fai = Commands.literal("fai").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        fai.then(Commands.literal("fermo").executes(ctx -> withBody(ctx, (bot, body) -> {
            body.stop();
            return "ClaudettoWGF si ferma.";
        })));
        fai.then(Commands.literal("segui")
                .executes(ctx -> act(ctx, bot -> Actions.follow(bot, ctx.getSource().getPlayerOrException().getPlainTextName(), 3)))
                .then(Commands.argument("chi", EntityArgument.player())
                        .executes(ctx -> act(ctx, bot -> Actions.follow(bot, EntityArgument.getPlayer(ctx, "chi").getPlainTextName(), 3)))));
        fai.then(Commands.literal("vai").then(Commands.argument("dove", BlockPosArgument.blockPos()).executes(ctx -> {
            BlockPos pos = BlockPosArgument.getBlockPos(ctx, "dove");
            return act(ctx, bot -> Actions.goTo(bot, pos.getX(), pos.getY(), pos.getZ()));
        })));
        fai.then(Commands.literal("raccogli").then(Commands.argument("cosa", StringArgumentType.word())
                .executes(ctx -> act(ctx, bot -> Actions.gather(bot, StringArgumentType.getString(ctx, "cosa"), 0)))
                .then(Commands.argument("quanti", IntegerArgumentType.integer(1, 64))
                        .executes(ctx -> act(ctx, bot -> Actions.gather(bot, StringArgumentType.getString(ctx, "cosa"), IntegerArgumentType.getInteger(ctx, "quanti")))))));
        fai.then(Commands.literal("combatti").then(Commands.argument("chi", StringArgumentType.word())
                .executes(ctx -> act(ctx, bot -> Actions.fight(bot, StringArgumentType.getString(ctx, "chi"), 0)))
                .then(Commands.argument("quanti", IntegerArgumentType.integer(1, 20))
                        .executes(ctx -> act(ctx, bot -> Actions.fight(bot, StringArgumentType.getString(ctx, "chi"), IntegerArgumentType.getInteger(ctx, "quanti")))))));
        fai.then(Commands.literal("costruisci").then(Commands.argument("forma", StringArgumentType.word())
                .executes(ctx -> act(ctx, bot -> Actions.build(bot, StringArgumentType.getString(ctx, "forma"), 0, "")))
                .then(Commands.argument("misura", IntegerArgumentType.integer(1, 24))
                        .executes(ctx -> act(ctx, bot -> Actions.build(bot, StringArgumentType.getString(ctx, "forma"), IntegerArgumentType.getInteger(ctx, "misura"), "")))
                        .then(Commands.argument("blocco", StringArgumentType.word())
                                .executes(ctx -> act(ctx, bot -> Actions.build(bot, StringArgumentType.getString(ctx, "forma"),
                                        IntegerArgumentType.getInteger(ctx, "misura"), StringArgumentType.getString(ctx, "blocco"))))))));
        fai.then(Commands.literal("crafta").then(Commands.argument("oggetto", StringArgumentType.word())
                .executes(ctx -> act(ctx, bot -> Actions.craft(bot, StringArgumentType.getString(ctx, "oggetto"), 1)))
                .then(Commands.argument("quanti", IntegerArgumentType.integer(1, 64))
                        .executes(ctx -> act(ctx, bot -> Actions.craft(bot, StringArgumentType.getString(ctx, "oggetto"), IntegerArgumentType.getInteger(ctx, "quanti")))))));
        fai.then(Commands.literal("mangia").executes(ctx -> act(ctx, bot -> Actions.eat(bot, null))));
        fai.then(Commands.literal("dai").then(Commands.argument("chi", EntityArgument.player())
                .then(Commands.argument("oggetto", StringArgumentType.word())
                        .executes(ctx -> act(ctx, bot -> Actions.give(bot, EntityArgument.getPlayer(ctx, "chi").getPlainTextName(), StringArgumentType.getString(ctx, "oggetto"), 1)))
                        .then(Commands.argument("quanti", IntegerArgumentType.integer(1, 64))
                                .executes(ctx -> act(ctx, bot -> Actions.give(bot, EntityArgument.getPlayer(ctx, "chi").getPlainTextName(),
                                        StringArgumentType.getString(ctx, "oggetto"), IntegerArgumentType.getInteger(ctx, "quanti"))))))));
        fai.then(Commands.literal("gesto").then(Commands.argument("tipo", StringArgumentType.word())
                .executes(ctx -> act(ctx, bot -> Actions.emote(bot, StringArgumentType.getString(ctx, "tipo"),
                        ctx.getSource().getPlayer() != null ? ctx.getSource().getPlayer().getPlainTextName() : null)))));
        fai.then(Commands.literal("raccatta").executes(ctx -> act(ctx, Actions::collect)));
        fai.then(Commands.literal("tieni").then(Commands.argument("oggetto", StringArgumentType.word())
                .executes(ctx -> withBody(ctx, (bot, body) -> Actions.hold(bot, StringArgumentType.getString(ctx, "oggetto"))))));
        return fai;
    }

    interface ActionMaker {
        Actions.Result make(ServerPlayer bot) throws CommandSyntaxException;
    }

    static int act(CommandContext<CommandSourceStack> ctx, ActionMaker maker) throws CommandSyntaxException {
        return withBody(ctx, (bot, body) -> {
            Actions.Result r = maker.make(bot);
            if (r.task() == null) return r.message();
            body.start(r.task());
            return "ClaudettoWGF: " + r.task().describe() + ".";
        });
    }

    private static int join(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        if (Bots.bot(server) != null) return say(ctx.getSource(), "ClaudettoWGF è già in gioco.");
        ServerPlayer near = ctx.getSource().getPlayer();
        ServerPlayer bot = Bots.join(server, near);
        if (bot == null) return say(ctx.getSource(), "Non riesco a farlo entrare: c'è già un giocatore con il suo nome?");
        if (!Config.get().hasAnthropicKey()) {
            say(ctx.getSource(), "Attenzione: manca la chiave di Claude, quindi non pensa e non parla (si muove solo con /claudetto fai). "
                    + "Dagliela con /claudetto chiave claude <chiave>, a live spenta.");
        }
        return 1;
    }

    private static int status(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        ServerPlayer bot = Bots.bot(server);
        StringBuilder sb = new StringBuilder();
        if (bot == null) {
            sb.append("ClaudettoWGF non è in gioco (/claudetto entra).");
        } else {
            Body body = Bots.body();
            Task task = body != null ? body.task() : null;
            sb.append("ClaudettoWGF è in gioco a ").append(bot.blockPosition().toShortString())
                    .append(", vita ").append((int) Math.ceil(bot.getHealth())).append("/").append((int) bot.getMaxHealth())
                    .append(", fame ").append(bot.getFoodData().getFoodLevel()).append("/20. ")
                    .append(task != null ? "Adesso: " + task.describe() + "." : "Adesso non sta facendo niente.");
        }
        sb.append(" Chiave Anthropic: ").append(Config.get().hasAnthropicKey() ? "sì" : "NO")
                .append(", chiave ElevenLabs: ").append(Config.get().hasVoiceKey() ? "sì" : "NO")
                .append(", modello: ").append(Config.get().modello).append(". ").append(Brain.spendingLine());
        return say(source, sb.toString());
    }

    static int say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    static ServerPlayer needBot(CommandSourceStack source) {
        ServerPlayer bot = Bots.bot(source.getServer());
        if (bot == null) say(source, "ClaudettoWGF non è in gioco (/claudetto entra).");
        return bot;
    }

    interface BodyAction {
        String run(ServerPlayer bot, Body body) throws CommandSyntaxException;
    }

    static int withBody(CommandContext<CommandSourceStack> ctx, BodyAction action) throws CommandSyntaxException {
        ServerPlayer bot = needBot(ctx.getSource());
        Body body = Bots.body();
        if (bot == null || body == null) return 0;
        return say(ctx.getSource(), action.run(bot, body));
    }
}
