package com.troll.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    /** Is the jump key down (on the player's own client)? */
    @Accessor("jumping")
    boolean troll$jumping();
}
