package com.prigioni.prison;

import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.defense.Turret;
import com.prigioni.entity.ModEntities;
import com.prigioni.item.PlacerItem;
import com.prigioni.npc.Guard;
import com.prigioni.util.Talk;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Hiring guards and putting turrets: only in your own prison. */
public final class Staff {
    private Staff() {
    }

    public static final int MAX_GUARDS = 30;
    public static final int MAX_TURRETS = 12;

    public static boolean place(ServerPlayer sp, PlacerItem.Kind kind, BlockPos pos) {
        Side side = ModData.directorSide(sp);
        if (side == null) {
            Prisons.denied(sp, "prigioni.staff.not_director");
            return false;
        }
        var server = sp.level().getServer();
        if (Places.plotAt(server, Vec3.atBottomCenterOf(pos)) != side) {
            Prisons.denied(sp, "prigioni.staff.not_your_prison");
            return false;
        }
        ServerLevel level = (ServerLevel) sp.level();
        if (kind == PlacerItem.Kind.TURRET) {
            if (Census.turrets(side) >= MAX_TURRETS) {
                Prisons.denied(sp, "prigioni.staff.too_many");
                return false;
            }
            Vec3 look = sp.position();
            return spawnTurret(level, side, pos, look.add(sp.getLookAngle().scale(10.0)));
        }
        if (Census.guards(side) + Census.armed(side) >= MAX_GUARDS) {
            Prisons.denied(sp, "prigioni.staff.too_many");
            return false;
        }
        Guard g = ModEntities.GUARD.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (g == null) {
            return false;
        }
        boolean armed = kind == PlacerItem.Kind.ARMED_GUARD;
        g.setSide(side);
        g.setArmed(armed);
        g.setSkin(guardSkin(side, armed, level.getRandom().nextInt(2)), false);
        g.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, sp.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(g);
        level.sendParticles(ParticleTypes.POOF, g.getX(), g.getY() + 1.0, g.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, g.getX(), g.getY(), g.getZ(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        Talk.bubble(level, g, armed ? "prigioni.talk.armed_hired" : "prigioni.talk.guard_hired", 60, Talk.STYLE_SAY);
        Census.refresh(server);
        return true;
    }

    public static String guardSkin(Side side, boolean armed, int variant) {
        return armed ? "guard/armed_" + side.id() : "guard/guard_" + side.id() + "_" + (variant % 2 + 1);
    }

    /** A turret standing at {@code feet}, looking towards {@code lookAt}. False if a turret is already there. */
    public static boolean spawnTurret(ServerLevel level, Side side, BlockPos feet, Vec3 lookAt) {
        if (!level.getEntitiesOfClass(Turret.class, new AABB(feet).inflate(0.4)).isEmpty()) {
            return false;
        }
        Turret t = ModEntities.TURRET.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (t == null) {
            return false;
        }
        double dx = lookAt.x - (feet.getX() + 0.5);
        double dz = lookAt.z - (feet.getZ() + 0.5);
        float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
        t.setSide(side);
        t.snapTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, yaw, 0.0F);
        level.addFreshEntity(t);
        level.sendParticles(ParticleTypes.POOF, t.getX(), t.getY() + 0.6, t.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.6F, 1.4F);
        return true;
    }
}
