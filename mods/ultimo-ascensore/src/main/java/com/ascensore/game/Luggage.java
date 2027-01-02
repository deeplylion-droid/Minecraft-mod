package com.ascensore.game;

import com.ascensore.Ascensore;
import com.ascensore.data.ModData;
import com.ascensore.data.Stash;
import com.ascensore.world.Tower;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;

/** Puts aside what the players have when they get in the lift and gives it back when they come out. */
public final class Luggage {
    private Luggage() {
    }

    /** Remembers where he is and takes his things (only once: who already has something put aside keeps that). */
    public static void take(ServerPlayer p) {
        if (p.getAttached(ModData.STASH) == null) {
            List<Stash.Entry> items = new ArrayList<>();
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty()) {
                    items.add(new Stash.Entry(i, s.copy()));
                }
            }
            ItemStack held = p.containerMenu.getCarried();
            if (!held.isEmpty()) {
                items.add(new Stash.Entry(-1, held.copy()));
                p.containerMenu.setCarried(ItemStack.EMPTY);
            }
            p.setAttached(ModData.STASH, new Stash(p.level().dimension().identifier().toString(), p.position(), p.getYRot(), p.getXRot(), p.gameMode().getId(), List.copyOf(items)));
            inv.clearContent();
            p.inventoryMenu.broadcastChanges();
        }
    }

    public static boolean has(ServerPlayer p) {
        return p.getAttached(ModData.STASH) != null;
    }

    /** Back where he was, with what he had. */
    public static void giveBack(ServerPlayer p) {
        Stash s = p.getAttached(ModData.STASH);
        if (s == null) {
            if (Tower.isHere(p.level())) {
                home(p);
            }
            return;
        }
        MinecraftServer server = p.level().getServer();
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(s.dimension())));
        if (level == null || Tower.isHere(level)) {
            home(p);
        } else {
            Vec3 at = s.at();
            p.teleportTo(level, at.x, at.y, at.z, Set.of(), s.yaw(), s.pitch(), true);
        }
        p.setGameMode(GameType.byId(s.mode()));
        Inventory inv = p.getInventory();
        for (Stash.Entry e : s.entries()) {
            ItemStack stack = e.stack().copy();
            if (e.slot() >= 0 && e.slot() < inv.getContainerSize() && inv.getItem(e.slot()).isEmpty()) {
                inv.setItem(e.slot(), stack);
            } else if (!inv.add(stack)) {
                p.drop(stack, false, Prediction.SERVER_ONLY);
            }
        }
        p.removeAttached(ModData.STASH);
        p.inventoryMenu.broadcastChanges();
        p.resetFallDistance();
        Ascensore.LOG.info("{} is out of the lift, {} stacks given back", p.getGameProfile().name(), s.entries().size());
    }

    private static void home(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        LevelData.RespawnData r = server.getRespawnData();
        ServerLevel level = server.getLevel(r.dimension());
        if (level == null) {
            level = server.overworld();
        }
        BlockPos pos = r.pos();
        p.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Set.of(), r.yaw(), 0.0F, true);
    }
}
