package com.prigioni.prison;

import com.prigioni.data.Side;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The places of each prison in the world (its current level's layout turned into world positions). */
public final class Places {
    private Places() {
    }

    public static @Nullable Layout layout(MinecraftServer server, Side side) {
        PrisonData data = PrisonData.get(server);
        Tier t = data.prison(side).tierEnum();
        return t.template == null ? null : Layout.get(server, t.template);
    }

    public static @Nullable Layout marketLayout(MinecraftServer server) {
        return Layout.get(server, "market");
    }

    public static @Nullable Complex complex(MinecraftServer server) {
        return PrisonData.get(server).complex();
    }

    /** A block of the plot's layout, in the world. */
    public static BlockPos block(Complex c, Side side, Layout l, BlockPos local) {
        return c.toWorld(Complex.plotU(side), Complex.PLOT_W, l.groundY, local);
    }

    /** Where to stand on a layout spot (the middle of the block, feet on its bottom). */
    public static Vec3 stand(Complex c, Side side, Layout l, BlockPos local) {
        BlockPos b = block(c, side, l, local);
        return new Vec3(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
    }

    public static BlockPos marketBlock(Complex c, Layout l, BlockPos local) {
        return c.toWorld(Complex.MARKET_U, Complex.MARKET_W, l.groundY, local);
    }

    public static @Nullable Vec3 cellStand(MinecraftServer server, Side side, int cell, boolean superCell) {
        Complex c = complex(server);
        Layout l = layout(server, side);
        if (c == null || l == null) {
            return null;
        }
        List<Layout.Cell> list = superCell ? l.superCells : l.cells;
        return cell >= 0 && cell < list.size() ? stand(c, side, l, list.get(cell).stand()) : null;
    }

    public static @Nullable BlockPos cellDoor(MinecraftServer server, Side side, int cell, boolean superCell) {
        Complex c = complex(server);
        Layout l = layout(server, side);
        if (c == null || l == null) {
            return null;
        }
        List<Layout.Cell> list = superCell ? l.superCells : l.cells;
        return cell >= 0 && cell < list.size() ? block(c, side, l, list.get(cell).door()) : null;
    }

    /** The world box of a cell's inside. */
    public static @Nullable AABB cellBox(MinecraftServer server, Side side, int cell, boolean superCell) {
        Complex c = complex(server);
        Layout l = layout(server, side);
        if (c == null || l == null) {
            return null;
        }
        List<Layout.Cell> list = superCell ? l.superCells : l.cells;
        if (cell < 0 || cell >= list.size()) {
            return null;
        }
        return box(c, side, l, list.get(cell).box());
    }

    public static AABB box(Complex c, Side side, Layout l, Layout.Box b) {
        BlockPos a = block(c, side, l, new BlockPos(b.x1(), b.y1(), b.z1()));
        BlockPos z = block(c, side, l, new BlockPos(b.x2(), b.y2(), b.z2()));
        return new AABB(Math.min(a.getX(), z.getX()), Math.min(a.getY(), z.getY()), Math.min(a.getZ(), z.getZ()),
                Math.max(a.getX(), z.getX()) + 1, Math.max(a.getY(), z.getY()) + 1, Math.max(a.getZ(), z.getZ()) + 1);
    }

    /** Inside the prison's walls (the layout's boundary; the whole plot if the layout has none). */
    public static @Nullable AABB boundary(MinecraftServer server, Side side) {
        Complex c = complex(server);
        if (c == null) {
            return null;
        }
        Layout l = layout(server, side);
        if (l == null || l.boundary == null) {
            return c.plot(side);
        }
        return box(c, side, l, l.boundary).inflate(0.0, 2.0, 0.0);
    }

    public static boolean inside(MinecraftServer server, Side side, Vec3 p) {
        AABB b = boundary(server, side);
        return b != null && b.contains(p);
    }

    /** Which plot a point is on (null: neither). */
    public static @Nullable Side plotAt(MinecraftServer server, Vec3 p) {
        Complex c = complex(server);
        if (c == null) {
            return null;
        }
        for (Side s : Side.ALL) {
            if (c.plot(s).contains(p)) {
                return s;
            }
        }
        return null;
    }

    public static boolean inMarket(MinecraftServer server, Vec3 p) {
        Complex c = complex(server);
        return c != null && c.market().contains(p);
    }

    public static List<Vec3> lineup(MinecraftServer server, Side side) {
        List<Vec3> out = new ArrayList<>();
        Complex c = complex(server);
        Layout l = layout(server, side);
        if (c != null && l != null) {
            for (BlockPos b : l.lineup) {
                out.add(stand(c, side, l, b));
            }
        }
        return out;
    }

    public static @Nullable Vec3 mugshot(MinecraftServer server, Side side) {
        Complex c = complex(server);
        Layout l = layout(server, side);
        return c == null || l == null || l.mugshot == null ? null : stand(c, side, l, l.mugshot).add(0.0, 1.0, 0.0);
    }

    public static @Nullable Vec3 busStop(MinecraftServer server, Side side) {
        Complex c = complex(server);
        Layout l = layout(server, side);
        if (c == null) {
            return null;
        }
        if (l == null) {
            return c.point(Complex.plotU(side) + Complex.PLOT_W / 2.0, 1.0, 1.0);
        }
        return stand(c, side, l, l.busStop);
    }

    public static @Nullable Vec3 gate(MinecraftServer server, Side side) {
        Complex c = complex(server);
        Layout l = layout(server, side);
        return c == null || l == null ? busStop(server, side) : stand(c, side, l, l.gate);
    }

    public static @Nullable Vec3 spawn(MinecraftServer server, Side side) {
        Complex c = complex(server);
        Layout l = layout(server, side);
        return c == null || l == null ? busStop(server, side) : stand(c, side, l, l.spawn);
    }

    public static @Nullable BlockPos canteen(MinecraftServer server, Side side) {
        Complex c = complex(server);
        Layout l = layout(server, side);
        return c == null || l == null || l.canteen == null ? null : block(c, side, l, l.canteen);
    }

    public static @Nullable BlockPos terminal(MinecraftServer server, Side side) {
        Complex c = complex(server);
        Layout l = layout(server, side);
        return c == null || l == null || l.terminal == null ? null : block(c, side, l, l.terminal);
    }

    /** A free spot in the yard (or near the gate if there is no yard). */
    public static @Nullable Vec3 yardSpot(MinecraftServer server, Side side, RandomSource r) {
        Complex c = complex(server);
        Layout l = layout(server, side);
        if (c == null || l == null) {
            return null;
        }
        if (l.yard == null) {
            return stand(c, side, l, l.gate);
        }
        Layout.Box y = l.yard;
        int x = y.x1() + r.nextInt(y.x2() - y.x1() + 1);
        int z = y.z1() + r.nextInt(y.z2() - y.z1() + 1);
        return stand(c, side, l, new BlockPos(x, y.y1(), z));
    }

    public static List<Vec3> exits(MinecraftServer server, Side side) {
        List<Vec3> out = new ArrayList<>();
        Complex c = complex(server);
        Layout l = layout(server, side);
        if (c != null && l != null) {
            for (BlockPos b : l.exits) {
                out.add(stand(c, side, l, b));
            }
            if (out.isEmpty()) {
                out.add(stand(c, side, l, l.gate));
            }
        }
        return out;
    }

    public static List<BlockPos> guardPosts(MinecraftServer server, Side side, boolean armed) {
        List<BlockPos> out = new ArrayList<>();
        Complex c = complex(server);
        Layout l = layout(server, side);
        if (c != null && l != null) {
            for (BlockPos b : armed ? l.armedPosts : l.guardPosts) {
                out.add(block(c, side, l, b));
            }
        }
        return out;
    }

    public static List<BlockPos> turretMounts(MinecraftServer server, Side side) {
        List<BlockPos> out = new ArrayList<>();
        Complex c = complex(server);
        Layout l = layout(server, side);
        if (c != null && l != null) {
            for (BlockPos b : l.turretMounts) {
                out.add(block(c, side, l, b));
            }
        }
        return out;
    }

    /** The cameras of the template (position and where they look). */
    public static List<Layout.Spot> cameras(MinecraftServer server, Side side) {
        List<Layout.Spot> out = new ArrayList<>();
        Complex c = complex(server);
        Layout l = layout(server, side);
        if (c != null && l != null) {
            for (Layout.Spot s : l.cameras) {
                out.add(new Layout.Spot(block(c, side, l, s.pos()), c.toWorld(s.facing())));
            }
        }
        return out;
    }

    /** The middle of the prison (for sounds and the bomb). */
    public static Vec3 centre(Complex c, Side side) {
        return c.point(Complex.plotU(side) + Complex.PLOT_W / 2.0 - 0.5, 1.0, Complex.PLOT_D / 2.0 - 0.5);
    }

    /** The world direction of a layout facing. */
    public static Direction facing(Complex c, Direction local) {
        return c.toWorld(local);
    }
}
