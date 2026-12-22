package com.ondate.mixin;

import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a phantom flies: it steers towards this point and nothing else (its move control ignores the wanted position). */
@Mixin(Phantom.class)
public interface PhantomAccessor {
    @Accessor("moveTargetPoint")
    void ondate$flyTo(Vec3 point);
}
