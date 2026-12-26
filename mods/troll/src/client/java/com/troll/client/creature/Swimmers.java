package com.troll.client.creature;

import com.troll.creature.Creature;
import com.troll.creature.CreatureAct;
import com.troll.creature.CreatureBody;
import com.troll.creature.CreatureFile;
import com.troll.data.ModData;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** How the creature players swim, tick by tick, on this client: tail beats, turns, tilt. */
public final class Swimmers {
    private Swimmers() {
    }

    private static final class One {
        Creature creature;
        CreatureFile file;
        float swim;
        float swimO;
        float going;
        float goingO;
        float bend;
        float bendO;
        float pitch;
        float pitchO;
        float yaw;
        float dry;
        float dryO;
        /** Game time of the last bite in the air (a swing that hit nobody). */
        long snapped = -100L;
        boolean swinging;
    }

    private static final Map<Integer, One> ALL = new HashMap<>();

    public static void reset() {
        ALL.clear();
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            ALL.clear();
            return;
        }
        for (AbstractClientPlayer p : mc.level.players()) {
            Creature c = p.getAttached(ModData.CREATURE);
            One o = ALL.get(p.getId());
            if (c == null) {
                if (o != null) {
                    ALL.remove(p.getId());
                    p.refreshDimensions();
                }
                continue;
            }
            if (o == null) {
                o = new One();
                o.yaw = p.getYRot();
                o.pitch = o.pitchO = p.getXRot();
                ALL.put(p.getId(), o);
            }
            if (o.creature == null || o.creature.stage() != c.stage() || o.file != CreatureFile.client()
                    || Math.abs(p.getBbWidth() - p.getDimensions(p.getPose()).width()) > 1.0E-3F) {
                // the hitbox follows the stage (the server does the same by itself); after a respawn the body is a new one
                p.refreshDimensions();
                o.file = CreatureFile.client();
            }
            o.creature = c;
            o.swimO = o.swim;
            o.goingO = o.going;
            o.bendO = o.bend;
            o.pitchO = o.pitch;
            o.dryO = o.dry;
            o.dry = Mth.clamp(o.dry + (!p.isInWater() && p.onGround() && CreatureFile.client().water ? 0.25F : -0.25F), 0.0F, 1.0F);
            double dx = p.getX() - p.xo;
            double dy = p.getY() - p.yo;
            double dz = p.getZ() - p.zo;
            double speed = Math.sqrt(dx * dx + dy * dy + dz * dz);
            float length = Math.max(0.5F, CreatureBody.stage(p).length());
            o.going += (Mth.clamp((float) speed * 6.0F, 0.0F, 1.0F) - o.going) * 0.25F;
            // small ones beat the tail faster
            o.swim += 0.02F + (float) Math.min(speed, 1.5) * (0.35F + 0.28F / length);
            float yaw = p.getYRot();
            float turn = Mth.wrapDegrees(yaw - o.yaw);
            o.yaw = yaw;
            o.bend += (Mth.clamp(turn * 1.7F, -32.0F, 32.0F) - o.bend) * 0.22F;
            float tilt = p.isInWater() ? p.getXRot() : Mth.clamp((float) (-dy * 60.0), -50.0F, 50.0F);
            o.pitch += (Mth.clamp(tilt, -75.0F, 75.0F) - o.pitch) * 0.35F;
            if (p.isSwinging() && !o.swinging) {
                o.snapped = mc.level.getGameTime();
            }
            o.swinging = p.isSwinging();
        }
    }

    /** The pose of a creature player at this frame. */
    public static SharkPose pose(Player p, float partial) {
        SharkPose s = new SharkPose();
        CreatureFile f = CreatureFile.client();
        Creature c = p.getAttached(ModData.CREATURE);
        int stage = c == null ? 0 : c.stage();
        One o = ALL.get(p.getId());
        long now = p.level().getGameTime();
        s.body = SharkModels.body(stage, f.last());
        s.length = f.stage(stage).length();
        s.age = p.tickCount + partial;
        s.height = p.getBbHeight();
        s.yaw = p.getViewYRot(partial);
        s.red = p.hurtTime > 0 || p.deathTime > 0 ? 1.0F : 0.0F;
        s.dead = p.deathTime <= 0 ? 0.0F : Mth.clamp((p.deathTime + partial - 1.0F) / 14.0F, 0.01F, 1.0F);
        if (o != null) {
            s.swim = Mth.lerp(partial, o.swimO, o.swim);
            s.going = Mth.lerp(partial, o.goingO, o.going);
            s.bend = Mth.lerp(partial, o.bendO, o.bend);
            s.pitch = Mth.lerp(partial, o.pitchO, o.pitch);
            s.out = Mth.lerp(partial, o.dryO, o.dry);
        }
        CreatureAct act = ModData.act(p);
        s.act = act.playing(now);
        s.actAge = now - act.at() + partial;
        if (s.act == CreatureAct.NONE && o != null && now - o.snapped < CreatureAct.length(CreatureAct.BITE)) {
            s.act = CreatureAct.BITE;
            s.actAge = now - o.snapped + partial;
        }
        float grown = now - act.grownAt() + partial;
        if (grown >= 0.0F && grown < CreatureAct.GROW) {
            s.grown = grown;
            s.fromBody = SharkModels.body(act.from(), f.last());
            s.fromLength = act.from() == stage ? s.length * 0.4F : f.stage(act.from()).length();
        }
        return s;
    }
}
