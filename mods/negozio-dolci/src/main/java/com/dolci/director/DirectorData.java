package com.dolci.director;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;

/** Who the director is (the only player whose remote works) and the customers' ticket counter. */
public final class DirectorData extends SavedData {
    private static final String NAME = "dolci_director";

    @Nullable
    private UUID owner;
    private String ownerName = "";
    private long ticket;

    public static DirectorData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(DirectorData::load, DirectorData::new, NAME);
    }

    private static DirectorData load(CompoundTag tag) {
        DirectorData d = new DirectorData();
        d.owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        d.ownerName = tag.getString("OwnerName");
        d.ticket = tag.getLong("Ticket");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putLong("Ticket", ticket);
        return tag;
    }

    public @Nullable UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    public boolean isDirector(Player player) {
        return player.getUUID().equals(owner);
    }

    public void setOwner(@Nullable Player player) {
        owner = player == null ? null : player.getUUID();
        ownerName = player == null ? "" : player.getName().getString();
        setDirty();
    }

    public long nextTicket() {
        ticket++;
        setDirty();
        return ticket;
    }
}
