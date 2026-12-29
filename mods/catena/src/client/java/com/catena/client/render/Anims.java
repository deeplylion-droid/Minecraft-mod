package com.catena.client.render;

import com.catena.client.ChainPhysics;
import com.catena.client.ClientGame;
import com.catena.client.rope.Wrists;
import com.catena.data.ModData;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What the chain does to each player's body, smoothed from tick to tick: arms pulled, legs dangling, a yank. */
public final class Anims {
    private Anims() {
    }

    public static final class Anim {
        /** 0-1 for the left and the right arm: how much the chain holds it up. */
        final float[] pull = new float[2];
        final float[] pullO = new float[2];
        /** Which way (world). */
        final Vec3[] dir = {Vec3.ZERO, Vec3.ZERO};
        final Vec3[] dirO = {Vec3.ZERO, Vec3.ZERO};
        float hang;
        float hangO;
        /** 0-1: on his back, dragged like a sack; and the blocks he has been dragged, for the bumps. */
        float sack;
        float sackO;
        float slid;
        float slidO;
        /** Which way he is dragged (world, flat). */
        Vec3 drag = Vec3.ZERO;
        Vec3 dragO = Vec3.ZERO;
        /** Game time of the last yank given and taken. */
        long gave = Long.MIN_VALUE / 2;
        long took = Long.MIN_VALUE / 2;
        long seen;

        public float pull(HumanoidArm arm, float partial) {
            int i = arm == HumanoidArm.LEFT ? 0 : 1;
            return Mth.lerp(partial, this.pullO[i], this.pull[i]);
        }

        public Vec3 dir(HumanoidArm arm, float partial) {
            int i = arm == HumanoidArm.LEFT ? 0 : 1;
            Vec3 d = this.dirO[i].lerp(this.dir[i], partial);
            return d.lengthSqr() < 1.0E-6 ? new Vec3(0.0, -1.0, 0.0) : d.normalize();
        }

        public float hang(float partial) {
            return Mth.lerp(partial, this.hangO, this.hang);
        }

        public float sack(float partial) {
            float k = Mth.lerp(partial, this.sackO, this.sack);
            return k * k * (3.0F - 2.0F * k);
        }

        public float slid(float partial) {
            return Mth.lerp(partial, this.slidO, this.slid);
        }

        public Vec3 drag(float partial) {
            Vec3 d = this.dragO.lerp(this.drag, partial);
            return d.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : d.normalize();
        }

        public float gave(long now, float partial) {
            return now - this.gave + partial;
        }

        public float took(long now, float partial) {
            return now - this.took + partial;
        }
    }

    private static final Map<Integer, Anim> ANIMS = new HashMap<>();

    public static void reset() {
        ANIMS.clear();
    }

    public static @Nullable Anim get(int entity) {
        return ANIMS.get(entity);
    }

    private static Anim of(int entity) {
        return ANIMS.computeIfAbsent(entity, k -> new Anim());
    }

    public static void yank(int by, int mate, long now) {
        of(by).gave = now;
        of(mate).took = now;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            ANIMS.clear();
            return;
        }
        long now = level.getGameTime();
        for (Player p : level.players()) {
            List<ClientGame.Link> links = ClientGame.of(p);
            Anim a = ANIMS.get(p.getId());
            if (a == null) {
                if (links.isEmpty()) {
                    continue;
                }
                a = of(p.getId());
            }
            a.seen = now;
            float[] want = new float[2];
            boolean hangs = false;
            for (ClientGame.Link l : links) {
                Player o = l.other(p);
                if (!o.isAlive()) {
                    continue;
                }
                int i = Wrists.arm(p, l) == HumanoidArm.LEFT ? 0 : 1;
                float t = ChainPhysics.tension(l);
                Vec3 d = o.position().add(0.0, o.getBbHeight() * 0.55, 0.0).subtract(p.position().add(0.0, p.getBbHeight() * 0.72, 0.0));
                if (d.lengthSqr() > 1.0E-4) {
                    a.dirO[i] = a.dir[i];
                    a.dir[i] = a.dir[i].lerp(d.normalize(), 0.5);
                }
                boolean above = o.getY() - p.getY() > 1.0;
                boolean air = !p.onGround() && !p.isInWater() && !p.onClimbable();
                if (above && air && t > 0.6F) {
                    hangs = true;
                    t = 1.0F;
                }
                want[i] = t < 0.45F ? 0.0F : (t - 0.45F) / 0.55F;
            }
            for (int i = 0; i < 2; i++) {
                a.pullO[i] = a.pull[i];
                a.pull[i] += (want[i] - a.pull[i]) * 0.35F;
            }
            a.sackO = a.sack;
            boolean down = ModData.state(p).sack();
            a.sack = Mth.clamp(a.sack + (down ? 0.16F : -0.2F), 0.0F, 1.0F);
            a.slidO = a.slid;
            a.slid += (float) Math.min(0.6, p.position().subtract(p.xo, p.yo, p.zo).horizontalDistance());
            a.dragO = a.drag;
            if (!links.isEmpty()) {
                Player o = links.getFirst().other(p);
                Vec3 flat = new Vec3(o.getX() - p.getX(), 0.0, o.getZ() - p.getZ());
                if (flat.lengthSqr() > 0.01) {
                    a.drag = a.sack < 0.05F ? flat.normalize() : a.drag.lerp(flat.normalize(), 0.3);
                    a.dragO = a.sack < 0.05F ? a.drag : a.dragO;
                }
            }
            a.hangO = a.hang;
            a.hang += ((hangs ? 1.0F : 0.0F) - a.hang) * 0.25F;
        }
        for (Iterator<Anim> it = ANIMS.values().iterator(); it.hasNext(); ) {
            if (it.next().seen < now - 100) {
                it.remove();
            }
        }
    }
}
