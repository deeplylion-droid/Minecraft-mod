package com.letale.mixin;

import com.letale.hazard.Food;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What was just eaten or drunk (raw meat, river water, golden apples...). */
@Mixin(Consumable.class)
public abstract class ConsumableMixin {
    @Inject(method = "onConsume", at = @At("HEAD"))
    private void letale$eaten(Level level, LivingEntity user, ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
        if (level instanceof ServerLevel server) {
            Food.eaten(server, user, stack);
        }
    }
}
