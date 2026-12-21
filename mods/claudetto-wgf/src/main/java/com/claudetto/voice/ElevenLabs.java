package com.claudetto.voice;

import com.claudetto.Claudetto;
import com.claudetto.brain.Brain;
import com.claudetto.config.Config;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/**
 * The two ElevenLabs calls: text to speech (raw 24 kHz PCM, made 48 kHz for the voice chat) and speech to text
 * (16 kHz PCM, the format with the least delay). The key and the voice are in config/claudetto/config.json.
 */
final class ElevenLabs {
    private static final String API = "https://api.elevenlabs.io";
    /**
     * His voice when the players choose none (voce_id): "Chris Basetta - Smiley and Engaging" from the ElevenLabs Voice
     * Library, a young Italian man (chosen by the user in 1.0.2). Library voices need a paid plan.
     */
    static final String DEFAULT_VOICE = "t3hJ92dgZhDVtsff084B";
    /** A ready-made ElevenLabs voice (until 1.0.1 the default): every account can use it, so it is the spare one. */
    static final String SPARE_VOICE = "JBFqnCBsd6RMkjVDRZzb";
    /** The chosen voice the account refused while the spare one worked: skipped until the settings are reloaded. */
    private static volatile String refused = "";

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private ElevenLabs() {}

    private static String base() {
        String b = Config.get().indirizzo_elevenlabs;
        return b == null || b.isBlank() ? API : b.strip().replaceAll("/+$", "");
    }

    /** After /claudetto ricarica the chosen voice is tried again (the players may have changed it, or their plan). */
    static void forgetRefusal() {
        refused = "";
    }

    /** The line as 48 kHz mono samples. */
    static short[] speak(String text) throws IOException, InterruptedException {
        Config c = Config.get();
        String chosen = c.voce_id == null || c.voce_id.isBlank() ? DEFAULT_VOICE : c.voce_id.strip();
        String voice = chosen.equals(refused) ? SPARE_VOICE : chosen;
        String key = c.chiave_elevenlabs.strip();
        HttpResponse<byte[]> response = sendText(text, voice, key);
        int code = response.statusCode();
        if (code != 200 && code >= 400 && code < 500 && code != 429 && !voice.equals(SPARE_VOICE)) {
            // Maybe this account cannot use that voice (a library voice on the free plan, a voice its owner removed):
            // if the ready-made voice works, the voice was the problem, not the key or the credits
            HttpResponse<byte[]> spare = sendText(text, SPARE_VOICE, key);
            if (spare.statusCode() == 200) {
                refused = chosen;
                Claudetto.LOG.warn("ElevenLabs refused the voice {} ({}: {}): using the spare voice", chosen, code, shortText(response.body()));
                Brain.warnOperators("ElevenLabs non fa usare a " + c.nome + " la voce scelta (errore " + code + "): parla con la voce di riserva. "
                        + "Le voci della libreria di ElevenLabs vogliono un piano a pagamento; la voce si cambia con voce_id nel config e /claudetto ricarica.");
                response = spare;
            }
        }
        if (response.statusCode() != 200) {
            throw new IOException("ElevenLabs text to speech answered " + response.statusCode() + ": " + shortText(response.body()));
        }
        return upsample(toSamples(response.body()));
    }

    /**
     * /claudetto chiave elevenlabs: a very short line ("Ok.", 3 characters of the quota) said with this key and the
     * chosen voice, and if ElevenLabs refuses the voice, with the spare one. The audio is thrown away.
     */
    static Voice.KeyCheck check(String key) throws IOException, InterruptedException {
        Config c = Config.get();
        String chosen = c.voce_id == null || c.voce_id.isBlank() ? DEFAULT_VOICE : c.voce_id.strip();
        boolean isDefault = chosen.equals(DEFAULT_VOICE);
        HttpResponse<byte[]> r = sendText("Ok.", chosen, key);
        int code = r.statusCode();
        if (code == 200) return new Voice.KeyCheck(200, false, "", isDefault, chosen);
        String detail = message(r.body());
        if (code >= 400 && code < 500 && code != 429 && !chosen.equals(SPARE_VOICE)) {
            HttpResponse<byte[]> spare = sendText("Ok.", SPARE_VOICE, key);
            if (spare.statusCode() == 200) return new Voice.KeyCheck(code, true, detail, isDefault, chosen);
            return new Voice.KeyCheck(spare.statusCode(), false, message(spare.body()), isDefault, chosen);
        }
        return new Voice.KeyCheck(code, false, detail, isDefault, chosen);
    }

    /** After a new key: the chosen voice is tried again, unless the check just saw ElevenLabs refuse it. */
    static void keyAccepted(Voice.KeyCheck k) {
        refused = k.spareOnly() ? k.voice() : "";
    }

    /** The reason in an ElevenLabs error ({"detail": {"status": ..., "message": ...}}), short. */
    private static String message(byte[] body) {
        try {
            com.google.gson.JsonElement json = JsonParser.parseString(new String(body, StandardCharsets.UTF_8));
            if (json.isJsonObject() && json.getAsJsonObject().has("detail")) {
                com.google.gson.JsonElement d = json.getAsJsonObject().get("detail");
                String text = d.isJsonPrimitive() ? d.getAsString()
                        : d.isJsonObject() && d.getAsJsonObject().has("message") ? d.getAsJsonObject().get("message").getAsString()
                        : d.isJsonObject() && d.getAsJsonObject().has("status") ? d.getAsJsonObject().get("status").getAsString() : d.toString();
                return text.length() > 160 ? text.substring(0, 160) + "..." : text;
            }
        } catch (RuntimeException ignored) {
            // not JSON
        }
        String s = shortText(body);
        return s.length() > 160 ? s.substring(0, 160) + "..." : s;
    }

    private static HttpResponse<byte[]> sendText(String text, String voice, String key) throws IOException, InterruptedException {
        Config c = Config.get();
        JsonObject body = new JsonObject();
        body.addProperty("text", text);
        body.addProperty("model_id", c.voce_modello);
        body.addProperty("language_code", "it");
        HttpRequest request = HttpRequest.newBuilder(URI.create(base() + "/v1/text-to-speech/" + URLEncoder.encode(voice, StandardCharsets.UTF_8)
                        + "?output_format=pcm_24000"))
                .timeout(Duration.ofSeconds(30))
                .header("xi-api-key", key)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    /** What was said in these 16 kHz mono samples (empty if nothing understandable). */
    static String transcribe(short[] samples16k) throws IOException, InterruptedException {
        Config c = Config.get();
        String model = c.trascrizione_modello;
        HttpResponse<byte[]> response = sendSpeech(samples16k, model);
        // A model name that does not exist (yet) on their account: the first Scribe always does
        if (response.statusCode() >= 400 && response.statusCode() < 500 && !"scribe_v1".equals(model)) {
            Claudetto.LOG.warn("ElevenLabs refused the transcription model {} ({}): trying scribe_v1", model, shortText(response.body()));
            response = sendSpeech(samples16k, "scribe_v1");
        }
        if (response.statusCode() != 200) {
            throw new IOException("ElevenLabs speech to text answered " + response.statusCode() + ": " + shortText(response.body()));
        }
        JsonObject json = JsonParser.parseString(new String(response.body(), StandardCharsets.UTF_8)).getAsJsonObject();
        return json.has("text") && !json.get("text").isJsonNull() ? json.get("text").getAsString().strip() : "";
    }

    private static HttpResponse<byte[]> sendSpeech(short[] samples16k, String model) throws IOException, InterruptedException {
        String boundary = "----claudetto" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        field(out, boundary, "model_id", model);
        field(out, boundary, "language_code", "it");
        field(out, boundary, "file_format", "pcm_s16le_16");
        field(out, boundary, "tag_audio_events", "false");
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"voce.pcm\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(toBytes(samples16k));
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create(base() + "/v1/speech-to-text"))
                .timeout(Duration.ofSeconds(30))
                .header("xi-api-key", Config.get().chiave_elevenlabs.strip())
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                .build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    private static void field(ByteArrayOutputStream out, String boundary, String name, String value) throws IOException {
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n")
                .getBytes(StandardCharsets.UTF_8));
    }

    private static String shortText(byte[] body) {
        String s = new String(body, StandardCharsets.UTF_8).replace('\n', ' ');
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    // ---- samples

    static short[] toSamples(byte[] pcm) {
        ByteBuffer b = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN);
        short[] out = new short[pcm.length / 2];
        for (int i = 0; i < out.length; i++) out[i] = b.getShort();
        return out;
    }

    static byte[] toBytes(short[] samples) {
        ByteBuffer b = ByteBuffer.allocate(samples.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (short s : samples) b.putShort(s);
        return b.array();
    }

    /** 24 kHz to 48 kHz: every sample, then the point halfway to the next one. */
    static short[] upsample(short[] in) {
        short[] out = new short[in.length * 2];
        for (int i = 0; i < in.length; i++) {
            int next = i + 1 < in.length ? in[i + 1] : in[i];
            out[2 * i] = in[i];
            out[2 * i + 1] = (short) ((in[i] + next) / 2);
        }
        return out;
    }

    /** 48 kHz to 16 kHz: the average of every three samples (a simple low pass, enough for speech). */
    static short[] downsample(short[] in, int length) {
        short[] out = new short[length / 3];
        for (int i = 0; i < out.length; i++) out[i] = (short) ((in[3 * i] + in[3 * i + 1] + in[3 * i + 2]) / 3);
        return out;
    }
}
