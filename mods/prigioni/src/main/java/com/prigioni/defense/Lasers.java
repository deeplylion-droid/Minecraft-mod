package com.prigioni.defense;

import com.prigioni.ModDamage;
import com.prigioni.ModSounds;
import com.prigioni.block.ModBlocks;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.npc.Guard;
import com.prigioni.npc.Prisoner;
import com.prigioni.prison.Arrests;
import com.prigioni.prison.Places;
import com.prigioni.util.Fx;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The laser barriers (a beam between two posts) and the electric fence: whoever does not belong to the prison
 * gets a shock (escapees are knocked down, intruders and bandits are hurt and thrown back).
 */
public final class Lasers {
    private Lasers() {
    }

    public static final float LASER_DAMAGE = 4.0F;
    public static final float FENCE_DAMAGE = 3.0F;
    private static final Map<Integer, Long> LAST = new HashMap<>();

    /** Called every tick by a post with a partner. */
    public static void tickBeam(Level level, BlockPos pos, BlockPos partner) {
        if (!(level instanceof ServerLevel sl) || level.getGameTime() % 2 != 0) {
            return;
        }
        if (level.getGameTime() % 80 == 0) {
            level.playSound(null, pos, ModSounds.LASER_HUM, SoundSource.BLOCKS, 0.35F, 1.0F);
        }
        AABB beam = new AABB(pos.getX() + 0.4, pos.getY() + 0.1, pos.getZ() + 0.4, partner.getX() + 0.6, partner.getY() + 0.9, partner.getZ() + 0.6);
        Side owner = Places.plotAt(sl.getServer(), Vec3.atCenterOf(pos));
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, beam)) {
            if (!belongs(sl.getServer(), owner, e)) {
                shock(sl, e, owner, LASER_DAMAGE, Vec3.atCenterOf(pos), Vec3.atCenterOf(partner));
            }
        }
    }

    /** Is {@code e} at home here (so the beams and the fence leave it alone)? */
    public static boolean belongs(MinecraftServer server, Side owner, LivingEntity e) {
        if (owner == null) {
            return true;
        }
        if (e instanceof Guard g) {
            return g.side() == owner;
        }
        if (e instanceof Prisoner p) {
            // the prisoners walking to their cells or to the yard pass: only those running away are stopped
            return !(p.side() == owner && p.isEscaping());
        }
        if (e instanceof Player p) {
            if (p.isCreative() || p.isSpectator()) {
                return true;
            }
            if (ModData.directorSide(p) == owner) {
                return true;
            }
            if (ModData.prisonerSide(p) == owner) {
                return !ModData.onTheRun(p);
            }
            return false;
        }
        return !(e instanceof net.minecraft.world.entity.monster.Enemy) && !(e instanceof com.prigioni.npc.Bandit);
    }

    public static void shock(ServerLevel level, LivingEntity e, Side owner, float damage, Vec3 a, Vec3 b) {
        long now = level.getGameTime();
        Long last = LAST.get(e.getId());
        if (last != null && now - last < 15) {
            return;
        }
        LAST.put(e.getId(), now);
        if (LAST.size() > 512) {
            LAST.entrySet().removeIf(en -> now - en.getValue() > 100);
        }
        Vec3 at = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
        Fx.sparks(level, at, 10);
        level.playSound(null, at.x, at.y, at.z, ModSounds.LASER_ZAP, SoundSource.BLOCKS, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        if (e instanceof Prisoner p) {
            p.knockOut(100);
            return;
        }
        if (e instanceof ServerPlayer sp && ModData.prisonerSide(sp) != null) {
            Arrests.stunPlayer(sp, 100);
            return;
        }
        e.hurtServer(level, ModDamage.source(level, ModDamage.ELECTRIC), damage);
        if (e instanceof com.prigioni.npc.Bandit bandit) {
            bandit.zapped();
        }
        // thrown back, away from the line
        Vec3 ab = b.subtract(a);
        Vec3 ap = e.position().subtract(a);
        double t = ab.lengthSqr() < 1.0E-4 ? 0.0 : Math.max(0.0, Math.min(1.0, ap.dot(ab) / ab.lengthSqr()));
        Vec3 near = a.add(ab.scale(t));
        Vec3 away = e.position().subtract(near).multiply(1.0, 0.0, 1.0);
        if (away.lengthSqr() < 1.0E-3) {
            away = e.getLookAngle().scale(-1.0).multiply(1.0, 0.0, 1.0);
        }
        away = away.normalize().scale(0.9);
        e.push(away.x, 0.35, away.z);
        e.needsSync = true;
    }

    /** The electric fence: whoever touches it (checked every 4 ticks for the creatures near the prisons). */
    public static void tickFences(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level.getGameTime() % 4 != 0) {
            return;
        }
        var c = Places.complex(server);
        if (c == null) {
            return;
        }
        for (Side side : Side.ALL) {
            AABB plot = c.plot(side);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, plot)) {
                if (belongs(server, side, e)) {
                    continue;
                }
                AABB box = e.getBoundingBox().inflate(0.12);
                BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
                boolean touch = false;
                for (int x = (int) Math.floor(box.minX); x <= (int) Math.floor(box.maxX) && !touch; x++) {
                    for (int y = (int) Math.floor(box.minY); y <= (int) Math.floor(box.maxY) && !touch; y++) {
                        for (int z = (int) Math.floor(box.minZ); z <= (int) Math.floor(box.maxZ) && !touch; z++) {
                            m.set(x, y, z);
                            var s = level.getBlockState(m);
                            if (s.is(ModBlocks.ELECTRIC_FENCE)) {
                                for (AABB part : s.getShape(level, m).toAabbs()) {
                                    if (part.move(m).intersects(box)) {
                                        touch = true;
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
                if (touch) {
                    Vec3 at = e.position();
                    shock(level, e, side, FENCE_DAMAGE, at.add(-1, 0, 0), at.add(1, 0, 0));
                    level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRIC, SoundSource.BLOCKS, 1.0F, 1.0F);
                }
            }
        }
    }

    @SuppressWarnings("unused")
    private static boolean isGuardOf(Entity e, Side s) {
        return e instanceof Guard g && g.side() == s;
    }
}
