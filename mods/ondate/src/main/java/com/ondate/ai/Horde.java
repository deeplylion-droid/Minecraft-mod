package com.ondate.ai;

import com.ondate.Ondate;
import com.ondate.data.ModData;
import com.ondate.game.Game;
import com.ondate.mixin.MobAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * The creatures of the waves that are in the world right now (loaded), with their {@link Raider}. They come in
 * when they are spawned or loaded with a chunk, and go out when they die, are removed or unloaded: "mobs left"
 * on the screen are these plus the ones still to come.
 */
public final class Horde {
    private Horde() {
    }

    private static final Map<UUID, Raider> RAIDERS = new HashMap<>();
    /** Creatures of an old game found in a chunk: removed at the end of the tick. */
    private static final List<Entity> STALE = new ArrayList<>();

    public static void init() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && mob.hasAttached(ModData.RAID)) {
                ModData.Raid info = mob.getAttached(ModData.RAID);
                // the saved game, not the view of the last tick: a creature may come out from a button of the remote
                com.ondate.game.GameData d = com.ondate.game.GameData.get(level.getServer());
                if (info != null && info.game() == d.gameId && d.phase.fighting()) {
                    boolean back = !RAIDERS.containsKey(mob.getUUID());
                    enlist(mob, info);
                    if (back && Ondate.DEBUG && !Game.spawning) {
                        Ondate.LOG.info("[horde] {} of the game is back (wave {}{})", mob.getType().toShortString(), info.wave() + 1,
                                info.boss() ? ", the boss" : "");
                    }
                } else {
                    STALE.add(entity);
                }
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            Raider r = RAIDERS.remove(entity.getUUID());
            if (r != null && r.breaking() != null) {
                Breaker.tick(level);
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            Entity by = source.getEntity();
            if (by != null) {
                Raider r = RAIDERS.get(by.getUUID());
                if (r != null && taken > 0.0F) {
                    r.lastHit = victim.level().getGameTime();
                    if (Ondate.DEBUG && victim instanceof Player) {
                        Ondate.LOG.info("[hit] {} hits {} for {} ({}), life left {}", by.getName().getString(), victim.getName().getString(), taken,
                                source.getMsgId(), victim.getHealth());
                    }
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            RAIDERS.clear();
            STALE.clear();
            Breaker.forget();
        });
    }

    /** Makes a creature part of the wave: its goals, its controller. */
    public static Raider enlist(Mob mob, ModData.Raid info) {
        Raider old = RAIDERS.get(mob.getUUID());
        if (old != null && old.mob == mob) {
            return old;
        }
        mob.setAttached(ModData.RAID, info);
        mob.setPersistenceRequired();
        // loaded again after an unload: the old goals may still be there
        mob.getGoalSelector().removeAllGoals(g -> g instanceof MarchGoal);
        var targets = ((MobAccessor) mob).ondate$targetSelector();
        targets.removeAllGoals(g -> g instanceof HuntGoal);
        Raider raider = new Raider(mob, info);
        mob.getGoalSelector().addGoal(-1, new MarchGoal(raider));
        targets.addGoal(-1, new HuntGoal(raider));
        RAIDERS.put(mob.getUUID(), raider);
        return raider;
    }

    public static boolean isActive(Raider raider) {
        return RAIDERS.get(raider.mob.getUUID()) == raider && !raider.mob.isRemoved();
    }

    public static boolean isRaider(Entity entity) {
        return RAIDERS.containsKey(entity.getUUID());
    }

    public static @Nullable Raider get(Entity entity) {
        return RAIDERS.get(entity.getUUID());
    }

    /** The creatures of a wave that are loaded (the boss included, if {@code wave} is the boss's). */
    public static int count(int game, int wave) {
        int n = 0;
        for (Raider r : RAIDERS.values()) {
            if (r.info.game() == game && r.info.wave() == wave && r.mob.isAlive()) {
                n++;
            }
        }
        return n;
    }

    /** All the creatures of a game that are loaded. */
    public static int count(int game) {
        int n = 0;
        for (Raider r : RAIDERS.values()) {
            if (r.info.game() == game && r.mob.isAlive()) {
                n++;
            }
        }
        return n;
    }

    public static List<Raider> all() {
        return List.copyOf(RAIDERS.values());
    }

    /** Every tick: the controllers of the loaded creatures, the stale ones away. */
    public static void tick(ServerLevel level, Game.@Nullable View game) {
        if (!STALE.isEmpty()) {
            for (Entity e : STALE) {
                if (!e.isRemoved() && !RAIDERS.containsKey(e.getUUID())) {
                    if (Ondate.DEBUG) {
                        Ondate.LOG.info("[horde] removing a creature of an old game: {}", e.getType().toShortString());
                    }
                    e.discard();
                }
            }
            STALE.clear();
        }
        Breaker.tick(level);
        if (game == null || RAIDERS.isEmpty()) {
            return;
        }
        for (Raider r : List.copyOf(RAIDERS.values())) {
            Mob mob = r.mob;
            if (mob.isRemoved() || !mob.isAlive()) {
                continue;
            }
            if (mob.level() != level || !level.isPositionEntityTicking(mob.blockPosition())) {
                continue;
            }
            if (r.info.game() != game.gameId()) {
                mob.discard();
                continue;
            }
            try {
                r.tick(level, game);
            } catch (RuntimeException e) {
                Ondate.LOG.error("Ondate: error with {}", mob.getType().toShortString(), e);
            }
        }
    }

    /** The glow on the last creatures of a wave, so the players find them. */
    public static void glow(int game, int wave, boolean on) {
        for (Raider r : RAIDERS.values()) {
            if (r.info.game() == game && r.info.wave() <= wave && r.mob.isAlive() && r.mob.hasGlowingTag() != on) {
                r.mob.setGlowingTag(on);
            }
        }
    }

    /** Takes away every creature of a game (the end, or the director stops everything). */
    public static int dismiss(ServerLevel level, int game, boolean puff) {
        int n = 0;
        for (Raider r : List.copyOf(RAIDERS.values())) {
            if (r.info.game() == game && !r.mob.isRemoved()) {
                if (r.mob.isDeadOrDying()) {
                    // its death animation removes it by itself (the boss falling is the last shot of the video)
                    continue;
                }
                if (puff && r.mob.level() instanceof ServerLevel sl) {
                    sl.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, r.mob.getX(), r.mob.getY() + r.mob.getBbHeight() * 0.5,
                            r.mob.getZ(), 12, r.mob.getBbWidth() * 0.4, r.mob.getBbHeight() * 0.3, r.mob.getBbWidth() * 0.4, 0.02);
                }
                r.mob.discard();
                n++;
            }
        }
        Breaker.clear(level);
        return n;
    }

    /** True if this creature is the boss of the game. */
    public static boolean isBoss(LivingEntity e) {
        Raider r = RAIDERS.get(e.getUUID());
        return r != null && r.info.boss();
    }
}
