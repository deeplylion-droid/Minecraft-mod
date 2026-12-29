package com.catena.chain;

import com.catena.Catena;
import com.catena.ModDamage;
import com.catena.ModSounds;
import com.catena.config.Settings;
import com.catena.game.Couple;
import com.catena.game.Match;
import com.catena.game.MatchData;
import com.catena.game.Member;
import com.catena.net.Net;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Who dies takes the others of his chain with him; then, a few seconds later, they all come back together, in the same
 * place (the last bed either of them slept in, or the start). The bed is one for the couple.
 */
public final class SharedDeath {
    private SharedDeath() {
    }

    /** People who died together and come back together. */
    private record Pending(List<UUID> who, long at) {
    }

    private static final List<Pending> PENDING = new ArrayList<>();
    /** Ticks each one has been dead (a safety net: nobody stays on the death screen). */
    private static final Map<UUID, Integer> DEAD = new HashMap<>();
    /** The last bed of each one, to notice the new ones. */
    private static final Map<UUID, ServerPlayer.RespawnConfig> BEDS = new HashMap<>();
    private static final Map<UUID, Boolean> BED_SEEN = new HashMap<>();
    /** The death message of whoever is about to die. */
    private static final Map<UUID, Component> LAST_WORDS = new HashMap<>();
    private static boolean killing;

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer p) {
                LAST_WORDS.put(p.getUUID(), p.getCombatTracker().getDeathMessage());
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register(SharedDeath::died);
    }

    public static void reset() {
        PENDING.clear();
        DEAD.clear();
        BEDS.clear();
        BED_SEEN.clear();
        LAST_WORDS.clear();
        killing = false;
    }

    public static int respawnTicks() {
        return (int) Math.round(Settings.get().respawnSeconds * 20.0);
    }

    private static void died(LivingEntity entity, DamageSource source) {
        if (killing || !(entity instanceof ServerPlayer p)) {
            return;
        }
        MinecraftServer server = p.level().getServer();
        MatchData d = MatchData.get(server);
        if (!d.chained() || !Settings.get().sharedDeath) {
            return;
        }
        List<ServerPlayer> group = Chains.group(p);
        if (group.size() < 2) {
            // alone for now (divorce, the other is away): he comes back by himself, but the screen is the same
            if (d.coupleOf(p.getUUID()) == null || d.coupleOf(p.getUUID()).winner) {
                return;
            }
        }
        ServerPlayer guilty = p;
        boolean murder = false;
        if (source.getEntity() instanceof ServerPlayer k && k != p && group.contains(k)) {
            guilty = k;
            murder = true;
        }
        // vanilla has already emptied its notes by now: what it was about to say, taken a moment before
        Component cause = LAST_WORDS.remove(p.getUUID());
        if (cause == null) {
            cause = source.getLocalizedDeathMessage(p);
        }
        killing = true;
        List<ServerPlayer> dead = new ArrayList<>();
        dead.add(p);
        try {
            for (ServerPlayer q : group) {
                if (q == p || !q.isAlive()) {
                    continue;
                }
                q.stopRiding();
                q.hurtServer((ServerLevel) q.level(), q.level().damageSources().source(ModDamage.TIED, p, p), Float.MAX_VALUE);
                if (!q.isAlive()) {
                    dead.add(q);
                }
            }
        } finally {
            killing = false;
        }
        // whose fault it was
        Couple couple = d.coupleOf(guilty.getUUID());
        Member m = couple == null ? null : couple.member(guilty.getUUID());
        if (m != null) {
            m.faults++;
        }
        List<Couple> hit = new ArrayList<>();
        List<UUID> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (ServerPlayer q : dead) {
            Couple c = d.coupleOf(q.getUUID());
            if (c != null && !hit.contains(c)) {
                hit.add(c);
                c.deaths++;
            }
            ids.add(q.getUUID());
            names.add(q.getGameProfile().name());
        }
        d.changed();
        long now = server.overworld().getGameTime();
        PENDING.add(new Pending(ids, now + respawnTicks()));
        RandomSource random = p.getRandom();
        List<String> lines = murder ? Settings.get().murder : Settings.get().blame;
        String line = lines.get(random.nextInt(lines.size())).replace("%s", guilty.getGameProfile().name());
        int deaths = couple == null ? 0 : couple.deaths;
        Net.Death packet = new Net.Death(ids, names, guilty.getUUID(), guilty.getGameProfile().name(), murder, cause, line, deaths, m == null ? 0 : m.faults,
                couple == null ? -1 : couple.id, respawnTicks());
        for (ServerPlayer q : dead) {
            Net.send(q, packet);
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.FALLEN, SoundSource.PLAYERS, 1.0F, 0.9F);
        Catena.LOG.info("{} died{}: {} (dead together: {})", p.getGameProfile().name(), murder ? " killed by " + guilty.getGameProfile().name() : "",
                cause.getString(), String.join(", ", names));
        Match.syncSoon();
    }

    public static void tick(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        long now = server.overworld().getGameTime();
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            if (p.at <= now) {
                it.remove();
                comeBack(server, p.who);
            }
        }
        if (!d.chained() || !Settings.get().sharedDeath) {
            DEAD.clear();
            return;
        }
        // nobody stays dead: who died while the other was away, or left the game dead
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isDeadOrDying() && d.coupleOf(p.getUUID()) != null && !waiting(p.getUUID())) {
                if (DEAD.merge(p.getUUID(), 1, Integer::sum) > respawnTicks()) {
                    DEAD.remove(p.getUUID());
                    comeBack(server, List.of(p.getUUID()));
                }
            } else {
                DEAD.remove(p.getUUID());
            }
        }
    }

    private static boolean waiting(UUID id) {
        for (Pending p : PENDING) {
            if (p.who.contains(id)) {
                return true;
            }
        }
        return false;
    }

    /** All of them, in the same place. */
    private static void comeBack(MinecraftServer server, List<UUID> who) {
        ServerPlayer lead = null;
        List<ServerPlayer> back = new ArrayList<>();
        for (UUID id : who) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
                continue;
            }
            if (p.isDeadOrDying()) {
                p.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
                p = server.getPlayerList().getPlayer(id);
                if (p == null) {
                    continue;
                }
            }
            back.add(p);
            if (lead == null) {
                lead = p;
            }
        }
        for (ServerPlayer p : back) {
            if (p != lead) {
                Tether.bring(p, lead);
            }
        }
        if (lead != null) {
            Tether.jumped(lead);
            lead.level().playSound(null, lead.getX(), lead.getY(), lead.getZ(), ModSounds.REBORN, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        Match.syncSoon();
    }

    /** Every second: the bed one of them slept in is everybody's in the couple. */
    public static void shareBeds(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        if (!d.chained()) {
            return;
        }
        for (Couple c : d.couples) {
            ServerPlayer.RespawnConfig fresh = null;
            boolean changed = false;
            for (Member m : c.members) {
                ServerPlayer p = server.getPlayerList().getPlayer(m.id);
                if (p == null) {
                    continue;
                }
                ServerPlayer.RespawnConfig mine = p.getRespawnConfig();
                if (BED_SEEN.containsKey(m.id) && !java.util.Objects.equals(BEDS.get(m.id), mine) && mine != null) {
                    fresh = mine;
                    changed = true;
                }
                BED_SEEN.put(m.id, true);
                BEDS.put(m.id, mine);
            }
            if (changed) {
                for (Member m : c.members) {
                    ServerPlayer p = server.getPlayerList().getPlayer(m.id);
                    if (p != null) {
                        p.setRespawnPosition(fresh, false);
                        BEDS.put(m.id, fresh);
                    }
                }
            }
        }
    }
}
