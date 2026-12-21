package com.claudetto.brain;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaCacheControlEphemeral;
import com.anthropic.models.beta.messages.BetaContentBlock;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaMessageParam;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.BetaTextBlockParam;
import com.anthropic.models.beta.messages.BetaTool;
import com.anthropic.models.beta.messages.BetaToolChoiceNone;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.claudetto.Claudetto;
import com.claudetto.bot.Bots;
import com.claudetto.config.Config;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * His thinking: one thread that, when something happens (or every so often), sends Claude what changed and what
 * he sees, and runs the tools Claude asks for. One request per "thought": the results of the tools go with the
 * next one, together with what changed in the meantime (a tool whose answer he needs at once makes the next
 * thought come soon). The conversation is only ever added to, so the cache keeps working; when it gets long he
 * writes a summary and starts a new one from it.
 */
final class Thinker implements Runnable {
    /** Tokens of the prompt after which the conversation is summarized and started again. */
    private static final long COMPACT_AT = 60_000;
    /** Players this far away do not count as "here" (he thinks less often when nobody is near). */
    static final double NEAR = 40;
    private static final Set<String> FALLBACK_MODELS = Set.of("claude-opus-5-5", "claude-opus-5", "claude-sonnet-5-5", "claude-fable-5",
            "claude-fable-5-1", "claude-fable-5-2");
    private static final Set<String> EFFORTS = Set.of("low", "medium", "high", "xhigh", "max");

    private final MinecraftServer server;
    private final Thread thread;
    private final Object lock = new Object();
    private volatile boolean running = true;
    private final AnthropicClient client;
    private final List<BetaTextBlockParam> system;
    private final List<BetaMessageParam> history = new ArrayList<>();
    /** Tool answers waiting for the next request. */
    private final List<BetaContentBlockParam> pending = new ArrayList<>();
    private boolean pendingUrgent;
    /** The summary of the conversation before the last restart, said once at the start of the new one. */
    private @Nullable String carried;
    private long lastRequest, lastThought;
    private long promptTokens;
    private int failures;
    /** Thoughts in a row with nothing new and nothing done. */
    private int quiet;
    private long backoffUntil;
    private volatile boolean keyRejected;
    private volatile @Nullable String lastBlockedReason;

    Thinker(MinecraftServer server, @Nullable String carried) {
        this.server = server;
        this.carried = carried;
        Config c = Config.get();
        AnthropicOkHttpClient.Builder b = AnthropicOkHttpClient.builder().apiKey(c.chiave_anthropic.trim())
                .timeout(Duration.ofSeconds(90)).maxRetries(2);
        if (c.indirizzo_api != null && !c.indirizzo_api.isBlank()) b.baseUrl(c.indirizzo_api.trim());
        this.client = b.build();
        this.system = List.of(BetaTextBlockParam.builder().text(Prompt.system()).cacheControl(BetaCacheControlEphemeral.builder().build()).build());
        this.thread = new Thread(this, "ClaudettoWGF brain");
        this.thread.setDaemon(true);
    }

    void start() {
        thread.start();
    }

    void wake() {
        synchronized (lock) {
            lock.notifyAll();
        }
    }

    boolean keyRejected() {
        return keyRejected;
    }

    /**
     * Stops thinking. With {@code summaryWaitMillis > 0} he first writes what to remember next time (waiting at
     * most that long: the server may be shutting down).
     */
    void finish(boolean remember, long waitMillis) {
        running = false;
        wake();
        Thread writer = new Thread(() -> {
            try {
                thread.join(20_000);
                if (remember) writeMemory();
            } catch (Exception e) {
                Claudetto.LOG.warn("Could not write the summary of the game", e);
            } finally {
                client.close();
            }
        }, "ClaudettoWGF memory");
        writer.setDaemon(true);
        writer.start();
        if (waitMillis <= 0) return;
        try {
            writer.join(waitMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void run() {
        while (running) {
            try {
                synchronized (lock) {
                    lock.wait(250);
                }
                if (!running) break;
                if (!due()) continue;
                think();
                failures = 0;
            } catch (InterruptedException e) {
                break;
            } catch (AnthropicServiceException e) {
                failed(e);
            } catch (Exception e) {
                failures++;
                backoffUntil = System.currentTimeMillis() + Math.min(120_000, 5_000L * failures);
                Claudetto.LOG.warn("Thinking failed ({}): trying again in a while", e.toString());
                if (Claudetto.DEBUG) Claudetto.LOG.warn("Thinking failed", e);
            }
        }
    }

    private void failed(AnthropicServiceException e) {
        int status = e.statusCode();
        failures++;
        if (status == 401 || status == 403) {
            keyRejected = true;
            Claudetto.LOG.error("The Anthropic API refused the key (HTTP {}): he stops thinking until a new key or /claudetto ricarica", status);
            Brain.tellOperators("La chiave di Anthropic non funziona (errore " + status + "): ClaudettoWGF non pensa più. "
                    + "Dagli una chiave nuova con /claudetto chiave claude <chiave> (o correggila nel config e scrivi /claudetto ricarica).");
            backoffUntil = Long.MAX_VALUE;
            return;
        }
        if (status == 400) {
            // Most likely the conversation itself is broken: start a new one (he keeps his sheet and memory)
            Claudetto.LOG.warn("The API refused the request (HTTP 400: {}): starting a new conversation", e.getMessage());
            history.clear();
            pending.clear();
            carried = "La conversazione di prima si è interrotta per un errore tecnico: continua a giocare normalmente.";
            backoffUntil = System.currentTimeMillis() + 5_000;
            return;
        }
        backoffUntil = System.currentTimeMillis() + Math.min(120_000, 10_000L * failures);
        Claudetto.LOG.warn("The Anthropic API answered HTTP {}: trying again in {} s", status, (backoffUntil - System.currentTimeMillis()) / 1000);
    }

    /** Whether he should think now. */
    private boolean due() {
        long now = System.currentTimeMillis();
        if (now < backoffUntil || keyRejected || Brain.paused()) return false;
        if (!Brain.playersOnline()) return false;
        String blocked = Brain.SPENDING.blocked();
        if (blocked != null) {
            if (!blocked.equals(lastBlockedReason)) {
                lastBlockedReason = blocked;
                Brain.tellEveryone(Config.get().nome + " smette di pensare per un po': " + blocked + ".");
            }
            return false;
        }
        lastBlockedReason = null;
        Config c = Config.get();
        if (now - lastRequest < (long) (c.pausa_minima_secondi * 1000)) return false;
        if (Brain.EVENTS.hasImportant() || pendingUrgent || lastThought == 0) return true;
        // Nothing happening: he looks around less and less often (x1, x2, x4), and much less with nobody near
        long every = (long) c.pensa_ogni_secondi * 1000L * (Brain.playersNear() ? (1L << Math.min(2, quiet)) : 6);
        return now - lastThought >= every;
    }

    private void think() throws Exception {
        ServerPlayer bot = onServer(() -> Bots.bot(server));
        if (bot == null) return;
        if (promptTokens > COMPACT_AT) compact();
        List<String> events = Brain.EVENTS.take();
        boolean nothingNew = events.isEmpty() && pending.isEmpty();
        String state = onServer(() -> GameState.describe(bot));
        StringBuilder text = new StringBuilder();
        if (carried != null) {
            text.append("[riassunto di prima]\n").append(carried).append("\n\n");
            carried = null;
        }
        text.append("[eventi]\n");
        if (events.isEmpty()) text.append("(niente di nuovo)\n");
        for (String e : events) text.append("- ").append(e).append('\n');
        text.append("\n[stato]\n").append(state);
        List<BetaContentBlockParam> content = new ArrayList<>(pending);
        pending.clear();
        pendingUrgent = false;
        content.add(BetaContentBlockParam.ofText(text.toString()));
        history.add(BetaMessageParam.ofUserOfContentBlockParams(content));
        if (Claudetto.DEBUG) Claudetto.LOG.info("[think] {}", text.toString().replace('\n', '|'));

        BetaMessage answer = request(false);
        if (answer == null) return;
        BetaStopReason stop = answer.stopReason().orElse(BetaStopReason.END_TURN);
        boolean cut = stop.equals(BetaStopReason.MAX_TOKENS);
        boolean acted = answer.content().stream().anyMatch(BetaContentBlock::isToolUse);
        quiet = nothingNew && !acted ? quiet + 1 : 0;
        if (acted) onServer(() -> {
            Tools.beginAnswer();
            return null;
        });
        for (BetaContentBlock block : answer.content()) {
            block.text().ifPresent(t -> {
                if (Claudetto.DEBUG && !t.text().isBlank()) Claudetto.LOG.info("[text] {}", t.text());
            });
            BetaToolUseBlock use = block.toolUse().orElse(null);
            if (use == null) continue;
            Tools.Answer a;
            if (!running) {
                a = Tools.Answer.no("Non fatto: sei uscito dalla partita.");
            } else if (cut) {
                a = Tools.Answer.no("La tua risposta è stata tagliata perché troppo lunga: rifallo più corto.");
            } else {
                Map<?, ?> input = inputOf(use);
                a = onServer(() -> {
                    ServerPlayer b = Bots.bot(server);
                    return b == null ? Tools.Answer.no("Non sei più in gioco.") : Tools.run(server, b, use.name(), input);
                });
                if (Claudetto.DEBUG) Claudetto.LOG.info("[tool] {} {} -> {}", use.name(), input, a.text());
            }
            if (a.error() || use.name().equals("guarda_intorno")) pendingUrgent = true;
            pending.add(BetaContentBlockParam.ofToolResult(BetaToolResultBlockParam.builder().toolUseId(use.id()).content(a.text())
                    .isError(a.error()).build()));
        }
    }

    /** One request with the whole conversation; the answer is added to it. Null when there is no answer to keep. */
    private @Nullable BetaMessage request(boolean noTools) {
        Config c = Config.get();
        String model = c.modello.trim();
        MessageCreateParams.Builder b = MessageCreateParams.builder()
                .model(model)
                .maxTokens(Math.max(512, c.max_token_risposta))
                .systemOfBetaTextBlockParams(system)
                .messages(history)
                .cacheControl(BetaCacheControlEphemeral.builder().build());
        String effort = c.sforzo == null ? "low" : c.sforzo.trim().toLowerCase(Locale.ROOT);
        if (!model.startsWith("claude-haiku-4")) b.outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.of(EFFORTS.contains(effort) ? effort : "low")).build());
        // The tools are always the same list, so they stay in the cache; "none" when only a summary is wanted
        for (BetaTool tool : Tools.all()) b.addTool(tool);
        if (noTools) b.toolChoice(BetaToolChoiceNone.builder().build());
        if (c.riserva_automatica && FALLBACK_MODELS.contains(model)) b.fallbacksDefault().addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01);
        lastRequest = System.currentTimeMillis();
        lastThought = lastRequest;
        BetaMessage answer = client.beta().messages().create(b.build());
        double usd = Brain.SPENDING.add(answer.model().asString(), answer.usage());
        promptTokens = answer.usage().inputTokens() + answer.usage().cacheReadInputTokens().orElse(0L)
                + answer.usage().cacheCreationInputTokens().orElse(0L);
        if (Claudetto.DEBUG) {
            Claudetto.LOG.info("[api] {} stop={} prompt={} (cache {}) out={} cost={}", answer.model().asString(), answer.stopReason().map(Object::toString).orElse("?"),
                    promptTokens, answer.usage().cacheReadInputTokens().orElse(0L), answer.usage().outputTokens(), String.format("%.4f $", usd));
        }
        if (answer.stopReason().map(r -> r.equals(BetaStopReason.REFUSAL)).orElse(false)) {
            // Not kept: the next thought starts again from the last question (a refusal is very rare in a game)
            Claudetto.LOG.warn("The model declined to answer this time");
            return null;
        }
        history.add(answer.toParam());
        return answer;
    }

    /** The conversation is getting long: he summarizes it and goes on from the summary. */
    private void compact() {
        String summary = ask("Il discorso è diventato lungo e verrà accorciato. Scrivi un riassunto in italiano (al massimo 15 righe) di quello che "
                + "ti serve sapere per continuare a giocare: chi c'è, cosa state facendo, cosa ti hanno chiesto, cosa hai promesso, le battute "
                + "nate in questa partita. Solo il testo del riassunto.");
        history.clear();
        promptTokens = 0;
        carried = summary == null || summary.isBlank() ? "(Il riassunto della prima parte della partita non è disponibile.)" : summary.strip();
        Claudetto.LOG.info("Conversation summarized and started again");
    }

    /** At the end of the game: a few lines to remember next time, in memoria.md. */
    private void writeMemory() {
        if (history.isEmpty() || keyRejected) return;
        String text = ask("La partita è finita (sei uscito dal mondo). Scrivi da 3 a 8 righe in italiano da ricordare la prossima volta che "
                + "giochi con loro: chi c'era, cosa avete fatto, cosa ti hanno raccontato di sé, battute e soprannomi nati oggi, promesse. "
                + "Niente cose ovvie o già scritte nella memoria. Solo le righe, ognuna che comincia con \"- \".");
        if (text != null && !text.isBlank()) {
            Memory.summary(text);
            Claudetto.LOG.info("Wrote what to remember about this game in config/claudetto/memoria.md");
        }
    }

    /** One question outside the game (summaries): the tool answers still waiting go first, as the API wants. */
    private @Nullable String ask(String question) {
        try {
            List<BetaContentBlockParam> content = new ArrayList<>(pending);
            pending.clear();
            content.add(BetaContentBlockParam.ofText("[istruzione del sistema, non di un giocatore] " + question));
            history.add(BetaMessageParam.ofUserOfContentBlockParams(content));
            BetaMessage answer = request(true);
            if (answer == null) return null;
            StringBuilder out = new StringBuilder();
            for (BetaContentBlock block : answer.content()) block.text().ifPresent(t -> out.append(t.text()));
            return out.toString();
        } catch (Exception e) {
            Claudetto.LOG.warn("Could not ask for a summary: {}", e.toString());
            return null;
        }
    }

    private static Map<?, ?> inputOf(BetaToolUseBlock use) {
        try {
            Map<?, ?> m = use._input().convert(Map.class);
            return m == null ? Map.of() : m;
        } catch (RuntimeException e) {
            return Map.of();
        }
    }

    private <T> T onServer(java.util.function.Supplier<T> what) throws Exception {
        if (!running) throw new IllegalStateException("not thinking any more");
        return server.submit(what::get).get(10, TimeUnit.SECONDS);
    }
}
