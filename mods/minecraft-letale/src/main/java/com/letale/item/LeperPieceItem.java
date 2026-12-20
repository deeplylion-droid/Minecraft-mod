package com.letale.item;

import com.letale.entity.LeperPiece;
import com.letale.entity.ModEntities;
import com.letale.hazard.Hazards;
import com.letale.leprosy.LeperPart;
import com.letale.leprosy.Leprosy;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A piece of a leper picked up from the ground ("Naso di Red"): right click throws it (hard enough to
 * bonk who it hits; thrown at its owner it goes back to its place); the owner puts it back crouching
 * and using it, a friend by using it on him.
 */
public class LeperPieceItem extends Item {
    /** How fast it is thrown. */
    public static final double THROW = 0.95;

    public LeperPieceItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(LeperPart part, UUID owner, String name) {
        ItemStack stack = new ItemStack(ModItems.LEPER_PIECE);
        CompoundTag tag = new CompoundTag();
        tag.putInt("part", part.ordinal());
        tag.putString("owner", owner.toString());
        tag.putString("name", name);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(part.model), List.of()));
        return stack;
    }

    private static CompoundTag tag(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    public static @Nullable LeperPart part(ItemStack stack) {
        CompoundTag tag = tag(stack);
        return tag.contains("part") ? LeperPart.of(tag.getIntOr("part", 0)) : null;
    }

    public static @Nullable UUID owner(ItemStack stack) {
        try {
            String s = tag(stack).getStringOr("owner", "");
            return s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String ownerName(ItemStack stack) {
        return tag(stack).getStringOr("name", "?");
    }

    @Override
    public Component getName(ItemStack stack) {
        LeperPart part = part(stack);
        if (part == null) {
            return super.getName(stack);
        }
        return Component.translatable("item.letale.leper_piece.of", Component.translatable(part.nameKey()), ownerName(stack));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        LeperPart part = part(stack);
        UUID owner = owner(stack);
        if (part == null || owner == null) {
            return InteractionResult.PASS;
        }
        if (player.isSecondaryUseActive()) {
            // crouching: put it back on
            if (player instanceof ServerPlayer p) {
                if (!p.getUUID().equals(owner)) {
                    Hazards.note(p, "letale.leper.not_yours", ownerName(stack));
                } else if (Leprosy.reattach(p, part, null)) {
                    stack.shrink(1);
                } else {
                    Hazards.note(p, "letale.leper.not_missing", Component.translatable(part.key()));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (player.getCooldowns().isOnCooldown(stack)) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            Vec3 look = player.getLookAngle();
            Vec3 at = player.getEyePosition().add(look.scale(0.4)).add(0.0, -0.15, 0.0);
            LeperPiece piece = new LeperPiece(ModEntities.LEPER_PIECE, server);
            piece.setup(part, owner, ownerName(stack), at, look.scale(THROW).add(0.0, 0.1, 0.0).add(player.getDeltaMovement().multiply(1, 0, 1)), player);
            server.addFreshEntity(piece);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.7F, 0.6F);
        }
        player.getCooldowns().addCooldown(stack, 8);
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    /** A friend puts it back on the leper. */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        LeperPart part = part(stack);
        UUID owner = owner(stack);
        if (part == null || !(target instanceof Player) || !target.getUUID().equals(owner) || player.getUUID().equals(owner)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer by && target instanceof ServerPlayer t) {
            if (Leprosy.reattach(t, part, by)) {
                stack.shrink(1);
            } else {
                Hazards.note(by, "letale.leper.not_missing_on", t.getName(), Component.translatable(part.key()));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.letale.leper_piece.tip").withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable("item.letale.leper_piece.tip2").withStyle(ChatFormatting.GRAY));
    }
}
