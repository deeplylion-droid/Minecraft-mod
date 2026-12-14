package com.tsunami.bunker;

import com.tsunami.entity.ModEntities;
import com.tsunami.entity.Turret;
import com.tsunami.game.TsunamiData;
import com.tsunami.util.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;

/** The turrets on the platform round the dome (bought at the console). */
public final class Turrets {
    private Turrets() {
    }

    public static void place(ServerLevel level, TsunamiData d) {
        BlockPos c = d.centre();
        for (int[] t : Layout.TURRETS) {
            BlockPos p = Layout.world(c, d.facing, t[0], t[1], t[2]);
            if (!level.getEntitiesOfClass(Turret.class, new AABB(p).inflate(0.5)).isEmpty()) {
                continue;
            }
            Turret turret = ModEntities.TORRETTA.create(level, EntitySpawnReason.EVENT);
            if (turret == null) {
                continue;
            }
            double x = p.getX() + 0.5;
            double z = p.getZ() + 0.5;
            float yaw = (float) (Mth.atan2(z - (c.getZ() + 0.5), x - (c.getX() + 0.5)) * Mth.RAD_TO_DEG) - 90.0F;
            turret.snapTo(x, p.getY(), z, yaw, 0.0F);
            turret.headYaw = yaw;
            turret.headYawO = yaw;
            level.addFreshEntity(turret);
            Fx.ring(level, x, p.getY() + 0.1, z, 1.5F);
        }
    }

    public static void remove(ServerLevel level, TsunamiData d) {
        BlockPos c = d.centre();
        for (Turret t : level.getEntitiesOfClass(Turret.class, new AABB(c).inflate(Layout.PLATFORM + 2))) {
            t.discard();
        }
    }
}
