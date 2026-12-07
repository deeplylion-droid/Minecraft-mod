package com.natale.item;

import com.natale.entity.ModEntities;
import com.natale.entity.Sleigh;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Puts Santa's sleigh on the ground, facing away from whoever places it. */
public class SleighItem extends Item {
    public SleighItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getClickedFace() != Direction.UP) {
            return InteractionResult.PASS;
        }
        if (context.getLevel() instanceof ServerLevel level) {
            Sleigh sleigh = ModEntities.SLEIGH.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
            if (sleigh == null) {
                return InteractionResult.FAIL;
            }
            Vec3 at = context.getClickLocation();
            float yaw = context.getPlayer() == null ? 0.0F : context.getPlayer().getYRot();
            sleigh.snapTo(at.x, at.y, at.z, yaw, 0.0F);
            if (!level.noCollision(sleigh, sleigh.getBoundingBox())) {
                return InteractionResult.FAIL;
            }
            level.addFreshEntity(sleigh);
            if (context.getPlayer() != null && !context.getPlayer().isCreative()) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("natale.sleigh.tip").withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("natale.sleigh.tip2").withStyle(ChatFormatting.GRAY));
    }
}
