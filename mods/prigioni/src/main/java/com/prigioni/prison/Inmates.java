package com.prigioni.prison;

import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Role;
import com.prigioni.data.Side;
import com.prigioni.data.Stash;
import com.prigioni.item.ModItems;
import com.prigioni.net.Sync;
import com.prigioni.npc.Prisoner;
import com.prigioni.server.Chooser;
import com.prigioni.util.Fx;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The prisoners who are players: they hand in what they had (given back when free), get a cell (the prison is
 * paid as for any prisoner), and can try to get out with the spoon, in a riot, or through a hole. Out of the
 * cell they are on the run: guards, turrets and directors chase them; far enough away they are free, and choose
 * again what to be.
 */
public final class Inmates {
    private Inmates() {
    }

    /** Free when this far from the prison's middle. */
    public static final double FREE_AT = 70.0;
    /** Players waiting on the road for their prison to be rebuilt (or for a free cell). */
    private static final Set<UUID> WAITING = new HashSet<>();

    /** A player becomes a prisoner of {@code side}. */
    public static void admit(ServerPlayer sp, Side side) {
        MinecraftServer server = sp.level().getServer();
        stash(sp);
        sp.setAttached(ModData.ON_THE_RUN, 0L);
        // a spoon in the sock: found if the prison has guards (half the times)
        boolean found = Census.guards(side) > 0 && sp.getRandom().nextBoolean();
        if (!found) {
            sp.getInventory().add(new ItemStack(ModItems.SPOON));
        }
        sp.connection.send(new ClientboundSetTitlesAnimationPacket(8, 70, 20));
        sp.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("prigioni.inmate.title").withStyle(ChatFormatting.GOLD)));
        sp.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable(found ? "prigioni.inmate.spoon_found" : "prigioni.inmate.spoon_hidden")
                .withStyle(ChatFormatting.GRAY)));
        if (!lockUp(sp, side, true)) {
            WAITING.add(sp.getUUID());
            Vec3 stop = Places.busStop(server, side);
            if (stop != null) {
                sp.teleportTo(stop.x, stop.y, stop.z);
            }
            sp.sendSystemMessage(Component.translatable("prigioni.inmate.no_cell").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Into the cell (the same one if it has it), the door shut. {@code pay}: the prison earns as for a new prisoner. */
    public static boolean lockUp(ServerPlayer sp, Side side, boolean pay) {
        MinecraftServer server = sp.level().getServer();
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        if (p.building() || p.tier == 0) {
            return false;
        }
        int cell = Prisons.claimCell(server, side, sp.getUUID(), false);
        if (cell < 0) {
            return false;
        }
        Vec3 stand = Places.cellStand(server, side, cell, false);
        BlockPos door = Places.cellDoor(server, side, cell, false);
        if (stand == null) {
            return false;
        }
        sp.teleportTo(stand.x, stand.y, stand.z);
        if (door != null) {
            Prisoner.setDoor((ServerLevel) sp.level(), door, false);
        }
        sp.setAttached(ModData.ON_THE_RUN, 0L);
        WAITING.remove(sp.getUUID());
        if (pay) {
            Money.income(server, side, Money.scaled(server, p.tierEnum().income), sp);
            p.arrivals++;
        }
        data.changed();
        Sync.dirty();
        return true;
    }

    /** The prison is rebuilding itself: they wait on the road. */
    public static void waitOutside(ServerPlayer sp) {
        WAITING.add(sp.getUUID());
        sp.setAttached(ModData.ON_THE_RUN, 0L);
    }

    public static void afterRebuild(MinecraftServer server, Side side) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (ModData.prisonerSide(sp) == side && WAITING.contains(sp.getUUID())) {
                lockUp(sp, side, false);
            }
        }
    }

    /** Free (escaped, or the prison was blown up): their things back, and they choose again. */
    public static void free(ServerPlayer sp, boolean escaped) {
        free(sp, escaped, true);
    }

    public static void free(ServerPlayer sp, boolean escaped, boolean reopen) {
        MinecraftServer server = sp.level().getServer();
        Side side = ModData.prisonerSide(sp);
        if (side != null) {
            PrisonData.get(server).prison(side).free(sp.getUUID());
            PrisonData.get(server).changed();
        }
        WAITING.remove(sp.getUUID());
        sp.setAttached(ModData.ON_THE_RUN, 0L);
        sp.removeAttached(ModData.STUNNED);
        Arrests.unfreeze(sp);
        Inventory inv = sp.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(ModItems.SPOON)) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        restore(sp);
        sp.connection.send(new ClientboundSetTitlesAnimationPacket(8, 70, 20));
        sp.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(escaped ? "prigioni.inmate.free" : "prigioni.inmate.blown")
                .withStyle(ChatFormatting.GREEN)));
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.CROWD_CHEER, SoundSource.PLAYERS, 1.0F, 1.0F);
        if (escaped && side != null) {
            Prisons.escaped(server, side, sp);
        }
        if (reopen) {
            sp.setAttached(ModData.ROLE, Role.NONE);
            Chooser.refreshTeam(sp);
            Chooser.open(sp);
        }
        Sync.dirty();
    }

    public static void freeAll(MinecraftServer server, Side side) {
        for (ServerPlayer sp : new ArrayList<>(server.getPlayerList().getPlayers())) {
            if (ModData.prisonerSide(sp) == side) {
                free(sp, false);
            }
        }
    }

    // ------------------------------------------------------------------ each half second

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        if (now % 10 != 0) {
            return;
        }
        Complex c = Places.complex(server);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            Side side = ModData.prisonerSide(sp);
            Arrests.tickStun(sp);
            if (side == null || c == null || sp.level() != level) {
                continue;
            }
            Prison p = PrisonData.get(server).prison(side);
            if (WAITING.contains(sp.getUUID())) {
                if (now % 40 == 0) {
                    lockUp(sp, side, false);
                }
                continue;
            }
            int cell = p.cellOf(sp.getUUID());
            if (cell < 0) {
                // lost the cell (the prison changed): find another
                if (!lockUp(sp, side, false)) {
                    WAITING.add(sp.getUUID());
                }
                continue;
            }
            boolean run = ModData.onTheRun(sp);
            AABB box = Places.cellBox(server, side, cell, false);
            boolean inCell = box != null && box.inflate(0.4, 0.5, 0.4).contains(sp.position());
            boolean inside = Places.inside(server, side, sp.position());
            if (!run) {
                if (!inCell && !(p.rioting && inside)) {
                    // out: on the run
                    com.prigioni.Prigioni.LOG.info("Player {} is on the run from the {} prison", sp.getScoreboardName(), side);
                    sp.setAttached(ModData.ON_THE_RUN, now);
                    Prisons.alarm(server, side, sp);
                    Fx.bannerTo(sp, "prigioni.banner.you_run", 0xFFAA33, 50, Fx.SOUND_NONE);
                }
            } else if (inCell) {
                sp.setAttached(ModData.ON_THE_RUN, 0L);
                Prisons.endAlarmIfQuiet(server, side);
            } else if (sp.position().distanceTo(Places.centre(c, side)) > FREE_AT) {
                com.prigioni.Prigioni.LOG.info("Player {} got away from the {} prison", sp.getScoreboardName(), side);
                free(sp, true);
            }
        }
    }

    // ------------------------------------------------------------------ belongings

    private static void stash(ServerPlayer p) {
        Inventory inv = p.getInventory();
        List<Stash.Entry> entries = new ArrayList<>(p.getAttachedOrElse(ModData.STASH, Stash.EMPTY).entries());
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) {
                entries.add(new Stash.Entry(i, s.copy()));
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        p.setAttached(ModData.STASH, new Stash(entries));
    }

    private static void restore(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (Stash.Entry e : p.getAttachedOrElse(ModData.STASH, Stash.EMPTY).entries()) {
            ItemStack s = e.stack().copy();
            if (e.slot() >= 0 && e.slot() < inv.getContainerSize() && inv.getItem(e.slot()).isEmpty()) {
                inv.setItem(e.slot(), s);
            } else if (!inv.add(s)) {
                p.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
        p.removeAttached(ModData.STASH);
    }
}
