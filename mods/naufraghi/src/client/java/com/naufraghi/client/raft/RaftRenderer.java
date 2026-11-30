package com.naufraghi.client.raft;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.naufraghi.Naufraghi;
import com.naufraghi.entity.Raft;
import com.naufraghi.item.ModItems;
import com.naufraghi.raft.RaftAim;
import net.minecraft.client.Minecraft;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * The raft, tile by tile: four logs side by side lashed with two rope bands, or the same logs covered
 * with planks. Faces between neighbouring tiles are not drawn (nothing shows through, nothing
 * flickers); damaged tiles show cracks and bite marks. Holding bound logs shows where the next tile goes.
 */
public class RaftRenderer extends EntityRenderer<Raft, RaftRenderer.State> {
    private static final Identifier TEX = Naufraghi.id("textures/entity/raft.png");
    private static final float T = 64.0F;

    public static class State extends EntityRenderState {
        public final List<int[]> tiles = new ArrayList<>(); // x, z, type, hp, light
        public float time;
        public boolean ghost;
        public int gx;
        public int gz;
        public int ghostLight;
    }

    public RaftRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Raft raft, float partialTicks) {
        return raft.worldBounds().inflate(1.0, 0.5, 1.0);
    }

    @Override
    public boolean affectedByCulling(Raft raft) {
        return true;
    }

    @Override
    public void extractRenderState(Raft raft, State s, float partial) {
        super.extractRenderState(raft, s, partial);
        s.time = raft.level().getGameTime() + partial;
        s.tiles.clear();
        double x = Mth.lerp(partial, raft.xo, raft.getX());
        double y = Mth.lerp(partial, raft.yo, raft.getY());
        double z = Mth.lerp(partial, raft.zo, raft.getZ());
        for (var e : raft.tiles().entrySet()) {
            int tx = Raft.kx(e.getKey());
            int tz = Raft.kz(e.getKey());
            int light = LightCoordsUtil.getLightCoords(raft.level(), BlockPos.containing(x + tx, y + 0.4, z + tz));
            s.tiles.add(new int[]{tx, tz, e.getValue()[0], e.getValue()[1], light});
        }
        s.ghost = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && (mc.player.getMainHandItem().is(ModItems.BOUND_LOGS) || mc.player.getOffhandItem().is(ModItems.BOUND_LOGS))) {
            RaftAim.Aim aim = RaftAim.aim(mc.player, 5.0, false);
            if (aim != null && aim.raft() == raft) {
                s.ghost = true;
                s.gx = aim.x();
                s.gz = aim.z();
                s.ghostLight = LightCoordsUtil.getLightCoords(raft.level(), BlockPos.containing(x + s.gx, y + 0.4, z + s.gz));
            }
        }
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // a gentle bob on the waves (the deck you stand on stays put: it is only a few hundredths of a block)
        poseStack.translate(0.0F, Mth.sin(s.time * 0.09F) * 0.012F, 0.0F);
        java.util.Set<Long> has = new java.util.HashSet<>();
        for (int[] t : s.tiles) {
            has.add(pack(t[0], t[1]));
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEX), (pose, buffer) -> {
            for (int[] t : s.tiles) {
                Tile tile = new Tile(buffer, pose, t[0], t[1], t[4], 0xFFFFFFFF);
                tile.draw(t[2], t[3], has.contains(pack(t[0] - 1, t[1])), has.contains(pack(t[0] + 1, t[1])),
                        has.contains(pack(t[0], t[1] - 1)), has.contains(pack(t[0], t[1] + 1)));
            }
        });
        if (s.ghost) {
            int alpha = (int) (110 + 60 * Mth.sin(s.time * 0.25F));
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TEX), (pose, buffer) -> {
                Tile tile = new Tile(buffer, pose, s.gx, s.gz, s.ghostLight, ARGB.color(alpha, 0xFFFFFF));
                tile.draw(Raft.LOG, Raft.LOG_HP, false, false, false, false);
            });
        }
        poseStack.popPose();
        super.submit(s, poseStack, collector, camera);
    }

    private static long pack(int x, int z) {
        return (long) x << 32 | (z & 0xFFFFFFFFL);
    }

    /** One tile's boxes, in pixels of the tile (x, z from -8 to 8, y up from the water line). */
    private static final class Tile {
        private final VertexConsumer b;
        private final PoseStack.Pose pose;
        private final float ox;
        private final float oz;
        private final int light;
        private final int color;

        Tile(VertexConsumer b, PoseStack.Pose pose, int tx, int tz, int light, int color) {
            this.b = b;
            this.pose = pose;
            this.ox = tx;
            this.oz = tz;
            this.light = light;
            this.color = color;
        }

        void draw(int type, int hp, boolean west, boolean east, boolean north, boolean south) {
            boolean planks = type == Raft.PLANKS;
            float ratio = hp / (float) (planks ? Raft.PLANKS_HP : Raft.LOG_HP);
            int wear = ratio > 0.66F ? 0 : ratio > 0.33F ? 1 : 2;
            float logTop = planks ? 3.0F : 4.0F;
            for (int i = 0; i < 4; i++) {
                float z0 = -8 + 4 * i;
                float z1 = z0 + 4;
                float lift = 0.0F;
                float y0 = -1.0F + lift;
                float y1 = logTop + lift;
                float bv = wear * 5.0F;
                // a log along X: bark on top, sides, bottom; pale ends
                this.box(-8, y0, z0, 8, y1, z1,
                        new float[]{0, bv, 16, bv + 4},           // up
                        new float[]{0, bv + 1, 16, bv + 5},       // down
                        i == 0 && !north ? new float[]{0, bv, 16, bv + 5} : null,     // north
                        i == 3 && !south ? new float[]{0, bv, 16, bv + 5} : null,     // south
                        !west ? new float[]{16, 0, 20, 5} : null, // west end
                        !east ? new float[]{16, 0, 20, 5} : null); // east end
            }
            if (planks) {
                for (int i = 0; i < 4; i++) {
                    float x0 = -8 + 4 * i;
                    float pv = 16 + 4 * i + (wear > 0 ? 16 : 0);
                    this.box(x0, 3.0F, -8, x0 + 4, 4.0F, 8,
                            new float[]{0, pv, 16, pv + 4},    // up: 16 along z, rotated below
                            null,
                            !north ? new float[]{16, 16, 20, 17} : null,
                            !south ? new float[]{16, 16, 20, 17} : null,
                            i == 0 && !west ? new float[]{16, 17, 32, 18} : null,
                            i == 3 && !east ? new float[]{16, 17, 32, 18} : null);
                }
            } else {
                // two rope bands across the logs
                for (float bx : new float[]{-5.0F, 5.0F}) {
                    this.box(bx - 0.75F, -1.25F, -8, bx + 0.75F, 4.3F, 8,
                            new float[]{32, 6, 34, 22},
                            new float[]{32, 6, 34, 22},
                            !north ? new float[]{48, 0, 50, 6} : null,
                            !south ? new float[]{48, 0, 50, 6} : null,
                            new float[]{32, 0, 48, 6},
                            new float[]{32, 0, 48, 6});
                }
            }
        }

        /**
         * A box with the given faces (null = not drawn); uv rectangles in texels. Up/down: u along X (or Z for
         * planks, which run along Z), v across; sides: u along their length, v downwards.
         */
        void box(float x0, float y0, float z0, float x1, float y1, float z1, float[] up, float[] down, float[] north, float[] south,
                 float[] west, float[] east) {
            float s = 1.0F / 16.0F;
            float X0 = this.ox + x0 * s;
            float X1 = this.ox + x1 * s;
            float Y0 = y0 * s;
            float Y1 = y1 * s;
            float Z0 = this.oz + z0 * s;
            float Z1 = this.oz + z1 * s;
            boolean alongZ = (z1 - z0) > (x1 - x0) + 0.01F;
            if (up != null) {
                this.quad(X0, Y1, Z0, X0, Y1, Z1, X1, Y1, Z1, X1, Y1, Z0, turned(up, alongZ), 0, 1, 0);
            }
            if (down != null) {
                this.quad(X0, Y0, Z1, X0, Y0, Z0, X1, Y0, Z0, X1, Y0, Z1, turned(down, alongZ), 0, -1, 0);
            }
            if (north != null) {
                this.quad(X1, Y1, Z0, X1, Y0, Z0, X0, Y0, Z0, X0, Y1, Z0, north, 0, 0, -1);
            }
            if (south != null) {
                this.quad(X0, Y1, Z1, X0, Y0, Z1, X1, Y0, Z1, X1, Y1, Z1, south, 0, 0, 1);
            }
            if (west != null) {
                this.quad(X0, Y1, Z0, X0, Y0, Z0, X0, Y0, Z1, X0, Y1, Z1, west, -1, 0, 0);
            }
            if (east != null) {
                this.quad(X1, Y1, Z1, X1, Y0, Z1, X1, Y0, Z0, X1, Y1, Z0, east, 1, 0, 0);
            }
        }

        /**
         * Up and down faces: the long side of the texture region goes along the long side of the face
         * (the region is turned a quarter if they disagree).
         */
        private static float[] turned(float[] uv, boolean faceAlongZ) {
            boolean regionWide = (uv[2] - uv[0]) >= (uv[3] - uv[1]);
            boolean faceAlongX = !faceAlongZ;
            return regionWide == faceAlongX ? uv : new float[]{uv[0], uv[1], uv[2], uv[3], 1};
        }

        /** Four corners in order: top-left, bottom-left, bottom-right, top-right (as seen from outside). */
        private void quad(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                          float[] uv, float nx, float ny, float nz) {
            float u0 = uv[0] / T;
            float v0 = uv[1] / T;
            float u1 = uv[2] / T;
            float v1 = uv[3] / T;
            boolean r = uv.length > 4;
            // corner uvs: TL, BL, BR, TR
            float[][] c = r ? new float[][]{{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}} : new float[][]{{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
            this.v(x0, y0, z0, c[0], nx, ny, nz);
            this.v(x1, y1, z1, c[1], nx, ny, nz);
            this.v(x2, y2, z2, c[2], nx, ny, nz);
            this.v(x3, y3, z3, c[3], nx, ny, nz);
        }

        private void v(float x, float y, float z, float[] uv, float nx, float ny, float nz) {
            this.b.addVertex(this.pose, x, y, z).setColor(this.color).setUv(uv[0], uv[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(this.light)
                    .setNormal(this.pose, nx, ny, nz);
        }
    }
}
