package com.vincoli.client.fx;

import com.vincoli.ModParticles;
import com.vincoli.client.render.BodyVisual;
import com.vincoli.rule.Rules;
import com.vincoli.vincolo.Vincolo;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What is left on the ground by who goes slowly; and the swinging of what is worn. */
public final class Trails {
    private Trails() {
    }

    private static final double EVERY = 0.34;
    private static final Map<Integer, Vec3> LAST = new HashMap<>();
    private static int alternate;

    public static void reset() {
        LAST.clear();
        BodyVisual.reset();
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        for (Player p : mc.level.players()) {
            int mask = Rules.mask(p);
            if (mask == 0) {
                LAST.remove(p.getId());
                continue;
            }
            BodyVisual.tick(p);
            if (!Vincolo.LUMACA.in(mask)) {
                continue;
            }
            Vec3 here = p.position();
            Vec3 last = LAST.get(p.getId());
            if (last == null || last.distanceToSqr(here) > 9.0) {
                LAST.put(p.getId(), here);
                continue;
            }
            if (!p.onGround() || p.isInWater() || here.subtract(last).horizontalDistance() < EVERY) {
                continue;
            }
            LAST.put(p.getId(), here);
            BlockPos on = p.getOnPos();
            if (mc.level.getBlockState(on).isAir()) {
                continue;
            }
            // one above the other they would flicker: each a hair higher than the one before
            double up = 0.012 + (alternate = (alternate + 1) % 12) * 0.0012;
            double yaw = Math.atan2(-(here.x - last.x), here.z - last.z);
            mc.level.addParticle(ModParticles.SLIME, last.x, here.y + up, last.z, yaw + (mc.level.getRandom().nextFloat() - 0.5F) * 0.5F, 0.0, 0.0);
        }
        if (mc.level.getGameTime() % 200 == 0) {
            LAST.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        }
    }
}
