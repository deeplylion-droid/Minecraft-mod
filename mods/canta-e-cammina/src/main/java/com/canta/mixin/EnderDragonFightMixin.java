package com.canta.mixin;

import com.canta.game.Show;
import com.canta.guide.Guide;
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
    private void canta$dragonDead(EnderDragon dragon, CallbackInfo ci) {
        if (dragon.level() instanceof ServerLevel level) {
            Guide.dragonDown(level.getServer());
            Show.dragonDead(level.getServer());
        }
    }
}
