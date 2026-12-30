package com.vincoli.client.render;

import com.vincoli.client.NameTags;
import com.vincoli.client.fx.HatFlight;
import com.vincoli.rule.Rules;
import com.vincoli.vincolo.Vincolo;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;

/** What is needed to draw the constraints on a player, taken once a frame. */
public final class BodyVisual {
    public static final RenderStateDataKey<BodyVisual> KEY = RenderStateDataKey.create(() -> "vincoli:corpo");

    public int mask;
    /** A time that goes on, different for each player. */
    public float time;
    /** The propeller of the beanie: it turns faster while he runs. */
    public float spin;
    /** The key of the doorman and the feelers of the snail swing with the steps. */
    public float swing;
    /** The hats are flying to their new owners: nothing on the head for now. */
    public boolean bare;

    public boolean has(Vincolo v) {
        return v.in(this.mask);
    }

    private static final class Spring {
        float swing, speed, spin, spinBefore, swingBefore;
        double x, z;
        long at;
    }

    private static final Map<Integer, Spring> SPRINGS = new HashMap<>();

    public static void reset() {
        SPRINGS.clear();
    }

    /** Once a tick for every player who has something on. */
    public static void tick(Player p) {
        Spring s = SPRINGS.computeIfAbsent(p.getId(), i -> new Spring());
        double dx = p.getX() - s.x;
        double dz = p.getZ() - s.z;
        long now = p.level().getGameTime();
        boolean fresh = now - s.at > 3 || dx * dx + dz * dz > 4.0;
        s.at = now;
        s.x = p.getX();
        s.z = p.getZ();
        float moved = fresh ? 0.0F : (float) Math.sqrt(dx * dx + dz * dz);
        s.swingBefore = s.swing;
        s.spinBefore = s.spin;
        float want = Mth.clamp(moved * 2.2F, 0.0F, 0.6F) + Mth.sin(now * 0.6F) * Mth.clamp(moved * 1.6F, 0.0F, 0.3F);
        s.speed = (s.speed + (want - s.swing) * 0.3F) * 0.75F;
        s.swing += s.speed;
        s.spin += 0.18F + moved * 3.2F + (p.onGround() ? 0.0F : 0.5F);
    }

    public static void extract(Avatar entity, AvatarRenderState state, float partial) {
        if (!(entity instanceof Player p)) {
            state.setData(KEY, null);
            return;
        }
        NameTags.extract(p, state);
        int mask = Rules.mask(p);
        if (mask == 0) {
            state.setData(KEY, null);
            return;
        }
        BodyVisual v = new BodyVisual();
        v.mask = mask;
        v.time = p.tickCount + partial + p.getId() * 37 % 200;
        v.bare = HatFlight.bare(p.getUUID());
        Spring s = SPRINGS.get(p.getId());
        if (s != null) {
            v.spin = Mth.lerp(partial, s.spinBefore, s.spin);
            v.swing = Mth.lerp(partial, s.swingBefore, s.swing);
        }
        if (v.has(Vincolo.MANI_LEGATE)) {
            // nothing in his hands
            state.rightHandItemState.clear();
            state.leftHandItemState.clear();
        }
        state.setData(KEY, v);
    }
}
