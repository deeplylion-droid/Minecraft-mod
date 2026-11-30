package com.naufraghi.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.naufraghi.item.ModItems;
import com.naufraghi.survival.IslandInteractions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.BottleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A glass bottle filled in the sea holds sea water, not drinking water. */
@Mixin(BottleItem.class)
public abstract class BottleItemMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/alchemy/PotionContents;createItemStack(Lnet/minecraft/world/item/Item;Lnet/minecraft/core/Holder;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack naufraghi$seaWater(Item item, Holder<Potion> potion, Operation<ItemStack> original, @Local(argsOnly = true) Level level,
                                         @Local BlockPos pos) {
        if (IslandInteractions.isSalty(level, pos)) {
            return new ItemStack(ModItems.SALT_WATER_BOTTLE);
        }
        return original.call(item, potion);
    }
}
