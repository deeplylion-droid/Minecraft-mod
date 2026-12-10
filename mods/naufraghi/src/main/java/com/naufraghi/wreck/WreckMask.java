package com.naufraghi.wreck;

import com.naufraghi.Naufraghi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.io.IOException;
import java.io.InputStream;

/**
 * Which cells of the wreck template are the ship's own blocks (protected) and which hold the water
 * inside the hull (drained by the pump), from {@code naufraghi_wreck/mask.bin} (written by the same
 * script that writes the template). The same on the server and on the clients. Also the transforms
 * between template space (bow at +x) and the world, for an origin and a rotation about it.
 */
public final class WreckMask {
    private WreckMask() {
    }

    private static final int N = WreckLayout.SIZE_X * WreckLayout.SIZE_Y * WreckLayout.SIZE_Z;
    private static byte[] solid = new byte[0];
    private static byte[] water = new byte[0];
    private static boolean loaded;

    private static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        int bytes = (N + 7) / 8;
        try (InputStream in = WreckMask.class.getResourceAsStream("/naufraghi_wreck/mask.bin")) {
            if (in == null) {
                throw new IOException("missing");
            }
            byte[] all = in.readAllBytes();
            if (all.length < bytes * 2) {
                throw new IOException("short: " + all.length);
            }
            solid = java.util.Arrays.copyOfRange(all, 0, bytes);
            water = java.util.Arrays.copyOfRange(all, bytes, bytes * 2);
        } catch (IOException e) {
            Naufraghi.LOGGER.error("Cannot read the wreck's mask", e);
        }
    }

    private static boolean bit(byte[] set, int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= WreckLayout.SIZE_X || y >= WreckLayout.SIZE_Y || z >= WreckLayout.SIZE_Z) {
            return false;
        }
        load();
        int i = (y * WreckLayout.SIZE_Z + z) * WreckLayout.SIZE_X + x;
        return (i >> 3) < set.length && (set[i >> 3] & (1 << (i & 7))) != 0;
    }

    /** A block of the ship (template space). */
    public static boolean solid(int x, int y, int z) {
        return bit(solid, x, y, z);
    }

    /** Water inside the hull (template space). */
    public static boolean water(int x, int y, int z) {
        return bit(water, x, y, z);
    }

    public static boolean solid(BlockPos t) {
        return solid(t.getX(), t.getY(), t.getZ());
    }

    // ------------------------------------------------------------------ transforms

    public static BlockPos toWorld(BlockPos origin, Rotation rotation, int x, int y, int z) {
        return origin.offset(StructureTemplate.transform(new BlockPos(x, y, z), Mirror.NONE, rotation, BlockPos.ZERO));
    }

    public static BlockPos toWorld(BlockPos origin, Rotation rotation, int[] t) {
        return toWorld(origin, rotation, t[0], t[1], t[2]);
    }

    public static BlockPos toTemplate(BlockPos origin, Rotation rotation, BlockPos world) {
        return StructureTemplate.transform(world.subtract(origin), Mirror.NONE, inverse(rotation), BlockPos.ZERO);
    }

    /**
     * A point in template space (blocks, fractional) to the world, consistent with the block transform:
     * the centre of template cell (x, z) lands on the centre of the block that cell becomes.
     */
    public static net.minecraft.world.phys.Vec3 toWorld(BlockPos origin, Rotation rotation, double x, double y, double z) {
        double wx, wz;
        switch (rotation) {
            case CLOCKWISE_90 -> {
                wx = 1.0 - z;
                wz = x;
            }
            case CLOCKWISE_180 -> {
                wx = 1.0 - x;
                wz = 1.0 - z;
            }
            case COUNTERCLOCKWISE_90 -> {
                wx = z;
                wz = 1.0 - x;
            }
            default -> {
                wx = x;
                wz = z;
            }
        }
        return new net.minecraft.world.phys.Vec3(origin.getX() + wx, origin.getY() + y, origin.getZ() + wz);
    }

    /** The centre of a template cell in the world (cells rotate about their corner, so the centre moves). */
    public static net.minecraft.world.phys.Vec3 cellCentre(BlockPos origin, Rotation rotation, int x, int y, int z) {
        return toWorld(origin, rotation, x + 0.5, y, z + 0.5);
    }

    public static Rotation inverse(Rotation r) {
        return switch (r) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> r;
        };
    }

    /** A direction of template space (east = towards the bow) in the world. */
    public static net.minecraft.core.Direction toWorld(Rotation rotation, net.minecraft.core.Direction d) {
        return rotation.rotate(d);
    }
}
