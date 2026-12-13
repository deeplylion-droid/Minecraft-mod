package com.poliziotti.client.fx;

import com.poliziotti.ModParticles;
import com.poliziotti.client.crook.CrookRenderer;
import com.poliziotti.client.hud.PoliceHud;
import com.poliziotti.client.render.Ropes;
import com.poliziotti.item.ModItems;
import com.poliziotti.net.Net;
import com.poliziotti.util.Fx;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Draws what the server says happened (util.Fx): taser wires, rings, sparkles, puffs of string and cardboard, sprays, smoke. */
public final class FxClient {
    private FxClient() {
    }

    private static final RandomSource RANDOM = RandomSource.create();
    private static final int WIRE_TICKS = 26;
    private static final int RING_TICKS = 18;

    private record Wire(int from, int target, Vec3 end, long start) {
    }

    private record Ring(int kind, int entity, Vec3 at, float radius, long start) {
    }

    private static final List<Wire> WIRES = new ArrayList<>();
    private static final List<Ring> RINGS = new ArrayList<>();

    public static void receive(Net.Fx p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Entity e = p.entity() >= 0 ? level.getEntity(p.entity()) : null;
        Entity other = p.other() >= 0 ? level.getEntity(p.other()) : null;
        Vec3 at = new Vec3(p.x(), p.y(), p.z());
        long now = level.getGameTime();
        switch (p.kind()) {
            case Fx.TASER -> {
                WIRES.add(new Wire(p.entity(), p.other(), at, now));
                burst(level, ParticleTypes.ELECTRIC_SPARK, other != null ? centre(other) : at, 18, 0.25, 0.15);
            }
            case Fx.SCAN, Fx.SHOUT -> RINGS.add(new Ring(p.kind(), p.entity(), e != null ? e.position() : at, Math.max(1.0F, p.value()), now));
            case Fx.ARREST -> {
                Vec3 c = e != null ? centre(e) : at;
                if (p.value() > 0.5F) {
                    burst(level, ModParticles.GOLD_SPARKLE, c, 46, 0.7, 0.25);
                    burst(level, ParticleTypes.FIREWORK, c, 22, 0.4, 0.2);
                    burst(level, ParticleTypes.END_ROD, c.add(0, 0.6, 0), 10, 0.3, 0.08);
                } else {
                    burst(level, ParticleTypes.POOF, c, 10, 0.4, 0.03);
                    burst(level, new ItemParticleOption(ParticleTypes.ITEM, Items.STRING), c, 14, 0.35, 0.12);
                }
            }
            case Fx.FLASH -> {
                burst(level, ParticleTypes.END_ROD, at, 14, 0.2, 0.2);
                if (mc.player != null) {
                    double d = mc.player.getEyePosition().distanceTo(at);
                    if (d < 18.0) {
                        PoliceHud.flash((float) (1.0 - d / 18.0) * 0.9F);
                    }
                }
            }
            case Fx.SHAKE -> Shake.add(p.value());
            case Fx.HURT -> PoliceHud.hurt(p.value());
            case Fx.SNAP -> burst(level, new ItemParticleOption(ParticleTypes.ITEM, Items.STRING), e != null ? centre(e) : at, 22, 0.3, 0.22);
            case Fx.RIP -> {
                burst(level, new ItemParticleOption(ParticleTypes.ITEM, ModItems.CARDBOARD_PRISON), at.add(0, 0.6, 0), 40, 0.6, 0.3);
                burst(level, ParticleTypes.POOF, at.add(0, 0.6, 0), 12, 0.6, 0.05);
            }
            case Fx.BADGE -> {
                Vec3 hand = e != null ? CrookRenderer.handOf(e, 1.0F) : at;
                burst(level, ModParticles.GOLD_SPARKLE, hand, 20, 0.35, 0.06);
                burst(level, ParticleTypes.END_ROD, hand, 5, 0.1, 0.05);
            }
            case Fx.REDEEMED -> {
                Vec3 c = e != null ? e.position() : at;
                burst(level, ParticleTypes.HEART, c.add(0, 1.4, 0), 8, 0.5, 0.1);
                burst(level, ParticleTypes.HAPPY_VILLAGER, c.add(0, 1.0, 0), 14, 0.5, 0.1);
                for (int i = 0; i < 14; i++) {
                    double a = i * Math.PI * 2.0 / 14.0;
                    level.addParticle(ParticleTypes.END_ROD, c.x + Math.cos(a) * 0.45, c.y + 2.25, c.z + Math.sin(a) * 0.45, 0.0, 0.0, 0.0);
                }
            }
            case Fx.SPRAY -> {
                Vec3 from = e != null ? sprayHand(e) : at;
                int color = SPRAY_COLORS[RANDOM.nextInt(SPRAY_COLORS.length)];
                DustParticleOptions dust = new DustParticleOptions(color, 1.1F);
                Vec3 d = at.subtract(from);
                for (int i = 0; i < 22; i++) {
                    double k = RANDOM.nextDouble();
                    Vec3 q = from.add(d.scale(k));
                    level.addParticle(dust, q.x + RANDOM.nextGaussian() * 0.06 * k, q.y + RANDOM.nextGaussian() * 0.06 * k, q.z + RANDOM.nextGaussian() * 0.06 * k,
                            0.0, 0.0, 0.0);
                }
            }
            case Fx.SMOKE -> {
                float r = Math.max(1.0F, p.value());
                for (int i = 0; i < 90; i++) {
                    double a = RANDOM.nextDouble() * Math.PI * 2.0;
                    double rr = Math.sqrt(RANDOM.nextDouble()) * r;
                    level.addParticle(ModParticles.SMOKE_PUFF, at.x + Math.cos(a) * rr, at.y + RANDOM.nextDouble() * 2.6, at.z + Math.sin(a) * rr,
                            Math.cos(a) * 0.05, 0.01 + RANDOM.nextDouble() * 0.02, Math.sin(a) * 0.05);
                }
                PoliceHud.flash(mc.player != null && mc.player.position().distanceTo(at) < r + 1.5 ? 0.35F : 0.0F);
            }
            default -> {
            }
        }
    }

    private static final int[] SPRAY_COLORS = {0xFF40B0, 0x40E060, 0x40A0FF, 0xFFD020, 0xFF6020};

    private static Vec3 centre(Entity e) {
        return e.getBoundingBox().getCenter();
    }

    /** The crook's right hand while it sprays, about. */
    private static Vec3 sprayHand(Entity e) {
        float yaw = (e instanceof LivingEntity l ? l.yBodyRot : e.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        Vec3 right = new Vec3(-Mth.cos(yaw), 0.0, -Mth.sin(yaw));
        return e.position().add(0.0, 1.35, 0.0).add(forward.scale(0.55)).add(right.scale(0.38));
    }

    private static void burst(ClientLevel level, net.minecraft.core.particles.ParticleOptions type, Vec3 c, int n, double spread, double speed) {
        for (int i = 0; i < n; i++) {
            level.addParticle(type, c.x + RANDOM.nextGaussian() * spread * 0.5, c.y + RANDOM.nextGaussian() * spread * 0.5,
                    c.z + RANDOM.nextGaussian() * spread * 0.5, RANDOM.nextGaussian() * speed, RANDOM.nextGaussian() * speed + speed * 0.5,
                    RANDOM.nextGaussian() * speed);
        }
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        if (level == null) {
            WIRES.clear();
            RINGS.clear();
            return;
        }
        long now = level.getGameTime();
        for (Iterator<Wire> it = WIRES.iterator(); it.hasNext(); ) {
            Wire w = it.next();
            long age = now - w.start;
            if (age > WIRE_TICKS || age < 0) {
                it.remove();
                continue;
            }
            Entity t = w.target >= 0 ? level.getEntity(w.target) : null;
            if (t != null && age < 20 && age % 2 == 0) {
                burst(level, ParticleTypes.ELECTRIC_SPARK, centre(t), 4, 0.6, 0.08);
            }
        }
        for (Iterator<Ring> it = RINGS.iterator(); it.hasNext(); ) {
            Ring r = it.next();
            long age = now - r.start;
            if (age > RING_TICKS || age < 0) {
                it.remove();
                continue;
            }
            Entity e = r.entity >= 0 ? level.getEntity(r.entity) : null;
            if (r.kind == Fx.SCAN) {
                // a green radar ring going out along the ground
                Vec3 c = e != null ? e.position() : r.at;
                double rad = r.radius * (age + 1) / RING_TICKS;
                int n = Mth.clamp((int) (rad * 5.0), 8, 90);
                DustParticleOptions green = new DustParticleOptions(0x40FF80, 1.6F);
                for (int i = 0; i < n; i++) {
                    double a = (i + RANDOM.nextDouble() * 0.5) * Math.PI * 2.0 / n;
                    double x = c.x + Math.cos(a) * rad;
                    double z = c.z + Math.sin(a) * rad;
                    double y = ground(level, x, c.y, z);
                    level.addParticle(green, x, y + 0.15, z, 0.0, 0.0, 0.0);
                }
            } else if (r.kind == Fx.SHOUT && e != null && age % 3 == 0 && age <= 9) {
                // the megaphone: rings of sound out of the cone
                Vec3 look = e.getViewVector(1.0F);
                Vec3 mouth = e.getEyePosition().add(look.scale(0.8 + age * 0.45));
                level.addParticle(ParticleTypes.SONIC_BOOM, mouth.x, mouth.y - 0.1, mouth.z, 0.0, 0.0, 0.0);
                level.addParticle(ParticleTypes.NOTE, mouth.x, mouth.y + 0.3, mouth.z, RANDOM.nextDouble(), 0.0, 0.0);
            }
        }
    }

    private static double ground(ClientLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y) + 2, Mth.floor(z));
        for (int i = 0; i < 6; i++) {
            if (!level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty() && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                return p.getY();
            }
            p.move(0, -1, 0);
        }
        return y;
    }

    /** The taser's two wires, from the gun to the target, buzzing. */
    public static void submit(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || WIRES.isEmpty()) {
            return;
        }
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = context.levelState().cameraRenderState.pos;
        long now = level.getGameTime();
        for (Wire w : WIRES) {
            Entity from = level.getEntity(w.from);
            if (from == null) {
                continue;
            }
            Entity t = w.target >= 0 ? level.getEntity(w.target) : null;
            Vec3 a = CrookRenderer.handOf(from, partial);
            // in first person the wires leave from the taser's two prongs, exactly where the gun is drawn
            Vec3[] prongs = null;
            if (from instanceof net.minecraft.client.player.LocalPlayer local && Muzzle.firstPerson(mc, local)) {
                net.minecraft.world.InteractionHand hand = local.getMainHandItem().is(com.poliziotti.item.ModItems.TASER)
                        ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND;
                net.minecraft.world.entity.HumanoidArm arm = Muzzle.arm(local, hand);
                prongs = new Vec3[]{
                        Muzzle.firstPerson(mc, local, arm, false, Muzzle.TASER_IDLE, Muzzle.TASER_LEFT, partial, context.levelState().cameraRenderState),
                        Muzzle.firstPerson(mc, local, arm, false, Muzzle.TASER_IDLE, Muzzle.TASER_RIGHT, partial, context.levelState().cameraRenderState)};
            }
            Vec3 b = t != null ? t.getPosition(partial).add(0.0, t.getBbHeight() * 0.55, 0.0) : w.end;
            float age = now - w.start + partial;
            // the darts fly out in the first two ticks
            float out = Math.min(1.0F, age / 2.0F);
            Vec3 end = a.lerp(b, out);
            BlockPos lp = BlockPos.containing(end);
            int light = LightCoordsUtil.pack(Math.max(8, level.getBrightness(LightLayer.BLOCK, lp)), level.getBrightness(LightLayer.SKY, lp));
            for (int k = 0; k < 2; k++) {
                if (prongs != null) {
                    a = prongs[k];
                    end = a.lerp(b, out);
                }
                List<Vec3> pts = new ArrayList<>();
                Vec3 d = end.subtract(a);
                Vec3 side = d.cross(new Vec3(0, 1, 0));
                side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
                int n = 12;
                long seed = (now / 1) * 31 + k * 7 + w.start;
                RandomSource r = RandomSource.create(seed);
                for (int i = 0; i <= n; i++) {
                    double f = i / (double) n;
                    double jitter = (i == 0 || i == n) ? 0.0 : (r.nextDouble() - 0.5) * 0.06;
                    double sag = -0.18 * 4.0 * f * (1.0 - f) * Math.min(1.0, d.length() / 6.0);
                    double spread = (k == 0 ? -1 : 1) * 0.06 * Math.sin(f * Math.PI);
                    pts.add(a.add(d.scale(f)).add(side.scale(spread + jitter)).add(0.0, sag + jitter, 0.0));
                }
                Ropes.wire(context.submitNodeCollector(), context.poseStack(), cam, cam, pts, light);
            }
        }
    }

    public static void reset() {
        WIRES.clear();
        RINGS.clear();
    }
}
