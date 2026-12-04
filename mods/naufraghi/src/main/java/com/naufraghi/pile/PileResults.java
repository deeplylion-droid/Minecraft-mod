package com.naufraghi.pile;

import com.naufraghi.entity.Structures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What a finished pile leaves behind. */
public final class PileResults {
    private PileResults() {
    }

    public static void create(ServerLevel level, PileRecipe recipe, Vec3 pos, float yaw) {
        if (recipe.result() instanceof PileRecipe.ItemResult ir) {
            ItemEntity e = new ItemEntity(level, pos.x, pos.y + 0.6, pos.z, ir.stack());
            e.setDeltaMovement(0.0, 0.25, 0.0);
            e.setPickUpDelay(10);
            level.addFreshEntity(e);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.x, pos.y + 0.7, pos.z, 8, 0.3, 0.2, 0.3, 0.0);
            return;
        }
        PileRecipe.StructureResult sr = (PileRecipe.StructureResult) recipe.result();
        if (sr.kind().equals("campfire")) {
            BlockPos b = BlockPos.containing(pos.x, pos.y + 0.2, pos.z);
            BlockState here = level.getBlockState(b);
            if ((here.isAir() || here.canBeReplaced()) && level.getBlockState(b.below()).isSolid()) {
                level.setBlockAndUpdate(b, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
                return;
            }
        } else {
            Entity made = Structures.create(sr.kind(), level, pos, yaw);
            if (made != null) {
                return;
            }
        }
        // could not be set down here: the item of the structure, to place it by hand
        ItemEntity e = new ItemEntity(level, pos.x, pos.y + 0.6, pos.z, new ItemStack(sr.item()));
        e.setDeltaMovement(0.0, 0.25, 0.0);
        level.addFreshEntity(e);
    }
}
