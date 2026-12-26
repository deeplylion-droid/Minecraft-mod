package com.troll.client.mixin;

import com.troll.client.creature.CreatureClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The creature's left button is a bite: its jaws shut on the screen, whatever they catch. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"))
    private void troll$bite(CallbackInfoReturnable<Boolean> cir) {
        if (CreatureClient.is()) {
            CreatureClient.bite();
        }
    }
}
