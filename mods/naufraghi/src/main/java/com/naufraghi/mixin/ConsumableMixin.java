package com.naufraghi.mixin;

import com.naufraghi.survival.ThirstLogic;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Consumable.class)
public abstract class ConsumableMixin {
    /** A bottle of fresh water (from the filter or the rain catcher) quenches thirst; so does milk, a little. */
    @Inject(method = "onConsume", at = @At("HEAD"))
    private void naufraghi$drink(Level level, LivingEntity user, ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
        if (level.isClientSide() || !(user instanceof ServerPlayer p)) {
            return;
        }
        if (stack.is(Items.POTION)) {
            PotionContents c = stack.get(DataComponents.POTION_CONTENTS);
            if (c != null && c.is(Potions.WATER)) {
                ThirstLogic.drink(p, 6);
            }
        } else if (stack.is(Items.MILK_BUCKET)) {
            ThirstLogic.drink(p, 3);
        }
    }
}
