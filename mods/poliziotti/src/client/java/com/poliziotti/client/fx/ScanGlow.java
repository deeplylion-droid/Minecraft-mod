package com.poliziotti.client.fx;

import com.poliziotti.net.Net;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.client.Minecraft;

/**
 * The crime scanner's answer: for a few seconds the crooks around glow red and the suspects yellow,
 * through the walls (only the cop who scanned sees it).
 */
public final class ScanGlow {
    private ScanGlow() {
    }

    public static final int CROOK = 0xFFFF3030;
    public static final int SUSPECT = 0xFFFFD030;

    private static final Int2IntOpenHashMap COLOR = new Int2IntOpenHashMap();
    private static final Int2LongOpenHashMap UNTIL = new Int2LongOpenHashMap();

    public static void receive(Net.Scan p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long until = mc.level.getGameTime() + p.ticks();
        for (int id : p.suspects()) {
            COLOR.put(id, SUSPECT);
            UNTIL.put(id, until);
        }
        for (int id : p.crooks()) {
            COLOR.put(id, CROOK);
            UNTIL.put(id, until);
        }
    }

    /** The outline colour of this entity now (0: none). */
    public static int color(int id) {
        if (COLOR.isEmpty()) {
            return 0;
        }
        Minecraft mc = Minecraft.getInstance();
        long until = UNTIL.get(id);
        if (mc.level == null || until == 0L) {
            return 0;
        }
        if (mc.level.getGameTime() > until) {
            COLOR.remove(id);
            UNTIL.remove(id);
            return 0;
        }
        return COLOR.get(id);
    }

    public static void reset() {
        COLOR.clear();
        UNTIL.clear();
    }
}
