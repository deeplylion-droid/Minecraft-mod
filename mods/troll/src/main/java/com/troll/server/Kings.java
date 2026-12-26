package com.troll.server;

import com.troll.creature.CreatureBody;
import com.troll.creature.Creatures;
import com.troll.ModSounds;
import com.troll.Troll;
import com.troll.config.TrollConfig;
import com.troll.data.King;
import com.troll.data.ModData;
import com.troll.data.Status;
import com.troll.net.Net;
import com.troll.power.Power;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The king: who he is, his powers (cooldowns, target checks, the antivirus that blocks them), his
 * invisibility and glitch form, and the finale (players with the antivirus hitting him clean him).
 */
public final class Kings {
    private Kings() {
    }

    private record Task(long at, Consumer<MinecraftServer> run) {
    }

    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Task> ADDED = new ArrayList<>();
    private static long tick;
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    /** Kings who were invisible last tick (so the end of it can be shown). */
    private static final Set<UUID> HIDDEN = new HashSet<>();
    /** attacker -> game time of his last cleaning hit (one per half second). */
    private static final Map<UUID, Long> LAST_CLEAN = new HashMap<>();

    public static void later(int ticks, Consumer<MinecraftServer> run) {
        ADDED.add(new Task(tick + Math.max(1, ticks), run));
    }

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.Cast.TYPE, (payload, context) -> {
            Power power = Power.byIndex(payload.power());
            if (power != null) {
                cast(context.player(), power, payload.target().orElse(null), false);
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(Net.Form.TYPE, (payload, context) -> toggleForm(context.player()));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                tick(server);
            } catch (RuntimeException e) {
                Troll.LOGGER.error("Troll tick failed", e);
            }
        });
        // the finale: a player with the antivirus who hits the king cleans him a bit
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof ServerPlayer attacker && entity instanceof ServerPlayer king && ModData.isKing(king)) {
                cleaningHit(attacker, king);
            }
            return InteractionResult.PASS;
        });
        // the fake copies vanish at the first hit, whatever it is (also /kill: never a dead copy dropping the king's things)
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (Decoys.isDecoy(entity)) {
                Decoys.vanish(entity);
                return false;
            }
            // a ghost inside the ground does not suffocate
            return !(entity instanceof ServerPlayer p && ModData.ghost(p) && source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL));
        });
        // the king falling to somebody with the antivirus is the end of him too: he does not come back as the king
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer king && ModData.isKing(king) && TrollConfig.get().finale()
                    && source.getEntity() instanceof ServerPlayer attacker && attacker != king && ModData.immune(attacker)) {
                cleaned(king, attacker);
            }
        });
        // the lag never takes anybody back to the place where he has just died
        ServerPlayerEvents.AFTER_RESPAWN.register((old, now, alive) -> History.forget(now.getUUID()));
        // in single player the next world runs in the same game: nothing of this one may be left
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            TASKS.clear();
            ADDED.clear();
            BARS.clear();
            HIDDEN.clear();
            LAST_CLEAN.clear();
            Tricks.reset();
            Decoys.reset();
            History.reset();
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> Decoys.onLoad(entity));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer p = handler.player;
            if (ModData.ghost(p)) {
                Tricks.popOut(p);
            }
            History.forget(p.getUUID());
            for (ServerBossEvent bar : BARS.values()) {
                bar.removePlayer(p);
            }
        });
    }

    // ------------------------------------------------------------------ role

    public static List<ServerPlayer> kings(MinecraftServer server) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ModData.isKing(p)) {
                list.add(p);
            }
        }
        return list;
    }

    /** Makes a player the king (there is only one: whoever was king before stops). */
    public static void crown(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        for (ServerPlayer other : kings(server)) {
            if (other != p) {
                uncrown(other, false);
            }
        }
        if (CreatureBody.is(p)) {
            // one role at a time
            Creatures.leave(p);
        }
        TrollConfig cfg = TrollConfig.get();
        p.setAttached(ModData.KING, new King(true, cfg.formAtStart(), 0L, 0));
        p.setAttached(ModData.READY, new ArrayList<>(java.util.Collections.nCopies(Power.ALL.length, 0L)));
        Fx.to(p, Net.CROWNED, 0);
        p.sendSystemMessage(Component.translatable("troll.crowned", cfg.name(), Component.keybind("key.troll.wheel")).withStyle(s -> s.withColor(cfg.color())));
    }

    /** Takes the role away: the copies vanish, he is visible again. */
    public static void uncrown(ServerPlayer p, boolean cleaned) {
        King k = ModData.king(p);
        if (!k.king()) {
            return;
        }
        p.setAttached(ModData.KING, King.NONE);
        p.removeAttached(ModData.READY);
        p.removeEffect(MobEffects.INVISIBILITY);
        HIDDEN.remove(p.getUUID());
        Decoys.removeAll(p.level().getServer(), p.getUUID());
        ServerBossEvent bar = BARS.remove(p.getUUID());
        if (bar != null) {
            bar.removeAllPlayers();
        }
        if (!cleaned) {
            p.sendSystemMessage(Component.translatable("troll.uncrowned", TrollConfig.get().name()));
        }
    }

    public static void toggleForm(ServerPlayer p) {
        King k = ModData.king(p);
        if (!k.king()) {
            return;
        }
        boolean show = !k.form();
        p.setAttached(ModData.KING, k.withForm(show));
        Fx.send(p, show ? Net.FORM_ON : Net.FORM_OFF, 0);
        Fx.sound(p, show ? ModSounds.FORM_ON : ModSounds.FORM_OFF, 1.0F, 1.0F);
    }

    public static void goInvisible(ServerPlayer king, int duration) {
        long now = king.level().getGameTime();
        king.setAttached(ModData.KING, ModData.king(king).withInvisibleUntil(now + duration));
        king.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, duration, 0, false, false, true));
        HIDDEN.add(king.getUUID());
        Fx.send(king, Net.INVIS_ON, 0);
        Fx.sound(king, ModSounds.INVIS_ON, 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ powers

    /**
     * The king picked a power. {@code test} = from the command: no cooldown, any distance. Returns an
     * error for the command, or null when it worked.
     */
    public static Component cast(ServerPlayer king, Power power, UUID targetId, boolean test) {
        TrollConfig cfg = TrollConfig.get();
        if (!ModData.isKing(king)) {
            return Component.translatable("troll.error.not_king", cfg.name());
        }
        TrollConfig.PowerCfg pc = cfg.power(power);
        if (!pc.active()) {
            return say(king, Component.translatable("troll.cast.off", pc.name()));
        }
        ServerLevel level = king.level();
        long now = level.getGameTime();
        long ready = ModData.readyAt(king, power.ordinal());
        if (!test && now < ready) {
            return say(king, Component.translatable("troll.cast.cooldown", pc.name(), (ready - now + 19) / 20));
        }
        ServerPlayer target = null;
        if (power.needsTarget) {
            target = targetId == null ? null : level.getServer().getPlayerList().getPlayer(targetId);
            if (target == null || target == king || target.isSpectator() || !target.isAlive() || target.level() != level) {
                return say(king, Component.translatable("troll.cast.no_target"));
            }
            if (!test && target.distanceTo(king) > cfg.range() + 4.0) {
                return say(king, Component.translatable("troll.cast.too_far", target.getDisplayName()));
            }
            if (ModData.immune(target)) {
                // the antivirus blocks it: a short recharge, so he cannot spam it
                setReady(king, power, now + 60);
                Fx.send(target, Net.BLOCKED, power.ordinal());
                Fx.sound(target, ModSounds.BLOCK, 1.2F, 1.0F);
                king.sendOverlayMessage(Component.translatable("troll.cast.blocked", target.getDisplayName()).withStyle(ChatFormatting.GREEN));
                target.sendOverlayMessage(Component.translatable("troll.cast.blocked_you", cfg.name()).withStyle(ChatFormatting.GREEN));
                return null;
            }
        }
        Tricks.apply(king, power, target);
        setReady(king, power, now + pc.cooldown());
        Troll.LOGGER.info("{} used {} on {}", king.getPlainTextName(), power.id, target == null ? "himself" : target.getPlainTextName());
        return null;
    }

    private static Component say(ServerPlayer king, Component c) {
        king.sendOverlayMessage(c.copy().withStyle(ChatFormatting.RED));
        return c;
    }

    private static void setReady(ServerPlayer king, Power power, long at) {
        List<Long> list = new ArrayList<>(java.util.Collections.nCopies(Power.ALL.length, 0L));
        List<Long> old = king.getAttached(ModData.READY);
        if (old != null) {
            for (int i = 0; i < Math.min(old.size(), list.size()); i++) {
                list.set(i, old.get(i));
            }
        }
        list.set(power.ordinal(), at);
        king.setAttached(ModData.READY, list);
    }

    public static void resetCooldowns(ServerPlayer king) {
        if (ModData.isKing(king)) {
            king.setAttached(ModData.READY, new ArrayList<>(java.util.Collections.nCopies(Power.ALL.length, 0L)));
        }
    }

    // ------------------------------------------------------------------ antivirus and finale

    public static void protect(ServerPlayer p, int ticks) {
        long now = p.level().getGameTime();
        Status s = ModData.status(p);
        // the antivirus also stops whatever the king is doing to him now
        Status clean = new Status(0L, s.ghostUntil(), s.ghostFloor(), 0L, now + ticks, 0L, 0L);
        p.setAttached(ModData.STATUS, clean);
        p.removeEffect(MobEffects.LEVITATION);
        if (s.ghost(now)) {
            Tricks.popOut(p);
        }
        Fx.send(p, Net.IMMUNE, ticks);
        Fx.sound(p, ModSounds.BLOCK, 1.0F, 1.4F);
    }

    private static void cleaningHit(ServerPlayer attacker, ServerPlayer king) {
        TrollConfig cfg = TrollConfig.get();
        if (!cfg.finale() || !ModData.immune(attacker) || attacker == king) {
            return;
        }
        long now = attacker.level().getGameTime();
        Long last = LAST_CLEAN.get(attacker.getUUID());
        if (last != null && now >= last && now - last < 10) {
            return;
        }
        LAST_CLEAN.put(attacker.getUUID(), now);
        King k = ModData.king(king);
        int hits = k.hits() + 1;
        king.setAttached(ModData.KING, k.withHits(hits));
        Fx.send(king, Net.CLEAN_HIT, hits);
        Fx.sound(king, ModSounds.GLITCH, 1.4F, 0.7F);
        if (hits >= cfg.finaleHits()) {
            cleaned(king, attacker);
        }
    }

    /** The end of the king: a big glitch, the crown is gone, everybody sees it. */
    public static void cleaned(ServerPlayer king, ServerPlayer by) {
        TrollConfig cfg = TrollConfig.get();
        MinecraftServer server = king.level().getServer();
        Fx.send(king.level(), Net.CLEANED, king, king.position().add(0.0, 1.0, 0.0), 0);
        Fx.sound(king, ModSounds.CLEANED, 2.0F, 1.0F);
        uncrown(king, true);
        // a short title: any name the character may have goes in the smaller line under it
        Component title = Component.translatable("troll.cleaned.title").withStyle(s -> s.withColor(0x60FF90).withBold(true));
        Component sub = by == null ? Component.translatable("troll.cleaned.subtitle_none", cfg.name())
                : Component.translatable("troll.cleaned.subtitle", cfg.name(), by.getDisplayName());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 30));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
            p.sendSystemMessage(Component.translatable("troll.cleaned.chat", king.getDisplayName(), cfg.name()).withStyle(ChatFormatting.GREEN));
        }
        Troll.LOGGER.info("{} was cleaned", king.getPlainTextName());
    }

    // ------------------------------------------------------------------ tick

    private static void tick(MinecraftServer server) {
        tick++;
        TASKS.addAll(ADDED);
        ADDED.clear();
        if (!TASKS.isEmpty()) {
            Iterator<Task> it = TASKS.iterator();
            List<Task> due = new ArrayList<>();
            while (it.hasNext()) {
                Task t = it.next();
                if (t.at <= tick) {
                    due.add(t);
                    it.remove();
                }
            }
            for (Task t : due) {
                t.run.accept(server);
            }
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            History.record(p);
        }
        Tricks.tickGhosts(server);
        Decoys.tick(server);
        Joining.tick(server);
        tickInvisible(server);
        if (tick % 10 == 0) {
            tickBars(server);
        }
        if (TrollConfig.pollChanges()) {
            Joining.sendConfigToAll(server);
        }
    }

    private static void tickInvisible(MinecraftServer server) {
        if (HIDDEN.isEmpty()) {
            return;
        }
        HIDDEN.removeIf(id -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
                return true;
            }
            if (ModData.king(p).invisible(p.level().getGameTime())) {
                return false;
            }
            Fx.send(p, Net.INVIS_OFF, 0);
            Fx.sound(p, ModSounds.INVIS_OFF, 1.0F, 1.0F);
            return true;
        });
    }

    /** The king's integrity bar: everybody sees it once the finale has started (someone has the antivirus, or he was hit). */
    private static void tickBars(MinecraftServer server) {
        TrollConfig cfg = TrollConfig.get();
        boolean anyImmune = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ModData.immune(p)) {
                anyImmune = true;
                break;
            }
        }
        Set<UUID> alive = new HashSet<>();
        for (ServerPlayer king : kings(server)) {
            King k = ModData.king(king);
            boolean show = cfg.finale() && (anyImmune || k.hits() > 0);
            ServerBossEvent bar = BARS.get(king.getUUID());
            if (!show) {
                if (bar != null) {
                    bar.removeAllPlayers();
                }
                continue;
            }
            alive.add(king.getUUID());
            if (bar == null) {
                bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), barColor(cfg.color()), BossEvent.BossBarOverlay.NOTCHED_10);
                BARS.put(king.getUUID(), bar);
            }
            bar.setColor(barColor(cfg.color()));
            bar.setName(Component.translatable("troll.bar", cfg.name()).withStyle(s -> s.withColor(cfg.color())));
            bar.setProgress(Math.max(0.0F, 1.0F - k.hits() / (float) cfg.finaleHits()));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!bar.getPlayers().contains(p)) {
                    bar.addPlayer(p);
                }
            }
        }
        BARS.entrySet().removeIf(e -> {
            if (!alive.contains(e.getKey()) && server.getPlayerList().getPlayer(e.getKey()) == null) {
                e.getValue().removeAllPlayers();
                return true;
            }
            return false;
        });
    }

    /** The vanilla bar colour nearest to the character's. */
    private static BossEvent.BossBarColor barColor(int rgb) {
        BossEvent.BossBarColor best = BossEvent.BossBarColor.PURPLE;
        int[][] table = {{0xEC, 0x00, 0xB8}, {0x00, 0xB7, 0xEC}, {0xEC, 0x35, 0x00}, {0x1D, 0xEC, 0x00}, {0xE9, 0xEC, 0x00}, {0x7B, 0x00, 0xEC}, {0xEC, 0xEC, 0xEC}};
        BossEvent.BossBarColor[] colors = {BossEvent.BossBarColor.PINK, BossEvent.BossBarColor.BLUE, BossEvent.BossBarColor.RED,
                BossEvent.BossBarColor.GREEN, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarColor.PURPLE, BossEvent.BossBarColor.WHITE};
        int bestDistance = Integer.MAX_VALUE;
        for (int i = 0; i < table.length; i++) {
            int r = ((rgb >> 16) & 255) - table[i][0];
            int g = ((rgb >> 8) & 255) - table[i][1];
            int b = (rgb & 255) - table[i][2];
            int d = r * r + g * g + b * b;
            if (d < bestDistance) {
                bestDistance = d;
                best = colors[i];
            }
        }
        return best;
    }

    /** Everybody near a point (for the effects that touch more than one player). */
    static List<ServerPlayer> around(ServerLevel level, Vec3 at, double r) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer p : PlayerLookup.around(level, at, r)) {
            list.add(p);
        }
        return list;
    }

    static boolean touching(Entity a, Entity b) {
        AABB box = a.getBoundingBox().inflate(0.3);
        return box.intersects(b.getBoundingBox());
    }
}
