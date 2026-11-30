package com.naufraghi.entity;

import com.naufraghi.item.ModItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * A parasol of palm fronds on a pole: whoever stands under it is in the shade (no sunburn, less
 * thirst). Set it down on the beach or on the raft.
 */
public class Parasol extends Structure {
    /** How far from the pole the shade reaches, in blocks. */
    public static final double SHADE = 2.0;
    /** Height of the canopy above the pole's foot. */
    public static final double CANOPY = 2.45;

    public Parasol(EntityType<? extends Parasol> type, Level level) {
        super(type, level);
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.PARASOL);
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        return InteractionResult.PASS;
    }

    /** Is this player standing under a parasol? */
    public static boolean shades(Player p) {
        AABB box = p.getBoundingBox().inflate(SHADE + 0.5, CANOPY + 1.0, SHADE + 0.5);
        List<Parasol> near = p.level().getEntitiesOfClass(Parasol.class, box);
        double eye = p.getEyeY();
        for (Parasol par : near) {
            double dx = p.getX() - par.getX();
            double dz = p.getZ() - par.getZ();
            if (dx * dx + dz * dz <= SHADE * SHADE && eye < par.getY() + CANOPY + 0.1 && eye > par.getY() - 0.5) {
                return true;
            }
        }
        return false;
    }
}
