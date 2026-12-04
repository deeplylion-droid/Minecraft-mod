package com.naufraghi.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Creates the structures built from piles (and set down by their items). */
public final class Structures {
    private Structures() {
    }

    public static @Nullable EntityType<? extends Entity> type(String kind) {
        return switch (kind) {
            case "water_filter" -> ModEntities.WATER_FILTER;
            case "sail" -> ModEntities.SAIL;
            case "anchor" -> ModEntities.ANCHOR;
            case "rain_catcher" -> ModEntities.RAIN_CATCHER;
            case "crate" -> ModEntities.CRATE;
            case "grill" -> ModEntities.GRILL;
            case "fish_trap" -> ModEntities.FISH_TRAP;
            case "parasol" -> ModEntities.PARASOL;
            case "board" -> ModEntities.BOARD;
            case "hammock" -> ModEntities.HAMMOCK;
            case "pyre" -> ModEntities.PYRE;
            case "crab_track" -> ModEntities.CRAB_TRACK;
            case "volley_net" -> ModEntities.VOLLEY_NET;
            default -> null;
        };
    }

    /** A new structure at {@code pos}, facing {@code yaw}; on a raft if it stands on one. Null if this kind cannot be made here. */
    public static @Nullable Entity create(String kind, ServerLevel level, Vec3 pos, float yaw) {
        if (kind.equals("raft")) {
            return Raft.launch(level, pos);
        }
        EntityType<? extends Entity> type = type(kind);
        if (type == null) {
            return null;
        }
        Entity e = type.create(level, EntitySpawnReason.TRIGGERED);
        if (e == null) {
            return null;
        }
        if (e instanceof CrabTrack || e instanceof VolleyNet) {
            // long and narrow: it lies square to the compass
            yaw = Math.round(yaw / 90.0F) * 90.0F;
        }
        e.snapTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        level.addFreshEntity(e);
        if (e instanceof Structure s) {
            Raft raft = Raft.under(level, pos);
            if (raft != null) {
                s.setPos(pos.x, raft.deckY(), pos.z);
                s.attachTo(raft);
            }
        }
        return e;
    }
}
