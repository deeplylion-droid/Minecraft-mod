package com.letale.mixin;

import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LargeFireball.class)
public interface LargeFireballAccessor {
    @Accessor("explosionPower")
    int letale$power();

    @Accessor("explosionPower")
    void letale$setPower(int power);
}
