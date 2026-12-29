package com.catena.client.rope;

import com.catena.client.ClientGame;
import com.catena.client.render.FirstPersonWrist;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Where the ring of every shackle is this frame: from the drawn model when there is one, else about where it would be. */
public final class Wrists {
    private Wrists() {
    }

    private record Spot(Vec3 pos, long frame) {
    }

    private static final Map<Integer, Spot> LEFT = new HashMap<>();
    private static final Map<Integer, Spot> RIGHT = new HashMap<>();
    private static long frame;

    public static void put(int entity, HumanoidArm arm, Vec3 pos) {
        (arm == HumanoidArm.LEFT ? LEFT : RIGHT).put(entity, new Spot(pos, frame));
    }

    static void nextFrame() {
        frame++;
        if (LEFT.size() > 256 || RIGHT.size() > 256) {
            LEFT.clear();
            RIGHT.clear();
        }
    }

    public static void reset() {
        LEFT.clear();
        RIGHT.clear();
    }

    /** The wrist this chain is on: the off hand's, or the other one for the second chain (the middle of a chain of three). */
    public static HumanoidArm arm(Player p, ClientGame.Link link) {
        List<ClientGame.Link> mine = ClientGame.of(p);
        boolean second = mine.size() > 1 && mine.indexOf(link) == 1;
        return second ? p.getMainArm() : p.getMainArm().getOpposite();
    }

    public static Vec3 of(Minecraft mc, Player p, HumanoidArm arm, float partial, CameraRenderState camera) {
        if (p == mc.player && mc.getCameraEntity() == p && mc.options.getCameraType().isFirstPerson()) {
            return FirstPersonWrist.ring(mc, mc.player, arm, partial, camera);
        }
        Vec3 drawn = fresh(arm == HumanoidArm.LEFT ? LEFT : RIGHT, p.getId());
        return drawn != null ? drawn : guess(p, arm, partial);
    }

    private static @Nullable Vec3 fresh(Map<Integer, Spot> spots, int id) {
        Spot s = spots.get(id);
        return s != null && s.frame >= frame - 1 ? s.pos : null;
    }

    /** The hand hanging at the side. */
    public static Vec3 guess(Player p, HumanoidArm arm, float partial) {
        float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
        double side = (arm == HumanoidArm.RIGHT ? -1.0 : 1.0) * 0.58 * p.getScale();
        return p.getPosition(partial).add(Mth.cos(yaw) * side, (p.isCrouching() ? 0.62 : 0.86) * p.getScale(), Mth.sin(yaw) * side);
    }
}
