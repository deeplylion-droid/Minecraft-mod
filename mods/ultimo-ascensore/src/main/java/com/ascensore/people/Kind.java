package com.ascensore.people;

import com.ascensore.Ascensore;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * One kind of monster: what the server needs to know about it (the models are on the clients). Everything comes from {@code ascensore/mostri.json} in the
 * jar, written together with the models.
 *
 * @param disguised it looks like a person until it turns
 * @param face      the bone of its face, and {@code centre} the middle of the face from there (px)
 * @param style     corre, cammina, striscia, salta, fluttua, soffitto, rotola
 * @param step      blocks covered by one loop of its run
 * @param speed     blocks per second that suit it
 * @param door      how far it stands from the closed doors (model px)
 * @param tells     what can give it away while it still looks human (bits of {@link Tell})
 * @param turning   ticks of its transformation
 * @param attack    ticks of its jump at the face
 * @param onTurn    sounds of the transformation; {@code onRun} of its steps or breath; {@code scream} when it has got you
 */
public record Kind(String id, String name, boolean disguised, String face, float[] centre, String style, float step, float speed, float door, int tells, int turning, int attack,
                   List<String> onTurn, String onRun, String scream) {
    private static final Map<String, Kind> ALL = new LinkedHashMap<>();

    public static void init() {
        try (InputStream in = Kind.class.getResourceAsStream("/ascensore/mostri.json")) {
            if (in == null) {
                Ascensore.LOG.error("The list of the monsters is not in the jar");
                return;
            }
            JsonArray a = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray();
            for (JsonElement e : a) {
                Kind k = read(e.getAsJsonObject());
                ALL.put(k.id, k);
            }
        } catch (IOException | RuntimeException e) {
            Ascensore.LOG.error("Could not read the list of the monsters", e);
        }
    }

    private static Kind read(JsonObject o) {
        JsonObject times = o.getAsJsonObject("animazioni");
        JsonObject sounds = o.has("suoni") ? o.getAsJsonObject("suoni") : new JsonObject();
        float[] centre = {0.0F, 3.5F, 0.0F};
        if (o.has("centro")) {
            JsonArray c = o.getAsJsonArray("centro");
            for (int i = 0; i < 3; i++) {
                centre[i] = c.get(i).getAsFloat();
            }
        }
        List<String> turn = new ArrayList<>();
        if (sounds.has("rivela")) {
            for (JsonElement s : sounds.getAsJsonArray("rivela")) {
                turn.add(s.getAsString());
            }
        }
        String run = sounds.has("vai") && !sounds.getAsJsonArray("vai").isEmpty() ? sounds.getAsJsonArray("vai").get(0).getAsString() : "";
        int tells = 0;
        if (o.has("indizi")) {
            for (JsonElement t : o.getAsJsonArray("indizi")) {
                tells |= Tell.bit(t.getAsString());
            }
        }
        return new Kind(o.get("id").getAsString(), o.get("nome").getAsString(), !o.has("travestito") || o.get("travestito").getAsBoolean(), o.get("muso").getAsString(), centre,
                o.has("stile") ? o.get("stile").getAsString() : "corre", o.has("passo") ? o.get("passo").getAsFloat() : 2.0F, o.has("velocita") ? o.get("velocita").getAsFloat() : 5.5F,
                o.has("porta_dist") ? o.get("porta_dist").getAsFloat() : 10.0F, tells, Math.round(times.get("rivela").getAsFloat() * 20.0F), Math.round(times.get("attacco").getAsFloat() * 20.0F),
                turn, run, sounds.has("urlo") ? sounds.get("urlo").getAsString() : "urlo_mostro");
    }

    public static @Nullable Kind byId(String id) {
        return ALL.get(id);
    }

    public static List<Kind> all() {
        return List.copyOf(ALL.values());
    }

    /** It never runs in the corridor by itself: it belongs to a special floor. */
    public boolean special() {
        return this.id.equals("manichino") || this.id.equals("braccio") || this.id.equals("faccione") || this.id.equals("sosia");
    }

    /** The arm: its place is the hatch in the ceiling, and it hangs down from there. */
    public boolean hangs() {
        return this.id.equals("braccio");
    }

    public boolean ceiling() {
        return "soffitto".equals(this.style);
    }
}
