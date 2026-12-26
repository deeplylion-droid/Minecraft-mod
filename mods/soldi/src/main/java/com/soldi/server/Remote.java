package com.soldi.server;

import com.soldi.Soldi;
import com.soldi.block.Counters;
import com.soldi.config.EventSpec;
import com.soldi.config.PriceList;
import com.soldi.economy.Counter;
import com.soldi.game.Directing;
import com.soldi.game.Match;
import com.soldi.game.MatchData;
import com.soldi.item.BanknoteItem;
import com.soldi.net.Fx;
import com.soldi.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The director's remote on the server: who may use it and what each button does. The first who uses it becomes
 * the director; an operator can always take over, anybody when the director is not there.
 */
public final class Remote {
    private Remote() {
    }

    /** Event number n of the file (0-based). */
    public static final int EVENT = 1;
    public static final int START = 2;
    public static final int STOP = 3;
    public static final int PAUSE = 4;
    public static final int RELOAD = 5;
    /** The amount for the next match. */
    public static final int AMOUNT = 6;
    /** The key of the remote: opens it without the item (also for a spectator), only for the director or an operator. */
    public static final int OPEN = 7;

    private static final List<String> UNSEEN = new ArrayList<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Press.TYPE, (payload, context) -> press(context.player(), payload.action(), payload.number()));
        ServerPlayNetworking.registerGlobalReceiver(Net.Withdraw.TYPE, (payload, context) ->
                BanknoteItem.withdraw(context.player(), payload.value(), payload.count()));
        ServerPlayNetworking.registerGlobalReceiver(Net.Sell.TYPE, (payload, context) -> {
            ServerPlayer p = context.player();
            BlockPos pos = BlockPos.of(payload.pos());
            if (p.isAlive() && !p.isSpectator() && Counters.reachable(p, pos, 8.0)
                    && Counter.sellAll(p, BuiltInRegistries.ITEM.byId(payload.item()), payload.one())) {
                p.level().playSound(null, pos, com.soldi.ModSounds.SALE, net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 1.0F);
            }
        });
    }

    private static boolean operator(ServerPlayer p) {
        return Commands.LEVEL_GAMEMASTERS.check(p.permissions());
    }

    /** True if this player may use the remote (and becomes the director if there is none). */
    public static boolean claim(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        MatchData d = MatchData.get(server);
        ServerPlayer current = d.director == null ? null : server.getPlayerList().getPlayer(d.director);
        if (d.director == null || d.director.equals(p.getUUID()) || operator(p) || current == null) {
            if (!p.getUUID().equals(d.director)) {
                direct(server, p);
            }
            return true;
        }
        p.sendOverlayMessage(Component.translatable("soldi.msg.not_director", d.directorName));
        return false;
    }

    public static void direct(MinecraftServer server, ServerPlayer p) {
        MatchData d = MatchData.get(server);
        d.director = p.getUUID();
        d.directorName = p.getGameProfile().name();
        d.changed();
        Match.syncSoon();
        Soldi.LOG.info("{} is the director", d.directorName);
    }

    /** Opens the remote's screen on the director's client. */
    public static void open(ServerPlayer p) {
        if (!claim(p)) {
            return;
        }
        send(p, true, "", false);
        for (String n : UNSEEN) {
            p.sendSystemMessage(Component.literal("⚠ Soldi: " + n).withStyle(ChatFormatting.GOLD));
        }
        UNSEEN.clear();
    }

    private static void send(ServerPlayer p, boolean open, String message, boolean error) {
        MatchData d = MatchData.get(p.level().getServer());
        PriceList list = PriceList.get();
        List<Net.Button> buttons = new ArrayList<>();
        for (EventSpec e : list.events) {
            buttons.add(new Net.Button(e.icon(), e.name()));
        }
        List<String> problems = list.problems.size() > 4 ? list.problems.subList(0, 4) : list.problems;
        Net.send(p, new Net.Remote(open, buttons, d.amount > 0 ? d.amount : list.startAmount, d.directorName, List.copyOf(problems), message, error));
    }

    private static void press(ServerPlayer p, int action, int number) {
        MinecraftServer server = p.level().getServer();
        MatchData d = MatchData.get(server);
        if (action == OPEN) {
            if (p.getUUID().equals(d.director) || operator(p)) {
                open(p);
            } else {
                p.sendOverlayMessage(d.director == null ? Component.translatable("soldi.msg.no_director")
                        : Component.translatable("soldi.msg.not_director", d.directorName));
            }
            return;
        }
        if (!claim(p)) {
            return;
        }
        String error = null;
        String done = "";
        switch (action) {
            case EVENT -> {
                List<EventSpec> events = PriceList.get().events;
                if (number >= 0 && number < events.size()) {
                    EventSpec e = events.get(number);
                    error = Directing.run(server, e);
                    done = e.name();
                }
            }
            case START -> error = Match.start(server, p, number);
            case STOP -> error = Match.stop(server);
            case PAUSE -> error = Match.pause(server, !d.paused);
            case AMOUNT -> {
                d.amount = Math.max(1, Math.min(1_000_000, number));
                d.changed();
            }
            case RELOAD -> {
                PriceList.load(server);
                Net.sendAll(server, Net.Prices.of(PriceList.get()));
                List<String> problems = PriceList.get().problems;
                tell(server, problems, false);
                done = problems.isEmpty() ? "Listino riletto" : "Listino riletto: " + problems.size() + " avvisi in chat";
            }
            default -> {
            }
        }
        Soldi.LOG.info("Remote of {}: button {} ({}): {}", p.getGameProfile().name(), action, number,
                error != null ? "refused: " + error : "ok" + (done.isEmpty() ? "" : " (" + done + ")"));
        Fx.to(p, error != null ? Fx.ERROR : Fx.CLICK, 0, 0, "");
        send(p, false, error != null ? error : done, error != null);
        Match.syncSoon();
    }

    /** The problems of the file: to the director's chat, or kept for when he opens the remote. */
    public static void tell(MinecraftServer server, List<String> problems, boolean byItself) {
        MatchData d = MatchData.get(server);
        ServerPlayer director = d.director == null ? null : server.getPlayerList().getPlayer(d.director);
        if (director == null) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (operator(p)) {
                    director = p;
                    break;
                }
            }
        }
        UNSEEN.clear();
        if (director != null) {
            if (byItself) {
                director.sendOverlayMessage(Component.translatable(problems.isEmpty() ? "soldi.msg.reloaded" : "soldi.msg.reloaded_problems",
                        problems.size()).withStyle(problems.isEmpty() ? ChatFormatting.GREEN : ChatFormatting.GOLD));
            }
            for (String n : problems) {
                director.sendSystemMessage(Component.literal("⚠ Soldi: " + n).withStyle(ChatFormatting.GOLD));
            }
        } else {
            UNSEEN.addAll(problems);
        }
    }
}
