package com.troll.server;

import com.troll.ModSounds;
import com.troll.Troll;
import com.troll.mixin.MannequinAccess;
import com.troll.net.Net;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * The king's fake copies: a vanilla mannequin with his skin, name and equipment (it looks exactly like
 * a player), which wanders a bit, looks at people, now and then waves or crouches, and vanishes in a
 * glitch as soon as something hits it (or when its time is up).
 */
public final class Decoys {
    private Decoys() {
    }

    public static final String TAG = "troll_decoy";

    private static final class Copy {
        final UUID entity;
        final UUID owner;
        final ServerLevel level;
        final Vec3 home;
        final long until;
        int walk;
        int idle;
        float yaw;

        Copy(UUID entity, UUID owner, ServerLevel level, Vec3 home, long until, float yaw) {
            this.entity = entity;
            this.owner = owner;
            this.level = level;
            this.home = home;
            this.until = until;
            this.yaw = yaw;
            this.idle = 20;
        }
    }

    private static final Map<UUID, Copy> COPIES = new HashMap<>();

    static void reset() {
        COPIES.clear();
    }

    public static boolean isDecoy(Entity e) {
        return e instanceof Mannequin && (COPIES.containsKey(e.getUUID()) || e.entityTags().contains(TAG));
    }

    /** The king who owns this copy, or null. */
    public static UUID owner(Entity e) {
        Copy c = COPIES.get(e.getUUID());
        return c == null ? null : c.owner;
    }

    public static int spawn(ServerPlayer king, int count, int lifetime) {
        ServerLevel level = king.level();
        int made = 0;
        for (int i = 0; i < count; i++) {
            Mannequin m = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.TRIGGERED);
            if (m == null) {
                continue;
            }
            double angle = Math.toRadians(king.getYRot() + 90.0 + i * 360.0 / count);
            double dist = count == 1 ? 0.0 : 1.2;
            Vec3 at = king.position().add(Math.cos(angle) * dist, 0.0, Math.sin(angle) * dist);
            m.snapTo(at.x, at.y, at.z, king.getYRot(), king.getXRot());
            m.setYHeadRot(king.getYHeadRot());
            m.setYBodyRot(king.yBodyRot);
            MannequinAccess access = (MannequinAccess) m;
            access.troll$setProfile(ResolvableProfile.createResolved(king.getGameProfile()));
            access.troll$setHideDescription(true);
            m.setCustomName(king.getDisplayName());
            m.setCustomNameVisible(true);
            m.setMainArm(king.getMainArm());
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || slot.getType() == EquipmentSlot.Type.HAND) {
                    m.setItemSlot(slot, king.getItemBySlot(slot).copy());
                }
            }
            m.addTag(TAG);
            m.setAttached(com.troll.data.ModData.DECOY, king.getUUID());
            // known before it enters the world: onLoad removes the copies nobody knows
            COPIES.put(m.getUUID(), new Copy(m.getUUID(), king.getUUID(), level, at, level.getGameTime() + lifetime, king.getYRot()));
            if (!level.addFreshEntity(m)) {
                COPIES.remove(m.getUUID());
                continue;
            }
            Fx.send(level, Net.DECOY_SPAWN, m, m.position().add(0.0, 1.0, 0.0), 0);
            made++;
        }
        if (made > 0) {
            Fx.sound(king, ModSounds.DECOY, 1.0F, 1.0F);
        }
        return made;
    }

    /** A copy got hit (or its time ran out): it vanishes in a glitch. */
    public static void vanish(Entity e) {
        COPIES.remove(e.getUUID());
        if (e.level() instanceof ServerLevel level && !e.isRemoved()) {
            Fx.send(level, Net.DECOY_VANISH, e, e.position().add(0.0, 1.0, 0.0), 0);
            Fx.sound(e, ModSounds.DECOY_VANISH, 1.2F, 1.0F);
            e.discard();
            Troll.LOGGER.info("A fake copy was hit and vanished");
        }
    }

    /** Every copy of a king goes (he stopped being king, or he was cleaned). */
    public static void removeAll(MinecraftServer server, UUID owner) {
        Iterator<Map.Entry<UUID, Copy>> it = COPIES.entrySet().iterator();
        while (it.hasNext()) {
            Copy c = it.next().getValue();
            if (owner == null || c.owner.equals(owner)) {
                Entity e = c.level.getEntity(c.entity);
                it.remove();
                if (e != null) {
                    Fx.send(c.level, Net.DECOY_VANISH, e, e.position().add(0.0, 1.0, 0.0), 0);
                    e.discard();
                }
            }
        }
    }

    public static void tick(MinecraftServer server) {
        if (COPIES.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Copy>> it = COPIES.entrySet().iterator();
        while (it.hasNext()) {
            Copy c = it.next().getValue();
            Entity e = c.level.getEntity(c.entity);
            if (!(e instanceof Mannequin m) || !e.isAlive()) {
                if (c.level.getGameTime() > c.until + 200) {
                    it.remove();
                }
                continue;
            }
            if (c.level.getGameTime() >= c.until) {
                it.remove();
                Fx.send(c.level, Net.DECOY_VANISH, m, m.position().add(0.0, 1.0, 0.0), 0);
                Fx.sound(m, ModSounds.DECOY_VANISH, 1.0F, 1.0F);
                m.discard();
                continue;
            }
            act(c, m);
        }
    }

    /** Wander near where it appeared, look at people, wave, crouch: like a player waiting around. */
    private static void act(Copy c, Mannequin m) {
        RandomSource r = m.getRandom();
        Player near = c.level.getNearestPlayer(m, 10.0);
        if (c.walk > 0) {
            c.walk--;
            m.setSpeed(0.1F);
            m.zza = 1.0F;
            m.setJumping(m.horizontalCollision && m.onGround());
            m.setYRot(c.yaw);
            m.setYHeadRot(c.yaw);
            if (c.walk == 0) {
                c.idle = 20 + r.nextInt(50);
            }
        } else {
            m.zza = 0.0F;
            m.setJumping(false);
            if (near != null) {
                double dx = near.getX() - m.getX();
                double dz = near.getZ() - m.getZ();
                double dy = near.getEyeY() - m.getEyeY();
                float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
                m.setYHeadRot(Mth.approachDegrees(m.getYHeadRot(), yaw, 12.0F));
                m.setXRot(Mth.approach(m.getXRot(), pitch, 6.0F));
            }
            if (--c.idle <= 0) {
                Vec3 to = c.home.add(r.nextGaussian() * 3.5, 0.0, r.nextGaussian() * 3.5);
                c.yaw = (float) (Mth.atan2(to.z - m.getZ(), to.x - m.getX()) * Mth.RAD_TO_DEG) - 90.0F;
                c.walk = 15 + r.nextInt(30);
            } else if (r.nextInt(140) == 0) {
                m.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
            } else if (r.nextInt(220) == 0) {
                m.setPose(m.getPose() == Pose.CROUCHING ? Pose.STANDING : Pose.CROUCHING);
            }
        }
        if (m.getPose() == Pose.CROUCHING && c.walk > 0) {
            m.setPose(Pose.STANDING);
        }
    }

    /** Copies that were saved with the world: never left behind as statues. */
    public static void onLoad(Entity e) {
        if (e instanceof Mannequin && e.entityTags().contains(TAG) && !COPIES.containsKey(e.getUUID())) {
            Troll.LOGGER.info("Removing a fake copy left over from before");
            e.discard();
        }
    }
}
