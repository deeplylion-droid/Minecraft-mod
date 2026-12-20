package com.letale.mixin;

import com.letale.hazard.Food;
import com.letale.hazard.Hazards;
import com.letale.illness.Illnesses;
import com.letale.leprosy.LeperPart;
import com.letale.leprosy.Leprosy;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * What was just eaten or drunk (raw meat, river water, golden apples, the illnesses...). A leper
 * without his nose tastes nothing: the food fills him only half.
 */
@Mixin(Consumable.class)
public abstract class ConsumableMixin {
    @Unique
    private static float letale$saturation = -1.0F;

    @Inject(method = "onConsume", at = @At("HEAD"))
    private void letale$eaten(Level level, LivingEntity user, ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
        if (level instanceof ServerLevel server) {
            Food.eaten(server, user, stack);
            if (user instanceof ServerPlayer p) {
                Illnesses.eaten(p, stack);
                letale$saturation = stack.has(DataComponents.FOOD) && Leprosy.missing(p, LeperPart.NOSE)
                        ? p.getFoodData().getSaturationLevel() : -1.0F;
            }
        }
    }

    @Inject(method = "onConsume", at = @At("RETURN"))
    private void letale$noNose(Level level, LivingEntity user, ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
        if (letale$saturation >= 0.0F && user instanceof ServerPlayer p) {
            float before = letale$saturation;
            letale$saturation = -1.0F;
            float gained = p.getFoodData().getSaturationLevel() - before;
            if (gained > 0.0F) {
                p.getFoodData().setSaturation(before + gained * 0.5F);
                Hazards.note(p, "letale.leper.no_taste");
            }
        }
    }
}
