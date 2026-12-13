package com.poliziotti.item;

import com.poliziotti.entity.ModEntities;
import com.poliziotti.entity.Prison;
import com.poliziotti.role.Tier;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Sets a prison down on the block clicked, facing whoever sets it down. */
public class PrisonItem extends Item {
    private final Tier tier;

    public PrisonItem(Properties properties, Tier tier) {
        super(properties);
        this.tier = tier;
    }

    private EntityType<? extends Prison> type() {
        return this.tier.rich() ? ModEntities.LASER_CELL : ModEntities.CARDBOARD_PRISON;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getClickedFace() != Direction.UP) {
            return InteractionResult.FAIL;
        }
        Level level = context.getLevel();
        BlockPos pos = new BlockPlaceContext(context).getClickedPos();
        Vec3 at = new Vec3(pos.getX() + 0.5, context.getClickLocation().y, pos.getZ() + 0.5);
        AABB box = this.type().getDimensions().makeBoundingBox(at.x, at.y, at.z).deflate(0.05);
        Player player = context.getPlayer();
        if (!level.noCollision(null, box) || !level.getEntitiesOfClass(Prison.class, box.inflate(0.1)).isEmpty()) {
            if (player != null && !level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("poliziotti.msg.no_room"));
            }
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            Prison prison = this.type().create(server, EntitySpawnReason.SPAWN_ITEM_USE);
            if (prison == null) {
                return InteractionResult.FAIL;
            }
            float yaw = Math.round((context.getRotation() - 180.0F) / 90.0F) * 90.0F;
            prison.snapTo(at.x, at.y, at.z, yaw, 0.0F);
            server.addFreshEntity(prison);
            level.playSound(null, at.x, at.y, at.z, this.tier.rich() ? SoundEvents.IRON_DOOR_CLOSE : SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
            prison.gameEvent(GameEvent.ENTITY_PLACE, player);
        }
        context.getItemInHand().consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(this.tier.rich() ? "item.poliziotti.laser_cell.tip" : "item.poliziotti.cardboard_prison.tip")
                .withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("item.poliziotti.prison.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
