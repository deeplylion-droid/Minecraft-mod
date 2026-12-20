package com.letale.illness;

import com.letale.hazard.Hazards;
import com.letale.item.ModItems;
import com.letale.server.ModRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** How the illnesses pass from one to another: the breath (coughs, sneezes), the masks that stop it. */
public final class Contagion {
    private Contagion() {
    }

    /** Through a mask, this share of the germs gets in (the one who breathes them) ... */
    public static final float MASK_IN = 0.2F;
    /** ... and this share gets out (the one who coughs them). */
    public static final float MASK_OUT = 0.15F;

    public static boolean masked(LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.MASK);
    }

    /** The chance that {@code to} catches it from {@code from}'s breath, with their masks. */
    public static float breath(float chance, LivingEntity from, LivingEntity to) {
        if (masked(to)) {
            chance *= MASK_IN;
        }
        if (masked(from)) {
            chance *= MASK_OUT;
        }
        return chance;
    }

    public static boolean roll(ServerLevel level, float chance) {
        return chance > 0.0F && level.getRandom().nextFloat() < chance;
    }

    /** Illnesses are on, and this player can catch them now. */
    public static boolean open(ServerPlayer p) {
        return Hazards.exposed(p) && ModRules.on(p.level().getServer(), ModRules.ILLNESSES);
    }

    /** The players who can catch something, within {@code range} of {@code at} (not {@code except}). */
    public static List<ServerPlayer> near(ServerLevel level, Vec3 at, double range, @Nullable Entity except) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer o : level.players()) {
            if (o != except && o.getEyePosition().distanceToSqr(at) <= range * range && open(o)) {
                list.add(o);
            }
        }
        return list;
    }
}
