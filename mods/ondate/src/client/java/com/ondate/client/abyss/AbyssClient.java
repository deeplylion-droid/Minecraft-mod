package com.ondate.client.abyss;

import com.ondate.abyss.Abyss;
import com.ondate.abyss.AbyssPhase;
import com.ondate.abyss.Repairs;
import com.ondate.net.Net;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FluidState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The dive as this client knows it: the last state from the server, with the depth going on smoothly in between, the cracks
 * and the holes; and what the sea looks like at that depth (its light, its fog, how far the walls of the trench have run).
 */
public final class AbyssClient {
    private AbyssClient() {
    }

    /** Blocks of rock that run past the windows from one stop to the next. */
    static final float SCROLL = 150.0F;

    private static Net.@Nullable AbyssState state;
    /** Client game time when the state arrived. */
    private static long at;
    /** When the last phase began (client game time), and the depth shown then. */
    private static long phaseAt;
    private static AbyssPhase lastPhase = AbyssPhase.IDLE;

    /** A crack, as it is and as it is drawn (it catches up in a few ticks). */
    public static final class Crack {
        public float progress;
        public float shown;
        public float shownO;
        /** Ticks since the last time it got worse in a jump (a blow, a new stage). */
        public int shock = 100;
    }

    public record Hole(BlockPos pos, Direction into, long since) {
    }

    public static final Map<BlockPos, Crack> CRACKS = new HashMap<>();
    public static final List<Hole> HOLES = new ArrayList<>();

    public static void receive(Net.AbyssState s) {
        Minecraft mc = Minecraft.getInstance();
        state = s;
        at = mc.level == null ? 0L : mc.level.getGameTime();
        AbyssPhase p = AbyssPhase.byId(s.phase());
        if (p != lastPhase) {
            lastPhase = p;
            phaseAt = at;
        }
        if (!p.under()) {
            CRACKS.clear();
            HOLES.clear();
            Repairs.CLIENT.clear();
        }
    }

    public static void receive(Net.Cracks s) {
        Set<BlockPos> now = new HashSet<>();
        for (int i = 0; i + 1 < s.cracks().size(); i += 2) {
            BlockPos pos = BlockPos.of(s.cracks().get(i));
            float progress = s.cracks().get(i + 1) / 255.0F;
            Crack c = CRACKS.computeIfAbsent(pos, x -> new Crack());
            if (Abyss.stage(progress) > Abyss.stage(c.progress) || progress > c.progress + 0.12F) {
                c.shock = 0;
            }
            c.progress = progress;
            now.add(pos);
        }
        CRACKS.keySet().retainAll(now);
        Repairs.CLIENT.addAll(now);
        Repairs.CLIENT.retainAll(now);
        Minecraft mc = Minecraft.getInstance();
        long time = mc.level == null ? 0L : mc.level.getGameTime();
        Map<BlockPos, Hole> before = new HashMap<>();
        for (Hole h : HOLES) {
            before.put(h.pos(), h);
        }
        HOLES.clear();
        for (int i = 0; i + 1 < s.holes().size(); i += 2) {
            BlockPos pos = BlockPos.of(s.holes().get(i));
            Hole old = before.get(pos);
            HOLES.add(new Hole(pos, Direction.from3DDataValue((int) (long) s.holes().get(i + 1)), old == null ? time : old.since()));
        }
    }

    public static void clear() {
        state = null;
        lastPhase = AbyssPhase.IDLE;
        CRACKS.clear();
        HOLES.clear();
        Repairs.CLIENT.clear();
        AbyssSounds.stop();
        SonarRings.clear();
        Curtain.clear();
    }

    public static void sonar(Net.Sonar s) {
        SonarRings.add(s);
    }

    /** Everything of the dive that is drawn in the world. */
    public static void submit(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context) {
        Scenery.submit(context);
        HullView.submit(context);
        SonarRings.submit(context);
    }

    public static void tick() {
        AbyssHud.tick();
        AbyssSounds.tick();
        for (Crack c : CRACKS.values()) {
            c.shownO = c.shown;
            c.shown += (c.progress - c.shown) * 0.35F;
            c.shock++;
        }
    }

    public static Net.@Nullable AbyssState state() {
        return state;
    }

    public static AbyssPhase phase() {
        return state == null ? AbyssPhase.IDLE : AbyssPhase.byId(state.phase());
    }

    /** A dive is going on (or being prepared). */
    public static boolean running() {
        return phase().running();
    }

    /** This client is in the sea of the abyss. */
    public static boolean inSea() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == Abyss.DIMENSION;
    }

    public static boolean paused() {
        return state != null && state.paused();
    }

    private static float passed(float partial) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null || paused() ? 0.0F : Math.max(0.0F, mc.level.getGameTime() - at + partial);
    }

    /** Ticks since the phase in course began. */
    public static float phaseAge(float partial) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0.0F : mc.level.getGameTime() - phaseAt + partial;
    }

    /** Ticks left of the countdown in course. */
    public static float remaining(float partial) {
        return state == null ? 0.0F : Math.max(0.0F, state.left() - passed(partial));
    }

    /** Ticks of air left. */
    public static float air(float partial) {
        if (state == null) {
            return 0.0F;
        }
        return state.leaking() ? Math.max(0.0F, state.air() - passed(partial)) : state.air();
    }

    /** How far the dive from a stop to the next is, 0 to 1 (1 when it stands still). */
    private static float gone(float partial) {
        if (state == null || state.total() <= 0) {
            return 1.0F;
        }
        if (phase() == AbyssPhase.DEFEAT) {
            // everything stops where it was
            return Mth.clamp(state.elapsed() / (float) state.total(), 0.0F, 1.0F);
        }
        return phase() != AbyssPhase.DIVE ? 1.0F : Mth.clamp((state.elapsed() + passed(partial)) / state.total(), 0.0F, 1.0F);
    }

    private static float ease(float t) {
        return t * t * (3.0F - 2.0F * t);
    }

    /** Metres. */
    public static float depth(float partial) {
        if (state == null || !phase().deep()) {
            return 0.0F;
        }
        return (float) Mth.lerp(ease(gone(partial)), state.from(), state.to());
    }

    /** Blocks the walls of the trench have run up since the surface. */
    static float scroll(float partial) {
        if (state == null || !phase().deep()) {
            return 0.0F;
        }
        return SCROLL * (state.stop() + ease(gone(partial)));
    }

    /** Blocks a tick the house goes down now (as the windows show it). */
    static float speed() {
        if (state == null || phase() != AbyssPhase.DIVE || paused() || state.total() <= 0) {
            return 0.0F;
        }
        float t = gone(0.0F);
        return SCROLL * 6.0F * t * (1.0F - t) / state.total();
    }

    /** The last dive, near its end: the bottom is there, no more walls. */
    static float landing(float partial) {
        if (state == null || !phase().deep() || state.stop() != state.names().size() - 1) {
            return 0.0F;
        }
        return phase() == AbyssPhase.VICTORY ? 1.0F : Mth.clamp((gone(partial) - 0.48F) / 0.06F, 0.0F, 1.0F);
    }

    /**
     * The mud of the bottom: in the last dive it comes up like a cloud and hides everything (the valley is built behind it),
     * and it settles when the house has landed.
     */
    static float mud(float partial) {
        if (state == null || !phase().deep() || state.stop() != state.names().size() - 1) {
            return 0.0F;
        }
        float t = phase() == AbyssPhase.VICTORY ? 1.0F - (phaseAge(partial) - 12.0F) / 80.0F : (gone(partial) - 0.28F) / 0.18F;
        t = Mth.clamp(t, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    // ------------------------------------------------------------------ the look of the sea

    /** How bright the water is by itself: 1 at the surface, 0 where only the lamps are left. */
    static float daylight(float partial) {
        if (state == null) {
            return 0.0F;
        }
        float k = Mth.clamp(1.0F - depth(partial) / Math.max(1, state.dark()), 0.0F, 1.0F);
        // still a little blue just above the depth of the dark, then nothing
        return (float) Math.pow(k, 0.7);
    }

    /** The end: a cold glow over the bottom, so everybody sees where they are. */
    static float glow(float partial) {
        return phase() == AbyssPhase.VICTORY ? Mth.clamp(phaseAge(partial) / 70.0F, 0.0F, 1.0F) : 0.0F;
    }

    /** The light everything has without a lamp. */
    public static Vector3f ambient(float partial) {
        float d = daylight(partial);
        float hue = Mth.clamp(depth(partial) / 300.0F, 0.0F, 1.0F);
        float g = glow(partial);
        // never exactly nothing: the lightmap divides by it
        return new Vector3f(0.004F + d * Mth.lerp(hue, 0.86F, 0.30F) + 0.15F * g, 0.005F + d * Mth.lerp(hue, 1.0F, 0.62F) + 0.23F * g,
                0.008F + d + 0.33F * g);
    }

    /** How much of the light of the house is lost with every block of water, on what swims. */
    private static final float FADE = 0.42F;

    /**
     * The light on a creature around the house: the lamps inside, seen from where it is. With no lamps in the house nothing
     * changes (then it is really dark).
     */
    public static int lit(net.minecraft.world.entity.Entity e, float partial, int light) {
        Net.AbyssState s = state;
        if (s == null || !phase().deep() || !inSea() || !(e instanceof net.minecraft.world.entity.LivingEntity) || e instanceof net.minecraft.world.entity.player.Player) {
            return light;
        }
        net.minecraft.world.phys.Vec3 at = e.getPosition(partial).add(0.0, e.getBbHeight() * 0.5, 0.0);
        double x0 = s.origin().getX() + 0.5;
        double y0 = s.origin().getY() + 1.5;
        double z0 = s.origin().getZ() + 0.5;
        double nx = Mth.clamp(at.x, x0, x0 + s.width() - 1);
        double ny = Mth.clamp(at.y, y0, y0 + s.height() - 2);
        double nz = Mth.clamp(at.z, z0, z0 + s.width() - 1);
        double cx = x0 + (s.width() - 1) * 0.5;
        double cz = z0 + (s.width() - 1) * 0.5;
        float best = net.minecraft.util.LightCoordsUtil.block(light);
        for (int i = 0; i <= 4; i++) {
            double k = i * 0.25;
            double x = Mth.lerp(k, nx, cx);
            double y = Mth.lerp(k, ny, y0 + 1.0);
            double z = Mth.lerp(k, nz, cz);
            int lamp = Minecraft.getInstance().level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, BlockPos.containing(x, y, z));
            double far = Math.sqrt((x - at.x) * (x - at.x) + (y - at.y) * (y - at.y) + (z - at.z) * (z - at.z)) - e.getBbWidth() * 0.5;
            if (lamp > 0) {
                // at the glass it is lit as if it were in the room, and more: it is what everybody must see coming
                best = Math.max(best, Math.min(15.0F, lamp * 1.2F + 4.0F) - FADE * (float) Math.max(0.0, far));
            }
        }
        return net.minecraft.util.LightCoordsUtil.withBlock(light, Mth.clamp(Math.round(best), 0, 15));
    }

    /** The colour of the water far away. */
    public static Vector3f fog(float partial) {
        float d = daylight(partial);
        float hue = Mth.clamp(depth(partial) / 300.0F, 0.0F, 1.0F);
        float g = glow(partial);
        float m = mud(partial);
        return new Vector3f(0.001F + d * Mth.lerp(hue, 0.13F, 0.035F) + 0.012F * g + 0.018F * m, 0.004F + d * Mth.lerp(hue, 0.70F, 0.27F) + 0.040F * g + 0.024F * m,
                0.010F + d * Mth.lerp(hue, 0.86F, 0.55F) + 0.075F * g + 0.020F * m);
    }

    /** Where the water begins to hide things. */
    public static float fogStart(float partial) {
        return Mth.lerp(mud(partial), Mth.lerp(Mth.clamp(depth(partial) / 900.0F, 0.0F, 1.0F), 6.0F, 0.0F), 0.5F);
    }

    /** How far one sees. */
    public static float fogEnd(float partial) {
        float d = depth(partial);
        float end = d < 200.0F ? Mth.lerp(d / 200.0F, 104.0F, 70.0F) : Mth.lerp(Mth.clamp((d - 200.0F) / 900.0F, 0.0F, 1.0F), 70.0F, 46.0F);
        return Mth.lerp(mud(partial), end + 26.0F * glow(partial), 9.0F);
    }

    /**
     * The still water of the sea is not drawn: seen from the house it would be a blue veil on every pane. What came into the
     * house is (it has a surface: air above, or it is not a whole block).
     */
    public static boolean hidden(net.minecraft.client.renderer.block.BlockAndTintGetter level, BlockPos pos, FluidState fluid) {
        return fluid.isSource() && fluid.is(FluidTags.WATER) && inSea() && !level.getBlockState(pos.above()).isAir();
    }
}
