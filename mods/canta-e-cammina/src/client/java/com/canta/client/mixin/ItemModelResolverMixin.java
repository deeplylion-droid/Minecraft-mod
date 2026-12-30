package com.canta.client.mixin;

import com.canta.client.ClientShow;
import com.canta.Canta;
import com.canta.item.ModItems;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The rings of the microphone are green or red like the light, without the hand going down and up as for another item. */
@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {
    @Unique
    private static final Identifier canta$GREEN = Canta.id("microfono_verde");
    @Unique
    private static final Identifier canta$RED = Canta.id("microfono_rosso");

    @ModifyExpressionValue(method = "appendItemLayers", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
    private Object canta$light(Object model, @Local(argsOnly = true) ItemStack item) {
        if (item.is(ModItems.MICROPHONE) && ClientShow.counts()) {
            return ClientShow.green() ? canta$GREEN : canta$RED;
        }
        return model;
    }
}
