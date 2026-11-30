package com.naufraghi.mixin;

import com.naufraghi.entity.Anaconda;
import com.naufraghi.entity.AnacondaPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Predicate;

/**
 * The anaconda's body pieces are found like the ender dragon's parts: crosshair, arrows, spears and
 * sword sweeps see them, every blow goes to the anaconda.
 */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;",
            at = @At("RETURN"))
    private void naufraghi$parts(@Nullable Entity except, AABB bb, Predicate<? super Entity> selector, CallbackInfoReturnable<List<Entity>> cir) {
        Level self = (Level) (Object) this;
        List<Anaconda> all = self.isClientSide() ? Anaconda.CLIENT : Anaconda.SERVER;
        if (all.isEmpty()) {
            return;
        }
        List<Entity> out = cir.getReturnValue();
        for (Anaconda a : all) {
            if (a.level() != self || a == except || !a.isAlive()) {
                continue;
            }
            if (a.distanceToSqr(bb.getCenter()) > (Anaconda.LENGTH + 4.0 + bb.getSize()) * (Anaconda.LENGTH + 4.0 + bb.getSize())) {
                continue;
            }
            for (AnacondaPart part : a.parts) {
                if (part != except && part.getBoundingBox().intersects(bb) && selector.test(part)) {
                    out.add(part);
                }
            }
        }
    }
}
