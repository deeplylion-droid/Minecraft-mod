package com.dolci;

import com.dolci.command.DolciCommand;
import com.dolci.director.DirectorRemoteItem;
import com.dolci.npc.Customer;
import com.dolci.npc.Seal;
import com.dolci.registry.ModSounds;
import com.dolci.shop.Later;
import com.dolci.shop.Sales;
import com.dolci.shop.Shop;
import com.dolci.sweet.Effects;
import com.dolci.sweet.Sweet;
import com.dolci.sweet.SweetItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Game events on the Forge bus (both sides where it matters). */
@Mod.EventBusSubscriber(modid = DolciMod.MODID)
public final class ServerEvents {
    private ServerEvents() {
    }

    /** A sweet on a vanilla villager: a sale instead of the trades. */
    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (remoteInHand(event)) {
            return;
        }
        if (event.getTarget() instanceof Villager villager) {
            ItemStack stack = event.getItemStack();
            if (stack.getItem() instanceof SweetItem && Sales.trySell(event.getEntity(), villager, stack)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            }
        }
    }

    @SubscribeEvent
    public static void onInteractAt(PlayerInteractEvent.EntityInteractSpecific event) {
        remoteInHand(event);
    }

    /**
     * With the remote in hand a right-click always opens the remote, whatever the director is looking at: the
     * click on the entity is turned into a pass, so the item is used (otherwise a villager following the
     * director, or a customer in the queue, would get the click: trades on screen in the middle of a take).
     */
    private static boolean remoteInHand(PlayerInteractEvent event) {
        if (!(event.getItemStack().getItem() instanceof DirectorRemoteItem)) {
            return false;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.PASS);
        return true;
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide) {
            Effects.tick(entity);
            Sales.tick(entity);
        }
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (!event.getEntity().level().isClientSide && Effects.safeFall(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** The tiny mushroom: a smaller box and lower eyes, on both sides. */
    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        Entity entity = event.getEntity();
        if (entity instanceof LivingEntity && entity.level() != null && Effects.is(entity, Sweet.TINY)) {
            EntityDimensions size = event.getNewSize();
            event.setNewSize(size.scale(Sweet.TINY_SCALE));
            event.setNewEyeHeight(event.getNewEyeHeight() * Sweet.TINY_SCALE);
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof LivingEntity living
                && living.getRemovalReason() != null && living.getRemovalReason().shouldDestroy()) {
            Effects.forget(living);
            Sales.forget(living);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Effects.syncTo(player, event.getTarget());
        }
    }

    /** Sealed furniture and doors cannot be used. */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getItemStack().getItem() instanceof DirectorRemoteItem) {
            // the remote opens even when the director looks at a door, the register or the sign
            event.setUseBlock(Event.Result.DENY);
            return;
        }
        if (Seal.sealed(event.getLevel(), event.getPos())) {
            boolean ours = event.getLevel().getBlockState(event.getPos()).getBlock().getClass().getName().startsWith("com.dolci.");
            if (ours) {
                return;
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            if (!event.getLevel().isClientSide) {
                event.getEntity().displayClientMessage(Component.translatable("dolci.sealed").withStyle(ChatFormatting.RED), true);
                event.getLevel().playSound(null, event.getPos(), ModSounds.STAMP.get(), SoundSource.BLOCKS, 0.4F, 1.4F);
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Later.tick(event.getServer());
            Sales.serverTick();
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        Later.clear();
        Shop.clear();
        Sales.clear();
        Effects.clear();
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        DolciCommand.register(event.getDispatcher());
    }

    static boolean isCustomer(Entity e) {
        return e instanceof Customer;
    }
}
