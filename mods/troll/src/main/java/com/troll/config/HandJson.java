package com.troll.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.google.gson.internal.Streams;
import com.google.gson.stream.JsonReader;
import com.google.gson.JsonParseException;
import java.io.StringReader;

/**
 * JSON written by hand: notes after {@code //} (or between {@code /*} and the closing mark) and commas left
 * before a closing bracket are fine. The lines keep their numbers, so an error says the right one.
 */
public final class HandJson {
    private HandJson() {
    }

    public static JsonObject read(String text) {
        JsonReader reader = new JsonReader(new StringReader(clean(text)));
        reader.setStrictness(Strictness.LENIENT);
        JsonElement e = Streams.parse(reader);
        if (!e.isJsonObject()) {
            throw new JsonParseException("il file deve cominciare con { e finire con }");
        }
        return e.getAsJsonObject();
    }

    /** Without the notes and the commas before a closing bracket (replaced by spaces). */
    private static String clean(String text) {
        StringBuilder out = new StringBuilder(text.length());
        int n = text.length();
        boolean inString = false;
        int lastComma = -1;
        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            if (inString) {
                out.append(c);
                if (c == '\\' && i + 1 < n) {
                    out.append(text.charAt(++i));
                } else if (c == '"' || c == '\n') {
                    inString = false;
                }
                continue;
            }
            if (c == '\uFEFF') {
                continue;
            }
            if (c == '/' && i + 1 < n && text.charAt(i + 1) == '/') {
                while (i < n && text.charAt(i) != '\n') {
                    i++;
                }
                out.append('\n');
                continue;
            }
            if (c == '/' && i + 1 < n && text.charAt(i + 1) == '*') {
                i += 2;
                while (i < n && !(text.charAt(i) == '*' && i + 1 < n && text.charAt(i + 1) == '/')) {
                    if (text.charAt(i) == '\n') {
                        out.append('\n');
                    }
                    i++;
                }
                i++;
                continue;
            }
            if (c == '"') {
                inString = true;
                lastComma = -1;
            } else if (c == ',') {
                lastComma = out.length();
            } else if (c == '}' || c == ']') {
                if (lastComma >= 0) {
                    out.setCharAt(lastComma, ' ');
                }
                lastComma = -1;
            } else if (!Character.isWhitespace(c)) {
                lastComma = -1;
            }
            out.append(c);
        }
        return out.toString();
    }
}
