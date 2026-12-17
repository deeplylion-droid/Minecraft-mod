package com.prigioni.prison;

import com.mojang.serialization.Codec;
import com.prigioni.Prigioni;
import com.prigioni.data.Side;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/** The whole game, one for the world (saved on the overworld): where the complex is and its two prisons. */
public final class PrisonData extends SavedData {
    public static final Codec<PrisonData> CODEC = CompoundTag.CODEC.xmap(PrisonData::new, PrisonData::save);
    public static final SavedDataType<PrisonData> TYPE = new SavedDataType<>(Prigioni.id("prisons"), PrisonData::new, CODEC, null);

    public boolean built;
    public BlockPos origin = BlockPos.ZERO;
    public Direction facing = Direction.SOUTH;
    public final Prison[] prisons = {new Prison(Side.POOR), new Prison(Side.RICH)};
    /** The market's seller. */
    public @Nullable UUID seller;
    /** The bomb: who dropped it on whom, and when (0 = never). */
    public long nukeAt;
    public int nukeTarget = -1;
    public int nukeFrom = -1;
    public @Nullable UUID nukeFlyer;

    public PrisonData() {
    }

    private PrisonData(CompoundTag t) {
        this.built = t.getBooleanOr("built", false);
        this.origin = BlockPos.of(t.getLongOr("origin", 0L));
        this.facing = Direction.from2DDataValue(t.getIntOr("facing", 0));
        for (Prison p : this.prisons) {
            t.getCompound(p.side.id()).ifPresent(p::load);
        }
        this.seller = Prison.parse(t.getStringOr("seller", ""));
        this.nukeAt = t.getLongOr("nuke_at", 0L);
        this.nukeTarget = t.getIntOr("nuke_target", -1);
        this.nukeFrom = t.getIntOr("nuke_from", -1);
        this.nukeFlyer = Prison.parse(t.getStringOr("nuke_flyer", ""));
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("built", this.built);
        t.putLong("origin", this.origin.asLong());
        t.putInt("facing", this.facing.get2DDataValue());
        for (Prison p : this.prisons) {
            t.put(p.side.id(), p.save());
        }
        if (this.seller != null) {
            t.putString("seller", this.seller.toString());
        }
        t.putLong("nuke_at", this.nukeAt);
        t.putInt("nuke_target", this.nukeTarget);
        t.putInt("nuke_from", this.nukeFrom);
        if (this.nukeFlyer != null) {
            t.putString("nuke_flyer", this.nukeFlyer.toString());
        }
        return t;
    }

    public static PrisonData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Prison prison(Side side) {
        return this.prisons[side.ordinal()];
    }

    public @Nullable Complex complex() {
        return this.built ? new Complex(this.origin, this.facing) : null;
    }

    public void changed() {
        this.setDirty();
    }
}
