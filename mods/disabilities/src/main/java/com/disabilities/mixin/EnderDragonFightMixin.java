package com.disabilities.mixin;

import com.disabilities.guide.Guide;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The dragon is dead (at the end of its fall, or at once with /kill): the match is over. */
@Mixin(EnderDragonFight.class)
abstract class EnderDragonFightMixin {
    @Inject(method = "setDragonKilled", at = @At("TAIL"))
    private void disabilities$dragonDead(EnderDragon dragon, CallbackInfo ci) {
        if (dragon.level() instanceof ServerLevel level) {
            Guide.dragonDown(level.getServer());
            com.disabilities.server.AllAtOnce.dragonDead(level.getServer());
        }
    }
}
