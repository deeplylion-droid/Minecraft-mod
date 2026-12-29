package com.catena.client.mixin;

import com.catena.client.render.Anims;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dragged along like a sack: in first person the eyes are down there too, a hand above the grass. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    /** How low the eyes go (blocks above the feet). */
    private static final double LOW = 0.42;

    @Shadow
    private @Nullable Entity entity;
    @Shadow
    private boolean detached;
    @Shadow
    private Vec3 position;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void catena$low(float partial, CallbackInfo ci) {
        if (this.detached || this.entity == null) {
            return;
        }
        Anims.Anim a = Anims.get(this.entity.getId());
        float k = a == null ? 0.0F : a.sack(partial);
        if (k < 0.005F) {
            return;
        }
        double low = Mth.lerp((double) partial, this.entity.yo, this.entity.getY()) + LOW + Math.max(0.0F, Mth.sin(a.slid(partial) * 5.3F)) * 0.06;
        this.setPosition(new Vec3(this.position.x, Mth.lerp((double) k, this.position.y, low), this.position.z));
    }
}
