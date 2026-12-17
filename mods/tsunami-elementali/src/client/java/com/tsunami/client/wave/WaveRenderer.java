package com.tsunami.client.wave;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tsunami.Tsunami;
import com.tsunami.client.ClientGame;
import com.tsunami.element.Element;
import com.tsunami.game.WaveMath;
import com.tsunami.game.WaveState;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The tsunami drawn from the same numbers the server uses ({@link WaveMath}): the wall of the element
 * running over the village with its curling crest, the flood standing behind it, the dome buried under
 * it (seen from inside through a murky shell), the water coming in when the dome breaks, and the
 * reactor's shield. Everything is clipped to the flood's zone round the bunker; the water hugs the dome
 * instead of passing through it.
 */
public final class WaveRenderer {
    private WaveRenderer() {
    }

    /** Column spacing across the wave, and the finer one near the dome. */
    public static final float STEP = 8.0F;
    public static final float FINE = 2.0F;
    public static final float FINE_NEAR = 18.0F;
    /** Over the last blocks of the zone the wall goes down to the flood's height. */
    public static final float EDGE = 40.0F;
    /** Ticks the wall takes to rise in front of the titan. */
    public static final float GROW = 40.0F;
    /** The water stays this far out of the dome's glass (the murky shell is a little inside it). */
    public static final float HUG = 0.75F;
    /**
     * A quad of the wave that would pass this far inside the dome's glass is not drawn (its corners slid out
     * to different sides of the dome: a curtain across the room); the murky shell covers that part.
     */
    public static final float INSIDE = 0.5F;
    public static final float SHELL = 0.6F;
    public static final float SHIELD = 1.7F;
    /** Tiles of the textures, in blocks. */
    public static final float TILE_FACE = 12.0F;
    public static final float TILE_FLAT = 16.0F;

    public static final Identifier FOAM_TEX = Tsunami.id("textures/wave/foam.png");
    public static final Identifier SHIELD_TEX = Identifier.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");

    // two of each, used on alternate frames: a frame's data is never touched while it may still be drawn
    private static final Mesh[] BODY = {new Mesh(), new Mesh()};
    private static final Mesh[] FOAM = {new Mesh(), new Mesh()};
    private static final Mesh[] SHELLS = {new Mesh(), new Mesh()};
    private static final Mesh[] SHIELDS = {new Mesh(), new Mesh()};
    private static int frame;

    public static Identifier texture(Element e) {
        return Tsunami.id("textures/wave/" + e.id + ".png");
    }

    /** How the element is drawn. */
    private static RenderType bodyType(Element e) {
        return switch (e) {
            case ACQUA, ACIDO, TEMPESTA, SABBIA -> RenderTypes.entityTranslucent(texture(e));
            case LAVA, NATURA, ORO, GLITCH -> RenderTypes.entityCutout(texture(e));
            case VUOTO -> RenderTypes.endPortal();
        };
    }

    private static RenderType foamType(Element e) {
        return switch (e) {
            case LAVA, VUOTO, ORO, GLITCH -> RenderTypes.eyes(FOAM_TEX);
            default -> RenderTypes.entityTranslucent(FOAM_TEX);
        };
    }

    private static int light(Element e) {
        if (e == Element.TEMPESTA && stormFlash > 0.0F) {
            return LightCoordsUtil.pack(15, 15);
        }
        return e == Element.LAVA || e == Element.ORO || e == Element.GLITCH ? LightCoordsUtil.pack(15, 15) : LightCoordsUtil.pack(0, 15);
    }

    /** The storm's wall lights up from inside now and then (0 = dark, up to 1 at a flash). Set every frame. */
    private static float stormFlash;
    /** The glitch's wall changes colour in jumps (a new "frame" every few ticks). */
    private static int glitchFrame;

    private static void flicker(Element e, float now) {
        stormFlash = 0.0F;
        if (e == Element.TEMPESTA) {
            // a few flashes a second, each a double blink
            int slot = (int) (now / 7.0F);
            long h = slot * 0x9E3779B97F4A7C15L;
            h ^= h >>> 29;
            if ((h & 3) == 0) {
                float in = now / 7.0F - slot;
                stormFlash = in < 0.25F ? 1.0F : in < 0.4F ? 0.0F : in < 0.55F ? 0.7F : 0.0F;
            }
        }
        glitchFrame = (int) (now / 3.0F);
    }

    public static void submit(LevelRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        WaveState w = ClientGame.wave;
        Element e = ClientGame.element();
        if (level == null || e == null || !w.hasBunker() || !ClientGame.inOverworld()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float now = level.getGameTime() + partial;
        flicker(e, now);
        Vec3 cam = ctx.levelState().cameraRenderState.pos;
        PoseStack poseStack = ctx.poseStack();
        SubmitNodeCollector collector = ctx.submitNodeCollector();
        frame ^= 1;
        Mesh body = BODY[frame];
        Mesh foam = FOAM[frame];
        Mesh shell = SHELLS[frame];
        Mesh shield = SHIELDS[frame];
        body.clear();
        foam.clear();
        shell.clear();
        shield.clear();
        float lv = WaveMath.level(w, now);
        if (w.waveStart() != 0L && now >= w.waveStart() && !Float.isNaN(lv)) {
            float dx = (float) (w.cx() + 0.5 - cam.x);
            float dy = (float) (w.base() - cam.y);
            float dz = (float) (w.cz() + 0.5 - cam.z);
            body.dome(dx, dy, dz, w.domeR() - INSIDE);
            foam.dome(dx, dy, dz, w.domeR() - INSIDE);
            buildWave(w, e, now, lv, cam, body, foam);
            buildDome(w, e, now, cam, shell, shield);
        }
        boolean positionOnly = e == Element.VUOTO;
        if (!body.isEmpty()) {
            float[] data = body.array();
            int n = body.floats();
            collector.submitCustomGeometry(poseStack, bodyType(e), (pose, buffer) -> Mesh.emit(data, n, pose, buffer, positionOnly));
        }
        if (!shell.isEmpty()) {
            float[] data = shell.array();
            int n = shell.floats();
            RenderType type = e == Element.VUOTO ? RenderTypes.endPortal() : bodyType(e);
            collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> Mesh.emit(data, n, pose, buffer, positionOnly));
        }
        if (!foam.isEmpty()) {
            float[] data = foam.array();
            int n = foam.floats();
            collector.submitCustomGeometry(poseStack, foamType(e), (pose, buffer) -> Mesh.emit(data, n, pose, buffer, false));
        }
        if (!shield.isEmpty()) {
            float[] data = shield.array();
            int n = shield.floats();
            float scroll = now * 0.01F;
            collector.submitCustomGeometry(poseStack, RenderTypes.energySwirl(SHIELD_TEX, scroll % 1.0F, (scroll * 0.7F) % 1.0F),
                    (pose, buffer) -> Mesh.emit(data, n, pose, buffer, false));
        }
    }

    // ------------------------------------------------------------------ the wall and the flood

    private static float smooth(float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    /** One column of the wave across its direction. */
    private static final class Column {
        float l;
        float sMin;
        float sMax;
        float front;
        float h;
        boolean dry;
        float flatEnd;
        /** The wall's profile in this column: s and y of each point (face + curl, then back slope). */
        final float[] s = new float[WaveMath.FACE.length + WaveMath.BACK_SLOPE.length];
        final float[] y = new float[WaveMath.FACE.length + WaveMath.BACK_SLOPE.length];
    }

    private static Column column(WaveState w, float l, float cs, float cl, float now, float lv, float grow, boolean receding) {
        Column c = new Column();
        float r = WaveMath.ZONE;
        float half = (float) Math.sqrt(Math.max(0.0F, r * r - (l - cl) * (l - cl)));
        c.l = l;
        c.sMin = cs - half;
        c.sMax = cs + half;
        c.front = WaveMath.frontAt(w, l, now);
        c.dry = c.front <= c.sMin || half < 1.0F;
        float base = w.base();
        float lvRel = Math.max(0.0F, lv - base);
        if (receding) {
            c.h = 0.0F;
            c.flatEnd = Math.min(c.sMax, c.front);
            return c;
        }
        float full = WaveMath.crest(w, l, now);
        float dist = (float) Math.sqrt((c.front - cs) * (c.front - cs) + (l - cl) * (l - cl));
        float taper = smooth((r - dist) / EDGE);
        c.h = (lvRel + Math.max(0.0F, full - lvRel) * taper) * grow;
        if (full < 1.0F) {
            c.h = 0.0F;
        }
        float[][] face = WaveMath.FACE;
        float[][] back = WaveMath.BACK_SLOPE;
        int n = 0;
        for (float[] p : face) {
            c.s[n] = Mth.clamp(c.front + p[0] * c.h, c.sMin, c.sMax);
            c.y[n] = base + p[1] * c.h;
            n++;
        }
        for (float[] p : back) {
            c.s[n] = Mth.clamp(c.front + p[0] * c.h, c.sMin, c.sMax);
            c.y[n] = p[1] < 0.0F ? lv : Math.max(base + p[1] * c.h, lv);
            n++;
        }
        c.flatEnd = c.h > 0.5F ? Math.min(c.sMax, c.front + back[back.length - 1][0] * c.h) : Math.min(c.sMax, c.front);
        return c;
    }

    private static void buildWave(WaveState w, Element e, float now, float lv, Vec3 cam, Mesh body, Mesh foam) {
        double bx = w.cx() + 0.5;
        double bz = w.cz() + 0.5;
        float cs = (float) WaveMath.along(w, bx, bz);
        float cl = (float) WaveMath.across(w, bx, bz);
        boolean receding = w.recedeStart() != 0L && now >= w.recedeStart();
        float grow = smooth((now - w.waveStart()) / GROW);
        float r = WaveMath.ZONE;
        float lMin = Math.max(-WaveMath.HALF_WIDTH + 1.0F, cl - r + 0.5F);
        float lMax = Math.min(WaveMath.HALF_WIDTH - 1.0F, cl + r - 0.5F);
        Column prev = null;
        float l = lMin;
        boolean last = false;
        while (true) {
            Column c = column(w, l, cs, cl, now, lv, grow, receding);
            if (prev != null) {
                strip(w, e, prev, c, now, lv, cam, body, foam);
            }
            prev = c;
            if (last) {
                break;
            }
            l += Math.abs(l - cl) < FINE_NEAR ? FINE : STEP;
            if (l >= lMax) {
                l = lMax;
                last = true;
            }
        }
    }

    /** Where the dome's centre is across the wave. */
    private static float cl(WaveState w) {
        return (float) WaveMath.across(w, w.cx() + 0.5, w.cz() + 0.5);
    }

    /** The quads between two columns. */
    private static void strip(WaveState w, Element e, Column a, Column b, float now, float lv, Vec3 cam, Mesh body, Mesh foam) {
        if (a.dry && b.dry) {
            return;
        }
        int light = light(e);
        float base = w.base();
        // the flood behind the wall
        float aEnd = a.dry ? a.sMin : a.flatEnd;
        float bEnd = b.dry ? b.sMin : b.flatEnd;
        float length = Math.max(aEnd - a.sMin, bEnd - b.sMin);
        if (length > 0.05F) {
            // short pieces next to the dome, where the flood slides round it
            boolean near = Math.min(Math.abs(a.l - cl(w)), Math.abs(b.l - cl(w))) < w.domeR() + 3.0F;
            int k = Math.max(1, Mth.ceil(length / (near ? FINE : 10.0F)));
            for (int i = 0; i < k; i++) {
                float k0 = (float) i / k;
                float k1 = (float) (i + 1) / k;
                float sa0 = Mth.lerp(k0, a.sMin, aEnd);
                float sa1 = Mth.lerp(k1, a.sMin, aEnd);
                float sb0 = Mth.lerp(k0, b.sMin, bEnd);
                float sb1 = Mth.lerp(k1, b.sMin, bEnd);
                flatVertex(w, e, sa0, a.l, lv, now, cam, body, light);
                flatVertex(w, e, sb0, b.l, lv, now, cam, body, light);
                flatVertex(w, e, sb1, b.l, lv, now, cam, body, light);
                flatVertex(w, e, sa1, a.l, lv, now, cam, body, light);
                body.endQuad();
            }
            // the zone's edge: a wall of the element down into the ground
            if (!a.dry && !b.dry) {
                float deep = base - 24.0F;
                wallVertex(w, e, a.sMin, a.l, lv, now, cam, body, light, 0.0F, 0.6F);
                wallVertex(w, e, b.sMin, b.l, lv, now, cam, body, light, 1.0F, 0.6F);
                wallVertex(w, e, b.sMin, b.l, deep, now, cam, body, light, 1.0F, 0.2F);
                wallVertex(w, e, a.sMin, a.l, deep, now, cam, body, light, 0.0F, 0.2F);
                body.endQuad();
            }
        }
        // the wall
        if (a.dry || b.dry || Math.max(a.h, b.h) < 0.5F) {
            return;
        }
        int faceN = WaveMath.FACE.length;
        float[] va = new float[a.s.length];
        float[] vb = new float[b.s.length];
        profileV(a, faceN, va, now);
        profileV(b, faceN, vb, now);
        // face and curl: points 0..faceN-1; back slope: from the crest (point faceN) back to the flood
        for (int j = 0; j + 1 < faceN; j++) {
            wallQuad(w, e, a, b, j, j + 1, va, vb, now, cam, body, light);
            if (e != Element.NATURA && j >= 5) {
                foamQuad(w, e, a, b, j, j + 1, va, vb, cam, foam, j >= WaveMath.CREST ? 1.0F : (j - 4) / 4.0F);
            }
        }
        for (int j = faceN; j + 1 < a.s.length; j++) {
            wallQuad(w, e, a, b, j, j + 1, va, vb, now, cam, body, light);
            if (e != Element.NATURA && j < faceN + 2) {
                foamQuad(w, e, a, b, j, j + 1, va, vb, cam, foam, j == faceN ? 1.0F : 0.45F);
            }
        }
    }

    /** The texture's v along the profile: the element climbs up the face. */
    private static void profileV(Column c, int faceN, float[] v, float now) {
        float acc = 0.0F;
        v[0] = -now * 0.035F;
        for (int j = 1; j < faceN; j++) {
            float ds = c.s[j] - c.s[j - 1];
            float dy = c.y[j] - c.y[j - 1];
            acc += (float) Math.sqrt(ds * ds + dy * dy);
            v[j] = acc / TILE_FACE - now * 0.035F;
        }
        acc = 0.0F;
        v[faceN] = now * 0.01F;
        for (int j = faceN + 1; j < c.s.length; j++) {
            float ds = c.s[j] - c.s[j - 1];
            float dy = c.y[j] - c.y[j - 1];
            acc += (float) Math.sqrt(ds * ds + dy * dy);
            v[j] = acc / TILE_FACE + now * 0.01F;
        }
    }

    private static void wallQuad(WaveState w, Element e, Column a, Column b, int j0, int j1, float[] va, float[] vb, float now, Vec3 cam, Mesh m,
            int light) {
        float ua = a.l / TILE_FACE;
        float ub = b.l / TILE_FACE;
        put(w, e, m, a.s[j0], a.l, a.y[j0], ua, va[j0], colour(w, e, a.y[j0], a.h), light, cam);
        put(w, e, m, b.s[j0], b.l, b.y[j0], ub, vb[j0], colour(w, e, b.y[j0], b.h), light, cam);
        put(w, e, m, b.s[j1], b.l, b.y[j1], ub, vb[j1], colour(w, e, b.y[j1], b.h), light, cam);
        put(w, e, m, a.s[j1], a.l, a.y[j1], ua, va[j1], colour(w, e, a.y[j1], a.h), light, cam);
        m.endQuad();
    }

    private static void foamQuad(WaveState w, Element e, Column a, Column b, int j0, int j1, float[] va, float[] vb, Vec3 cam, Mesh m, float strength) {
        int colour = foamColour(e, strength);
        int light = e == Element.LAVA || e == Element.VUOTO || e == Element.ORO || e == Element.GLITCH ? LightCoordsUtil.pack(15, 15)
                : LightCoordsUtil.pack(0, 15);
        float ua = a.l / 10.0F;
        float ub = b.l / 10.0F;
        put(w, e, m, a.s[j0], a.l, a.y[j0] + 0.08F, ua, va[j0] * 1.3F, colour, light, cam);
        put(w, e, m, b.s[j0], b.l, b.y[j0] + 0.08F, ub, vb[j0] * 1.3F, colour, light, cam);
        put(w, e, m, b.s[j1], b.l, b.y[j1] + 0.08F, ub, vb[j1] * 1.3F, colour, light, cam);
        put(w, e, m, a.s[j1], a.l, a.y[j1] + 0.08F, ua, va[j1] * 1.3F, colour, light, cam);
        m.endQuad();
    }

    private static void flatVertex(WaveState w, Element e, float s, float l, float lv, float now, Vec3 cam, Mesh m, int light) {
        // a slow swell on the flood
        float y = lv + 0.18F * Mth.sin(s * 0.11F + now * 0.06F) + 0.12F * Mth.sin(l * 0.13F - now * 0.045F);
        put(w, e, m, s, l, y, l / TILE_FLAT, s / TILE_FLAT - now * 0.004F, colourAt(e, FLOOD_SHADE), light, cam);
    }

    private static void wallVertex(WaveState w, Element e, float s, float l, float y, float now, Vec3 cam, Mesh m, int light, float u, float v) {
        put(w, e, m, s, l, y, u + l / TILE_FACE, v + y / TILE_FACE, colour(w, e, y, 20.0F), light, cam);
    }

    /** A corner in the wave's frame (s along, l across, y): to the world, out of the dome, relative to the camera. */
    private static void put(WaveState w, Element e, Mesh m, float s, float l, float y, float u, float v, int argb, int light, Vec3 cam) {
        double x = w.ox() + w.dx() * s - w.dz() * l;
        double z = w.oz() + w.dz() * s + w.dx() * l;
        double cx = w.cx() + 0.5;
        double cz = w.cz() + 0.5;
        double ddx = x - cx;
        double ddy = y - w.base();
        double ddz = z - cz;
        double d2 = ddx * ddx + ddy * ddy + ddz * ddz;
        double hug = w.domeR() + HUG;
        if (ddy > -1.0 && d2 < hug * hug) {
            // the dome holds the element back: the point slides out onto its surface
            double d = Math.max(0.001, Math.sqrt(d2));
            double k = hug / d;
            if (ddy < 0.0) {
                ddy = 0.0;
            }
            x = cx + ddx * k;
            y = (float) (w.base() + ddy * k);
            z = cz + ddz * k;
        }
        m.vertex((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z), u, v, argb, light);
    }

    /**
     * The shade of the flood's flat surface (0 = deep down, 1 = the crest of the wall): a little lighter than
     * the middle of the wall, not as light as the crest (lava as a crest colour was a pale yellow sea).
     */
    private static final float FLOOD_SHADE = 0.8F;

    /** The element's colour at height y of a wall of height h: darker deep down, lighter near the crest. */
    private static int colour(WaveState w, Element e, float y, float h) {
        return colourAt(e, Mth.clamp((y - (w.base() - 4.0F)) / Math.max(4.0F, h + 4.0F), 0.0F, 1.0F));
    }

    private static int colourAt(Element e, float t) {
        float r = e.red();
        float g = e.green();
        float b = e.blue();
        float dark;
        float light;
        float alpha;
        switch (e) {
            case TEMPESTA -> {
                // grey-blue thunderclouds, lit from inside by the lightning
                r = 0.42F + 0.5F * stormFlash;
                g = 0.47F + 0.48F * stormFlash;
                b = 0.6F + 0.4F * stormFlash;
                dark = 0.5F;
                light = 0.35F;
                alpha = Mth.lerp(t, 0.95F, 0.84F);
            }
            case SABBIA -> {
                dark = 0.55F;
                light = 0.25F;
                alpha = 0.97F;
            }
            case ORO -> {
                dark = 0.5F;
                light = 0.5F;
                alpha = 1.0F;
            }
            case GLITCH -> {
                // bands of colour that jump every few ticks
                int band = (int) (t * 9.0F) + glitchFrame * 7;
                int k = Math.floorMod((band * 1103515245 + 12345) >> 9, 5);
                switch (k) {
                    case 0 -> {
                        r = 1.0F;
                        g = 0.17F;
                        b = 0.84F;
                    }
                    case 1 -> {
                        r = 0.09F;
                        g = 0.95F;
                        b = 1.0F;
                    }
                    case 2 -> {
                        r = 0.15F;
                        g = 0.15F;
                        b = 0.15F;
                    }
                    default -> {
                        r = 1.0F;
                        g = 1.0F;
                        b = 1.0F;
                    }
                }
                dark = 0.8F;
                light = 0.2F;
                alpha = 1.0F;
            }
            case ACQUA -> {
                dark = 0.42F;
                light = 0.32F;
                alpha = Mth.lerp(t, 0.9F, 0.76F);
            }
            case LAVA -> {
                dark = 0.3F;
                light = 0.4F;
                alpha = 1.0F;
            }
            case ACIDO -> {
                dark = 0.45F;
                light = 0.3F;
                alpha = Mth.lerp(t, 0.9F, 0.8F);
            }
            case NATURA -> {
                dark = 0.45F;
                light = 0.25F;
                alpha = 1.0F;
            }
            default -> {
                dark = 0.6F;
                light = 0.2F;
                alpha = 1.0F;
            }
        }
        float k = Mth.lerp(t, dark, 1.0F);
        float top = Math.max(0.0F, t - 0.7F) / 0.3F * light;
        float rr = Mth.clamp(r * k + top, 0.0F, 1.0F);
        float gg = Mth.clamp(g * k + top, 0.0F, 1.0F);
        float bb = Mth.clamp(b * k + top, 0.0F, 1.0F);
        if (e == Element.LAVA) {
            // the hottest at the crest
            gg = Mth.clamp(gg + top * 0.6F, 0.0F, 1.0F);
        }
        return ((int) (alpha * 255) << 24) | ((int) (rr * 255) << 16) | ((int) (gg * 255) << 8) | (int) (bb * 255);
    }

    private static int foamColour(Element e, float strength) {
        int a = (int) (Mth.clamp(strength, 0.0F, 1.0F) * 230);
        int rgb = switch (e) {
            case ACQUA -> 0xF4FBFF;
            case LAVA -> 0xFFE070;
            case ACIDO -> 0xE6FF9A;
            case NATURA -> 0xFFC8E8;
            case VUOTO -> 0xC890FF;
            case TEMPESTA -> stormFlash > 0.0F ? 0xFFFFFF : 0xDCE6F2;
            case SABBIA -> 0xF6E2B4;
            case ORO -> 0xFFF3B0;
            case GLITCH -> (glitchFrame & 1) == 0 ? 0xFF2BD6 : 0x16F2FF;
        };
        return (a << 24) | rgb;
    }

    // ------------------------------------------------------------------ the dome

    private static void buildDome(WaveState w, Element e, float now, Vec3 cam, Mesh shell, Mesh shield) {
        double cx = w.cx() + 0.5;
        double cz = w.cz() + 0.5;
        float base = w.base();
        float outside = WaveMath.surfaceAt(w, cx, cz, now);
        float inner = WaveMath.innerLevel(w, now);
        int light = light(e);
        int lat = 10;
        int lon = 32;
        float r = w.domeR() + SHELL;
        // the element all round the glass: a murky shell, as high as the element reaches outside
        boolean any = false;
        for (int i = 0; i < lat; i++) {
            float p0 = (float) (i * Math.PI / 2 / lat);
            float p1 = (float) ((i + 1) * Math.PI / 2 / lat);
            for (int j = 0; j < lon; j++) {
                float t0 = (float) (j * Math.PI * 2 / lon);
                float t1 = (float) ((j + 1) * Math.PI * 2 / lon);
                float[][] q = {sphere(p0, t0, r), sphere(p0, t1, r), sphere(p1, t1, r), sphere(p1, t0, r)};
                boolean under = false;
                float[] tops = new float[4];
                for (int k = 0; k < 4; k++) {
                    float top = WaveMath.surfaceAt(w, cx + q[k][0], cz + q[k][2], now);
                    tops[k] = Float.isNaN(top) ? Float.NEGATIVE_INFINITY : top;
                    if (base + q[k][1] < tops[k]) {
                        under = true;
                    }
                }
                if (!under) {
                    continue;
                }
                any = true;
                // a corner above the element comes down to it, but never below the quad's lower ring: when the
                // front covers half the dome, a corner near the top came down to the floor in the middle of
                // the room (a curtain of the element across the inside)
                float low = base + Mth.sin(p0) * r;
                for (int k = 0; k < 4; k++) {
                    float y = Math.max(low, Math.min(base + q[k][1], Math.max(base, tops[k])));
                    int argb = shellColour(e, y - base);
                    shell.vertex((float) (cx + q[k][0] - cam.x), (float) (y - cam.y), (float) (cz + q[k][2] - cam.z), (float) (t0 + (k == 1 || k == 2
                            ? t1 - t0 : 0)) * 2.0F, (base + q[k][1]) / 8.0F - now * 0.01F, argb, light);
                }
                shell.endQuad();
            }
        }
        // the element that came in through the breach
        if (!Float.isNaN(inner) && inner > base - 0.4F) {
            float h = inner - base;
            float rin = w.domeR() - 0.55F;
            float rr = (float) Math.sqrt(Math.max(0.0F, rin * rin - h * h));
            if (rr > 0.2F) {
                int argb = shellColour(e, 0.0F);
                for (int j = 0; j < lon; j++) {
                    float t0 = (float) (j * Math.PI * 2 / lon);
                    float t1 = (float) ((j + 1) * Math.PI * 2 / lon);
                    float y = inner + 0.06F * Mth.sin(now * 0.2F + j);
                    shell.vertex((float) (cx - cam.x), (float) (inner - cam.y), (float) (cz - cam.z), 0.5F, 0.5F, argb, light);
                    shell.vertex((float) (cx + Mth.cos(t0) * rr - cam.x), (float) (y - cam.y), (float) (cz + Mth.sin(t0) * rr - cam.z),
                            0.5F + Mth.cos(t0) * rr / 16.0F, 0.5F + Mth.sin(t0) * rr / 16.0F, argb, light);
                    shell.vertex((float) (cx + Mth.cos(t1) * rr - cam.x), (float) (y - cam.y), (float) (cz + Mth.sin(t1) * rr - cam.z),
                            0.5F + Mth.cos(t1) * rr / 16.0F, 0.5F + Mth.sin(t1) * rr / 16.0F, argb, light);
                    shell.vertex((float) (cx - cam.x), (float) (inner - cam.y), (float) (cz - cam.z), 0.5F, 0.5F, argb, light);
                    shell.endQuad();
                }
            }
        }
        // the reactor's shield shines where the element touches it
        if (w.has(WaveState.SHIELD) && any && w.breachStart() == 0L) {
            float rs = w.domeR() + SHIELD;
            int argb = 0x90FFFFFF;
            int full = LightCoordsUtil.pack(15, 15);
            for (int i = 0; i < lat; i++) {
                float p0 = (float) (i * Math.PI / 2 / lat);
                float p1 = (float) ((i + 1) * Math.PI / 2 / lat);
                for (int j = 0; j < lon; j++) {
                    float t0 = (float) (j * Math.PI * 2 / lon);
                    float t1 = (float) ((j + 1) * Math.PI * 2 / lon);
                    float[][] q = {sphere(p0, t0, rs), sphere(p0, t1, rs), sphere(p1, t1, rs), sphere(p1, t0, rs)};
                    for (int k = 0; k < 4; k++) {
                        shield.vertex((float) (cx + q[k][0] - cam.x), (float) (base + q[k][1] - cam.y), (float) (cz + q[k][2] - cam.z),
                                (float) j / lon * 4.0F + (k == 1 || k == 2 ? 4.0F / lon : 0.0F), (float) (i + (k >= 2 ? 1 : 0)) / lat * 2.0F, argb, full);
                    }
                    shield.endQuad();
                }
            }
        }
    }

    /** A point on a sphere: polar angle from the equator up (0 = equator, pi/2 = top), azimuth. */
    private static float[] sphere(float up, float around, float r) {
        float c = Mth.cos(up);
        return new float[] {Mth.cos(around) * c * r, Mth.sin(up) * r, Mth.sin(around) * c * r};
    }

    /**
     * The colour of the element seen through the glass: water and acid are clear enough to look into,
     * brighter near the top of the dome (the light comes from above) and darker down at the floor.
     */
    private static int shellColour(Element e, float height) {
        float mix;
        int a;
        switch (e) {
            case ACQUA -> {
                mix = 0.6F;
                a = 195;
            }
            case ACIDO -> {
                mix = 0.35F;
                a = 190;
            }
            case TEMPESTA -> {
                // dark clouds pressed on the glass, white when the lightning flashes
                int c = stormFlash > 0.0F ? 0xC8D8F0 : 0x3A4458;
                return 0xFF000000 | c;
            }
            case SABBIA -> {
                return 0xFF000000 | (height > 6.0F ? 0xB89458 : 0x8C6C3C);
            }
            case ORO -> {
                return 0xFFE0A834;
            }
            case GLITCH -> {
                // the texture shows itself: magenta and black squares, a tint that jumps
                return (glitchFrame % 3) == 0 ? 0xFF7FF9FF : 0xFFFFFFFF;
            }
            default -> {
                return 0xFF000000 | e.fogColour;
            }
        }
        float lit = 0.72F + 0.28F * Mth.clamp(height / 10.0F, 0.0F, 1.0F);
        int rgb = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            float c = Mth.lerp(mix, (e.fogColour >> shift) & 255, (e.colour >> shift) & 255) * lit;
            rgb |= Mth.clamp((int) c, 0, 255) << shift;
        }
        return (a << 24) | rgb;
    }
}
