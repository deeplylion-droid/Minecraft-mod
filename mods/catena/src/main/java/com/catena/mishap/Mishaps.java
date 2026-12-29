package com.catena.mishap;

import com.catena.Catena;
import com.catena.ModDamage;
import com.catena.ModSounds;
import com.catena.chain.Chains;
import com.catena.chain.Tether;
import com.catena.config.Settings;
import com.catena.data.ModData;
import com.catena.data.PlayerState;
import com.catena.game.Couple;
import com.catena.game.Match;
import com.catena.game.MatchData;
import com.catena.game.Member;
import com.catena.item.ModItems;
import com.catena.net.Fx;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The mishaps: every few minutes a roulette spins on everybody's screen and stops on one of them. Those that take people
 * elsewhere (the swap, the pile) put everybody back where he was, so nobody gains or loses ground in the race.
 */
public final class Mishaps {
    private Mishaps() {
    }

    /** The roulette on the screen, before the mishap starts. */
    public static final int SPIN = 74;
    /** The electric chain bites when it is stretched beyond this part of its length. */
    public static final double SHOCK_AT = 0.7;
    /** Ticks crouching (and not looked at) that a need takes. */
    private static final int NEED_TICKS = 50;
    /** How far somebody who looks at you stops you, and how wide his look is (cosine). */
    private static final double LOOK_RANGE = 24.0;
    private static final double LOOK_COS = Math.cos(Math.toRadians(38.0));
    private static final int STINK_TICKS = 1200;
    private static final double STINK_RANGE = 3.5;

    private static final Identifier BALL_SPEED = Catena.id("palla_velocita");
    private static final Identifier BALL_JUMP = Catena.id("palla_salto");

    /** Who did it in his trousers: until when he stinks. */
    private static final Map<UUID, Long> STINK = new HashMap<>();
    /** Clouds left on the ground: where, and until when. */
    private record Cloud(ServerLevel level, Vec3 at, long until, UUID by) {
    }

    private static final List<Cloud> CLOUDS = new ArrayList<>();
    private static long lastZap;
    private static final Random RANDOM = new Random();

    public static void reset() {
        STINK.clear();
        CLOUDS.clear();
        lastZap = 0L;
    }

    /** Ticks between two mishaps. */
    public static int every() {
        return (int) Math.round(Settings.get().everyMinutes * 1200.0);
    }

    // ------------------------------------------------------------------ the clock

    public static void tick(MinecraftServer server, MatchData d) {
        long now = server.overworld().getGameTime();
        stink(server, now);
        if (d.mishap >= 0) {
            Mishap m = Mishap.byOrdinal(d.mishap);
            if (m == null) {
                d.mishap = -1;
                return;
            }
            if (d.spin > 0) {
                if (--d.spin == 0) {
                    begin(server, d, m);
                }
                return;
            }
            running(server, d, m, now);
            if (d.mishap >= 0 && --d.mishapLeft <= 0) {
                stop(server, d, true);
            }
            return;
        }
        if (!Settings.get().mishaps) {
            return;
        }
        if (--d.nextMishap <= 0) {
            Mishap m = pick(server, d);
            if (m == null) {
                // nobody is ready: a little later
                d.nextMishap = 200;
                return;
            }
            spin(server, d, m);
        }
    }

    /** What is wrong with this mishap now, or null. */
    public static @Nullable String cannot(MinecraftServer server, MatchData d, Mishap m) {
        if (Settings.get().ticks(m) <= 0) {
            return "È spento nel file (0 secondi).";
        }
        int full = 0;
        for (Couple c : d.couples) {
            int here = 0;
            for (Member mm : c.members) {
                ServerPlayer p = Chains.player(server, mm.id);
                if (Chains.usable(p) && p.isAlive()) {
                    here++;
                    if (m.crowd && p.level().dimension() == Level.END) {
                        return "Qualcuno è nell'End: lì non si scambia e non si ammucchia nessuno.";
                    }
                }
            }
            if (here > 1) {
                full++;
            }
        }
        if (full < (m.crowd ? 2 : 1)) {
            return m.crowd ? "Servono almeno due coppie al completo." : "Serve almeno una coppia al completo.";
        }
        return null;
    }

    /** Out of the bag, so they all come out before starting again. */
    private static @Nullable Mishap pick(MinecraftServer server, MatchData d) {
        for (int turn = 0; turn < 2; turn++) {
            if (d.bag.isEmpty()) {
                for (Mishap m : Mishap.values()) {
                    d.bag.add(m.ordinal());
                }
                Collections.shuffle(d.bag, RANDOM);
            }
            for (Iterator<Integer> it = d.bag.iterator(); it.hasNext(); ) {
                Mishap m = Mishap.byOrdinal(it.next());
                if (m == null || Settings.get().ticks(m) <= 0) {
                    it.remove();
                    continue;
                }
                if (cannot(server, d, m) == null) {
                    it.remove();
                    return m;
                }
            }
            if (turn == 0) {
                d.bag.clear();
            }
        }
        return null;
    }

    public static void spin(MinecraftServer server, MatchData d, Mishap m) {
        d.mishap = m.ordinal();
        d.spin = SPIN;
        d.mishapTotal = Settings.get().ticks(m);
        d.mishapLeft = d.mishapTotal;
        d.changed();
        Fx.all(server, Fx.SPIN, m.ordinal(), SPIN, "");
        Match.syncSoon();
        Catena.LOG.info("Mishap: {}", m.id);
    }

    // ------------------------------------------------------------------ start

    private static List<Couple> full(MinecraftServer server, MatchData d) {
        List<Couple> out = new ArrayList<>();
        for (Couple c : d.couples) {
            if (here(server, c).size() > 1) {
                out.add(c);
            }
        }
        return out;
    }

    private static List<ServerPlayer> here(MinecraftServer server, Couple c) {
        List<ServerPlayer> out = new ArrayList<>();
        for (Member m : c.members) {
            ServerPlayer p = Chains.player(server, m.id);
            if (Chains.usable(p) && p.isAlive()) {
                out.add(p);
            }
        }
        return out;
    }

    private static void begin(MinecraftServer server, MatchData d, Mishap m) {
        String no = cannot(server, d, m);
        if (no != null) {
            // somebody died or left while the roulette was spinning
            Catena.LOG.info("Mishap {} does not start: {}", m.id, no);
            d.mishap = -1;
            d.nextMishap = 200;
            d.changed();
            Fx.all(server, Fx.MISHAP_OVER, -1, 0, "");
            Match.syncSoon();
            return;
        }
        Map<UUID, String> mine = new HashMap<>();
        List<Couple> full = full(server, d);
        d.chains.clear();
        d.balls.clear();
        d.needs.clear();
        d.back.clear();
        switch (m) {
            case SWAP -> {
                // the first of each couple stays where he is, the others go to the next couple's first
                Collections.shuffle(full, RANDOM);
                for (int i = 0; i < full.size(); i++) {
                    List<ServerPlayer> stay = here(server, full.get(i));
                    List<ServerPlayer> come = here(server, full.get((i + 1) % full.size()));
                    List<UUID> line = new ArrayList<>();
                    ServerPlayer first = stay.get(0);
                    line.add(first.getUUID());
                    for (ServerPlayer p : come.subList(1, come.size())) {
                        line.add(p.getUUID());
                        mine.put(p.getUUID(), first.getGameProfile().name());
                        mine.merge(first.getUUID(), p.getGameProfile().name(), (x, y) -> x + ", " + y);
                    }
                    d.chains.add(line);
                }
                Chains.sync(server);
                for (List<UUID> line : d.chains) {
                    ServerPlayer first = Chains.player(server, line.get(0));
                    for (UUID id : line.subList(1, line.size())) {
                        ServerPlayer p = Chains.player(server, id);
                        if (p != null && first != null) {
                            Tether.bring(p, first);
                        }
                    }
                }
            }
            case PILE -> {
                Couple host = full.get(RANDOM.nextInt(full.size()));
                ServerPlayer lead = here(server, host).get(0);
                List<UUID> line = new ArrayList<>();
                List<Couple> order = new ArrayList<>(full);
                order.remove(host);
                order.add(0, host);
                for (Couple c : order) {
                    for (ServerPlayer p : here(server, c)) {
                        line.add(p.getUUID());
                        d.back.put(p.getUUID(), new MatchData.Place(p.level().dimension().identifier().toString(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
                    }
                }
                d.chains.add(line);
                Chains.sync(server);
                for (Couple c : order.subList(1, order.size())) {
                    for (ServerPlayer p : here(server, c)) {
                        Tether.bring(p, lead);
                    }
                }
            }
            case BALL, NEED -> {
                for (Couple c : full) {
                    List<ServerPlayer> two = here(server, c);
                    ServerPlayer p = two.get(RANDOM.nextInt(two.size()));
                    if (m == Mishap.BALL) {
                        d.balls.add(p.getUUID());
                        ball(p, true);
                    } else {
                        d.needs.put(p.getUUID(), 0);
                        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.BELLY, SoundSource.PLAYERS, 1.0F, 1.0F);
                    }
                    for (ServerPlayer q : two) {
                        mine.put(q.getUUID(), p.getGameProfile().name());
                    }
                }
            }
            default -> {
            }
        }
        d.changed();
        states(server, d);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Fx.to(p, Fx.MISHAP, m.ordinal(), d.mishapTotal, mine.getOrDefault(p.getUUID(), ""));
        }
        Chains.sync(server);
        Match.syncSoon();
    }

    // ------------------------------------------------------------------ every tick

    private static void running(MinecraftServer server, MatchData d, Mishap m, long now) {
        switch (m) {
            case SHOCK -> shock(server, now);
            case NEED -> needs(server, d, now);
            case BALL -> {
                for (UUID id : d.balls) {
                    ServerPlayer p = Chains.player(server, id);
                    if (p != null && p.isAlive() && p.onGround() && p.getKnownMovement().horizontalDistanceSqr() > 0.0025 && now % 22 == 0) {
                        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.BALL, SoundSource.PLAYERS, 0.5F, 0.9F + RANDOM.nextFloat() * 0.2F);
                    }
                }
            }
            default -> {
            }
        }
    }

    private static void shock(MinecraftServer server, long now) {
        if (now - lastZap < 28) {
            return;
        }
        double limit = Chains.length(server) * SHOCK_AT;
        boolean any = false;
        for (Chains.Link l : Chains.active(server)) {
            ServerPlayer a = l.a();
            ServerPlayer b = l.b();
            if (a.level() != b.level() || !a.isAlive() || !b.isAlive() || a.position().distanceTo(b.position()) < limit) {
                continue;
            }
            any = true;
            Fx.chain(a, Fx.ZAP, a.getId(), b.getId());
            a.level().playSound(null, (a.getX() + b.getX()) / 2.0, a.getY() + 1.0, (a.getZ() + b.getZ()) / 2.0, ModSounds.SHOCK, SoundSource.PLAYERS, 1.0F,
                    0.9F + RANDOM.nextFloat() * 0.2F);
            for (ServerPlayer p : new ServerPlayer[]{a, b}) {
                p.hurtServer((ServerLevel) p.level(), p.level().damageSources().source(ModDamage.SHOCK), 2.0F);
            }
        }
        if (any) {
            lastZap = now;
        }
    }

    // ---- the need

    /** Is anybody looking at {@code p} (his partner above all)? */
    private static boolean watched(ServerPlayer p) {
        Vec3 body = p.position().add(0.0, p.getBbHeight() * 0.6, 0.0);
        for (ServerPlayer q : ((ServerLevel) p.level()).players()) {
            if (q == p || q.isSpectator() || !q.isAlive() || q.distanceTo(p) > LOOK_RANGE) {
                continue;
            }
            Vec3 to = body.subtract(q.getEyePosition());
            double far = to.length();
            if (far < 0.4 || q.getViewVector(1.0F).dot(to.scale(1.0 / far)) > LOOK_COS && q.hasLineOfSight(p)) {
                return true;
            }
        }
        return false;
    }

    private static void needs(MinecraftServer server, MatchData d, long now) {
        List<UUID> finished = new ArrayList<>();
        for (Map.Entry<UUID, Integer> e : d.needs.entrySet()) {
            ServerPlayer p = Chains.player(server, e.getKey());
            if (p == null || !p.isAlive()) {
                continue;
            }
            boolean down = p.isShiftKeyDown() && p.onGround() && !p.isPassenger();
            boolean seen = down && watched(p);
            int done = e.getValue();
            if (down && !seen) {
                done = Math.min(100, done + Math.max(1, 100 / NEED_TICKS));
                if (now % 16 == 0) {
                    p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.FART, SoundSource.PLAYERS, 0.7F, 0.9F + RANDOM.nextFloat() * 0.3F);
                    ((ServerLevel) p.level()).sendParticles(com.catena.ModParticles.STINK, p.getX(), p.getY() + 0.3, p.getZ(), 3, 0.15, 0.1, 0.15, 0.01);
                }
            } else if (done > 0 && now % 3 == 0) {
                done--;
            }
            e.setValue(done);
            PlayerState s = ModData.state(p);
            ModData.set(p, new PlayerState(s.ball(), 1 + done / 4 * 4, seen, s.stink(), s.sack()));
            if (now % 90 == 0) {
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.BELLY, SoundSource.PLAYERS, 0.9F, 0.9F + RANDOM.nextFloat() * 0.2F);
            }
            if (done >= 100) {
                finished.add(e.getKey());
            }
        }
        for (UUID id : finished) {
            d.needs.remove(id);
            ServerPlayer p = Chains.player(server, id);
            if (p != null) {
                relieved(p, false, now);
            }
        }
        if (d.needs.isEmpty()) {
            d.mishapLeft = Math.min(d.mishapLeft, 40);
        }
    }

    /** Done: where it had to be done, or ({@code trousers}) where it had not. */
    private static void relieved(ServerPlayer p, boolean trousers, long now) {
        PlayerState s = ModData.state(p);
        ModData.set(p, new PlayerState(s.ball(), 0, false, trousers, s.sack()));
        ServerLevel level = (ServerLevel) p.level();
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.PLOP, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.FART, SoundSource.PLAYERS, 1.0F, trousers ? 0.75F : 1.0F);
        level.sendParticles(com.catena.ModParticles.STINK, p.getX(), p.getY() + 0.4, p.getZ(), 24, 0.5, 0.3, 0.5, 0.02);
        if (trousers) {
            STINK.put(p.getUUID(), now + STINK_TICKS);
        } else {
            Vec3 back = p.position().subtract(p.getForward().multiply(1.0, 0.0, 1.0).normalize().scale(0.35));
            ItemEntity poop = new ItemEntity(level, back.x, p.getY() + 0.25, back.z, new ItemStack(ModItems.POOP));
            poop.setDeltaMovement(Vec3.ZERO);
            poop.setPickUpDelay(60);
            level.addFreshEntity(poop);
            CLOUDS.add(new Cloud(level, back, now + 300, p.getUUID()));
        }
        Fx.chain(p, Fx.DONE, p.getId(), trousers ? 1 : 0);
        Catena.LOG.info("{} is done with it{}", p.getGameProfile().name(), trousers ? ", in his trousers" : "");
    }

    /** Whoever comes close to a cloud or to somebody who stinks feels sick. */
    private static void stink(MinecraftServer server, long now) {
        CLOUDS.removeIf(c -> c.until < now);
        if (now % 10 == 0) {
            for (Cloud c : CLOUDS) {
                c.level.sendParticles(com.catena.ModParticles.STINK, c.at.x, c.at.y + 0.3, c.at.z, 2, 0.5, 0.2, 0.5, 0.01);
                sick(c.level, c.at, c.by);
            }
        }
        for (Iterator<Map.Entry<UUID, Long>> it = STINK.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Long> e = it.next();
            ServerPlayer p = Chains.player(server, e.getKey());
            boolean washed = p != null && p.isInWater();
            if (e.getValue() < now || washed || p != null && !p.isAlive()) {
                it.remove();
                if (p != null) {
                    PlayerState s = ModData.state(p);
                    ModData.set(p, new PlayerState(s.ball(), s.need(), s.watched(), false, s.sack()));
                }
                continue;
            }
            if (p != null && now % 12 == 0) {
                ((ServerLevel) p.level()).sendParticles(com.catena.ModParticles.STINK, p.getX(), p.getY() + 0.7, p.getZ(), 2, 0.25, 0.3, 0.25, 0.01);
                sick((ServerLevel) p.level(), p.position(), p.getUUID());
            }
        }
    }

    private static void sick(ServerLevel level, Vec3 at, UUID not) {
        for (ServerPlayer q : level.players()) {
            if (!q.getUUID().equals(not) && !q.isSpectator() && !q.isCreative() && q.isAlive() && q.position().distanceTo(at) < STINK_RANGE) {
                MobEffectInstance old = q.getEffect(MobEffects.NAUSEA);
                if (old == null || old.getDuration() < 70) {
                    q.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0, false, false, true));
                }
            }
        }
    }

    // ---- the ball

    private static void ball(ServerPlayer p, boolean on) {
        modifier(p.getAttribute(Attributes.MOVEMENT_SPEED), BALL_SPEED, on ? -0.5 : 0.0);
        modifier(p.getAttribute(Attributes.JUMP_STRENGTH), BALL_JUMP, on ? -0.3 : 0.0);
    }

    private static void modifier(@Nullable AttributeInstance a, Identifier id, double amount) {
        if (a == null) {
            return;
        }
        if (amount == 0.0) {
            a.removeModifier(id);
        } else if (a.getModifier(id) == null) {
            a.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** What everybody sees on the players: put back after a death, a dimension, a rejoin. */
    private static void states(MinecraftServer server, MatchData d) {
        Mishap m = d.active();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean ball = m == Mishap.BALL && d.balls.contains(p.getUUID());
            Integer need = m == Mishap.NEED ? d.needs.get(p.getUUID()) : null;
            PlayerState s = ModData.state(p);
            ModData.set(p, new PlayerState(ball, need == null ? 0 : 1 + need / 4 * 4, need != null && s.watched(), STINK.containsKey(p.getUUID()), s.sack()));
            ball(p, ball);
        }
    }

    public static void everySecond(MinecraftServer server, MatchData d) {
        states(server, d);
    }

    public static void joined(MatchData d, ServerPlayer p) {
        ball(p, d.active() == Mishap.BALL && d.balls.contains(p.getUUID()));
    }

    // ------------------------------------------------------------------ the end

    /** Ends the mishap in course, if there is one; {@code natural} = its time is over (the others are told). */
    public static void stop(MinecraftServer server, MatchData d, boolean natural) {
        Mishap m = Mishap.byOrdinal(d.mishap);
        if (m == null) {
            return;
        }
        boolean spinning = d.spin > 0;
        d.mishap = -1;
        d.spin = 0;
        d.mishapLeft = 0;
        d.nextMishap = every();
        d.chains.clear();
        long now = server.overworld().getGameTime();
        if (!spinning) {
            switch (m) {
                case NEED -> {
                    if (natural) {
                        for (UUID id : new ArrayList<>(d.needs.keySet())) {
                            ServerPlayer p = Chains.player(server, id);
                            if (p != null && p.isAlive()) {
                                relieved(p, true, now);
                            }
                        }
                    }
                    d.needs.clear();
                }
                case BALL -> d.balls.clear();
                case PILE -> goBack(server, d);
                case SWAP, DIVORCE -> Match.gather(server, d);
                default -> {
                }
            }
        }
        d.back.clear();
        d.changed();
        states(server, d);
        Chains.sync(server);
        if (!spinning) {
            Match.gather(server, d);
        }
        Fx.all(server, Fx.MISHAP_OVER, natural ? m.ordinal() : -1, 0, "");
        Match.syncSoon();
        Catena.LOG.info("Mishap {} is over", m.id);
    }

    /** After the pile everybody goes back where he was (who died in the meantime follows the other). */
    private static void goBack(MinecraftServer server, MatchData d) {
        for (Map.Entry<UUID, MatchData.Place> e : d.back.entrySet()) {
            ServerPlayer p = Chains.player(server, e.getKey());
            MatchData.Place at = e.getValue();
            if (p == null || !p.isAlive()) {
                continue;
            }
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(at.level())));
            if (level == null) {
                continue;
            }
            p.stopRiding();
            p.teleportTo(level, at.x(), at.y(), at.z(), Set.of(), at.yaw(), at.pitch(), true);
            p.setPortalCooldown();
            p.resetFallDistance();
            level.sendParticles(ParticleTypes.POOF, at.x(), at.y() + 0.8, at.z(), 12, 0.3, 0.5, 0.3, 0.03);
        }
    }

    /** A new race: nothing left of the old one. */
    public static void clear(MinecraftServer server, MatchData d) {
        d.mishap = -1;
        d.spin = 0;
        d.mishapLeft = 0;
        d.mishapTotal = 0;
        d.nextMishap = every();
        d.bag.clear();
        d.chains.clear();
        d.balls.clear();
        d.needs.clear();
        d.back.clear();
        reset();
        states(server, d);
    }
}
