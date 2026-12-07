package com.natale.client.fx;

import com.natale.boss.PoopBomb;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.phys.Vec3;

/**
 * Client bits of the Giant Reindeer that the renderer reads: when it last pooped (a poop whose owner is the
 * reindeer has just appeared), how open its mouth is for the blizzard; and the confetti while it dies.
 */
public final class GiantReindeerFx {
    private GiantReindeerFx() {
    }

    private static final class Data {
        long poopTick = Long.MIN_VALUE;
        float breath;
        float breathO;
    }

    private static final Int2ObjectMap<Data> DATA = new Int2ObjectOpenHashMap<>();

    public static void init() {
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof PoopBomb poop && poop.getOwner() instanceof EnderDragon dragon) {
                DATA.computeIfAbsent(dragon.getId(), id -> new Data()).poopTick = level.getGameTime();
            }
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof EnderDragon) {
                DATA.remove(entity.getId());
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(GiantReindeerFx::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> DATA.clear());
    }

    private static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) {
            return;
        }
        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof EnderDragon dragon)) {
                continue;
            }
            Data d = DATA.computeIfAbsent(dragon.getId(), id -> new Data());
            d.breathO = d.breath;
            boolean blowing = !dragon.isDeadOrDying() && dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.SITTING_FLAMING;
            d.breath = Mth.approach(d.breath, blowing ? 1.0F : 0.0F, 0.12F);
            if (dragon.dragonDeathTime > 0 && dragon.dragonDeathTime < 190 && dragon.dragonDeathTime % 3 == 0) {
                RandomSource r = level.getRandom();
                Vec3 at = dragon.position().add((r.nextDouble() - 0.5) * 8.0, 1.0 + r.nextDouble() * 4.0, (r.nextDouble() - 0.5) * 8.0);
                FxClient.confetti(level, r, at, 30, 0.55, FxClient.WRAP[r.nextInt(FxClient.WRAP.length)]);
                if (dragon.dragonDeathTime % 12 == 0) {
                    FxClient.spawn(ParticleTypes.FIREWORK, at.x, at.y, at.z, 0.0, 0.1, 0.0);
                }
            }
        }
    }

    /** Ticks since the reindeer's last poop, or -1 when the attack animation is over. */
    public static float attackAge(EnderDragon dragon, float partial, float length) {
        Data d = DATA.get(dragon.getId());
        if (d == null || d.poopTick == Long.MIN_VALUE) {
            return -1.0F;
        }
        float age = (float) (dragon.level().getGameTime() - d.poopTick) + partial;
        return age >= 0.0F && age <= length ? age : -1.0F;
    }

    /** How far into the blizzard breath it is (0-1). */
    public static float breath(EnderDragon dragon, float partial) {
        Data d = DATA.get(dragon.getId());
        return d == null ? 0.0F : Mth.lerp(partial, d.breathO, d.breath);
    }
}
