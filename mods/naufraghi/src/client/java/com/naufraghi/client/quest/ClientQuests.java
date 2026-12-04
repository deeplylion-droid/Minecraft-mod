package com.naufraghi.client.quest;

import com.naufraghi.net.Net;
import com.naufraghi.shell.ShellKind;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** What the client knows of the group's progress with Tobia (the board and its screen draw it). */
public final class ClientQuests {
    private ClientQuests() {
    }

    public static Net.QuestState state = new Net.QuestState(0, 0, false, 0, 0, -1, 0, false, 1, 0, 0, 0, 0, false, -1, 0);
    /** The shell being pinned right now (it flies onto the board) and when it started (client game time). */
    public static int pinning = -1;
    public static long pinnedAt;
    /** When the wax seals were stamped on the two cards (client game time; long ago if they were there already). */
    public static long sealedAt = Long.MIN_VALUE / 2;
    public static long dailySealedAt = Long.MIN_VALUE / 2;
    private static final ItemStack[] SHELLS = new ItemStack[ShellKind.COUNT];

    public static void receive(Net.QuestState s) {
        Minecraft mc = Minecraft.getInstance();
        if (s.lastPinned() >= 0 && mc.level != null && (s.shells() & ~state.shells()) != 0) {
            pinning = s.lastPinned();
            pinnedAt = mc.level.getGameTime();
        }
        if (mc.level != null) {
            if (s.done() && (!state.done() || s.chapter() != state.chapter())) {
                sealedAt = mc.level.getGameTime();
            }
            if (s.dailyDone() && (!state.dailyDone() || s.daily() != state.daily())) {
                dailySealedAt = mc.level.getGameTime();
            }
        }
        state = s;
    }

    /** The seal's size as it is stamped: it comes down big and settles with a bounce. */
    public static float seal(long at, long now, float partial) {
        float age = now - at + partial;
        if (age < 0.0F || age > 14.0F) {
            return 1.0F;
        }
        if (age < 4.0F) {
            return 2.6F - 1.75F * (age / 4.0F);
        }
        float t = (age - 4.0F) / 10.0F;
        return 1.0F - 0.15F * (float) Math.cos(t * Math.PI * 3.0) * (1.0F - t);
    }

    public static boolean has(ShellKind kind) {
        return (state.shells() & kind.bit()) != 0;
    }

    /** One stack per kind, kept (the board draws them every frame). */
    public static ItemStack shell(int kind) {
        if (SHELLS[kind] == null) {
            SHELLS[kind] = new ItemStack(ShellKind.byIndex(kind).item());
        }
        return SHELLS[kind];
    }
}
