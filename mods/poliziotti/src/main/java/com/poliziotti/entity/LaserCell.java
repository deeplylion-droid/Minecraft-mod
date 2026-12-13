package com.poliziotti.entity;

import com.poliziotti.ModSounds;
import com.poliziotti.item.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The 1,000,000 € prison: a golden cell with red laser bars and a wall for the mugshots. Four crooks, nobody gets out. */
public class LaserCell extends Prison {
    /** Height of the floor the crooks stand on. */
    public static final double FLOOR = 0.1875;

    public LaserCell(EntityType<? extends LaserCell> type, Level level) {
        super(type, level);
    }

    @Override
    public int capacity() {
        return 4;
    }

    @Override
    public Item item() {
        return ModItems.LASER_CELL;
    }

    @Override
    protected Vec3 slot(int i) {
        // two in the back row, two in front
        double right = (i % 2 == 0 ? -0.5 : 0.5);
        double forward = i < 2 ? -0.45 : 0.4;
        return new Vec3(right, FLOOR, forward);
    }

    @Override
    protected void welcome(ServerLevel level, Crook crook) {
        flash(level, crook);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.LASER_ON, SoundSource.BLOCKS, 1.0F, 1.0F);
        // the siren on the roof wails once (heard within 32 blocks)
        level.playSound(null, this.getX(), this.getY() + 2.5, this.getZ(), ModSounds.SIREN, SoundSource.BLOCKS, 2.0F, 1.0F);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (this.tickCount % 60 == 0 && this.inmates() > 0) {
            level.playSound(null, this.getX(), this.getY() + 1, this.getZ(), ModSounds.LASER_HUM, SoundSource.BLOCKS, 0.35F, 1.0F);
        }
    }
}
