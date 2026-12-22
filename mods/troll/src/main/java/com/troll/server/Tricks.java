package com.troll.server;

import com.troll.ModSounds;
import com.troll.config.TrollConfig;
import com.troll.data.ModData;
import com.troll.data.Status;
import com.troll.net.Net;
import com.troll.power.Power;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** What each power does to its target (or to the king himself). */
public final class Tricks {
    private Tricks() {
    }

    /** Players who are ghosts right now (which body, which world, the height they started from): when it ends they are brought back to a safe place. */
    private static final Map<UUID, Ghost> GHOSTS = new HashMap<>();

    private record Ghost(int body, ServerLevel level, double startY) {
        boolean still(ServerPlayer p) {
            return p.getId() == this.body && p.level() == this.level && p.isAlive();
        }
    }

    static void reset() {
        GHOSTS.clear();
    }

    public static void apply(ServerPlayer king, Power power, ServerPlayer target) {
        TrollConfig cfg = TrollConfig.get();
        TrollConfig.PowerCfg pc = cfg.power(power);
        ServerLevel level = king.level();
        long now = level.getGameTime();
        switch (power) {
            case SCAMBIO -> swap(king, target);
            case LAG -> lag(target, cfg.lagSeconds() * 20);
            case INVERTITI -> {
                set(target, ModData.status(target).withInverted(now + pc.duration()));
                Fx.sound(target, ModSounds.INVERT, 1.0F, 1.0F);
            }
            case FANTASMA -> ghost(target, pc.duration(), cfg.ghostDepth());
            case RIMESCOLA -> shuffle(target);
            case COPIA -> Decoys.spawn(king, cfg.decoys(), pc.duration());
            case INVISIBILE -> Kings.goInvisible(king, pc.duration());
            case FLUTTUA -> lift(target, pc.duration(), cfg.floatStrength(), cfg.softLanding());
        }
        if (target != null) {
            Fx.send(target, Net.HIT, power.ordinal());
            Fx.sound(target, ModSounds.GLITCH, 1.0F, 0.9F + level.getRandom().nextFloat() * 0.25F);
        }
    }

    static void set(ServerPlayer p, Status s) {
        p.setAttached(ModData.STATUS, s);
    }

    // ------------------------------------------------------------------ swap

    private static void swap(ServerPlayer a, ServerPlayer b) {
        ServerLevel level = a.level();
        Vec3 pa = a.position();
        Vec3 pb = b.position();
        a.stopRiding();
        b.stopRiding();
        // each keeps looking where he was looking: the world jumps around him
        a.teleportTo(level, pb.x, pb.y, pb.z, Set.of(), a.getYRot(), a.getXRot(), true);
        b.teleportTo(level, pa.x, pa.y, pa.z, Set.of(), b.getYRot(), b.getXRot(), true);
        a.resetFallDistance();
        b.resetFallDistance();
        Fx.send(level, Net.SWAP, a, pa.add(0.0, 1.0, 0.0), 0);
        Fx.send(level, Net.SWAP, b, pb.add(0.0, 1.0, 0.0), 0);
        Fx.sound(level, pa, ModSounds.SWAP, 1.0F, 1.0F);
        Fx.sound(level, pb, ModSounds.SWAP, 1.0F, 1.1F);
    }

    // ------------------------------------------------------------------ lag

    /** Like a bad connection: the screen hangs, then he snaps back three times to where he was. */
    private static void lag(ServerPlayer target, int ticks) {
        long now = target.level().getGameTime();
        set(target, ModData.status(target).withLag(now + 16));
        List<History.Point> path = new ArrayList<>();
        for (int k = 1; k <= 3; k++) {
            History.Point p = History.back(target, ticks * k / 3);
            if (p != null) {
                path.add(p);
            }
        }
        Fx.sound(target, ModSounds.LAG, 1.0F, 1.0F);
        UUID id = target.getUUID();
        for (int k = 0; k < path.size(); k++) {
            History.Point p = path.get(k);
            int step = k;
            Kings.later(4 + 4 * k, server -> {
                ServerPlayer t = server.getPlayerList().getPlayer(id);
                if (t == null || !t.isAlive() || !t.level().dimension().equals(p.level())) {
                    return;
                }
                Vec3 from = t.position();
                t.stopRiding();
                t.teleportTo(t.level(), p.x(), p.y(), p.z(), Set.of(), p.yaw(), p.pitch(), true);
                t.setDeltaMovement(Vec3.ZERO);
                t.connection.send(new ClientboundSetEntityMotionPacket(t));
                t.resetFallDistance();
                Fx.send(t.level(), Net.LAG_JUMP, t, from.add(0.0, 1.0, 0.0), step);
            });
        }
    }

    // ------------------------------------------------------------------ ghost

    private static void ghost(ServerPlayer target, int duration, int depth) {
        long now = target.level().getGameTime();
        int floor = Math.max(target.level().getMinY() + 2, Mth.floor(target.getY()) - depth);
        set(target, ModData.status(target).withGhost(now + duration, floor));
        Ghost already = GHOSTS.get(target.getUUID());
        if (already == null || !already.still(target)) {
            GHOSTS.put(target.getUUID(), new Ghost(target.getId(), target.level(), target.getY()));
        }
        target.stopRiding();
        Fx.sound(target, ModSounds.GHOST, 1.0F, 1.0F);
    }

    /** The end of the ghost: back on solid ground, never inside a block. */
    public static void tickGhosts(net.minecraft.server.MinecraftServer server) {
        if (GHOSTS.isEmpty()) {
            return;
        }
        GHOSTS.entrySet().removeIf(e -> {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !e.getValue().still(p)) {
                // gone, dead or in another world: nothing to pull out of the ground
                return true;
            }
            if (ModData.ghost(p)) {
                p.resetFallDistance();
                return false;
            }
            popOut(p, e.getValue().startY());
            return true;
        });
    }

    public static void popOut(ServerPlayer p) {
        Ghost ghost = GHOSTS.remove(p.getUUID());
        popOut(p, ghost == null || !ghost.still(p) ? p.getY() : ghost.startY());
    }

    private static void popOut(ServerPlayer p, double startY) {
        ServerLevel level = p.level();
        Vec3 from = p.position();
        Vec3 safe = safeSpot(level, p, startY);
        set(p, ModData.status(p).withGhost(0L, 0));
        if (safe.distanceToSqr(from) > 0.01) {
            p.teleportTo(level, safe.x, safe.y, safe.z, Set.of(), p.getYRot(), p.getXRot(), true);
        }
        p.setDeltaMovement(Vec3.ZERO);
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        p.resetFallDistance();
        Fx.send(level, Net.POP, p, safe.add(0.0, 0.5, 0.0), 0);
    }

    /**
     * First a free place right here or a step away (if not below where he started: never left in a cave
     * under the ground), then upwards from where he started, then the surface.
     */
    private static Vec3 safeSpot(ServerLevel level, ServerPlayer p, double startY) {
        double x = p.getX();
        double z = p.getZ();
        int low = Mth.floor(startY) - 1;
        int y0 = Math.max(Mth.floor(p.getY()), low);
        if (Mth.floor(p.getY()) >= low && fits(level, p, x, p.getY(), z) && supported(level, x, p.getY(), z)) {
            return p.position();
        }
        // straight up first: out of the hole he sank into
        for (int dy = 0; dy <= 2; dy++) {
            if (fits(level, p, x, y0 + dy, z) && supported(level, x, y0 + dy, z)) {
                return new Vec3(x, y0 + dy, z);
            }
        }
        for (int r = 1; r <= 2; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy = 0; dy <= 1; dy++) {
                        double cx = Math.floor(x) + dx + 0.5;
                        double cz = Math.floor(z) + dz + 0.5;
                        if (fits(level, p, cx, y0 + dy, cz) && supported(level, cx, y0 + dy, cz)) {
                            return new Vec3(cx, y0 + dy, cz);
                        }
                    }
                }
            }
        }
        for (int y = y0 + 1; y < Math.min(level.getMaxY(), y0 + 80); y++) {
            if (fits(level, p, x, y, z) && supported(level, x, y, z)) {
                return new Vec3(x, y, z);
            }
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return new Vec3(x, top, z);
    }

    private static boolean fits(ServerLevel level, ServerPlayer p, double x, double y, double z) {
        AABB box = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(x, y, z).deflate(0.02);
        return level.noCollision(p, box) && !level.containsAnyLiquid(box.deflate(0.2));
    }

    private static boolean supported(ServerLevel level, double x, double y, double z) {
        BlockPos below = BlockPos.containing(x, y - 0.5, z);
        return !level.getBlockState(below).getCollisionShape(level, below).isEmpty();
    }

    // ------------------------------------------------------------------ hotbar

    private static void shuffle(ServerPlayer target) {
        Inventory inv = target.getInventory();
        RandomSource r = target.getRandom();
        List<ItemStack> slots = new ArrayList<>();
        for (int i = 0; i < Inventory.SELECTION_SIZE; i++) {
            slots.add(inv.getItem(i));
        }
        List<ItemStack> before = new ArrayList<>(slots);
        for (int tries = 0; tries < 6; tries++) {
            for (int i = slots.size() - 1; i > 0; i--) {
                int j = r.nextInt(i + 1);
                ItemStack t = slots.get(i);
                slots.set(i, slots.get(j));
                slots.set(j, t);
            }
            if (!sameOrder(before, slots)) {
                break;
            }
        }
        for (int i = 0; i < Inventory.SELECTION_SIZE; i++) {
            inv.setItem(i, slots.get(i));
        }
        int selected = r.nextInt(Inventory.SELECTION_SIZE);
        inv.setSelectedSlot(selected);
        target.connection.send(new ClientboundSetHeldSlotPacket(selected));
        target.containerMenu.broadcastChanges();
        target.inventoryMenu.broadcastChanges();
        Fx.to(target, Net.SHUFFLED, 0);
        Fx.sound(target, ModSounds.SHUFFLE, 1.0F, 1.0F);
    }

    private static boolean sameOrder(List<ItemStack> a, List<ItemStack> b) {
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i) != b.get(i) && !(a.get(i).isEmpty() && b.get(i).isEmpty())) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ float

    private static void lift(ServerPlayer target, int duration, int strength, boolean soft) {
        long now = target.level().getGameTime();
        target.stopRiding();
        target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, duration, Math.max(0, strength - 1), false, false, true));
        if (soft) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, duration + 140, 0, false, false, true));
        }
        set(target, ModData.status(target).withFloat(now + duration));
        // a little hop so the rise starts at once
        target.setDeltaMovement(target.getDeltaMovement().add(0.0, 0.35, 0.0));
        target.connection.send(new ClientboundSetEntityMotionPacket(target));
        Fx.sound(target, ModSounds.FLOAT, 1.0F, 1.0F);
    }
}
