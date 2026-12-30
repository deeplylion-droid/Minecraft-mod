package com.canta.rule;

import com.canta.Canta;
import com.canta.config.Settings;
import com.canta.game.Member;
import com.canta.game.Show;
import com.canta.game.ShowData;
import com.canta.net.Fx;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;

/**
 * Who moves in the red. Only the keys count (every client tells the server which are down): pushes, falls and currents move
 * him without a key, looking around is free, and a key still down half a second after the red is a step.
 */
public final class Steps {
    private Steps() {
    }

    public static final ResourceKey<DamageType> FINE = ResourceKey.create(Registries.DAMAGE_TYPE, Canta.id("multa"));

    /** Ticks before he can be caught again (or for the first time, when he has just arrived). */
    private static final Map<UUID, Integer> WAIT = new HashMap<>();
    /** Ticks of red so far. */
    private static int red;

    public static void init() {
        // through a portal, or back from the dead: two seconds to understand where he is
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> later(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((old, fresh, alive) -> later(fresh));
    }

    public static void reset() {
        WAIT.clear();
        red = 0;
    }

    /** The light changed. */
    public static void changed() {
        red = 0;
    }

    /** He has just come in, come back to life or gone through a portal: a moment to look around. */
    public static void later(ServerPlayer p) {
        WAIT.put(p.getUUID(), 50);
    }

    public static void forget(UUID id) {
        WAIT.remove(id);
    }

    /** Is he walking (or jumping, swimming, steering) because he wants to? */
    public static boolean walks(ServerPlayer p) {
        Input in = p.getLastClientInput();
        return in.forward() != in.backward() || in.left() != in.right() || in.jump();
    }

    /** Every tick of the show, whatever the light. */
    public static void tick(MinecraftServer server, ShowData d) {
        WAIT.replaceAll((id, t) -> Math.max(0, t - 1));
        Settings s = Settings.get();
        if (d.green) {
            red = 0;
            return;
        }
        red++;
        if (s.block || red <= Math.round(s.grace * 20.0)) {
            return;
        }
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            if (p.isAlive() && p.tickCount > 40 && p.connection.hasClientLoaded() && Show.canPlay(p) && Show.watched(d, p) && walks(p) && WAIT.getOrDefault(p.getUUID(), 0) <= 0) {
                fine(server, d, p, s);
            }
        }
    }

    private static void fine(MinecraftServer server, ShowData d, ServerPlayer p, Settings s) {
        WAIT.put(p.getUUID(), Math.max(1, (int) Math.round(s.every * 20.0)));
        Member m = d.orNew(p.getUUID(), p.getGameProfile().name());
        m.fines++;
        m.hearts += (float) s.hearts;
        d.changed();
        ServerLevel level = p.level();
        Fx.all(server, Fx.FINE, p.getUUID(), Math.round((float) s.hearts * 2.0F), Show.joke(), m.name);
        Show.bang(p);
        if (s.bolt) {
            LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
            if (bolt != null) {
                bolt.setPos(p.getX(), p.getY(), p.getZ());
                // only to be seen: no fire, no damage, no thunder over the one of the mod
                bolt.setVisualOnly(true);
                bolt.setSilent(true);
                level.addFreshEntity(bolt);
            }
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.0, p.getZ(), 24, 0.35, 0.6, 0.35, 0.4);
        if (s.hearts > 0.0) {
            String singer = Show.name(d);
            p.damageCooldownTime = 0;
            DamageSource source = new DamageSource(level.damageSources().source(FINE).typeHolder()) {
                @Override
                public Component getLocalizedDeathMessage(LivingEntity victim) {
                    return Component.translatable("death.attack.canta.multa.di", victim.getDisplayName(), singer);
                }
            };
            p.hurtServer(level, source, (float) s.hearts * 2.0F);
        }
        Canta.LOG.info("{} moved in the red: {} hearts so far", m.name, m.hearts);
        Show.syncSoon();
    }
}
