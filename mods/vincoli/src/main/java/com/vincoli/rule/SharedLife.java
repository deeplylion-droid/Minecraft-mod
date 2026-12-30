package com.vincoli.rule;

import com.vincoli.Vincoli;
import com.vincoli.config.Settings;
import com.vincoli.net.Fx;
import com.vincoli.vincolo.Vincolo;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;

/** One is hurt, everybody is hurt: whoever has this constraint takes the damage of all the others who have it. */
public final class SharedLife {
    private SharedLife() {
    }

    public static final ResourceKey<DamageType> SHARED = ResourceKey.create(Registries.DAMAGE_TYPE, Vincoli.id("condivisa"));

    /** The life each had just before a blow (what he loses if it kills him). */
    private static final Map<UUID, Float> BEFORE = new HashMap<>();
    /** The damage is going around already: no echo. */
    private static boolean passing;

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer p && Rules.has(p, Vincolo.VITA_CONDIVISA)) {
                BEFORE.put(p.getUUID(), p.getHealth() + p.getAbsorptionAmount());
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer p) {
                pass(p, taken);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer p) {
                pass(p, BEFORE.getOrDefault(p.getUUID(), 0.0F));
            }
        });
    }

    private static void pass(ServerPlayer hurt, float amount) {
        if (passing || amount < 0.01F || !Rules.has(hurt, Vincolo.VITA_CONDIVISA)) {
            return;
        }
        float share = amount * Settings.get().f("danno_condiviso");
        if (share < 0.01F) {
            return;
        }
        passing = true;
        try {
            for (ServerPlayer p : List.copyOf(hurt.level().getServer().getPlayerList().getPlayers())) {
                if (p == hurt || !p.isAlive() || !Rules.has(p, Vincolo.VITA_CONDIVISA)) {
                    continue;
                }
                p.damageCooldownTime = 0;
                DamageSource source = new DamageSource(p.level().damageSources().source(SHARED).typeHolder()) {
                    @Override
                    public Component getLocalizedDeathMessage(LivingEntity victim) {
                        return Component.translatable("death.attack.vincoli.condivisa.di", victim.getDisplayName(), hurt.getDisplayName());
                    }
                };
                if (p.hurtServer(p.level(), source, share)) {
                    p.level().sendParticles(ParticleTypes.DAMAGE_INDICATOR, p.getX(), p.getY() + p.getBbHeight() * 0.7, p.getZ(), 3, 0.25, 0.2, 0.25, 0.1);
                    Fx.to(p, Fx.SHARED, Math.round(share * 2.0F), 0, hurt.getGameProfile().name());
                }
            }
        } finally {
            passing = false;
        }
    }
}
