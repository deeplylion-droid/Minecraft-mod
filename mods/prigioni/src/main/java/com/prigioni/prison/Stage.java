package com.prigioni.prison;

import com.prigioni.Prigioni;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Keeps the whole complex running while someone plays near it: the two prisons and the market stay "simulated"
 * (creatures move) even when the directors are far from their own prison, so a bus called by phone arrives and the
 * new prisoners walk to their cells. Without it a bus called for the far prison stood still where it appeared.
 */
public final class Stage {
    private Stage() {
    }

    /** How far from the complex a player keeps it running (blocks). */
    public static final double REACH = 600.0;
    /** Ticket radius on a plot's middle: the chunks up to 3 away (the whole plot and a margin) are simulated. */
    private static final int PLOT_RADIUS = 5;
    private static final int MARKET_RADIUS = 4;

    private static @Nullable TicketType ticket;
    /** The tickets placed now: chunk -> radius. */
    private static final Map<ChunkPos, Integer> HELD = new HashMap<>();

    public static void init() {
        ticket = Registry.register(BuiltInRegistries.TICKET_TYPE, Prigioni.id("complex"),
                new TicketType(0L, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION));
    }

    public static void tick(MinecraftServer server) {
        if (ticket == null || server.getTickCount() % 20 != 0) {
            return;
        }
        ServerLevel level = server.overworld();
        Complex c = Places.complex(server);
        Map<ChunkPos, Integer> want = new HashMap<>();
        if (c != null && someoneNear(level, c)) {
            want.put(ChunkPos.containing(net.minecraft.core.BlockPos.containing(c.point(Complex.PLOT_W / 2.0, 0.0, Complex.PLOT_D / 2.0))), PLOT_RADIUS);
            want.put(ChunkPos.containing(net.minecraft.core.BlockPos.containing(c.point(Complex.RICH_U + Complex.PLOT_W / 2.0, 0.0, Complex.PLOT_D / 2.0))), PLOT_RADIUS);
            want.put(ChunkPos.containing(net.minecraft.core.BlockPos.containing(c.point(Complex.MARKET_U + Complex.MARKET_W / 2.0, 0.0, Complex.MARKET_W / 2.0))), MARKET_RADIUS);
        }
        if (want.equals(HELD)) {
            return;
        }
        for (Map.Entry<ChunkPos, Integer> e : HELD.entrySet()) {
            level.getChunkSource().removeTicketWithRadius(ticket, e.getKey(), e.getValue());
        }
        for (Map.Entry<ChunkPos, Integer> e : want.entrySet()) {
            level.getChunkSource().addTicketWithRadius(ticket, e.getKey(), e.getValue());
        }
        HELD.clear();
        HELD.putAll(want);
        Prigioni.LOG.info(want.isEmpty() ? "The complex rests (nobody near)" : "The complex runs ({} areas)", want.size());
    }

    /** The server stopped: the tickets go with it (they are not saved), forget them. */
    public static void stopped() {
        HELD.clear();
    }

    private static boolean someoneNear(ServerLevel level, Complex c) {
        Vec3 mid = c.point(Complex.RICH_U / 2.0 + Complex.PLOT_W / 2.0, 0.0, Complex.PLOT_D / 2.0);
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(mid) < REACH * REACH) {
                return true;
            }
        }
        return false;
    }
}
