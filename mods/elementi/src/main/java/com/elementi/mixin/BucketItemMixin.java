package com.elementi.mixin;

import com.elementi.element.Exclusive;
import com.elementi.rule.Exclusives;
import com.elementi.rule.Rules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only water pours water. */
@Mixin(BucketItem.class)
abstract class BucketItemMixin {
    @Shadow
    @Final
    private Fluid content;

    @Inject(method = "emptyContents", at = @At("HEAD"), cancellable = true)
    private void elementi$onlyWater(@Nullable LivingEntity user, Level level, BlockPos pos, @Nullable BlockHitResult hit, CallbackInfoReturnable<Boolean> cir) {
        if (user instanceof Player p && this.content.is(FluidTags.WATER)) {
            if (!Rules.can(p, Exclusive.WATER)) {
                Exclusives.cannot(p, Exclusive.WATER);
                cir.setReturnValue(false);
            } else if (p instanceof ServerPlayer sp) {
                Exclusives.done(sp, Exclusive.WATER);
            }
        }
    }
}
