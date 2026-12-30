package com.vincoli.rule;

import com.vincoli.net.Fx;
import com.vincoli.vincolo.Vincolo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Who has his hands tied cannot eat by himself: a friend puts it in his mouth (right click on him with food). */
final class Feeding {
    private Feeding() {
    }

    /** True if this click fed somebody (on the client: if it is going to). */
    static boolean fed(Player giver, Level level, InteractionHand hand, Entity entity) {
        if (!(entity instanceof Player target) || hand != InteractionHand.MAIN_HAND || giver.isSpectator() || !Rules.has(target, Vincolo.MANI_LEGATE)
                || Rules.has(giver, Vincolo.MANI_LEGATE)) {
            return false;
        }
        ItemStack stack = giver.getItemInHand(hand);
        Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable == null) {
            return false;
        }
        if (level instanceof ServerLevel server && giver instanceof ServerPlayer g && target instanceof ServerPlayer t) {
            feed(server, g, t, stack, consumable);
        }
        return true;
    }

    private static void feed(ServerLevel level, ServerPlayer giver, ServerPlayer target, ItemStack stack, Consumable consumable) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null && !target.canEat(food.canAlwaysEat())) {
            Fx.to(giver, Fx.FED, 2, 0, target.getGameProfile().name());
            return;
        }
        Vec3 mouth = target.getEyePosition().add(target.getViewVector(1.0F).scale(0.3)).add(0.0, -0.15, 0.0);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(1))), mouth.x, mouth.y, mouth.z, 12,
                0.1, 0.1, 0.1, 0.05);
        level.playSound(null, target.getX(), target.getEyeY(), target.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        ItemStack bite = stack.copyWithCount(1);
        ItemStack rest = consumable.onConsume(level, target, bite);
        if (!giver.getAbilities().instabuild) {
            stack.shrink(1);
            if (!rest.isEmpty() && rest != bite) {
                giver.getInventory().placeItemBackInInventory(rest, Prediction.SERVER_ONLY);
            }
        }
        Fx.to(target, Fx.FED, 0, 0, giver.getGameProfile().name());
        Fx.to(giver, Fx.FED, 1, 0, target.getGameProfile().name());
    }
}
