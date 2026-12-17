package com.tsunami.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tsunami.Tsunami;
import com.tsunami.block.ModBlocks;
import com.tsunami.bunker.Bunker;
import com.tsunami.bunker.Layout;
import com.tsunami.bunker.Upgrade;
import com.tsunami.client.render.Beams;
import com.tsunami.data.ModData;
import com.tsunami.data.Trip;
import com.tsunami.element.Element;
import com.tsunami.entity.Elemental;
import com.tsunami.game.Phase;
import com.tsunami.game.WaveMath;
import com.tsunami.game.WaveState;
import com.tsunami.net.Net;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The bunker's living parts on the client: the elevator's beam of light (everybody sees it; the rider's
 * client carries the rider up or down, jump = up, sneak = down on the elevator pad), the holograms over the
 * pads (what the room is, what it costs, a spinning model of it) and the radar's hologram over its table.
 */
public final class BunkerView {
    private BunkerView() {
    }

    private static final Identifier HOLOGRAM = Tsunami.id("textures/entity/hologram.png");
    private static final Identifier HOLOGRAM_BEAM = Tsunami.id("textures/entity/hologram_beam.png");
    private static final Identifier ELEVATOR_BEAM = Tsunami.id("textures/entity/elevator_beam.png");
    private static final Identifier RADAR = Tsunami.id("textures/gui/radar.png");
    private static final Identifier SWEEP = Tsunami.id("textures/gui/radar_sweep.png");
    private static final int CYAN = 0x7FF8FF;

    /** Holograms are drawn within this distance of the camera. */
    private static final double HOLO_RANGE = 18.0;

    private static boolean jumpWas;
    private static boolean sneakWas;
    private static int cooldown;
    private static boolean hinted;
    /** Radar tables seen near the player (looked for once a second). */
    private static final List<BlockPos> RADARS = new ArrayList<>();
    private static int scan;

    public static void reset() {
        jumpWas = false;
        sneakWas = false;
        cooldown = 0;
        hinted = false;
        RADARS.clear();
    }

    // ------------------------------------------------------------------ ticking: the ride, the pad's keys

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            return;
        }
        long now = level.getGameTime();
        Trip trip = player.getAttached(ModData.TRIP);
        if (trip != null && trip.active(now)) {
            // carried by the beam: to the middle of the shaft, at the trip's height
            double y = trip.y(now);
            double x = Mth.lerp(0.35, player.getX(), trip.x());
            double z = Mth.lerp(0.35, player.getZ(), trip.z());
            player.setDeltaMovement(0.0, y - player.getY(), 0.0);
            player.setPos(x, y, z);
            player.fallDistance = 0.0;
            player.setOnGround(!trip.moving(now));
        }
        if (cooldown > 0) {
            cooldown--;
        }
        boolean jump = mc.options.keyJump.isDown();
        boolean sneak = mc.options.keyShift.isDown();
        if (onElevatorPad(player) && (trip == null || !trip.active(now))) {
            if (!hinted) {
                hinted = true;
                player.sendOverlayMessage(Component.translatable("tsunami.elevator.hint").withStyle(ChatFormatting.AQUA));
            }
            if (cooldown == 0 && jump && !jumpWas) {
                ClientPlayNetworking.send(new Net.Elevator(1));
                cooldown = 20;
            } else if (cooldown == 0 && sneak && !sneakWas) {
                ClientPlayNetworking.send(new Net.Elevator(-1));
                cooldown = 20;
            }
        } else {
            hinted = false;
        }
        jumpWas = jump;
        sneakWas = sneak;
        if (++scan >= 20) {
            scan = 0;
            findRadars(level, player);
        }
    }

    /** Standing in the shaft on a floor's elevator pad (as the server checks it). */
    private static boolean onElevatorPad(LocalPlayer p) {
        WaveState w = ClientGame.wave;
        if (!w.hasBunker() || !ClientGame.inOverworld()) {
            return false;
        }
        double dx = p.getX() - (w.cx() + 0.5);
        double dz = p.getZ() - (w.cz() + 0.5);
        if (dx * dx + dz * dz > 1.8 * 1.8) {
            return false;
        }
        int floor = Layout.floorOf(p.getY() - w.base());
        return floor >= 0 && Math.abs(p.getY() - (w.base() + Layout.feet(floor))) < 1.2 && p.onGround();
    }

    private static void findRadars(ClientLevel level, LocalPlayer p) {
        RADARS.clear();
        if (!ClientGame.has(Upgrade.RADAR)) {
            return;
        }
        BlockPos at = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-12, -6, -12), at.offset(12, 6, 12))) {
            if (level.getBlockState(pos).is(ModBlocks.RADAR_TABLE)) {
                RADARS.add(pos.immutable());
                if (RADARS.size() > 2) {
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !ClientGame.inOverworld()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float now = level.getGameTime() + partial;
        CameraRenderState camera = context.levelState().cameraRenderState;
        Vec3 cam = camera.pos;
        PoseStack ps = context.poseStack();
        SubmitNodeCollector c = context.submitNodeCollector();
        beams(level, ps, c, cam, now);
        WaveState w = ClientGame.wave;
        if (!w.hasBunker()) {
            return;
        }
        pads(level, w, ps, c, camera, cam, now, mc.font);
        for (BlockPos pos : RADARS) {
            radar(level, w, pos, ps, c, cam, now);
        }
    }

    /** The light beam of every rider. */
    private static void beams(ClientLevel level, PoseStack ps, SubmitNodeCollector c, Vec3 cam, float now) {
        for (var p : level.players()) {
            Trip t = p.getAttached(ModData.TRIP);
            if (t == null || !t.active((long) now)) {
                continue;
            }
            float k = Mth.clamp((now - t.start() + 2.0F) / 4.0F, 0.0F, 1.0F) * Mth.clamp((t.start() + t.ticks() + Trip.GRACE - now) / 6.0F, 0.0F, 1.0F);
            if (k <= 0.0F) {
                continue;
            }
            double lo = Math.min(t.from(), t.to());
            double hi = Math.max(t.from(), t.to()) + 2.2;
            ps.pushPose();
            ps.translate(t.x() - cam.x, lo - cam.y, t.z() - cam.z);
            // the specks rise when it goes up, fall when it goes down
            float dir = t.to() > t.from() ? 1.0F : -1.0F;
            Beams.column(ps, c, ELEVATOR_BEAM, 0.0F, (float) (hi - lo), 0.85F, ((int) (190 * k) << 24) | 0xCFFBFF, dir * now * 0.08F, 16);
            Beams.column(ps, c, ELEVATOR_BEAM, 0.0F, (float) (hi - lo), 0.45F, ((int) (230 * k) << 24) | 0xFFFFFF, dir * now * 0.12F, 12);
            ps.popPose();
        }
    }

    /** What a room's hologram shows spinning over its pad. */
    private static ItemLike icon(Upgrade u) {
        return switch (u) {
            case LETTI -> Items.BED.pick(net.minecraft.world.item.DyeColor.RED);
            case OFFICINA -> Items.SMITHING_TABLE;
            case RADAR -> Items.RECOVERY_COMPASS;
            case INFERMERIA -> Items.GOLDEN_APPLE;
            case CUCINA -> Items.SMOKER;
            case POZIONI -> Items.BREWING_STAND;
            case MAGAZZINO -> Items.CHEST;
            case FORGIA -> Items.ANVIL;
            case GENERATORE -> Items.REDSTONE_BLOCK;
            case LABORATORIO -> Items.CAULDRON;
            case SERRA -> Items.FLOWERING_AZALEA;
            case TERMINALE -> Items.OBSERVER;
            case PILASTRI -> Items.LIGHTNING_ROD.weathering().unaffected();
            case REATTORE -> Items.BEACON;
            case ARMERIA -> com.tsunami.item.ModItems.LANCIA_TEMPESTA;
            case PALESTRA -> ModBlocks.WEIGHT_BENCH;
            case AMPLIFICATORE -> Items.AMETHYST_CLUSTER;
            case RAFFINERIA -> ModBlocks.REFINERY;
            case CORAZZERIA -> Items.NETHERITE_CHESTPLATE;
            case BATTERIA -> ModBlocks.LASER_BATTERY;
            case STABILIZZATORE -> Items.CONDUIT;
            case RIGENERATORE -> Items.HEART_OF_THE_SEA;
            default -> Items.IRON_BLOCK;
        };
    }

    private static void pads(ClientLevel level, WaveState w, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera, Vec3 cam, float now,
            Font font) {
        BlockPos centre = new BlockPos(w.cx(), w.base(), w.cz());
        Direction facing = w.facing();
        for (int floor = 0; floor < Layout.FLOORS; floor++) {
            for (int slot = 0; slot < 4; slot++) {
                Upgrade u = Upgrade.at(floor, slot);
                if (u == null || ClientGame.has(u) && !ClientGame.building(u)) {
                    continue;
                }
                int[] l = Layout.pad(floor, slot);
                BlockPos pad = Layout.world(centre, facing, l[0], l[1], l[2]);
                Vec3 top = Vec3.atBottomCenterOf(pad.above());
                if (top.distanceToSqr(cam) > HOLO_RANGE * HOLO_RANGE || !level.getBlockState(pad).is(ModBlocks.PAD)) {
                    continue;
                }
                hologram(level, u, top, ps, c, camera, cam, now, font);
            }
        }
    }

    private static void hologram(ClientLevel level, Upgrade u, Vec3 at, PoseStack ps, SubmitNodeCollector c, CameraRenderState camera, Vec3 cam,
            float now, Font font) {
        boolean building = ClientGame.building(u);
        boolean blocked = u.needs != null && !ClientGame.has(u.needs);
        float flicker = 0.85F + 0.15F * Mth.sin(now * 0.7F + at.x() * 3.0F) * Mth.sin(now * 0.23F);
        int colour = building ? 0xFFD060 : blocked ? 0x8090A0 : CYAN;
        ps.pushPose();
        ps.translate(at.x - cam.x, at.y - cam.y + 0.04, at.z - cam.z);
        Beams.ring(ps, c, HOLOGRAM, 0.2F, 1.25F, ((int) (200 * flicker) << 24) | colour, now * 0.03F, 32);
        Beams.column(ps, c, HOLOGRAM_BEAM, 0.0F, 2.1F, 0.95F, ((int) (110 * flicker) << 24) | colour, -now * 0.02F, 20);
        // the room's model, slowly turning
        ps.pushPose();
        ps.translate(0.0, 1.05 + 0.08 * Mth.sin(now * 0.08F), 0.0);
        ps.rotateDegrees(Axis.YP, now * 2.0F);
        ps.scale(1.4F, 1.4F, 1.4F);
        ItemStackRenderState item = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(item, new ItemStack(icon(u)), ItemDisplayContext.GROUND, level, null, 0);
        item.submit(ps, c, LightCoordsUtil.FULL_BRIGHT, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0);
        ps.popPose();
        // the name and the price, turned to the camera
        ps.translate(0.0, 2.45, 0.0);
        ps.rotate(camera.orientation);
        float s = 0.022F;
        ps.scale(s, -s, s);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(u.key()).withStyle(s2 -> s2.withColor(colour)));
        if (building) {
            lines.add(Component.translatable("screen.tsunami.building"));
        } else if (blocked) {
            lines.add(Component.translatable("screen.tsunami.needs", Component.translatable(u.needs.key())));
        } else {
            lines.add(Bunker.price(u.cost()));
            lines.add(Component.translatable("tsunami.pad.how"));
        }
        float y = -lines.size() * 10.0F;
        for (Component line : lines) {
            FormattedCharSequence seq = line.getVisualOrderText();
            float w = font.width(seq);
            c.submitText(ps, -w / 2.0F, y, seq, false, Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT, 0xFFFFFFFF, 0x60000000, 0);
            y += 10.0F;
        }
        ps.popPose();
    }

    /** The radar table's hologram: the dome in the middle, the titan, the wave and the monsters around. */
    private static void radar(ClientLevel level, WaveState w, BlockPos table, PoseStack ps, SubmitNodeCollector c, Vec3 cam, float now) {
        Vec3 mid = Vec3.atBottomCenterOf(table).add(0.0, 1.0, 0.0);
        if (mid.distanceToSqr(cam) > 24 * 24) {
            return;
        }
        float r = 0.95F;
        double scale = r / 220.0;
        ps.pushPose();
        ps.translate(mid.x - cam.x, mid.y - cam.y, mid.z - cam.z);
        flat(ps, c, RADAR, r, 0xB0FFFFFF, 0.0F);
        ps.pushPose();
        ps.translate(0.0, 0.01, 0.0);
        flat(ps, c, SWEEP, r, 0xC0FFFFFF, -now * 0.08F);
        ps.popPose();
        Element e = ClientGame.element();
        Phase phase = ClientGame.phase();
        double cx = w.cx() + 0.5;
        double cz = w.cz() + 0.5;
        if (e != null && (phase == Phase.TITAN || phase.flooded() || phase == Phase.CALM)) {
            // the titan's side: where the next wave comes from (its point when it is there)
            double tx = w.tx() - cx;
            double tz = w.tz() - cz;
            double d = Math.sqrt(tx * tx + tz * tz);
            if (d > 1.0) {
                double k = Math.min(r * 0.92, d * scale) / d;
                blip(ps, c, tx * k, tz * k, 0.09F, e.colour, now, true);
            }
            if (phase == Phase.WAVE) {
                // the front: a line across the radar
                float front = WaveMath.front(w, now);
                double along = WaveMath.along(w, cx, cz);
                double dist = (along - front) * scale;
                if (Math.abs(dist) < r) {
                    double half = Math.sqrt(r * r - dist * dist);
                    for (int i = -6; i <= 6; i++) {
                        double l = half * i / 6.0;
                        double px = -w.dx() * dist - w.dz() * l;
                        double pz = -w.dz() * dist + w.dx() * l;
                        blip(ps, c, px, pz, 0.04F, e.colour, now, false);
                    }
                }
            }
        }
        // the creatures of the elements near (scaled to 64 blocks)
        AABB box = new AABB(cx - 64, w.base() - 40, cz - 64, cx + 64, w.base() + 60, cz + 64);
        for (Entity m : level.getEntitiesOfClass(LivingEntity.class, box, x -> x instanceof Elemental && x.isAlive())) {
            double k = r * 0.92 / 64.0;
            Element me = Elemental.of((LivingEntity) m);
            blip(ps, c, (m.getX() - cx) * k, (m.getZ() - cz) * k, 0.035F, me == null ? 0xFF4040 : me.colour, now, false);
        }
        ps.popPose();
    }

    private static void blip(PoseStack ps, SubmitNodeCollector c, double x, double z, float size, int rgb, float now, boolean pulse) {
        ps.pushPose();
        ps.translate(x, 0.03 + (pulse ? 0.05 * Mth.sin(now * 0.3F) : 0.0), z);
        float s = pulse ? size * (1.0F + 0.25F * Mth.sin(now * 0.4F)) : size;
        flat(ps, c, com.tsunami.client.fx.FxClient.GLOW, s, 0xFF000000 | rgb, 0.0F);
        ps.popPose();
    }

    /** A flat square of light (both faces), its texture whole. */
    private static void flat(PoseStack ps, SubmitNodeCollector c, Identifier tex, float r, int argb, float spin) {
        ps.pushPose();
        ps.rotate(Axis.YP.rotation(spin));
        c.submitCustomGeometry(ps, net.minecraft.client.renderer.rendertype.RenderTypes.beaconBeam(tex, true), (pose, buffer) -> {
            v(buffer, pose, -r, -r, argb, 0.0F, 0.0F);
            v(buffer, pose, -r, r, argb, 0.0F, 1.0F);
            v(buffer, pose, r, r, argb, 1.0F, 1.0F);
            v(buffer, pose, r, -r, argb, 1.0F, 0.0F);
            v(buffer, pose, r, -r, argb, 1.0F, 0.0F);
            v(buffer, pose, r, r, argb, 1.0F, 1.0F);
            v(buffer, pose, -r, r, argb, 0.0F, 1.0F);
            v(buffer, pose, -r, -r, argb, 0.0F, 0.0F);
        });
        ps.popPose();
    }

    private static void v(com.mojang.blaze3d.vertex.VertexConsumer b, PoseStack.Pose pose, float x, float z, int argb, float u, float vv) {
        b.addVertex(pose, x, 0.0F, z).setColor(argb).setUv(u, vv).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                .setLight(Beams.FULL).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
