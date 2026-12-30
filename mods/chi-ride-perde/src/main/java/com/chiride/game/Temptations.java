package com.chiride.game;

import com.chiride.ChiRide;
import com.chiride.ModParticles;
import com.chiride.ModSounds;
import com.chiride.config.Settings;
import com.chiride.net.Fx;
import com.chiride.voice.Shift;
import com.chiride.voice.Voices;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Every few minutes something happens to make them laugh. */
public final class Temptations {
    private Temptations() {
    }

    private static final float HELIUM = 1.62F;
    private static final float OGRE = 0.68F;
    private static final float PARROT = 1.38F;
    /** The ones that have not come yet: each comes once before any comes twice. */
    private static final List<Temptation> BAG = new ArrayList<>();
    private static int chorus;

    static int first() {
        BAG.clear();
        double every = Settings.get().temptEvery;
        return every <= 0.0 ? 0 : (int) Math.round(every * 10.0);
    }

    static int length() {
        return (int) Math.round(Settings.get().temptFor * 20.0);
    }

    /** Can this one come now? */
    static boolean possible(Temptation t) {
        return Settings.get().tempts.contains(t) && (!t.voice || Voices.present());
    }

    static float speed(MatchData d) {
        Temptation t = Temptation.byId(d.tempt);
        return t == Temptation.HELIUM ? HELIUM : t == Temptation.OGRE ? OGRE : 1.0F;
    }

    static void tick(MinecraftServer server, MatchData d) {
        Temptation t = Temptation.byId(d.tempt);
        if (t != null) {
            during(server, d, t);
            if (--d.temptLeft <= 0) {
                end(server, d, true);
            }
            return;
        }
        double every = Settings.get().temptEvery;
        if (every <= 0.0) {
            return;
        }
        if (d.next > 0) {
            d.next--;
        } else if (!Var.busy()) {
            Temptation next = draw();
            if (next != null) {
                start(server, d, next, null);
            } else {
                d.next = 200;
            }
        }
    }

    private static @Nullable Temptation draw() {
        for (int i = 0; i < 2; i++) {
            if (BAG.isEmpty()) {
                BAG.addAll(List.of(Temptation.values()));
                Collections.shuffle(BAG);
            }
            while (!BAG.isEmpty()) {
                Temptation t = BAG.removeLast();
                if (possible(t)) {
                    return t;
                }
            }
        }
        return null;
    }

    /** @param by the ghost who called it (null = it came by itself) */
    public static void start(MinecraftServer server, MatchData d, Temptation t, @Nullable ServerPlayer by) {
        if (d.tempt >= 0) {
            end(server, d, false);
        }
        d.tempt = t.ordinal();
        d.temptLeft = length();
        d.next = Math.max(200, (int) Math.round(Settings.get().temptEvery * 20.0) - d.temptLeft);
        d.changed();
        chorus = 0;
        Voices.speed(speed(d));
        Voices.sentences(t == Temptation.PARROT || t == Temptation.LAUGH_TRACK);
        Fx.all(server, Fx.TEMPT, by == null ? Fx.NOBODY : by.getUUID(), t.ordinal(), 0, by == null ? "" : by.getGameProfile().name());
        ChiRide.LOG.info("Temptation: {}{}", t.id, by == null ? "" : " (called by " + by.getGameProfile().name() + ")");
        Match.sync(server, d);
    }

    public static void end(MinecraftServer server, MatchData d, boolean say) {
        int was = d.tempt;
        Voices.speed(1.0F);
        Voices.sentences(false);
        if (was < 0) {
            return;
        }
        d.tempt = -1;
        d.temptLeft = 0;
        d.changed();
        if (say) {
            Fx.all(server, Fx.TEMPT_END, Fx.NOBODY, was, 0, "");
        }
        Match.sync(server, d);
    }

    private static void during(MinecraftServer server, MatchData d, Temptation t) {
        if (d.temptLeft % 20 == 0) {
            // the server may have been closed and opened again in the middle
            Voices.speed(speed(d));
            Voices.sentences(t == Temptation.PARROT || t == Temptation.LAUGH_TRACK);
        }
        if (chorus > 0) {
            chorus--;
        }
        if (t == Temptation.PARROT || t == Temptation.LAUGH_TRACK) {
            for (Voices.Sentence s = Voices.sentence(); s != null; s = Voices.sentence()) {
                ServerPlayer p = server.getPlayerList().getPlayer(s.who());
                if (p == null || chorus > 0 || Var.busy()) {
                    continue;
                }
                Fx.all(server, Fx.CHORUS, p.getUUID(), t.ordinal(), 0, "");
                if (t == Temptation.PARROT) {
                    short[] said = Shift.tape(s.clip(), PARROT);
                    chorus = said.length / 2400 + 10;
                    Voices.play(said);
                } else {
                    chorus = 50;
                }
            }
        }
    }

    /** Called by the mixin: this player has just jumped. */
    public static void jumped(ServerPlayer p) {
        MatchData d = MatchData.get(p.level().getServer());
        if (!d.running() || d.tempt != Temptation.FARTS.ordinal() || d.member(p.getUUID()) == null) {
            return;
        }
        Match.sound(p, ModSounds.FART, 24.0F, 0.85F + p.getRandom().nextFloat() * 0.35F);
        double yaw = Math.toRadians(p.yBodyRot);
        p.level().sendParticles(ModParticles.STINK, p.getX() + Math.sin(yaw) * 0.35, p.getY() + 0.75, p.getZ() - Math.cos(yaw) * 0.35, 14, 0.14, 0.1, 0.14, 0.035);
    }
}
