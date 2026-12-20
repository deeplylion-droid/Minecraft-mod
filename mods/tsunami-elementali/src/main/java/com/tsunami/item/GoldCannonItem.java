package com.tsunami.item;

import com.tsunami.ModDamage;
import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.entity.ElementBolt;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Cannone d'oro (from the armoury of floor 4): hold the right button and it fires a stream of gold coins. Every coin
 * gilds who it hits: at the fifth the creature is a golden statue, and when the statue ends it shatters.
 */
public class GoldCannonItem extends Item implements ElementalWeapon {
    /** A coin every so many ticks while held. */
    public static final int RATE = 4;
    public static final float COIN_DAMAGE = 5.0F;
    public static final double RANGE = 30.0;

    public GoldCannonItem(Properties properties) {
        super(properties);
    }

    @Override
    public Element element() {
        return Element.ORO;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        int used = this.getUseDuration(stack, user) - remaining;
        if (!(level instanceof ServerLevel server) || used % RATE != 0) {
            return;
        }
        Vec3 eyes = user.getEyePosition();
        Vec3 look = user.getLookAngle();
        Vec3 spread = look.add((server.getRandom().nextDouble() - 0.5) * 0.05, (server.getRandom().nextDouble() - 0.5) * 0.04,
                (server.getRandom().nextDouble() - 0.5) * 0.05);
        // near the muzzle as it is seen in first person (0.52 right, 0.30 down, 1.51 ahead of the eyes), but not so
        // far ahead that the coins start behind a wall you stand close to
        Vec3 side = new Vec3(-look.z, 0.0, look.x).normalize().scale(user.getUsedItemHand() == InteractionHand.MAIN_HAND ? 0.45 : -0.45);
        ElementBolt.shoot(server, user, Element.ORO, ElementBolt.COIN, eyes.add(look.scale(1.0)).add(side).add(0.0, -0.28, 0.0),
                eyes.add(spread.scale(RANGE)), 1.6F, COIN_DAMAGE, 0.45F).weapon(ModDamage.CANNON).life(40);
        server.playSound(null, user.getX(), user.getY(), user.getZ(), ModSounds.CANNON_SHOT, SoundSource.PLAYERS, 0.8F,
                0.9F + server.getRandom().nextFloat() * 0.25F);
    }
}
