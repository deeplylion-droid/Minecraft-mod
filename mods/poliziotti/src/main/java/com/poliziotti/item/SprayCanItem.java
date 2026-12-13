package com.poliziotti.item;

import com.poliziotti.ModSounds;
import com.poliziotti.crime.Director;
import com.poliziotti.entity.Graffiti;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;

/** Taken from a crook: right click on a wall (2 x 2 free) and you leave a graffiti too. */
public class SprayCanItem extends Item {
    public SprayCanItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!context.getClickedFace().getAxis().isHorizontal()) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (context.getLevel() instanceof ServerLevel level) {
            if (!Director.validWall(level, context.getClickedPos(), context.getClickedFace())
                    || !level.getEntitiesOfClass(Graffiti.class, new AABB(context.getClickedPos()).inflate(1.5)).isEmpty()) {
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("poliziotti.msg.no_wall"));
                }
                return InteractionResult.FAIL;
            }
            Graffiti.spray(level, context.getClickedPos(), context.getClickedFace(), player, 40);
            level.playSound(null, context.getClickedPos(), ModSounds.SPRAY, SoundSource.PLAYERS, 1.0F, 1.0F);
            if (player != null) {
                context.getItemInHand().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.poliziotti.spray_can.tip").withStyle(ChatFormatting.GRAY));
    }
}
