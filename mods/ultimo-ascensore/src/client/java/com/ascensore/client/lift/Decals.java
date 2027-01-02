package com.ascensore.client.lift;

import com.ascensore.Ascensore;
import com.ascensore.lift.Layout;
import com.ascensore.lift.LiftState;
import com.ascensore.lift.Phase;
import com.ascensore.world.Theme;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** What was left on the walls and on the floor of a corridor: blood, hands, scratches, words. From the seed of the floor, so everybody sees the same. */
final class Decals {
    private Decals() {
    }

    private static final RenderType BLOOD = RenderTypes.entityTranslucent(Ascensore.id("textures/lift/sangue.png"));
    private static final RenderType WORDS = RenderTypes.entityTranslucent(Ascensore.id("textures/lift/scritte.png"));
    private static final int LINES = 8;

    /** side: 0 floor, 1 the wall at +x, 2 the wall at -x. */
    private record Mark(int side, double a, double z, double y, double w, double h, boolean words, int i, boolean flip) {
    }

    private static long seed = Long.MIN_VALUE;
    private static List<Mark> marks = List.of();

    private static List<Mark> of(LiftState s) {
        if (s.seed() != seed) {
            seed = s.seed();
            marks = make(s);
        }
        return marks;
    }

    private static List<Mark> make(LiftState s) {
        List<Mark> out = new ArrayList<>();
        Theme theme = Theme.of(s.theme());
        if (theme == Theme.HALL) {
            return out;
        }
        RandomSource r = RandomSource.create(s.seed() * 31L + 17L);
        double p = s.floors() <= 2 ? 1.0 : Math.min(1.0, (s.floors() - s.floor()) / (double) (s.floors() - 2));
        // the first two floors are clean; then there is always something on the floor near the doors, and more and more of it
        int n = p < 0.03 ? 0 : (int) Math.round(3.0 + r.nextDouble() * 3.0 + p * 9.0);
        for (int i = 0; i < n; i++) {
            double z = i < 2 ? 2.6 + r.nextDouble() * 9.0 : 3.0 + r.nextDouble() * 30.0;
            if (i == 0 || r.nextInt(5) < 2) {
                // the floor: a puddle, or something dragged away
                boolean drag = r.nextBoolean();
                double x = Layout.MID + (r.nextDouble() - 0.5) * 4.0;
                int pick = drag ? 8 + r.nextInt(3) : r.nextInt(3) == 0 ? r.nextInt(3) : 11 + r.nextInt(2);
                double size = drag ? 2.0 : 1.4 + r.nextDouble() * 1.0;
                int pieces = drag ? 1 + r.nextInt(3) : 1;
                for (int k = 0; k < pieces; k++) {
                    out.add(new Mark(0, x, z + k * size, 0.0, size, size, false, drag ? 8 + r.nextInt(3) : pick, r.nextBoolean()));
                }
            } else {
                int side = 1 + r.nextInt(2);
                if (Math.abs((z - Layout.SIDE_FIRST + 600.0) % Layout.SIDE_STEP - 0.5) < 1.9 || (z - Layout.SIDE_FIRST + 600.0) % Layout.SIDE_STEP > Layout.SIDE_STEP - 1.4) {
                    // not across a door
                    z += 2.6;
                }
                int pick = new int[]{0, 1, 2, 3, 4, 5, 6, 7, 6, 13, 14, 15}[r.nextInt(12)];
                double size = pick == 6 || pick == 7 ? 1.3 : 1.6 + r.nextDouble() * 0.7;
                out.add(new Mark(side, 0.0, z, 0.35 + r.nextDouble() * 1.2, size, size, false, pick, r.nextBoolean()));
            }
        }
        if (r.nextDouble() < 0.10 + 0.30 * p) {
            double z = Layout.SIDE_FIRST + 3.5 + Layout.SIDE_STEP * r.nextInt(3);
            out.add(new Mark(1 + r.nextInt(2), 0.0, z, 1.35, 4.6, 0.575, true, r.nextInt(LINES), false));
        }
        return out;
    }

    static void submit(SubmitNodeCollector out, PoseStack ps, ClientLevel level, Vec3 cam) {
        LiftState s = ClientLift.state();
        // only when that corridor is there: not while its blocks are being changed
        boolean there = s.what() == Phase.FLOOR || s.what() == Phase.SHUT || s.what() == Phase.LOST || s.what() == Phase.TRAVEL && s.length() > 0 && ClientLift.age(0.0F) > s.length() - 30.0F;
        if (!there) {
            return;
        }
        for (Mark m : of(s)) {
            double e = 0.014 + 0.0007 * (m.i % 5) + 0.0004 * (Math.floorMod((int) (m.z * 10.0), 7));
            double x = m.side == 0 ? m.a : m.side == 1 ? Layout.HALL_HALF + 1.0 - e : -Layout.HALL_HALF + e;
            double y = Layout.FLOOR + (m.side == 0 ? e : m.y);
            int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(m.side == 0 ? x : x + (m.side == 1 ? -0.3 : 0.3), y + 0.3, m.z));
            float u0;
            float u1;
            float v0;
            float v1;
            if (m.words) {
                u0 = 0.0F;
                u1 = 1.0F;
                v0 = m.i * 24 / 192.0F;
                v1 = (m.i + 1) * 24 / 192.0F;
            } else {
                u0 = m.i % 4 / 4.0F;
                u1 = u0 + 0.25F;
                v0 = m.i / 4 / 4.0F;
                v1 = v0 + 0.25F;
            }
            if (m.flip) {
                float t = u0;
                u0 = u1;
                u1 = t;
            }
            float a0 = u0;
            float a1 = u1;
            out.submitCustomGeometry(ps, m.words ? WORDS : BLOOD, (pose, b) -> {
                double w = m.w / 2.0;
                double z = m.z;
                if (m.side == 0) {
                    Quads.quad(pose, b, x - w, y, z - w, x - w, y, z + w, x + w, y, z + w, x + w, y, z - w, a0, v0, a1, v1, 0.0F, 1.0F, 0.0F, light, Quads.WHITE);
                } else if (m.side == 1) {
                    // seen from the middle, its left side is at the far end: z grows to the left
                    Quads.quad(pose, b, x, y + m.h, z - w, x, y, z - w, x, y, z + w, x, y + m.h, z + w, a0, v0, a1, v1, -1.0F, 0.0F, 0.0F, light, Quads.WHITE);
                } else {
                    Quads.quad(pose, b, x, y + m.h, z + w, x, y, z + w, x, y, z - w, x, y + m.h, z - w, a0, v0, a1, v1, 1.0F, 0.0F, 0.0F, light, Quads.WHITE);
                }
            });
        }
    }
}
