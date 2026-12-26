package com.ondate.server;

import com.ondate.Ondate;
import com.ondate.game.Game;
import com.ondate.game.GameData;
import com.ondate.net.Fx;
import com.ondate.net.Net;
import com.ondate.scenario.Scenario;
import com.ondate.scenario.Scenarios;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The director's remote on the server: who may use it, and what each button does. The first who uses it
 * becomes the director; an operator can always take over, anybody when the director is offline. When a button
 * works nothing is written in the chat (the screen and the titles show it); only the errors come back.
 */
public final class Remote {
    private Remote() {
    }

    public static final int PREPARE = 1;
    public static final int NEXT = 2;
    public static final int PAUSE = 3;
    public static final int BOSS = 4;
    public static final int STOP = 5;
    public static final int TIME = 6;
    public static final int CENTRE = 7;
    public static final int SCENARIO = 8;
    public static final int MINUTES = 9;
    public static final int RELOAD = 10;
    public static final int REFRESH = 11;
    /** The key of the remote (B): opens it without the item, also for a spectator, but only for the director or an operator. */
    public static final int OPEN = 12;

    /** Problems of the files the director has not seen yet. */
    private static final List<String> UNSEEN = new ArrayList<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Press.TYPE, (payload, context) -> {
            ServerPlayer p = context.player();
            press(p, payload.action(), payload.number());
        });
    }

    /** True if this player may use the remote (and becomes the director if there is none). */
    public static boolean claim(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        GameData d = GameData.get(server);
        boolean op = Commands.LEVEL_GAMEMASTERS.check(p.permissions());
        ServerPlayer current = d.director == null ? null : server.getPlayerList().getPlayer(d.director);
        if (d.director == null || d.director.equals(p.getUUID()) || op || current == null) {
            if (d.director == null || !d.director.equals(p.getUUID())) {
                d.director = p.getUUID();
                d.directorName = p.getGameProfile().name();
                d.changed();
                Game.syncSoon();
                Ondate.LOG.info("Ondate: {} is the director", d.directorName);
            }
            return true;
        }
        p.sendOverlayMessage(Component.translatable("ondate.msg.not_director", d.directorName));
        return false;
    }

    /** Opens the remote's screen on the director's client. */
    public static void open(ServerPlayer p) {
        if (!claim(p)) {
            return;
        }
        send(p, true, "", false);
        for (String n : unseen()) {
            p.sendSystemMessage(Component.literal("⚠ Ondate: " + n).withStyle(net.minecraft.ChatFormatting.GOLD));
        }
    }

    private static void send(ServerPlayer p, boolean open, String message, boolean error) {
        MinecraftServer server = p.level().getServer();
        GameData d = GameData.get(server);
        List<String> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        List<Integer> waves = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        int chosen = 0;
        Scenario selected = Director.scenario(server);
        for (Scenario s : Scenarios.all()) {
            if (selected != null && s.id().equals(selected.id())) {
                chosen = ids.size();
            }
            ids.add(s.id());
            names.add(s.name());
            waves.add(s.waveCount());
        }
        if (selected != null) {
            for (String pr : selected.problems()) {
                problems.add(pr);
                if (problems.size() >= 6) {
                    break;
                }
            }
        }
        Net.send(p, new Net.Remote(open, ids, names, waves, chosen, selected != null && selected.abyss() != null, d.minutes, d.directorName, problems, message, error));
    }

    private static void press(ServerPlayer p, int action, int number) {
        MinecraftServer server = p.level().getServer();
        GameData d = GameData.get(server);
        if (action == REFRESH) {
            if (d.director != null && d.director.equals(p.getUUID())) {
                send(p, false, "", false);
            }
            return;
        }
        if (action == OPEN) {
            boolean op = Commands.LEVEL_GAMEMASTERS.check(p.permissions());
            if (d.director != null && d.director.equals(p.getUUID()) || op) {
                open(p);
            } else if (d.director == null) {
                p.sendOverlayMessage(Component.translatable("ondate.msg.no_director"));
            } else {
                p.sendOverlayMessage(Component.translatable("ondate.msg.not_director", d.directorName));
            }
            return;
        }
        if (!claim(p)) {
            return;
        }
        String error = null;
        String done = "";
        switch (action) {
            case PREPARE -> {
                int minutes = number > 0 ? number : d.minutes;
                error = Game.prepare(server, p, (ServerLevel) p.level(), p.position(), minutes, d.selected.isEmpty() ? null : d.selected);
            }
            case NEXT -> error = Director.next(server);
            case PAUSE -> error = Director.pause(server, !Director.paused(server));
            case BOSS -> error = Director.boss(server);
            case STOP -> error = Director.stop(server);
            case TIME -> error = Director.addTime(server, number);
            case CENTRE -> error = Director.centre(server, (ServerLevel) p.level(), p.blockPosition());
            case SCENARIO -> {
                List<Scenario> all = Scenarios.all();
                if (!all.isEmpty()) {
                    Scenario s = all.get(Math.floorMod(number, all.size()));
                    error = Game.choose(server, s.id());
                    done = s.name();
                }
            }
            case MINUTES -> Game.setMinutes(server, number);
            case RELOAD -> {
                List<String> news = new ArrayList<>();
                done = Scenarios.reload(server, news);
                if (!news.isEmpty()) {
                    for (String n : news) {
                        p.sendSystemMessage(Component.literal("⚠ " + n).withStyle(net.minecraft.ChatFormatting.GOLD));
                    }
                    done = done + " (" + news.size() + " avvisi in chat)";
                }
            }
            default -> {
            }
        }
        Ondate.LOG.info("Ondate: remote of {}: button {} ({}): {}", p.getGameProfile().name(), action, number,
                error != null ? "refused: " + error : "ok" + (done.isEmpty() ? "" : " (" + done + ")"));
        if (error != null) {
            Fx.to(p, Fx.CLICK, 1, 0.0F, "");
        } else {
            Fx.to(p, Fx.CLICK, 0, 0.0F, "");
        }
        send(p, false, error != null ? error : done, error != null);
        Game.syncSoon();
        com.ondate.abyss.Abyss.syncSoon();
    }

    /** Problems of the files found by themselves: told to the director (once). */
    public static void tell(MinecraftServer server, List<String> news) {
        GameData d = GameData.get(server);
        ServerPlayer director = d.director == null ? null : server.getPlayerList().getPlayer(d.director);
        for (String n : news) {
            if (director != null) {
                director.sendSystemMessage(Component.literal("⚠ Ondate: " + n).withStyle(net.minecraft.ChatFormatting.GOLD));
            } else if (!UNSEEN.contains(n)) {
                UNSEEN.add(n);
            }
        }
    }

    /** A problem during the game (a group that cannot be placed...): above the director's hotbar, not in the chat. */
    public static void warn(MinecraftServer server, String text) {
        GameData d = GameData.get(server);
        ServerPlayer director = d.director == null ? null : server.getPlayerList().getPlayer(d.director);
        if (director != null) {
            director.sendOverlayMessage(Component.literal("⚠ " + text).withStyle(net.minecraft.ChatFormatting.GOLD));
        }
    }

    /** The problems found while the director was away, shown when he opens the remote. */
    static List<String> unseen() {
        List<String> out = List.copyOf(UNSEEN);
        UNSEEN.clear();
        return out;
    }
}
