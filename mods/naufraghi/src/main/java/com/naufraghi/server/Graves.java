package com.naufraghi.server;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.Grave;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * A castaway's death leaves a grave where they fell (rule {@code naufraghi:graves}): it keeps
 * everything they carried, so nothing is lost to the sea or to time.
 */
public final class Graves {
    private Graves() {
    }

    /** Called where vanilla is about to scatter the dead player's things: they go into the grave instead. */
    public static void bury(ServerLevel level, ServerPlayer dead) {
        if (!level.getGameRules().get(ModRules.GRAVES) || dead.getY() < level.getMinY() - 1) {
            return;
        }
        Inventory inv = dead.getInventory();
        boolean hat = dead.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.STRAW_HAT);
        NonNullList<ItemStack> carried = NonNullList.withSize(Grave.SLOTS, ItemStack.EMPTY);
        int n = 0;
        for (int i = 0; i < inv.getContainerSize() && i < Grave.SLOTS; i++) {
            ItemStack stack = inv.removeItemNoUpdate(i);
            if (!stack.isEmpty()) {
                carried.set(i, stack);
                n++;
            }
        }
        if (n == 0) {
            // nothing to keep: one cross is enough where they keep dying
            for (Grave near : level.getEntitiesOfClass(Grave.class, dead.getBoundingBox().inflate(6.0))) {
                if (dead.getUUID().equals(near.owner())) {
                    return;
                }
            }
        }
        Grave grave = new Grave(ModEntities.GRAVE, level);
        grave.bury(dead, carried, Days.day(level.getServer().overworld()), dead.getCombatTracker().getDeathMessage(), hat);
        float yaw = Mth.wrapDegrees(Math.round((dead.getYRot() + 180.0F) / 45.0F) * 45.0F);
        grave.snapTo(dead.getX(), Math.max(dead.getY(), level.getMinY() + 1.0), dead.getZ(), yaw, 0.0F);
        level.addFreshEntity(grave);
        level.playSound(null, grave.getX(), grave.getY(), grave.getZ(), ModSounds.GRAVE_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
        if (n > 0) {
            boolean sea = level.getFluidState(dead.blockPosition()).is(FluidTags.WATER);
            dead.sendSystemMessage(Component.translatable(sea ? "naufraghi.grave.made.sea" : "naufraghi.grave.made",
                    Mth.floor(grave.getX()), Mth.floor(grave.getY()), Mth.floor(grave.getZ())).withStyle(ChatFormatting.GRAY));
        }
    }
}
