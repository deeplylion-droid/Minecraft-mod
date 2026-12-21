package com.claudetto.config;

import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * API keys typed in the game (since 1.0.3, with /claudetto chiave): what a key looks like, so that one pasted in the chat
 * never reaches the other players, the log, ClaudettoWGF himself or the chat history of the client.
 */
public final class Secrets {
    public enum Service {
        CLAUDE("Claude"), ELEVENLABS("ElevenLabs");

        public final String label;

        Service(String label) {
            this.label = label;
        }
    }

    public record Given(Service service, String key) {}

    /** Anthropic keys: sk-ant-api03-..., sk-ant-admin01-... */
    private static final Pattern ANTHROPIC = Pattern.compile("sk-ant-[A-Za-z0-9_-]{16,}");
    /** ElevenLabs keys: sk_ and hex digits; the older ones are 32 hex digits alone. */
    private static final Pattern ELEVENLABS = Pattern.compile("(?<![A-Za-z0-9])(?:sk_[0-9a-fA-F]{32,}|[0-9a-f]{32})(?![A-Za-z0-9])");
    /** "chiave claude <key>", also written as the command (the words the players use to give a key). */
    private static final Pattern GIVE = Pattern.compile(
            "^\\s*/?\\s*(?:claudetto\\s+)?chiave\\s+(claude|anthropic|elevenlabs|eleven\\s*labs|11\\s*labs|voce)\\s+(\\S+)\\s*$",
            Pattern.CASE_INSENSITIVE);

    private Secrets() {}

    /** Whether this line, typed in the chat, holds a key or gives one. */
    public static boolean looksSecret(@Nullable String text) {
        if (text == null || text.isEmpty()) return false;
        return ANTHROPIC.matcher(text).find() || ELEVENLABS.matcher(text).find() || GIVE.matcher(text).matches();
    }

    /** "chiave claude X" gives Claude and X; null if the line is not that. */
    public static @Nullable Given parse(@Nullable String text) {
        Matcher m = GIVE.matcher(text == null ? "" : text);
        if (!m.matches()) return null;
        String word = m.group(1).toLowerCase(Locale.ROOT);
        Service s = word.equals("claude") || word.equals("anthropic") ? Service.CLAUDE : Service.ELEVENLABS;
        return new Given(s, clean(m.group(2)));
    }

    /** A pasted key without the quotes or angle brackets that may come with it. */
    public static String clean(@Nullable String key) {
        String k = key == null ? "" : key.strip();
        while (k.length() > 1 && "\"'<>`".indexOf(k.charAt(0)) >= 0) k = k.substring(1);
        while (k.length() > 1 && "\"'<>`".indexOf(k.charAt(k.length() - 1)) >= 0) k = k.substring(0, k.length() - 1);
        return k.strip();
    }

    /** The last 4 characters, to tell two keys apart without showing them. */
    public static String tail(@Nullable String key) {
        if (key == null || key.isBlank()) return "";
        String k = key.strip();
        return "…" + k.substring(Math.max(0, k.length() - 4));
    }

    /** Why this cannot be a key of that service (answered at once, nothing saved); null if it may be one. */
    public static @Nullable String problem(Service s, String key) {
        if (key.chars().anyMatch(Character::isWhitespace)) return "ha degli spazi in mezzo";
        if (key.length() < 16) return "è troppo corta";
        if (s == Service.CLAUDE && !key.startsWith("sk-ant-")) return "le chiavi di Claude cominciano con sk-ant-";
        if (s == Service.ELEVENLABS && key.startsWith("sk-ant-")) return "questa è una chiave di Claude: va con /claudetto chiave claude";
        return null;
    }
}
