package com.elementi.client.render;

import com.elementi.client.ClientGame;
import com.elementi.client.NameTags;
import com.elementi.data.Look;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What is needed to draw an element on a player, taken once a frame. */
public final class ElementVisual {
    public static final RenderStateDataKey<ElementVisual> KEY = RenderStateDataKey.create(() -> "elementi:elemento");

    public Element element;
    public int id;
    /** Seconds do not matter: a time that goes on, different for each player. */
    public float time;
    public boolean pain;
    public boolean peg;
    public boolean charged;
    /** How the loose pieces are blown: back while he runs, down while he jumps (radians, already limited). */
    public float back;
    public float side;
    public boolean helmet;

    /** A spring for each player: the flames and the ribbons follow late. */
    private static final class Spring {
        float back, backSpeed, side, sideSpeed;
        long at;
        double x, z;
        float yaw;
    }

    private static final Map<Integer, Spring> SPRINGS = new HashMap<>();

    public static void reset() {
        SPRINGS.clear();
    }

    /** Once a tick (from {@link com.elementi.client.fx.Auras}). */
    public static void swing(Player p) {
        Spring s = SPRINGS.computeIfAbsent(p.getId(), i -> new Spring());
        double dx = p.getX() - s.x;
        double dz = p.getZ() - s.z;
        long now = p.level().getGameTime();
        boolean fresh = now - s.at > 3 || dx * dx + dz * dz > 4.0;
        s.at = now;
        s.x = p.getX();
        s.z = p.getZ();
        float turn = Mth.wrapDegrees(p.getYRot() - s.yaw);
        s.yaw = p.getYRot();
        if (fresh) {
            return;
        }
        Vec3 ahead = Vec3.directionFromRotation(0.0F, p.yBodyRot);
        float forward = (float) (dx * ahead.x + dz * ahead.z);
        float across = (float) (dx * -ahead.z + dz * ahead.x);
        float up = (float) p.getDeltaMovement().y;
        float want = Mth.clamp(forward * 2.4F - Math.min(0.0F, up) * 0.35F, -0.5F, 1.0F);
        float wantSide = Mth.clamp(across * 2.0F + turn * 0.02F, -0.8F, 0.8F);
        s.backSpeed = (s.backSpeed + (want - s.back) * 0.25F) * 0.72F;
        s.back += s.backSpeed;
        s.sideSpeed = (s.sideSpeed + (wantSide - s.side) * 0.25F) * 0.72F;
        s.side += s.sideSpeed;
    }

    public static void extract(Avatar entity, AvatarRenderState state, float partial) {
        if (!(entity instanceof Player p)) {
            state.setData(KEY, null);
            return;
        }
        NameTags.extract(p, state);
        Element e = ClientGame.playing() && !p.isSpectator() ? ModData.element(p) : null;
        if (e == null && !ModData.look(p).peg()) {
            state.setData(KEY, null);
            return;
        }
        ElementVisual v = new ElementVisual();
        v.element = e;
        v.id = p.getId();
        v.time = p.tickCount + partial + p.getId() * 37 % 200;
        Look look = ModData.look(p);
        v.pain = look.pain();
        v.peg = look.peg();
        v.charged = look.charged();
        Spring s = SPRINGS.get(p.getId());
        if (s != null) {
            v.back = s.back + s.backSpeed * partial;
            v.side = s.side + s.sideSpeed * partial;
        }
        v.helmet = !p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty();
        state.setData(KEY, v);
    }
}
