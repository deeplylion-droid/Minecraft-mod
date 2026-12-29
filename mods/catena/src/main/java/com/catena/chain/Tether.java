package com.catena.chain;

import com.catena.ModDamage;
import com.catena.ModSounds;
import com.catena.config.Settings;
import com.catena.data.ModData;
import com.catena.data.PlayerState;
import com.catena.game.MatchData;
import com.catena.game.Member;
import com.catena.mishap.Mishap;
import com.catena.net.Fx;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The chain on the server. Every client keeps its own player within reach of the other (smooth physics: in Minecraft a
 * player is moved by his own client); here nobody gets lost (who goes through a portal, throws a pearl or is teleported
 * takes the other with him), who hangs from the chain takes no fall damage and is not kicked for flying, a tight chain
 * trips up monsters and rivals, and the blocks somebody was dragged are counted.
 */
public final class Tether {
    private Tether() {
    }

    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
    /** Game time of the last jump (teleport, pearl, portal): who jumped leads. */
    private static final Map<UUID, Long> LAST_JUMP = new HashMap<>();
    /** Players held up by the chain (game time). */
    private static final Map<UUID, Long> HELD = new HashMap<>();
    /** Ticks a pair has been too far apart. */
    private static final Map<String, Integer> APART = new HashMap<>();
    /** Monsters and rivals tripped up lately (entity id, game time). */
    private static final Map<Integer, Long> HIT = new HashMap<>();
    private static final Map<String, Vec3> LAST_MID = new HashMap<>();
    /** When a chain last snapped tight (sound). */
    private static final Map<String, Long> SNAP = new HashMap<>();
    private static final Map<UUID, Double> STEPS = new HashMap<>();
    /** Who is being dragged without walking: since when, and when the last time was (game time). */
    private static final Map<UUID, long[]> SACK = new HashMap<>();
    /** On his back after this many ticks of being dragged, up again this many ticks after the end. */
    private static final int DOWN = 9;
    private static final int UP = 12;

    public static void init() {
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> jumped(player));
    }

    public static void reset() {
        LAST_POS.clear();
        LAST_JUMP.clear();
        HELD.clear();
        APART.clear();
        HIT.clear();
        LAST_MID.clear();
        SNAP.clear();
        STEPS.clear();
        SACK.clear();
    }

    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    /** This player leads for the next moments: the other is taken to him. */
    public static void jumped(ServerPlayer p) {
        LAST_JUMP.put(p.getUUID(), now(p.level().getServer()));
        LAST_POS.put(p.getUUID(), p.position());
    }

    public static boolean held(ServerPlayer p) {
        Long t = HELD.get(p.getUUID());
        return t != null && t >= now(p.level().getServer()) - 10;
    }

    public static void forget(ServerPlayer p) {
        LAST_POS.remove(p.getUUID());
        LAST_JUMP.remove(p.getUUID());
        HELD.remove(p.getUUID());
    }

    private static String key(Chains.Link l) {
        return l.a().getUUID() + ":" + l.b().getUUID();
    }

    public static void tick(MinecraftServer server) {
        MatchData d = MatchData.get(server);
        long now = now(server);
        Map<UUID, Vec3> moved = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Vec3 last = LAST_POS.put(p.getUUID(), p.position());
            if (last != null) {
                Vec3 step = p.position().subtract(last);
                if (step.lengthSqr() > 8.0 * 8.0) {
                    LAST_JUMP.put(p.getUUID(), now);
                } else {
                    moved.put(p.getUUID(), step);
                }
            }
        }
        Set<UUID> dragged = new HashSet<>();
        if (d.chained()) {
            chains(server, d, now, moved, dragged);
        }
        sacks(server, now, dragged);
        if (now % 200 == 0) {
            HIT.values().removeIf(t -> t < now - 40);
            HELD.values().removeIf(t -> t < now - 40);
            SNAP.values().removeIf(t -> t < now - 400);
        }
    }

    private static void chains(MinecraftServer server, MatchData d, long now, Map<UUID, Vec3> moved, Set<UUID> dragged) {
        double length = Chains.length(server);
        double reach = Chains.reach(server);
        for (Chains.Link l : Chains.active(server)) {
            ServerPlayer a = l.a();
            ServerPlayer b = l.b();
            if (!a.isAlive() || !b.isAlive()) {
                continue;
            }
            String key = key(l);
            boolean jump = now - Math.max(LAST_JUMP.getOrDefault(a.getUUID(), -1000L), LAST_JUMP.getOrDefault(b.getUUID(), -1000L)) < 60;
            if (a.level() != b.level()) {
                if (APART.merge(key, 1, Integer::sum) > (jump ? 3 : 20)) {
                    reunite(a, b);
                    APART.remove(key);
                }
                continue;
            }
            double dist = a.position().distanceTo(b.position());
            if (dist > reach + 4.0) {
                if (APART.merge(key, 1, Integer::sum) > (jump ? 6 : 30)) {
                    reunite(a, b);
                    APART.remove(key);
                }
                continue;
            }
            APART.remove(key);
            holdUp(a, b, now);
            holdUp(b, a, now);
            boolean tight = dist > length - 0.35;
            if (tight) {
                if (dragged(d, a, b, moved.get(a.getUUID()))) {
                    dragged.add(a.getUUID());
                }
                if (dragged(d, b, a, moved.get(b.getUUID()))) {
                    dragged.add(b.getUUID());
                }
                Long snap = SNAP.put(key, now);
                if (snap == null || snap < now - 40) {
                    SoundEvent sound = d.active() == Mishap.RUBBER ? ModSounds.RUBBER : ModSounds.TIGHT;
                    a.level().playSound(null, (a.getX() + b.getX()) / 2.0, a.getY() + 1.0, (a.getZ() + b.getZ()) / 2.0, sound, SoundSource.PLAYERS, 0.8F,
                            0.9F + a.getRandom().nextFloat() * 0.25F);
                }
            }
            if (Settings.get().trip) {
                trip(server, l, key, dist, length, now);
            }
        }
        steps(server, moved);
    }

    /** Who lets himself be dragged ends up on his back, like a sack; the first step puts him on his feet again. */
    private static void sacks(MinecraftServer server, long now, Set<UUID> dragged) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID id = p.getUUID();
            boolean feet = walks(p) || p.isShiftKeyDown() || p.isPassenger() || !p.isAlive() || p.isSpectator() || p.isInWater();
            if (feet) {
                SACK.remove(id);
            } else if (dragged.contains(id)) {
                SACK.computeIfAbsent(id, k -> new long[]{now, now})[1] = now;
            } else if (SACK.containsKey(id) && now - SACK.get(id)[1] > UP) {
                SACK.remove(id);
            }
            long[] since = SACK.get(id);
            PlayerState s = ModData.state(p);
            boolean down = since != null && (s.sack() || since[1] - since[0] >= DOWN);
            if (down != s.sack()) {
                ModData.set(p, s.sack(down));
            }
            if (down && dragged.contains(id) && p.onGround() && p.tickCount % 2 == 0) {
                BlockState under = p.level().getBlockState(p.getOnPos());
                if (!under.isAir()) {
                    p.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), p.getX(), p.getY() + 0.1, p.getZ(), 3, 0.25, 0.05, 0.25, 0.05);
                }
            }
        }
    }

    private static boolean walks(ServerPlayer p) {
        Input in = p.getLastClientInput();
        return in.forward() || in.backward() || in.left() || in.right();
    }

    /** The links rattle every few steps. */
    private static void steps(MinecraftServer server, Map<UUID, Vec3> moved) {
        Set<UUID> done = new HashSet<>();
        for (Chains.Link l : Chains.active(server)) {
            for (ServerPlayer p : new ServerPlayer[]{l.a(), l.b()}) {
                Vec3 step = moved.get(p.getUUID());
                if (step == null || !p.isAlive() || !done.add(p.getUUID())) {
                    continue;
                }
                double walked = STEPS.merge(p.getUUID(), step.horizontalDistance(), Double::sum);
                if (walked > 2.6) {
                    STEPS.put(p.getUUID(), 0.0);
                    p.level().playSound(null, p.getX(), p.getY() + 0.4, p.getZ(), ModSounds.STEP, SoundSource.PLAYERS, p.isSprinting() ? 0.45F : 0.3F,
                            0.85F + p.getRandom().nextFloat() * 0.3F);
                }
            }
        }
    }

    /** Hanging below somebody who stands firm: no fall damage and no kick for flying. */
    private static void holdUp(ServerPlayer p, ServerPlayer other, long now) {
        boolean below = other.getY() - p.getY() > 0.6;
        boolean steady = other.onGround() || other.isInWater() || other.isPassenger();
        boolean air = !p.onGround() && !p.isInWater() && !p.onClimbable();
        if (air && below && steady) {
            p.resetFallDistance();
            HELD.put(p.getUUID(), now);
        }
    }

    /** Moving towards the other on a tight chain without touching the keys: he is being dragged. */
    private static boolean dragged(MatchData d, ServerPlayer p, ServerPlayer by, Vec3 step) {
        if (step == null || step.lengthSqr() < 0.0016 || walks(p) || p.isPassenger()) {
            return false;
        }
        Vec3 to = by.position().subtract(p.position()).normalize();
        double along = step.dot(to);
        if (along < 0.03 || step.y < -0.3) {
            return false;
        }
        Member m = d.member(p.getUUID());
        Member o = d.member(by.getUUID());
        if (m != null) {
            m.dragged += along;
            d.changed();
        }
        if (o != null) {
            o.dragging += along;
        }
        return true;
    }

    // ------------------------------------------------------------------ back together

    /** The one left behind goes to the one who jumped last (pearl, portal, teleport); with no jump, to who stands on the ground. */
    public static void reunite(ServerPlayer a, ServerPlayer b) {
        long ja = LAST_JUMP.getOrDefault(a.getUUID(), -1000L);
        long jb = LAST_JUMP.getOrDefault(b.getUUID(), -1000L);
        long now = now(a.level().getServer());
        ServerPlayer lead;
        if (Math.max(ja, jb) > now - 100) {
            lead = ja >= jb ? a : b;
        } else if (a.onGround() != b.onGround()) {
            lead = a.onGround() ? a : b;
        } else {
            lead = a.getY() >= b.getY() ? a : b;
        }
        bring(lead == a ? b : a, lead);
    }

    /** A free spot a step away from {@code lead}, on the same ground; where he stands if there is none. */
    private static Vec3 beside(ServerPlayer p, ServerPlayer lead) {
        ServerLevel level = (ServerLevel) lead.level();
        Vec3 at = lead.position();
        double turn = Math.toRadians(lead.getYRot());
        double w = p.getBbWidth() * 0.5;
        // first at his side, then all around
        for (double a : new double[]{0.0, Math.PI, Math.PI / 4.0, -Math.PI / 4.0, Math.PI * 0.75, -Math.PI * 0.75, Math.PI / 2.0, -Math.PI / 2.0}) {
            Vec3 to = at.add(Math.cos(turn + a) * 1.1, 0.0, Math.sin(turn + a) * 1.1);
            AABB body = new AABB(to.x - w, to.y + 0.05, to.z - w, to.x + w, to.y + p.getBbHeight(), to.z + w);
            boolean ground = !lead.onGround() || !level.noCollision(p, body.move(0.0, -0.6, 0.0).setMaxY(to.y));
            boolean taken = !level.getEntitiesOfClass(ServerPlayer.class, body, q -> q != p && q != lead && !q.isSpectator()).isEmpty();
            if (!taken && ground && level.noCollision(p, body) && !level.containsAnyLiquid(body)) {
                return to;
            }
        }
        return at;
    }

    /** {@code p} is taken to {@code lead}, wherever he is. */
    public static void bring(ServerPlayer p, ServerPlayer lead) {
        boolean other = p.level() != lead.level();
        if (p.isSleeping()) {
            p.stopSleepInBed(true, true);
        }
        p.stopRiding();
        Vec3 to = beside(p, lead);
        p.teleportTo((ServerLevel) lead.level(), to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
        p.setPortalCooldown();
        p.resetFallDistance();
        LAST_POS.put(p.getUUID(), p.position());
        LAST_JUMP.remove(p.getUUID());
        Fx.to(p, Fx.PULLED, other ? 1 : 0, 0, lead.getGameProfile().name());
        lead.level().playSound(null, to.x, to.y + 0.5, to.z, ModSounds.YANK, SoundSource.PLAYERS, 0.8F, 0.8F);
        ((ServerLevel) lead.level()).sendParticles(ParticleTypes.POOF, to.x, to.y + 0.8, to.z, 12, 0.3, 0.5, 0.3, 0.03);
    }

    // ------------------------------------------------------------------ tripping up

    /** A tight chain (or one that sweeps quickly) through a monster or a rival knocks him down. */
    private static void trip(MinecraftServer server, Chains.Link l, String key, double dist, double length, long now) {
        ServerPlayer a = l.a();
        ServerPlayer b = l.b();
        Vec3 from = a.position().add(0.0, 0.8, 0.0);
        Vec3 to = b.position().add(0.0, 0.8, 0.0);
        Vec3 mid = from.add(to).scale(0.5);
        Vec3 lastMid = LAST_MID.put(key, mid);
        double speed = lastMid == null ? 0.0 : lastMid.distanceTo(mid);
        if (dist < 1.8 || dist < length - 1.0 || speed < 0.08 || speed > 3.0) {
            return;
        }
        ServerLevel level = (ServerLevel) a.level();
        float damage = (float) Settings.get().tripDamage;
        Vec3 push = mid.subtract(lastMid).normalize();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.6), e -> e.isAlive() && !(e instanceof ArmorStand))) {
            if (e == a || e == b || e instanceof ServerPlayer p && (p.isSpectator() || p.isCreative())) {
                continue;
            }
            AABB box = e.getBoundingBox().inflate(0.15);
            if (box.clip(from, to).isEmpty()) {
                continue;
            }
            Long last = HIT.get(e.getId());
            if (last != null && last > now - 25) {
                continue;
            }
            HIT.put(e.getId(), now);
            ServerPlayer owner = a.distanceToSqr(e) < b.distanceToSqr(e) ? a : b;
            DamageSource source = level.damageSources().source(ModDamage.TRIP, owner, owner);
            if (damage <= 0.0F || e.hurtServer(level, source, damage)) {
                if (e instanceof ServerPlayer p) {
                    Yank.fling(p, new Vec3(push.x * 0.45, 0.38, push.z * 0.45));
                    Fx.to(p, Fx.TRIPPED, 0, 0, owner.getGameProfile().name());
                } else {
                    e.push(push.x * 0.5, 0.32, push.z * 0.5);
                }
                level.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + 0.5, e.getZ(), 10, 0.3, 0.3, 0.3, 0.2);
                level.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.TIGHT, SoundSource.PLAYERS, 0.9F, 1.15F);
            }
        }
    }
}
