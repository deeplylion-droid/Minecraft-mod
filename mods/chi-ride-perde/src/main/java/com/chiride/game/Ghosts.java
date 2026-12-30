package com.chiride.game;

import com.chiride.ChiRide;
import com.chiride.ModParticles;
import com.chiride.ModSounds;
import com.chiride.config.Settings;
import com.chiride.net.Net;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

/**
 * Who has no hearts left: a whole clown that flies, touches nothing, and has only one thing left to do, making the others
 * laugh: he talks, he honks (left click), and every so often he can call a temptation (Z).
 */
public final class Ghosts {
    private Ghosts() {
    }

    /** What the client of this player knows (set by the client side of the mod). */
    public static Predicate<Player> onClient = p -> false;
    /** Instead of a temptation: a honk of the nose. */
    public static final int HONK = 99;

    /** Ticks of the match at which each ghost called his last temptation. */
    private static final Map<UUID, Long> CALLED = new HashMap<>();
    private static final Map<UUID, Integer> HONKED = new HashMap<>();

    static void reset() {
        CALLED.clear();
        HONKED.clear();
    }

    public static void init() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> is(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> is(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> is(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseItemCallback.EVENT.register((player, level, hand) -> is(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> is(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> !is(player));
    }

    public static boolean is(Player p) {
        if (p.level().isClientSide()) {
            return onClient.test(p);
        }
        if (!(p instanceof ServerPlayer s) || s.isCreative()) {
            return false;
        }
        MatchData d = MatchData.get(s.level().getServer());
        Member m = d.phase == MatchData.Phase.RUNNING ? d.member(p.getUUID()) : null;
        return m != null && m.out;
    }

    // ------------------------------------------------------------------

    static void make(ServerPlayer p, Member m) {
        if (m.before.isEmpty()) {
            m.before = p.gameMode().getName();
        }
        p.stopRiding();
        p.closeContainer();
        // his things stay in the world for the others
        p.getInventory().dropAll();
        p.removeAllEffects();
        p.level().sendParticles(ModParticles.CONFETTI, p.getX(), p.getY() + 1.2, p.getZ(), 90, 0.3, 0.5, 0.3, 0.35);
        again(p, m);
        p.setDeltaMovement(0.0, 0.7, 0.0);
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
    }

    /** He was a ghost already (he came back, he died, he changed world). */
    static void again(ServerPlayer p, Member m) {
        if (p.gameMode() == GameType.SURVIVAL) {
            p.setGameMode(GameType.ADVENTURE);
        }
        fly(p);
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
    }

    private static void fly(ServerPlayer p) {
        if (p.gameMode() == GameType.ADVENTURE && !(p.getAbilities().mayfly && p.getAbilities().invulnerable)) {
            p.getAbilities().mayfly = true;
            p.getAbilities().invulnerable = true;
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }
    }

    /** Every second. */
    static void check(MinecraftServer server, MatchData d) {
        if (d.phase != MatchData.Phase.RUNNING) {
            return;
        }
        for (Member m : d.members) {
            ServerPlayer p = m.out ? server.getPlayerList().getPlayer(m.id) : null;
            if (p != null && p.isAlive()) {
                if (p.gameMode() == GameType.SURVIVAL) {
                    p.setGameMode(GameType.ADVENTURE);
                }
                fly(p);
                p.clearFire();
            }
        }
    }

    /** The match is over: his body back. */
    static void restore(ServerPlayer p, Member m) {
        if (m.before.isEmpty()) {
            return;
        }
        GameType mode = GameType.byName(m.before);
        m.before = "";
        if (p.gameMode() == GameType.ADVENTURE) {
            if (mode == GameType.ADVENTURE) {
                p.getAbilities().mayfly = false;
                p.getAbilities().invulnerable = false;
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
            } else {
                p.setGameMode(mode);
            }
        }
        p.fallDistance = 0.0;
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 300, 0, false, false, true));
    }

    /** He was a ghost of a match that ended while he was away. */
    static void leftover(ServerPlayer p) {
        if (p.gameMode() == GameType.ADVENTURE && p.getAbilities().mayfly && p.getAbilities().invulnerable) {
            p.setGameMode(GameType.SURVIVAL);
        }
    }

    // ------------------------------------------------------------------ what he can do

    /** Ticks before he can call another temptation (0 = now, -1 = never). */
    static int wait(ServerPlayer p, MatchData d) {
        double every = Settings.get().ghostEvery;
        if (every <= 0.0) {
            return 0;
        }
        Long at = CALLED.get(p.getUUID());
        return at == null ? 0 : (int) Math.max(0L, Math.round(every * 20.0) - (d.elapsed - at));
    }

    public static void haunt(ServerPlayer p, int what) {
        MinecraftServer server = p.level().getServer();
        MatchData d = MatchData.get(server);
        if (!d.running() || !is(p)) {
            return;
        }
        if (what == HONK) {
            int tick = server.getTickCount();
            if (tick - HONKED.getOrDefault(p.getUUID(), -100) >= 8) {
                HONKED.put(p.getUUID(), tick);
                Match.sound(p, ModSounds.HONK, 32.0F, 0.9F + p.getRandom().nextFloat() * 0.25F);
                net.minecraft.world.phys.Vec3 nose = p.getEyePosition().add(p.getLookAngle().scale(0.45));
                p.level().sendParticles(ModParticles.CONFETTI, nose.x, nose.y, nose.z, 6, 0.05, 0.05, 0.05, 0.12);
            }
            return;
        }
        Temptation t = Temptation.byId(what);
        if (t == null || !Temptations.possible(t) || Settings.get().ghostEvery <= 0.0 || d.tempt >= 0 || wait(p, d) > 0) {
            return;
        }
        CALLED.put(p.getUUID(), d.elapsed);
        ChiRide.LOG.info("The ghost of {} calls {}", p.getGameProfile().name(), t.id);
        Temptations.start(server, d, t, p);
    }
}
