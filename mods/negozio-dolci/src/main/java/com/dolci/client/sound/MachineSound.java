package com.dolci.client.sound;

import com.dolci.deco.CandyMachineBlock;
import com.dolci.registry.ModBlocks;
import com.dolci.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

/** The hum of a running cotton candy machine. */
public class MachineSound extends AbstractTickableSoundInstance {
    private static final Set<BlockPos> PLAYING = new HashSet<>();
    private final BlockPos pos;

    private MachineSound(BlockPos pos) {
        super(ModSounds.MACHINE_LOOP.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.pos = pos.immutable();
        this.looping = true;
        this.delay = 0;
        this.volume = 0.7F;
        this.x = pos.getX() + 0.5;
        this.y = pos.getY() + 0.5;
        this.z = pos.getZ() + 0.5;
    }

    /** Starts the hum for a machine if it is not on yet. */
    public static void ensure(BlockPos pos) {
        if (PLAYING.add(pos.immutable())) {
            Minecraft.getInstance().getSoundManager().play(new MachineSound(pos));
        }
    }

    @Override
    public void tick() {
        var level = Minecraft.getInstance().level;
        BlockState state = level == null ? null : level.getBlockState(pos);
        if (state == null || !state.is(ModBlocks.CANDY_MACHINE.get()) || !state.getValue(CandyMachineBlock.RUNNING)) {
            PLAYING.remove(pos);
            stop();
        }
    }

    public static void clear() {
        PLAYING.clear();
    }
}
