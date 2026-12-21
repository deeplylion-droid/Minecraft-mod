package com.claudetto.sense;

import com.claudetto.bot.Bots;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.WeatherData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * His "senses": things a friend who knows the game well could tell (or could find out with a lot of work), as short
 * Italian text for the brain. Monsters around, also behind the walls and under the ground; the time, the night, the
 * moon, the weather that is coming and who risks the phantoms. Read on the server thread. The places ("cerca") are in
 * {@link Places}.
 */
public final class Senses {
    private Senses() {}

    /** How far he feels the monsters, around himself and around the players near him. */
    public static final int MONSTER_RANGE = 48;

    // ---- monsters

    private record Hit(Mob mob, Entity near, double distance) {}

    public static String monsters(ServerPlayer bot) {
        ServerLevel level = (ServerLevel) bot.level();
        List<Entity> refs = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (!Bots.isBot(p) && !p.isSpectator() && p.distanceTo(bot) < 160) refs.add(p);
        }
        refs.add(bot);
        Map<Integer, Mob> mobs = new LinkedHashMap<>();
        for (Entity r : refs) {
            for (Mob m : level.getEntitiesOfClass(Mob.class, r.getBoundingBox().inflate(MONSTER_RANGE, 32, MONSTER_RANGE),
                    m -> m instanceof Enemy && m.isAlive())) {
                mobs.put(m.getId(), m);
            }
        }
        boolean night = level.dimensionType().hasSkyLight() && level.isDarkOutside();
        if (mobs.isEmpty()) {
            return "Nessun mostro fino a " + MONSTER_RANGE + " blocchi da voi (contando anche quelli dietro i muri e sotto terra)."
                    + (night ? " Però è notte: all'aperto ne nascono di nuovi." : "");
        }
        // Each one goes with the nearest of you (a player first: "near Mario" says more than "near me")
        List<Hit> hits = new ArrayList<>();
        for (Mob m : mobs.values()) {
            Entity best = null;
            double bestD = Double.MAX_VALUE;
            for (Entity r : refs) {
                double d = r.distanceTo(m) + (r == bot ? 4 : 0);
                if (d < bestD) {
                    bestD = d;
                    best = r;
                }
            }
            if (best != null) hits.add(new Hit(m, best, best.distanceTo(m)));
        }
        hits.sort(Comparator.comparingDouble(Hit::distance));
        Map<String, List<Hit>> byKind = new LinkedHashMap<>();
        for (Hit h : hits) byKind.computeIfAbsent(h.mob().getType().getDescription().getString(), k -> new ArrayList<>()).add(h);

        StringBuilder sb = new StringBuilder();
        sb.append("Mostri fino a ").append(MONSTER_RANGE).append(" blocchi da voi: ").append(hits.size()).append(".\n");
        // The dangerous ones first, in a line of their own
        for (Hit h : hits) {
            if (h.mob() instanceof Creeper && h.distance() < 8 && h.near() instanceof Player) {
                sb.append("ATTENZIONE: un creeper a ").append(Math.round(h.distance())).append(" blocchi da ").append(who(h.near(), bot))
                        .append(behind(h.near(), h.mob()) ? ", alle sue spalle" : "").append(".\n");
            }
            if (h.mob() instanceof Warden) {
                sb.append("ATTENZIONE: c'è un Warden a ").append(Math.round(h.distance())).append(" blocchi da ").append(who(h.near(), bot))
                        .append(": silenzio, accovacciati, e via di lì.\n");
            }
        }
        int lines = 0;
        for (Map.Entry<String, List<Hit>> e : byKind.entrySet()) {
            if (lines++ >= 8) {
                sb.append("- e altri.\n");
                break;
            }
            List<Hit> list = e.getValue();
            Hit first = list.getFirst();
            int under = 0, targeting = 0;
            for (Hit h : list) {
                if (underground(level, h.mob())) under++;
                if (h.mob().getTarget() instanceof Player) targeting++;
            }
            sb.append("- ").append(list.size()).append(' ').append(e.getKey()).append(": ")
                    .append(list.size() > 1 ? "il più vicino " : "").append("a ").append(Math.round(first.distance())).append(" blocchi da ")
                    .append(who(first.near(), bot)).append(", ").append(compassFrom(first.near().position(), first.mob().position()));
            double dy = first.mob().getY() - first.near().getY();
            if (dy < -5) sb.append(", ").append(Math.round(-dy)).append(" blocchi più in basso");
            else if (dy > 5) sb.append(", ").append(Math.round(dy)).append(" blocchi più in alto");
            if (under == list.size()) sb.append(list.size() > 1 ? ", tutti sotto terra" : ", sotto terra");
            else if (under > 0) sb.append(" (").append(under).append(" di questi sotto terra)");
            else if (first.mob() instanceof Phantom) sb.append(", in cielo");
            else sb.append(", all'aperto");
            if (targeting > 0) sb.append(targeting == 1 ? "; uno sta puntando qualcuno" : "; " + targeting + " stanno puntando qualcuno");
            sb.append(".\n");
        }
        if (night) sb.append("È notte: all'aperto ne arrivano altri.");
        return sb.toString().strip();
    }

    private static String who(Entity e, ServerPlayer bot) {
        return e == bot ? "te" : e.getName().getString();
    }

    /** Under the ground: well below the top block of its column (a cave, a mine, a dungeon). */
    static boolean underground(ServerLevel level, Entity e) {
        return underground(level, e.blockPosition());
    }

    static boolean underground(ServerLevel level, BlockPos pos) {
        if (!level.dimensionType().hasSkyLight()) return false;
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return false;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        return pos.getY() < top - 3;
    }

    /** Whether {@code other} is behind where {@code e} is looking (more than 110 degrees off). */
    static boolean behind(Entity e, Entity other) {
        double dx = other.getX() - e.getX(), dz = other.getZ() - e.getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
        float yRot = e instanceof LivingEntity l ? l.getYHeadRot() : e.getYRot();
        return Math.abs(Mth.wrapDegrees(yaw - yRot)) > 110;
    }

    // ---- time, moon, weather, phantoms

    public static String time(ServerPlayer bot) {
        ServerLevel here = (ServerLevel) bot.level();
        ServerLevel world = here.getServer().overworld();
        long total = world.getOverworldClockTime();
        long t = Math.floorMod(total, 24000L);
        long day = Math.floorDiv(total, 24000L) + 1;
        StringBuilder sb = new StringBuilder();
        if (here.dimension() != Level.OVERWORLD) sb.append("Qui non c'è né giorno né notte; nel mondo normale: ");
        sb.append("giorno ").append(day).append(", ore ").append(clock(t)).append(" (").append(partOfDay(t)).append("). ");
        boolean advance = world.getGameRules().get(GameRules.ADVANCE_TIME);
        if (!advance) {
            sb.append("Il tempo è fermo (la regola advance_time è spenta): resta sempre così. ");
        } else if (t < 12000) {
            sb.append("Il tramonto è tra ").append(minutes(12000 - t)).append(", la notte (quando escono i mostri all'aperto) tra ")
                    .append(minutes(13000 - t)).append(". ");
        } else if (t < 13000) {
            sb.append("Sta tramontando: la notte arriva tra ").append(minutes(13000 - t)).append(". Il sole torna tra ")
                    .append(minutes(24000 - t)).append(". ");
        } else if (t < 23000) {
            sb.append("È notte: i mostri escono all'aperto. Comincia ad albeggiare tra ").append(minutes(23000 - t))
                    .append(", giorno pieno (gli zombi e gli scheletri al sole bruciano) tra ").append(minutes(24000 - t)).append(". ");
        } else {
            sb.append("Sta albeggiando: giorno pieno tra ").append(minutes(24000 - t)).append(". ");
        }
        if (advance) {
            if (world.isDarkOutside()) sb.append("Adesso si può dormire. ");
            else if (t < 12542) sb.append("Si potrà dormire tra ").append(minutes(12542 - t)).append(". ");
        }
        MoonPhase moon = world.environmentAttributes().getDimensionValue(EnvironmentAttributes.MOON_PHASE);
        sb.append("Luna ").append(t >= 12000 || t < 0 ? "di stanotte" : "della prossima notte").append(": ").append(moon(moon)).append(". ");
        sb.append(weather(world)).append(' ');
        String phantoms = phantoms(world);
        if (!phantoms.isEmpty()) sb.append(phantoms);
        return sb.toString().strip();
    }

    private static String weather(ServerLevel world) {
        WeatherData w = world.getWeatherData();
        String now = w.isRaining() ? (w.isThundering() ? "temporale" : "pioggia (o neve, dove fa freddo)") : "sereno";
        if (!world.getGameRules().get(GameRules.ADVANCE_WEATHER)) return "Meteo: " + now + ", e resta così (la regola advance_weather è spenta).";
        if (w.getClearWeatherTime() > 0) return "Meteo: sereno sicuro per altri " + minutes(w.getClearWeatherTime()) + ".";
        if (w.isRaining()) {
            if (w.isThundering()) {
                return "Meteo: temporale (fulmini: meglio stare al coperto); finisce tra " + minutes(Math.min(w.getThunderTime(), w.getRainTime())) + ".";
            }
            return "Meteo: piove; smette tra " + minutes(w.getRainTime()) + ".";
        }
        // Thunder only shows while it rains: it will be a storm if the thunder is on when the rain starts
        boolean storm = w.isThundering() ? w.getThunderTime() > w.getRainTime() : w.getThunderTime() <= w.getRainTime();
        return "Meteo: sereno; comincia a piovere tra " + minutes(w.getRainTime()) + (storm ? ", forse con un temporale" : "") + ".";
    }

    /** Players who have not slept for two or three nights (after three, phantoms come at night under the open sky). */
    private static String phantoms(ServerLevel world) {
        List<String> parts = new ArrayList<>();
        for (ServerPlayer p : world.getServer().getPlayerList().getPlayers()) {
            if (Bots.isBot(p) || p.isSpectator() || p.isCreative()) continue;
            int rest = p.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
            if (rest >= 72000) parts.add(p.getPlainTextName() + " non dorme da " + rest / 24000 + " giorni: di notte all'aperto gli arrivano i fantasmi");
            else if (rest >= 48000) parts.add(p.getPlainTextName() + " non dorme da due giorni: dalla terza notte arrivano i fantasmi");
        }
        return parts.isEmpty() ? "" : "Sonno: " + String.join("; ", parts) + ".";
    }

    private static String moon(MoonPhase phase) {
        return switch (phase) {
            case FULL_MOON -> "piena (più slime nelle paludi, e i mostri sono un po' più forti)";
            case WANING_GIBBOUS -> "calante, quasi piena";
            case THIRD_QUARTER -> "a metà, calante";
            case WANING_CRESCENT -> "una falce sottile, calante";
            case NEW_MOON -> "nuova (non si vede: niente slime in superficie nelle paludi)";
            case WAXING_CRESCENT -> "una falce sottile, crescente";
            case FIRST_QUARTER -> "a metà, crescente";
            case WAXING_GIBBOUS -> "crescente, quasi piena";
        };
    }

    private static String partOfDay(long t) {
        if (t < 1000) return "mattina presto";
        if (t < 6000) return "mattina";
        if (t < 11000) return "pomeriggio";
        if (t < 13000) return "tramonto";
        if (t < 18000) return "notte";
        if (t < 23000) return "notte fonda";
        return "alba";
    }

    /** Minecraft's clock: 0 is six in the morning. */
    static String clock(long t) {
        int h = (int) ((t / 1000 + 6) % 24);
        int m = (int) (t % 1000 * 60 / 1000);
        return String.format(Locale.ROOT, "%d:%02d", h, m);
    }

    /** Game ticks as real time, for a person (at 20 ticks a second). */
    public static String minutes(long ticks) {
        if (ticks <= 0) return "un attimo";
        if (ticks < 1100) {
            long s = Math.max(10, Math.round(ticks / 20.0 / 10.0) * 10);
            return s + " secondi";
        }
        long min = Math.round(ticks / 1200.0);
        if (min >= 90) return "più di un'ora";
        return min == 1 ? "circa un minuto" : "circa " + min + " minuti";
    }

    // ---- directions

    private static final String[] COMPASS = {"nord", "nord-est", "est", "sud-est", "sud", "sud-ovest", "ovest", "nord-ovest"};

    /** "verso nord-est", as seen from {@code from} (north is -Z, east is +X: the same as the F3 screen). */
    static String compassFrom(Vec3 from, Vec3 to) {
        String c = compass(to.x - from.x, to.z - from.z);
        return c.equals("qui") ? "proprio lì" : "verso " + c;
    }

    /** nord, nord-est, ... for a horizontal offset, or "qui" when it is under one's feet. */
    public static String compass(double dx, double dz) {
        if (dx * dx + dz * dz < 4) return "qui";
        double a = Math.toDegrees(Math.atan2(dx, -dz));
        if (a < 0) a += 360;
        return COMPASS[(int) Math.round(a / 45.0) % 8];
    }
}
