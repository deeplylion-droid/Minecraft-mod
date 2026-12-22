package com.ondate.mixin;

import com.ondate.ai.Horde;
import com.ondate.game.Game;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The explosions of the creatures of the waves (a creeper) break only what the others could break: the weak
 * blocks of the scenario, near the bunker. Stone and metal hold, and the rest of the world is not touched.
 */
@Mixin(Entity.class)
abstract class EntityMixin {
    @Inject(method = "shouldBlockExplode", at = @At("HEAD"), cancellable = true)
    private void ondate$weakOnly(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float power,
                                 CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!Horde.isRaider(self)) {
            return;
        }
        Game.View view = Game.view();
        if (view == null) {
            cir.setReturnValue(false);
            return;
        }
        double r = view.scenario().bunkerRadius() + 4.0;
        boolean near = pos.distSqr(view.centre()) <= r * r;
        cir.setReturnValue(near && view.scenario().breakSeconds(state) >= 0.0F);
    }
}
