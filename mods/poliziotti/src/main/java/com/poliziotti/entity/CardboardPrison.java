package com.poliziotti.entity;

import com.poliziotti.ModSounds;
import com.poliziotti.item.ModItems;
import com.poliziotti.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The 1 € prison: a cardboard box with "PRIGIONE" written on it in marker. One crook; out in two or three minutes. */
public class CardboardPrison extends Prison {
    /** The crook stands this far down, so only its head peeks out of the open top. */
    public static final double SINK = -0.32;

    public CardboardPrison(EntityType<? extends CardboardPrison> type, Level level) {
        super(type, level);
    }

    @Override
    public int capacity() {
        return 1;
    }

    @Override
    public Item item() {
        return ModItems.CARDBOARD_PRISON;
    }

    @Override
    protected Vec3 slot(int i) {
        return new Vec3(0, SINK, 0);
    }

    @Override
    protected void welcome(ServerLevel level, Crook crook) {
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.CARDBOARD, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** The crook tears its way out: the box is done for. */
    public void burst(ServerLevel level, Crook crook) {
        Fx.send(level, Fx.RIP, this, null, this.position().add(0, 0.6, 0), 1.0F, 64.0);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.CARDBOARD_RIP, SoundSource.BLOCKS, 1.4F, 1.0F);
        crook.stopRiding();
        crook.teleportTo(this.getX(), this.getY(), this.getZ());
        this.discard();
    }
}
