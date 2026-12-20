package com.claudetto.brain;

import com.anthropic.models.beta.messages.BetaUsage;
import com.claudetto.config.Config;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * What his thinking costs, from the token counts the API sends back, and the two caps from the config: per hour
 * (the last 60 minutes) and per game (since the server started). ElevenLabs is counted apart, in characters and
 * minutes, because it is paid on another account.
 */
final class Spending {
    private record Spent(long at, double usd) {}

    private final Deque<Spent> lastHour = new ArrayDeque<>();
    private double session;
    private long requests;
    private long inputTokens, outputTokens, cacheRead, cacheWrite;
    private long ttsChars;
    private double sttSeconds;

    /** Adds one answer of the API and returns what it cost in USD. */
    synchronized double add(String model, BetaUsage usage) {
        double[] price = Config.get().pricePerToken(model);
        long in = usage.inputTokens();
        long out = usage.outputTokens();
        long read = usage.cacheReadInputTokens().orElse(0L);
        long write = usage.cacheCreationInputTokens().orElse(0L);
        double usd = in * price[0] + out * price[1] + read * price[2] + write * price[3];
        inputTokens += in;
        outputTokens += out;
        cacheRead += read;
        cacheWrite += write;
        requests++;
        session += usd;
        lastHour.add(new Spent(System.currentTimeMillis(), usd));
        return usd;
    }

    synchronized void addSpeech(int chars) {
        ttsChars += chars;
    }

    synchronized void addListening(double seconds) {
        sttSeconds += seconds;
    }

    synchronized double hour() {
        long cut = System.currentTimeMillis() - 3_600_000L;
        while (!lastHour.isEmpty() && lastHour.peekFirst().at() < cut) lastHour.pollFirst();
        double sum = 0;
        for (Spent s : lastHour) sum += s.usd();
        return sum;
    }

    synchronized double session() {
        return session;
    }

    /** Null if he may think, otherwise why not (in Italian, for the players). */
    synchronized String blocked() {
        Config c = Config.get();
        if (c.spesa_massima_partita_usd > 0 && session >= c.spesa_massima_partita_usd)
            return String.format("ha già speso %.2f $ in questa partita (il massimo è %.2f $)", session, c.spesa_massima_partita_usd);
        double h = hour();
        if (c.spesa_massima_ora_usd > 0 && h >= c.spesa_massima_ora_usd)
            return String.format("ha già speso %.2f $ nell'ultima ora (il massimo è %.2f $ all'ora)", h, c.spesa_massima_ora_usd);
        return null;
    }

    synchronized String line() {
        String s = String.format("Spesa: %.2f $ in questa partita, %.2f $ nell'ultima ora (%d richieste", session, hour(), requests);
        if (requests > 0) {
            long all = inputTokens + cacheRead + cacheWrite;
            int cached = all > 0 ? (int) Math.round(100.0 * cacheRead / all) : 0;
            s += String.format(", %d%% dalla cache", cached);
        }
        s += ").";
        if (ttsChars > 0 || sttSeconds > 0)
            s += String.format(" Voce ElevenLabs: %d caratteri detti, %.1f minuti ascoltati.", ttsChars, sttSeconds / 60.0);
        return s;
    }
}
