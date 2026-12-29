package com.disabilities.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerPlayer.class)
public interface ServerPlayerAccessor {
    /** Where the player was in the overworld when they went through a portal to the Nether. */
    @Accessor("enteredNetherPosition")
    Vec3 disabilities$enteredNether();
}
