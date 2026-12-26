package com.troll.mixin;

import com.troll.creature.CreatureBody;
import com.troll.creature.CreatureFile;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The creature's body: a hitbox as big as its stage, in every pose. */
@Mixin(Avatar.class)
public abstract class AvatarMixin {
    @Inject(method = "getDefaultDimensions", at = @At("HEAD"), cancellable = true)
    private void troll$creature(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        if ((Object) this instanceof Player p && pose != Pose.SLEEPING && pose != Pose.DYING && CreatureBody.is(p)) {
            cir.setReturnValue(CreatureBody.dimensions(CreatureFile.of(p.level()), CreatureBody.stage(p).length()));
        }
    }
}
