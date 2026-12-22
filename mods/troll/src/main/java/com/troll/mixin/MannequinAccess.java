package com.troll.mixin;

import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The fake copy is a vanilla mannequin: its profile (the king's skin) and no "Mannequin" label under the name. */
@Mixin(Mannequin.class)
public interface MannequinAccess {
    @Invoker("setProfile")
    void troll$setProfile(ResolvableProfile profile);

    @Invoker("setHideDescription")
    void troll$setHideDescription(boolean hide);
}
