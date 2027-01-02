package com.ascensore.client.people;

import com.ascensore.Ascensore;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A Blockbench model (.bbmodel, "bedrock" or "free" format, per-face UV) turned into ModelParts,
 * with its animations played the way Blockbench plays them (linear, step and catmullrom keyframes,
 * loops wrapping like in the editor). So what you see in Blockbench is what you get in the game,
 * and a model saved from Blockbench can simply replace the file.
 *
 * Blockbench is Y up with the model's front towards -Z; ModelParts are Y down and mirrored in X:
 * positions become (-x, -y, z) and rotations (-x, -y, z), like Blockbench's own Java export.
 *
 * A monster has two textures: 0 = the skin of the person it was, 1 = its own. Each face remembers which one it wants, and only
 * the faces of the texture in {@link #drawing} are drawn: the same tree of bones is drawn once for each texture.
 */
public final class BbModel {
    /** The texture that is being drawn now (only the render thread draws). */
    static int drawing;

    public final ModelPart root;
    /** Every bone (Blockbench group) by name. */
    public final Map<String, ModelPart> bones;
    public final Map<String, Animation> animations;

    private BbModel(ModelPart root, Map<String, ModelPart> bones, Map<String, Animation> animations) {
        this.root = root;
        this.bones = bones;
        this.animations = animations;
    }

    /** What an animation has shrunk to nothing is not drawn at all. Call after the animations, before drawing. */
    public void hideShrunk() {
        for (ModelPart p : this.bones.values()) {
            p.visible = Math.abs(p.xScale) > 0.02F && Math.abs(p.yScale) > 0.02F && Math.abs(p.zScale) > 0.02F;
        }
    }

    public ModelPart bone(String name) {
        ModelPart p = this.bones.get(name);
        if (p == null) {
            throw new IllegalStateException("Missing bone " + name);
        }
        return p;
    }

    /** A bone, or null if the model has none by that name (models can be edited in Blockbench). */
    public ModelPart find(String name) {
        return this.bones.get(name);
    }

    public Animation animation(String name) {
        Animation a = this.animations.get(name);
        if (a == null) {
            throw new IllegalStateException("Missing animation " + name);
        }
        return a;
    }

    // ------------------------------------------------------------------ loading

    public static BbModel load(ResourceManager manager, Identifier file, String... skipBones) {
        Optional<Resource> resource = manager.getResource(file);
        if (resource.isEmpty()) {
            throw new IllegalStateException("Missing model " + file);
        }
        try (Reader reader = resource.get().openAsReader()) {
            return parse(JsonParser.parseReader(reader).getAsJsonObject(), skipBones);
        } catch (Exception e) {
            Ascensore.LOG.error("Could not load model {}", file, e);
            throw new IllegalStateException("Could not load model " + file, e);
        }
    }

    private record Element(float[] from, float[] to, float[] origin, float[] rotation, float inflate, Map<String, float[]> faces, int[] textures) {
    }

    private static float[] vec(JsonObject o, String key, float... fallback) {
        if (!o.has(key) || !o.get(key).isJsonArray()) {
            return fallback;
        }
        JsonArray a = o.getAsJsonArray(key);
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = number(a.get(i));
        }
        return out;
    }

    /** Numbers can be saved as strings (or simple Molang): anything that is not a number counts as 0. */
    private static float number(JsonElement e) {
        if (e == null || e.isJsonNull()) {
            return 0.0F;
        }
        try {
            return e.getAsFloat();
        } catch (RuntimeException ex) {
            try {
                return Float.parseFloat(e.getAsString().trim());
            } catch (RuntimeException ex2) {
                return 0.0F;
            }
        }
    }

    public static BbModel parse(JsonObject json, String... skipBones) {
        JsonObject res = json.getAsJsonObject("resolution");
        float resW = res != null ? number(res.get("width")) : 16.0F;
        float resH = res != null ? number(res.get("height")) : 16.0F;
        // the size in UV units of every texture
        List<float[]> sizes = new ArrayList<>();
        if (json.has("textures")) {
            for (JsonElement t : json.getAsJsonArray("textures")) {
                JsonObject o = t.getAsJsonObject();
                sizes.add(new float[]{o.has("uv_width") ? number(o.get("uv_width")) : resW, o.has("uv_height") ? number(o.get("uv_height")) : resH});
            }
        }
        Map<String, Element> elements = new HashMap<>();
        for (JsonElement el : json.getAsJsonArray("elements")) {
            JsonObject e = el.getAsJsonObject();
            if (e.has("type") && !"cube".equals(e.get("type").getAsString())) {
                continue;
            }
            if (e.has("visibility") && !e.get("visibility").getAsBoolean()) {
                continue;
            }
            Map<String, float[]> faces = new LinkedHashMap<>();
            List<Integer> textures = new ArrayList<>();
            JsonObject f = e.getAsJsonObject("faces");
            if (f != null) {
                for (String dir : new String[]{"north", "east", "south", "west", "up", "down"}) {
                    if (!f.has(dir)) {
                        continue;
                    }
                    JsonObject face = f.getAsJsonObject(dir);
                    if (!face.has("texture") || face.get("texture").isJsonNull()) {
                        continue;
                    }
                    float[] uv = vec(face, "uv", 0, 0, 0, 0);
                    if (uv.length == 4) {
                        int t = (int) number(face.get("texture"));
                        float[] size = t >= 0 && t < sizes.size() ? sizes.get(t) : new float[]{resW, resH};
                        faces.put(dir, new float[]{uv[0] / size[0], uv[1] / size[1], uv[2] / size[0], uv[3] / size[1]});
                        textures.add(t);
                    }
                }
            }
            elements.put(e.get("uuid").getAsString(), new Element(vec(e, "from", 0, 0, 0), vec(e, "to", 0, 0, 0), vec(e, "origin", 0, 0, 0),
                    vec(e, "rotation", 0, 0, 0), e.has("inflate") ? number(e.get("inflate")) : 0.0F, faces,
                    textures.stream().mapToInt(Integer::intValue).toArray()));
        }
        Map<String, ModelPart> bones = new LinkedHashMap<>();
        Map<String, String> uuidToBone = new HashMap<>();
        Map<String, ModelPart> top = new LinkedHashMap<>();
        List<String> skip = List.of(skipBones);
        for (JsonElement n : json.getAsJsonArray("outliner")) {
            if (n.isJsonObject()) {
                JsonObject g = n.getAsJsonObject();
                if (skip.contains(g.get("name").getAsString())) {
                    continue;
                }
                top.put(g.get("name").getAsString(), group(g, null, elements, bones, uuidToBone, skip));
            }
        }
        ModelPart root = new ModelPart(List.of(), top);
        // before format 5.0 keyframes were saved with X (and Y for rotations) inverted; Blockbench flips them on load
        JsonObject meta = json.getAsJsonObject("meta");
        boolean legacy = meta != null && meta.has("format_version") && olderThan(meta.get("format_version").getAsString(), 5, 0);
        Map<String, Animation> animations = new HashMap<>();
        if (json.has("animations")) {
            for (JsonElement a : json.getAsJsonArray("animations")) {
                Animation anim = Animation.parse(a.getAsJsonObject(), uuidToBone, bones, legacy);
                animations.put(anim.name, anim);
            }
        }
        return new BbModel(root, bones, animations);
    }

    /** Is a version like "4.10" older than major.minor? */
    private static boolean olderThan(String version, int major, int minor) {
        String[] p = version.trim().split("\\.");
        try {
            int a = Integer.parseInt(p[0]);
            int b = p.length > 1 ? Integer.parseInt(p[1]) : 0;
            return a < major || a == major && b < minor;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static ModelPart group(JsonObject g, float[] parentOrigin, Map<String, Element> elements, Map<String, ModelPart> bones,
                                   Map<String, String> uuidToBone, List<String> skip) {
        String name = g.get("name").getAsString();
        float[] origin = vec(g, "origin", 0, 0, 0);
        float[] rot = vec(g, "rotation", 0, 0, 0);
        List<ModelPart.Cube> cubes = new ArrayList<>();
        Map<String, ModelPart> children = new LinkedHashMap<>();
        int n = 0;
        for (JsonElement ch : g.getAsJsonArray("children")) {
            if (ch.isJsonPrimitive()) {
                Element e = elements.get(ch.getAsString());
                if (e == null) {
                    continue;
                }
                boolean rotated = e.rotation[0] != 0.0F || e.rotation[1] != 0.0F || e.rotation[2] != 0.0F;
                if (!rotated) {
                    ModelPart.Cube c = cube(e, origin);
                    if (c != null) {
                        cubes.add(c);
                    }
                } else {
                    // a rotated cube gets its own part, pivoting round the cube's origin (like Blockbench's export)
                    ModelPart.Cube c = cube(e, e.origin);
                    if (c != null) {
                        ModelPart part = new ModelPart(List.of(c), Map.of());
                        part.setInitialPose(PartPose.offsetAndRotation(-(e.origin[0] - origin[0]), -(e.origin[1] - origin[1]), e.origin[2] - origin[2],
                                -e.rotation[0] * Mth.DEG_TO_RAD, -e.rotation[1] * Mth.DEG_TO_RAD, e.rotation[2] * Mth.DEG_TO_RAD));
                        part.resetPose();
                        children.put(name + "#cube" + n++, part);
                    }
                }
            } else if (ch.isJsonObject()) {
                JsonObject sub = ch.getAsJsonObject();
                if (skip.contains(sub.get("name").getAsString())) {
                    continue;
                }
                children.put(sub.get("name").getAsString(), group(sub, origin, elements, bones, uuidToBone, skip));
            }
        }
        ModelPart part = new ModelPart(cubes, children);
        float ox = origin[0] - (parentOrigin != null ? parentOrigin[0] : 0.0F);
        float oy = origin[1] - (parentOrigin != null ? parentOrigin[1] : 0.0F);
        float oz = origin[2] - (parentOrigin != null ? parentOrigin[2] : 0.0F);
        part.setInitialPose(PartPose.offsetAndRotation(-ox, parentOrigin != null ? -oy : 24.0F - oy, oz,
                -rot[0] * Mth.DEG_TO_RAD, -rot[1] * Mth.DEG_TO_RAD, rot[2] * Mth.DEG_TO_RAD));
        part.resetPose();
        bones.put(name, part);
        if (g.has("uuid")) {
            uuidToBone.put(g.get("uuid").getAsString(), name);
        }
        return part;
    }

    /**
     * A cube that draws its own faces. With Sodium a plain cube is redrawn from the numbers of its constructor (box UV), whatever
     * its polygons say, and every texture would be wrong; this is what the game itself does, and Sodium leaves it alone.
     */
    private static final class Faces extends ModelPart.Cube {
        private final int[] textures;

        Faces(float x, float y, float z, float width, float height, float depth, EnumSet<Direction> faces, int[] textures) {
            super(0, 0, x, y, z, width, height, depth, 0, 0, 0, false, 16.0F, 16.0F, faces);
            this.textures = textures;
        }

        @Override
        public void compile(PoseStack.Pose pose, VertexConsumer builder, int light, int overlay, int color) {
            Matrix4f matrix = pose.pose();
            Vector3f v = new Vector3f();
            for (int i = 0; i < this.polygons.length; i++) {
                if (this.textures[i] != drawing) {
                    continue;
                }
                ModelPart.Polygon polygon = this.polygons[i];
                Vector3f normal = pose.transformNormal(polygon.normal(), v);
                float nx = normal.x();
                float ny = normal.y();
                float nz = normal.z();
                for (ModelPart.Vertex p : polygon.vertices()) {
                    matrix.transformPosition(p.worldX(), p.worldY(), p.worldZ(), v);
                    builder.addVertex(v.x(), v.y(), v.z(), color, p.u(), p.v(), overlay, light, nx, ny, nz);
                }
            }
        }
    }

    /**
     * One cube, its faces with their own UV rectangles, in the space of a part whose pivot is at
     * {@code pivot} (Blockbench coordinates).
     */
    private static ModelPart.Cube cube(Element e, float[] pivot) {
        if (e.faces.isEmpty()) {
            return null;
        }
        float g = e.inflate;
        float x0 = e.from[0] - g, y0 = e.from[1] - g, z0 = e.from[2] - g;
        float x1 = e.to[0] + g, y1 = e.to[1] + g, z1 = e.to[2] + g;
        // a box-UV cube with as many faces as we need; its polygons are replaced below
        EnumSet<Direction> dirs = EnumSet.noneOf(Direction.class);
        Direction[] all = Direction.values();
        for (int i = 0; i < e.faces.size(); i++) {
            dirs.add(all[i]);
        }
        ModelPart.Cube cube = new Faces(pivot[0] - x1, pivot[1] - y1, z0 - pivot[2], x1 - x0, y1 - y0, z1 - z0, dirs, e.textures);
        int i = 0;
        for (Map.Entry<String, float[]> face : e.faces.entrySet()) {
            float[][] c = corners(face.getKey(), x0, y0, z0, x1, y1, z1);
            float[] uv = face.getValue();
            float u1 = uv[0], v1 = uv[1], u2 = uv[2], v2 = uv[3];
            // Blockbench's corner order v0..v3 has uv (u1,v1) (u2,v1) (u1,v2) (u2,v2); v0 v2 v3 v1 goes round the face
            ModelPart.Vertex[] verts = {
                    vertex(c[0], pivot, u1, v1), vertex(c[2], pivot, u1, v2), vertex(c[3], pivot, u2, v2), vertex(c[1], pivot, u2, v1)};
            float[] nrm = normal(face.getKey());
            cube.polygons[i++] = new ModelPart.Polygon(verts, new Vector3f(-nrm[0], -nrm[1], nrm[2]));
        }
        return cube;
    }

    private static ModelPart.Vertex vertex(float[] p, float[] pivot, float u, float v) {
        return new ModelPart.Vertex(pivot[0] - p[0], pivot[1] - p[1], p[2] - pivot[2], u, v);
    }

    /** The corners of a face in Blockbench's order (see its setShape / updateUV). */
    private static float[][] corners(String face, float x0, float y0, float z0, float x1, float y1, float z1) {
        return switch (face) {
            case "east" -> new float[][]{{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z1}, {x1, y0, z0}};
            case "west" -> new float[][]{{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z0}, {x0, y0, z1}};
            case "up" -> new float[][]{{x0, y1, z0}, {x1, y1, z0}, {x0, y1, z1}, {x1, y1, z1}};
            case "down" -> new float[][]{{x0, y0, z1}, {x1, y0, z1}, {x0, y0, z0}, {x1, y0, z0}};
            case "south" -> new float[][]{{x0, y1, z1}, {x1, y1, z1}, {x0, y0, z1}, {x1, y0, z1}};
            default -> new float[][]{{x1, y1, z0}, {x0, y1, z0}, {x1, y0, z0}, {x0, y0, z0}};
        };
    }

    private static float[] normal(String face) {
        return switch (face) {
            case "east" -> new float[]{1, 0, 0};
            case "west" -> new float[]{-1, 0, 0};
            case "up" -> new float[]{0, 1, 0};
            case "down" -> new float[]{0, -1, 0};
            case "south" -> new float[]{0, 0, 1};
            default -> new float[]{0, 0, -1};
        };
    }

    // ------------------------------------------------------------------ animations

    public static final class Animation {
        public final String name;
        public final boolean loop;
        public final float length;
        final List<Track> tracks = new ArrayList<>();

        private Animation(String name, boolean loop, float length) {
            this.name = name;
            this.loop = loop;
            this.length = length;
        }

        static Animation parse(JsonObject a, Map<String, String> uuidToBone, Map<String, ModelPart> bones, boolean legacy) {
            String loopMode = a.has("loop") ? a.get("loop").getAsString() : "once";
            Animation anim = new Animation(a.get("name").getAsString(), "loop".equals(loopMode), number(a.get("length")));
            JsonObject animators = a.getAsJsonObject("animators");
            if (animators == null) {
                return anim;
            }
            for (Map.Entry<String, JsonElement> en : animators.entrySet()) {
                JsonObject an = en.getValue().getAsJsonObject();
                String bone = uuidToBone.getOrDefault(en.getKey(), an.has("name") ? an.get("name").getAsString() : "");
                ModelPart part = bones.get(bone);
                if (part == null) {
                    continue;
                }
                if (!an.has("keyframes")) {
                    // the short form of the jar: one line of text for each channel
                    for (int c = 0; c < 3; c++) {
                        String line = an.has(SHORT[c]) ? an.get(SHORT[c]).getAsString() : "";
                        if (!line.isEmpty()) {
                            anim.tracks.add(new Track(part, c, keys(line, c, legacy)));
                        }
                    }
                    continue;
                }
                Map<String, List<Key>> byChannel = new HashMap<>();
                for (JsonElement k : an.getAsJsonArray("keyframes")) {
                    JsonObject kf = k.getAsJsonObject();
                    JsonArray dp = kf.getAsJsonArray("data_points");
                    if (dp == null || dp.isEmpty()) {
                        continue;
                    }
                    JsonObject p = dp.get(0).getAsJsonObject();
                    String interp = kf.has("interpolation") ? kf.get("interpolation").getAsString() : "linear";
                    String channel = kf.get("channel").getAsString();
                    float x = number(p.get("x")), y = number(p.get("y")), z = number(p.get("z"));
                    if (legacy && ("rotation".equals(channel) || "position".equals(channel))) {
                        x = -x;
                        if ("rotation".equals(channel)) {
                            y = -y;
                        }
                    }
                    byChannel.computeIfAbsent(channel, c -> new ArrayList<>()).add(new Key(number(kf.get("time")), x, y, z, interp));
                }
                for (Map.Entry<String, List<Key>> ch : byChannel.entrySet()) {
                    int channel = switch (ch.getKey()) {
                        case "rotation" -> 0;
                        case "position" -> 1;
                        case "scale" -> 2;
                        default -> -1;
                    };
                    if (channel < 0) {
                        continue;
                    }
                    List<Key> keys = ch.getValue();
                    keys.sort((x, y) -> Float.compare(x.time, y.time));
                    anim.tracks.add(new Track(part, channel, keys.toArray(new Key[0])));
                }
            }
            return anim;
        }

        float at(float time) {
            return this.loop && this.length > 0.0F ? time - Mth.floor(time / this.length) * this.length : Math.min(time, this.length);
        }

        @Nullable Track track(ModelPart part, int channel) {
            for (Track t : this.tracks) {
                if (t.part == part && t.channel == channel) {
                    return t;
                }
            }
            return null;
        }

        /**
         * Adds this animation at {@code time} seconds, times {@code weight}, to the parts (call after
         * they were reset). Rotation in degrees and position in px, both converted from Blockbench.
         */
        public void apply(float time, float weight) {
            if (weight <= 0.0F) {
                return;
            }
            float t = this.at(time);
            float[] out = new float[3];
            for (Track tr : this.tracks) {
                tr.sample(t, this.loop, out);
                ModelPart p = tr.part;
                switch (tr.channel) {
                    case 0 -> {
                        p.xRot -= out[0] * Mth.DEG_TO_RAD * weight;
                        p.yRot -= out[1] * Mth.DEG_TO_RAD * weight;
                        p.zRot += out[2] * Mth.DEG_TO_RAD * weight;
                    }
                    case 1 -> {
                        p.x -= out[0] * weight;
                        p.y -= out[1] * weight;
                        p.z += out[2] * weight;
                    }
                    default -> {
                        p.xScale *= Mth.lerp(weight, 1.0F, out[0]);
                        p.yScale *= Mth.lerp(weight, 1.0F, out[1]);
                        p.zScale *= Mth.lerp(weight, 1.0F, out[2]);
                    }
                }
            }
        }
    }

    private static final String[] SHORT = {"r", "p", "s"};

    /**
     * Halfway between two animations ({@code k} = 0: only the first, 1: only the second). Each bone turns by the shortest way: the same pose can be written with a whole
     * turn more in one of the two, and a plain average would make it spin.
     */
    public static void mix(Animation a, float ta, Animation b, float tb, float k) {
        if (k <= 0.0F) {
            a.apply(ta, 1.0F);
            return;
        }
        if (k >= 1.0F) {
            b.apply(tb, 1.0F);
            return;
        }
        float[] from = new float[3];
        float[] to = new float[3];
        for (Track tr : a.tracks) {
            tr.sample(a.at(ta), a.loop, from);
            Track other = b.track(tr.part, tr.channel);
            rest(tr.channel, to);
            if (other != null) {
                other.sample(b.at(tb), b.loop, to);
            }
            put(tr.part, tr.channel, from, to, k);
        }
        for (Track tr : b.tracks) {
            if (a.track(tr.part, tr.channel) == null) {
                rest(tr.channel, from);
                tr.sample(b.at(tb), b.loop, to);
                put(tr.part, tr.channel, from, to, k);
            }
        }
    }

    private static void rest(int channel, float[] v) {
        v[0] = v[1] = v[2] = channel == 2 ? 1.0F : 0.0F;
    }

    private static void put(ModelPart p, int channel, float[] from, float[] to, float k) {
        if (channel == 0) {
            p.xRot -= (from[0] + Mth.wrapDegrees(to[0] - from[0]) * k) * Mth.DEG_TO_RAD;
            p.yRot -= (from[1] + Mth.wrapDegrees(to[1] - from[1]) * k) * Mth.DEG_TO_RAD;
            p.zRot += (from[2] + Mth.wrapDegrees(to[2] - from[2]) * k) * Mth.DEG_TO_RAD;
        } else if (channel == 1) {
            p.x -= Mth.lerp(k, from[0], to[0]);
            p.y -= Mth.lerp(k, from[1], to[1]);
            p.z += Mth.lerp(k, from[2], to[2]);
        } else {
            p.xScale *= Mth.lerp(k, from[0], to[0]);
            p.yScale *= Mth.lerp(k, from[1], to[1]);
            p.zScale *= Mth.lerp(k, from[2], to[2]);
        }
    }

    /** {@code "time x y z mode;time x y z mode..."}, in order of time; the mode is the first letter of Blockbench's word. */
    private static Key[] keys(String line, int channel, boolean legacy) {
        String[] all = line.split(";");
        Key[] out = new Key[all.length];
        for (int i = 0; i < all.length; i++) {
            String[] w = all[i].split(" ");
            float x = Float.parseFloat(w[1]);
            float y = Float.parseFloat(w[2]);
            if (legacy && channel < 2) {
                x = -x;
                if (channel == 0) {
                    y = -y;
                }
            }
            String mode = switch (w[4]) {
                case "c" -> "catmullrom";
                case "s" -> "step";
                case "b" -> "bezier";
                default -> "linear";
            };
            out[i] = new Key(Float.parseFloat(w[0]), x, y, Float.parseFloat(w[3]), mode);
        }
        return out;
    }

    record Key(float time, float x, float y, float z, String interpolation) {
    }

    record Track(ModelPart part, int channel, Key[] keys) {
        /** Blockbench's BoneAnimator.interpolate + Keyframe.getLerp / getCatmullromLerp. */
        void sample(float time, boolean loop, float[] out) {
            Key[] k = this.keys;
            int before = -1, after = -1;
            for (int i = 0; i < k.length; i++) {
                if (k[i].time < time && (before < 0 || k[i].time > k[before].time)) {
                    before = i;
                }
                if (k[i].time >= time && (after < 0 || k[i].time < k[after].time)) {
                    after = i;
                }
            }
            float eps = 1.0F / 1200.0F;
            if (before >= 0 && Math.abs(k[before].time - time) < eps) {
                set(out, k[before]);
                return;
            }
            if (after >= 0 && Math.abs(k[after].time - time) < eps) {
                set(out, k[after]);
                return;
            }
            if (before < 0 || after < 0) {
                set(out, k[before < 0 ? after : before]);
                return;
            }
            Key b = k[before], a = k[after];
            float alpha = (time - b.time) / (a.time - b.time);
            if ("step".equals(b.interpolation)) {
                set(out, b);
                return;
            }
            if (!"catmullrom".equals(b.interpolation) && !"catmullrom".equals(a.interpolation)) {
                out[0] = Mth.lerp(alpha, b.x, a.x);
                out[1] = Mth.lerp(alpha, b.y, a.y);
                out[2] = Mth.lerp(alpha, b.z, a.z);
                return;
            }
            int bp = before - 1 >= 0 ? before - 1 : -1;
            int ap = before + 2 < k.length ? before + 2 : -1;
            if (loop && k.length >= 3) {
                if (bp < 0) {
                    bp = k.length - 2;
                }
                if (ap < 0) {
                    ap = 1;
                }
            }
            // THREE.SplineCurve over (before_plus, before, after, after_plus), at this segment's parameter
            Key[] pts = new Key[4];
            int n = 0;
            if (bp >= 0) {
                pts[n++] = k[bp];
            }
            pts[n++] = b;
            pts[n++] = a;
            if (ap >= 0) {
                pts[n++] = k[ap];
            }
            float u = (alpha + (bp >= 0 ? 1 : 0)) / (n - 1);
            float p = (n - 1) * u;
            int i = Mth.floor(p);
            float w = p - i;
            if (i > n - 2) {
                i = n - 2;
                w = 1.0F;
            }
            Key q0 = pts[i > 0 ? i - 1 : i], q1 = pts[i], q2 = pts[Math.min(i + 1, n - 1)], q3 = pts[Math.min(i + 2, n - 1)];
            out[0] = cr(w, q0.x, q1.x, q2.x, q3.x);
            out[1] = cr(w, q0.y, q1.y, q2.y, q3.y);
            out[2] = cr(w, q0.z, q1.z, q2.z, q3.z);
        }

        private static void set(float[] out, Key k) {
            out[0] = k.x;
            out[1] = k.y;
            out[2] = k.z;
        }

        private static float cr(float t, float p0, float p1, float p2, float p3) {
            float v0 = (p2 - p0) * 0.5F;
            float v1 = (p3 - p1) * 0.5F;
            float t2 = t * t, t3 = t2 * t;
            return (2 * p1 - 2 * p2 + v0 + v1) * t3 + (-3 * p1 + 3 * p2 - 2 * v0 - v1) * t2 + v0 * t + p1;
        }
    }
}
