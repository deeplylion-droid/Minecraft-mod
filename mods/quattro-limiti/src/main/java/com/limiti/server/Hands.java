package com.limiti.server;

import com.limiti.Limiti;
import com.limiti.limit.Limit;
import com.limiti.limit.ModData;
import com.limiti.sound.ModSounds;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Tied hands: no breaking, placing, using items, opening chests or picking things up. You can still
 * kick (left click on a mob), open doors and gates with your shoulder, press buttons, sleep, ride a
 * boat or a minecart. The others feed you (right click on you with food) and dress you (right click
 * with a piece of armour). The same rules run on the client too, so nothing flickers.
 */
public final class Hands {
    private Hands() {
    }

    public static final ResourceKey<DamageType> KICK = ResourceKey.create(Registries.DAMAGE_TYPE, Limiti.id("kick"));
    /** Damage of a full-strength kick (1 heart, like a punch is half). */
    public static final float KICK_DAMAGE = 2.0F;
    /** Knockback of a full-strength kick. */
    public static final float KICK_PUSH = 0.7F;

    public static boolean tied(Player player) {
        return ModData.has(player, Limit.TIED) && !player.isCreative();
    }

    public static void init() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> tied(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (tied(player)) {
                hint(player, "limiti.msg.tied");
                return InteractionResult.FAIL;
            }
            if (ModData.has(player, Limit.MUTE) && player.getItemInHand(hand).is(Items.WRITABLE_BOOK)) {
                hint(player, "limiti.msg.mute_write");
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!tied(player)) {
                return InteractionResult.PASS;
            }
            BlockState state = level.getBlockState(hit.getBlockPos());
            // the shoulder and the elbow still work: doors, gates, buttons, levers, beds
            if (hand == InteractionHand.MAIN_HAND && !player.isSecondaryUseActive() && shoulderBlock(state)) {
                return InteractionResult.PASS;
            }
            hint(player, "limiti.msg.tied");
            return InteractionResult.FAIL;
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (tied(player)) {
                // you can sit in a boat or a minecart, nothing else
                if (entity instanceof VehicleEntity && hand == InteractionHand.MAIN_HAND) {
                    return InteractionResult.PASS;
                }
                hint(player, "limiti.msg.tied");
                return InteractionResult.FAIL;
            }
            if (entity instanceof Player target && tied(target) && hand == InteractionHand.MAIN_HAND) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.has(DataComponents.CONSUMABLE)) {
                    if (level instanceof ServerLevel server) {
                        feed(server, player, target, stack);
                    }
                    return InteractionResult.SUCCESS;
                }
                Equippable eq = stack.get(DataComponents.EQUIPPABLE);
                if (eq != null && eq.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                    if (level instanceof ServerLevel) {
                        dress(player, target, stack, eq.slot());
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!tied(player)) {
                return InteractionResult.PASS;
            }
            if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
                kick(server, sp, entity);
                return InteractionResult.SUCCESS;
            }
            // the client sends the attack as usual: the server turns it into a kick
            return InteractionResult.PASS;
        });
    }

    /** Blocks a player with tied hands can still use. */
    public static boolean shoulderBlock(BlockState state) {
        return state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.FENCE_GATES) || state.is(BlockTags.WOODEN_TRAPDOORS)
                || state.is(BlockTags.BUTTONS) || state.is(BlockTags.BEDS) || state.is(Blocks.LEVER);
    }

    /** Called when the limit changes. */
    public static void refresh(ServerPlayer player) {
        // nothing kept on the player for now: every rule reads the limit directly
    }

    private static void kick(ServerLevel level, ServerPlayer player, Entity target) {
        float strength = player.getAttackStrengthScale(0.5F);
        player.resetAttackStrengthTicker();
        if (!target.isAttackable() || target.skipAttackInteraction(player)) {
            return;
        }
        float damage = KICK_DAMAGE * (0.2F + strength * strength * 0.8F);
        net.minecraft.world.damagesource.DamageSource source = level.damageSources().source(KICK, player);
        boolean hurt = target.hurtServer(level, source, damage);
        if (hurt && target instanceof LivingEntity living) {
            float yaw = player.getYRot() * ((float) Math.PI / 180.0F);
            living.knockback(KICK_PUSH * strength, Math.sin(yaw), -Math.cos(yaw), source, damage);
        }
        level.playSound(null, target.getX(), target.getY() + target.getBbHeight() * 0.4, target.getZ(), ModSounds.KICK, SoundSource.PLAYERS,
                1.0F, 0.85F + level.getRandom().nextFloat() * 0.3F);
        player.causeFoodExhaustion(0.1F);
    }

    /** Someone puts food in a tied player's mouth: as if they ate it themselves. */
    private static void feed(ServerLevel level, Player giver, Player target, ItemStack stack) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null && !target.canEat(food.canAlwaysEat())) {
            giver.sendOverlayMessage(Component.translatable("limiti.msg.full", target.getDisplayName()).withStyle(ChatFormatting.YELLOW));
            return;
        }
        ItemStack bite = stack.copyWithCount(1);
        Consumable consumable = bite.get(DataComponents.CONSUMABLE);
        ItemStack rest = ItemStack.EMPTY;
        if (consumable != null) {
            rest = consumable.onConsume(level, target, bite);
        }
        Vec3 mouth = target.getEyePosition().add(target.getViewVector(1.0F).scale(0.3)).add(0.0, -0.15, 0.0);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(1))), mouth.x, mouth.y,
                mouth.z, 12, 0.1, 0.1, 0.1, 0.05);
        level.playSound(null, target.getX(), target.getEyeY(), target.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        if (!giver.getAbilities().instabuild) {
            stack.shrink(1);
            if (!rest.isEmpty() && rest != bite && !giver.getInventory().add(rest)) {
                giver.drop(rest, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
        target.sendOverlayMessage(Component.translatable("limiti.msg.fed_by", giver.getDisplayName()).withStyle(ChatFormatting.GOLD));
        giver.sendOverlayMessage(Component.translatable("limiti.msg.fed", target.getDisplayName()).withStyle(ChatFormatting.YELLOW));
    }

    /** Someone puts a piece of armour on a tied player (swapping what was there). */
    private static void dress(Player giver, Player target, ItemStack stack, EquipmentSlot slot) {
        ItemStack old = target.getItemBySlot(slot);
        target.setItemSlot(slot, stack.copyWithCount(1));
        if (!giver.getAbilities().instabuild) {
            stack.shrink(1);
        }
        if (!old.isEmpty() && !giver.getInventory().add(old)) {
            giver.drop(old, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS,
                1.0F, 1.0F);
        target.sendOverlayMessage(Component.translatable("limiti.msg.dressed_by", giver.getDisplayName()).withStyle(ChatFormatting.GOLD));
    }

    /** When each player was last told, on each side (one message per click, not one every tick while the button is held). */
    private static final java.util.Map<java.util.UUID, Integer> LAST_HINT = new java.util.HashMap<>();
    private static final java.util.Map<java.util.UUID, Integer> LAST_HINT_CLIENT = new java.util.HashMap<>();

    /**
     * A red line over the hotbar. It is shown on the side that refuses the click: the client refuses
     * most of them itself (a refused click never reaches the server), the server the rest.
     */
    private static void hint(Player player, String key) {
        java.util.Map<java.util.UUID, Integer> map = player.level().isClientSide() ? LAST_HINT_CLIENT : LAST_HINT;
        Integer last = map.get(player.getUUID());
        if (last == null || player.tickCount - last >= 10 || player.tickCount < last) {
            map.put(player.getUUID(), player.tickCount);
            player.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
        }
    }
}
