package com.prigioni.block;

import com.prigioni.ModSounds;
import com.prigioni.prison.Prisons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A cell door of iron bars. Only the directors of the prison it stands in open it by hand (and the guards, and
 * the code when a prisoner goes in or out); for everybody else it is locked.
 */
public class CellDoorBlock extends DoorBlock {
    public CellDoorBlock(BlockBehaviour.Properties properties) {
        super(BlockSetType.IRON, properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof net.minecraft.server.level.ServerLevel && player instanceof ServerPlayer sp) {
            if (!Prisons.mayOpenDoor(sp, pos)) {
                Prisons.denied(sp, "prigioni.door.locked");
                return InteractionResult.FAIL;
            }
            this.setOpen(player, level, state, pos, !this.isOpen(state));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void setOpen(@Nullable Entity source, Level level, BlockState state, BlockPos pos, boolean open) {
        if (state.is(this) && state.getValue(OPEN) != open) {
            super.setOpen(source, level, state, pos, open);
            level.playSound(null, pos, open ? ModSounds.CELL_DOOR_OPEN : ModSounds.CELL_DOOR_CLOSE, SoundSource.BLOCKS, 0.9F,
                    0.9F + level.getRandom().nextFloat() * 0.2F);
        }
    }
}
