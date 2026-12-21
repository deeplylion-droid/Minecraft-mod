package com.claudetto.sense;

import com.claudetto.bot.Bots;
import com.claudetto.brain.Brain;
import com.claudetto.config.Config;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The "sixth sense": a reflex the brain is too slow for. A creeper that comes up behind one of them, close, is called
 * out at once ("Mario, creeper alle spalle!"), in chat and aloud; the brain hears about it afterwards. And at sunset
 * the brain is told that the night is coming (it does not wake him up: it is said only if it is worth it).
 */
public final class Lookout {
    private Lookout() {}

    /** How close the creeper has to be (blocks), and how often he may warn the same player and anybody. */
    private static final double CREEPER_NEAR = 7.0;
    private static final int SAME_PLAYER_TICKS = 20 * 40, ANYBODY_TICKS = 20 * 6;
    /** He only watches players within this distance of him. */
    private static final double WATCH = 48;

    private static final List<String> LINES = List.of("%s, creeper alle spalle!", "%s! Dietro di te, un creeper!", "%s, girati: creeper!",
            "Attento %s, c'è un creeper dietro!", "%s, scappa: creeper dietro di te!");

    private static final Map<UUID, Integer> warned = new HashMap<>();
    private static int lastWarning = -100000;
    private static long lastDusk = -1;

    public static void tick(MinecraftServer server, ServerPlayer bot) {
        int now = server.getTickCount();
        if (now % 5 != 0 || !bot.isAlive() || !Brain.isThinking() || Brain.isPaused()) return;
        if (now % 100 == 0) dusk(server);
        if (!Config.get().sesto_senso || now - lastWarning < ANYBODY_TICKS) return;
        ServerLevel level = (ServerLevel) bot.level();
        for (ServerPlayer p : level.players()) {
            if (Bots.isBot(p) || p.isSpectator() || p.isCreative() || !p.isAlive() || p.distanceTo(bot) > WATCH) continue;
            Integer last = warned.get(p.getUUID());
            if (last != null && now - last < SAME_PLAYER_TICKS) continue;
            for (Creeper c : level.getEntitiesOfClass(Creeper.class, p.getBoundingBox().inflate(CREEPER_NEAR, 3, CREEPER_NEAR), Creeper::isAlive)) {
                double d = c.distanceTo(p);
                if (d > CREEPER_NEAR || !Senses.behind(p, c) || !c.hasLineOfSight(p)) continue;
                warned.put(p.getUUID(), now);
                lastWarning = now;
                String line = LINES.get(level.getRandom().nextInt(LINES.size())).formatted(spoken(p.getPlainTextName()));
                Brain.speak(server, bot, line);
                Brain.observe("[il tuo sesto senso] Hai appena avvisato " + p.getPlainTextName() + " di un creeper alle sue spalle (a "
                        + Math.round(d) + " blocchi). L'hai già detto: non ripeterlo.");
                return;
            }
        }
    }

    /** Once a day, at sunset: the night (and its monsters) is a minute away. */
    private static void dusk(MinecraftServer server) {
        ServerLevel world = server.overworld();
        long total = world.getOverworldClockTime();
        long t = Math.floorMod(total, 24000L), day = Math.floorDiv(total, 24000L);
        if (t < 11800 || t >= 12300 || day == lastDusk) return;
        lastDusk = day;
        boolean anyoneOutside = false;
        for (ServerPlayer p : world.players()) {
            if (!Bots.isBot(p) && !p.isSpectator() && p.level().dimension() == Level.OVERWORLD) anyoneOutside = true;
        }
        if (anyoneOutside) Brain.observe("[il cielo] Sta tramontando: tra circa un minuto è notte e all'aperto escono i mostri.");
    }

    /** The name as the voice can say it: RedDrag0n_ is "RedDragon". */
    static String spoken(String name) {
        String s = name.replace('_', ' ').replace('0', 'o').replace('1', 'i').replace('3', 'e').replace('4', 'a').replace('5', 's')
                .replace('7', 't').trim();
        return s.isEmpty() ? name : s;
    }
}
