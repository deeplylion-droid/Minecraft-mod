package com.naufraghi.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.naufraghi.world.PlacedStructure;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.commands.PlaceCommand;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;

/**
 * {@code /place structure} gives a structure only the chunk it is asked for: the mod's structures
 * ({@link PlacedStructure}) want the exact block, and who asked (to tell them why not, and to turn towards
 * them), so the command's request is kept for the length of the call.
 */
@Mixin(PlaceCommand.class)
public abstract class PlaceCommandMixin {
    @WrapMethod(method = "placeStructure")
    private static int naufraghi$request(CommandSourceStack source, Holder.Reference<Structure> structure, BlockPos pos, Operation<Integer> original) {
        PlacedStructure.commandStarts(source, pos);
        try {
            return original.call(source, structure, pos);
        } finally {
            PlacedStructure.commandEnds();
        }
    }
}
