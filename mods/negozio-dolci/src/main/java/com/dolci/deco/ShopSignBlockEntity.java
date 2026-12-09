package com.dolci.deco;

import com.dolci.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The text of the sign, its colours (one of {@link #STYLES} looks) and the light bulbs. */
public class ShopSignBlockEntity extends BlockEntity {
    public static final int STYLES = 6;
    public static final int MAX_LENGTH = 24;

    private String text = "DOLCI";
    private int style;
    private boolean bulbs = true;

    public ShopSignBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHOP_SIGN.get(), pos, state);
    }

    public String text() {
        return text;
    }

    public int style() {
        return style;
    }

    public boolean bulbs() {
        return bulbs;
    }

    public void edit(String text, int style, boolean bulbs) {
        String clean = text.replaceAll("[\\p{Cntrl}§]", "").trim();
        if (clean.length() > MAX_LENGTH) {
            clean = clean.substring(0, MAX_LENGTH);
        }
        this.text = clean;
        this.style = Math.floorMod(style, STYLES);
        this.bulbs = bulbs;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Text")) {
            text = tag.getString("Text");
        }
        style = Math.floorMod(tag.getInt("Style"), STYLES);
        bulbs = !tag.contains("Bulbs") || tag.getBoolean("Bulbs");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Text", text);
        tag.putInt("Style", style);
        tag.putBoolean("Bulbs", bulbs);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2.5, 0.5, 2.5);
    }
}
