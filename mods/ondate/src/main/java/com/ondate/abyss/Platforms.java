package com.ondate.abyss;

import com.ondate.Ondate;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The marked platform on the surface, and the house carried from one place to the other with everything in it (the chests
 * with their things, what lies on the floor, the pictures, the pets). The ground that was there before is kept, to put it
 * back with {@code /ondate abisso smonta}.
 */
public final class Platforms {
    private Platforms() {
    }

    /** The platform where the players build: the one they are standing on or near (same size), or a new one here. */
    static AbyssData.Platform prepare(ServerLevel level, AbyssData d, Vec3 at, int width, int height) {
        for (AbyssData.Platform p : d.platforms) {
            if (p.dimension() == level.dimension() && p.width() == width && p.height() == height
                    && at.distanceToSqr(centre(p.origin(), width)) < 32.0 * 32.0) {
                // the same platform again: the house stays as it is
                floor(level, p.origin(), width);
                return p;
            }
        }
        int cx = net.minecraft.util.Mth.floor(at.x);
        int cz = net.minecraft.util.Mth.floor(at.z);
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
        int y = Math.abs(at.y - top) <= 6.0 ? top - 1 : net.minecraft.util.Mth.floor(at.y) - 1;
        y = net.minecraft.util.Mth.clamp(y, level.getMinY() + 1, level.getMaxY() - height - 2);
        BlockPos origin = new BlockPos(cx - width / 2, y, cz - width / 2);
        StructureTemplate before = new StructureTemplate();
        before.fillFromWorld(level, origin, new Vec3i(width, height + 1, width), false, List.of());
        CompoundTag terrain = before.save(new CompoundTag());
        AbyssData.Platform p = new AbyssData.Platform(level.dimension(), origin, width, height, terrain);
        d.platforms.add(p);
        clear(level, origin, width, height, 1);
        floor(level, origin, width);
        Ondate.LOG.info("Ondate: platform of {}x{} at {} ({})", width, width, origin.toShortString(), level.dimension().identifier());
        return p;
    }

    static Vec3 centre(BlockPos origin, int width) {
        return new Vec3(origin.getX() + width * 0.5, origin.getY() + 1.0, origin.getZ() + width * 0.5);
    }

    static AABB box(BlockPos origin, int width, int height) {
        return new AABB(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + width, origin.getY() + height + 1, origin.getZ() + width);
    }

    /** The place to stand nearest to {@code near} on the platform or in the house, or null. */
    static @Nullable Vec3 stand(ServerLevel level, BlockPos origin, int width, int height, Vec3 near, ServerPlayer p) {
        net.minecraft.world.entity.EntityDimensions size = p.getDimensions(net.minecraft.world.entity.Pose.STANDING);
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                for (int y = 1; y < height; y++) {
                    BlockPos at = origin.offset(x, y, z);
                    Vec3 v = Vec3.atBottomCenterOf(at);
                    // (the same floor counts more than the distance)
                    double dist = (v.x - near.x) * (v.x - near.x) + (v.z - near.z) * (v.z - near.z) + 9.0 * (v.y - near.y) * (v.y - near.y);
                    if (dist < bestD && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)
                            && level.getFluidState(at).isEmpty() && level.noCollision(p, size.makeBoundingBox(v))) {
                        bestD = dist;
                        best = v;
                    }
                }
            }
        }
        return best;
    }

    /** Dark copper plates, a black and yellow edge, a lamp in each corner. */
    static BlockState plate(int x, int z, int width) {
        int last = width - 1;
        boolean edge = x == 0 || z == 0 || x == last || z == last;
        if (edge) {
            boolean cornerX = x == 0 || x == last;
            boolean cornerZ = z == 0 || z == last;
            if (cornerX && cornerZ) {
                return Blocks.SEA_LANTERN.defaultBlockState();
            }
            return ((x + z) / 2 % 2 == 0 ? Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.YELLOW) : Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.BLACK)).defaultBlockState();
        }
        int mid = width / 2;
        if (Math.abs(x - mid) == Math.abs(z - mid) && Math.abs(x - mid) == 2) {
            return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        }
        return (x + z) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState();
    }

    static void floor(ServerLevel level, BlockPos origin, int width) {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                level.setBlock(origin.offset(x, 0, z), plate(x, z, width), Hull.QUIET);
            }
        }
    }

    /** The four lamps in the corners go out. Returns false if they were already out. */
    static boolean lampsOut(ServerLevel level, BlockPos origin, int width) {
        boolean any = false;
        for (int i = 0; i < 4; i++) {
            BlockPos p = origin.offset((i & 1) * (width - 1), 0, (i >> 1) * (width - 1));
            if (level.getBlockState(p).is(Blocks.SEA_LANTERN)) {
                level.setBlock(p, Blocks.DARK_PRISMARINE.defaultBlockState(), Hull.QUIET);
                any = true;
            }
        }
        return any;
    }

    private static void clear(ServerLevel level, BlockPos origin, int width, int height, int fromY) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = height; y >= fromY; y--) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    p.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    if (!level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Hull.QUIET);
                    }
                }
            }
        }
    }

    /** What travels with the house besides its blocks. */
    private static boolean travels(Entity e) {
        return e instanceof ItemEntity || e instanceof HangingEntity || e instanceof ArmorStand
                || e instanceof net.minecraft.world.entity.vehicle.VehicleEntity
                || e instanceof LivingEntity && e instanceof OwnableEntity o && o.getOwnerReference() != null;
    }

    /**
     * Copies the box from one place to the other: blocks with what they contain, and the things and pets in it (these are
     * moved, not copied). The water of the deep does not come along.
     */
    static void carry(ServerLevel from, BlockPos a, ServerLevel to, BlockPos b, int width, int height) {
        StructureTemplate house = new StructureTemplate();
        house.fillFromWorld(from, a, new Vec3i(width, height + 1, width), false, List.of(Blocks.WATER));
        List<CompoundTag> things = new ArrayList<>();
        for (Entity e : from.getEntitiesOfClass(Entity.class, box(a, width, height), Platforms::travels)) {
            if (e.isPassenger()) {
                continue;
            }
            net.minecraft.world.level.storage.TagValueOutput out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                    net.minecraft.util.ProblemReporter.DISCARDING, from.registryAccess());
            if (e.saveAsPassenger(out)) {
                CompoundTag tag = out.buildResult();
                things.add(tag);
                e.discard();
            }
        }
        clear(to, b, width, height, 0);
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true).setKnownShape(true)
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        house.placeInWorld(to, b, b, settings, to.getRandom(), Hull.QUIET);
        double dx = b.getX() - a.getX();
        double dy = b.getY() - a.getY();
        double dz = b.getZ() - a.getZ();
        for (CompoundTag tag : things) {
            Entity e = EntityType.loadEntityRecursive(tag, to, new EntitySpawnRequest(EntitySpawnReason.LOAD, false), x -> x);
            if (e == null) {
                continue;
            }
            if (e instanceof HangingEntity hanging) {
                hanging.setPos(hanging.getX() + dx, hanging.getY() + dy, hanging.getZ() + dz);
            } else {
                e.snapTo(e.getX() + dx, e.getY() + dy, e.getZ() + dz, e.getYRot(), e.getXRot());
            }
            to.addFreshEntity(e);
        }
    }

    /** What floated away from the house is not lost: it lands on the platform. */
    static void fish(ServerLevel sea, BlockPos a, ServerLevel up, BlockPos b, int width, int height) {
        Vec3 c = centre(b, width);
        int n = 0;
        for (ItemEntity e : sea.getEntitiesOfClass(ItemEntity.class, box(a, width, height).inflate(64.0, 160.0, 64.0))) {
            ItemEntity copy = new ItemEntity(up, c.x + (up.getRandom().nextDouble() - 0.5) * 4.0, c.y + 1.0, c.z + (up.getRandom().nextDouble() - 0.5) * 4.0, e.getItem().copy());
            copy.setDefaultPickUpDelay();
            e.discard();
            up.addFreshEntity(copy);
            n++;
        }
        if (n > 0) {
            Ondate.LOG.info("Ondate: {} things that floated away are on the platform", n);
        }
    }

    /** Puts the ground of before back; the things in the chests of the house fall on it. Returns an error, or null. */
    static @Nullable String remove(net.minecraft.server.MinecraftServer server, AbyssData d, ServerLevel level, Vec3 near) {
        AbyssData.Platform best = null;
        double bestD = Double.MAX_VALUE;
        for (AbyssData.Platform p : d.platforms) {
            if (p.dimension() == level.dimension()) {
                double dist = near.distanceToSqr(centre(p.origin(), p.width()));
                if (dist < bestD) {
                    bestD = dist;
                    best = p;
                }
            }
        }
        if (best == null) {
            return "In questa dimensione non c'è nessuna piattaforma.";
        }
        if (d.phase.running() && best.origin().equals(d.top) && best.dimension() == d.surface) {
            return "C'è una partita in corso su questa piattaforma: prima fermala.";
        }
        BlockPos o = best.origin();
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(best.width() - 1, best.height(), best.width() - 1))) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof Container c) {
                Containers.dropContents(level, p, c);
            }
        }
        clear(level, o, best.width(), best.height(), 0);
        StructureTemplate before = new StructureTemplate();
        before.load(level.registryAccess().lookupOrThrow(Registries.BLOCK), best.terrain());
        before.placeInWorld(level, o, o, new StructurePlaceSettings().setKnownShape(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING),
                level.getRandom(), Hull.QUIET);
        for (ServerPlayer p : level.players()) {
            if (box(o, best.width(), best.height()).contains(p.position())) {
                // nobody buried in the hill that is back
                BlockPos up = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.blockPosition());
                if (p.getY() < up.getY()) {
                    p.teleportTo(p.getX(), up.getY(), p.getZ());
                }
            }
        }
        d.platforms.remove(best);
        d.changed();
        Ondate.LOG.info("Ondate: platform at {} taken away", o.toShortString());
        return null;
    }

    /** True if this block is part of a platform still standing on the surface. */
    static boolean isPlatform(ServerLevel level, AbyssData d, BlockPos pos) {
        for (AbyssData.Platform p : d.platforms) {
            if (p.dimension() == level.dimension() && inFloor(p.origin(), p.width(), pos)) {
                return true;
            }
        }
        return false;
    }

    static boolean inFloor(BlockPos o, int width, BlockPos pos) {
        return pos.getY() == o.getY() && pos.getX() >= o.getX() && pos.getZ() >= o.getZ() && pos.getX() < o.getX() + width && pos.getZ() < o.getZ() + width;
    }
}
