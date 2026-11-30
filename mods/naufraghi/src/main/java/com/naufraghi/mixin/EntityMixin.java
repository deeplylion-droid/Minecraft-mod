package com.naufraghi.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.naufraghi.raft.Rafts;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;

/**
 * The raft tiles are solid: every moving entity (players, mobs, items) collides with them as with
 * blocks, so you can walk on a raft while it sails.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @WrapOperation(method = "collide", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<VoxelShape> naufraghi$raftTiles(Level level, Entity self, AABB area, Operation<List<VoxelShape>> original) {
        List<VoxelShape> list = original.call(level, self, area);
        List<VoxelShape> rafts = Rafts.shapes((Entity) (Object) this, area);
        if (rafts.isEmpty()) {
            return list;
        }
        List<VoxelShape> all = new ArrayList<>(list.size() + rafts.size());
        all.addAll(list);
        all.addAll(rafts);
        return all;
    }
}
