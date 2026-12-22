package com.ondate.mixin;

import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The creatures of a game are loaded back from the world even in Peaceful: a dedicated server restarts with the
 * difficulty of server.properties, and vanilla would skip every hostile creature saved in the chunks ("Skipping
 * Entity with id ..."), losing the wave and the boss for good. The game then puts the difficulty back to Normal.
 */
@Mixin(EntityType.class)
abstract class EntityTypeMixin {
    @ModifyVariable(method = "create(Lnet/minecraft/world/level/storage/ValueInput;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/EntitySpawnRequest;)Ljava/util/Optional;",
            at = @At("HEAD"), argsOnly = true)
    private static EntitySpawnRequest ondate$keepRaiders(EntitySpawnRequest request, ValueInput input, Level level, EntitySpawnRequest original) {
        if (!request.ignoreChecks() && input.child("fabric:attachments").flatMap(a -> a.child("ondate:ondata")).isPresent()) {
            return new EntitySpawnRequest(request.reason(), true);
        }
        return request;
    }
}
