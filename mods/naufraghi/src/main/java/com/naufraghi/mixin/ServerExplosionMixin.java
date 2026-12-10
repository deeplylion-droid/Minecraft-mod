package com.naufraghi.mixin;

import com.naufraghi.wreck.Wreck;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Explosions do not break the wreck (its plating and fittings are part of the story: they get repaired, not blown up). */
@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
    @Shadow
    @Final
    private ServerLevel level;

    @Inject(method = "interactWithBlocks", at = @At("HEAD"))
    private void naufraghi$spareTheWreck(List<BlockPos> targetBlocks, CallbackInfo ci) {
        targetBlocks.removeIf(pos -> Wreck.isProtected(this.level, pos));
    }
}
