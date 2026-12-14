package com.tsunami.item;

import com.tsunami.ModSounds;
import com.tsunami.element.Element;
import com.tsunami.entity.ElementBolt;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The acid launcher from the laboratory: a glob of acid that splashes where it lands. */
public class AcidLauncherItem extends Item implements ElementalWeapon {
    public static final int RELOAD = 18;

    public AcidLauncherItem(Properties properties) {
        super(properties);
    }

    @Override
    public Element element() {
        return Element.ACIDO;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel sl) {
            Vec3 eyes = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Vec3 to = eyes.add(look.scale(18.0));
            ElementBolt.shoot(sl, player, Element.ACIDO, ElementBolt.BOLT, eyes.add(look.scale(0.9)).add(0, -0.15, 0), to, 1.2F, 7.0F, 0.5F).splash(2.5F).life(40);
            sl.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.POWER_ACID, player.getSoundSource(), 1.0F, 1.2F);
            player.getCooldowns().addCooldown(player.getItemInHand(hand), RELOAD);
        }
        return InteractionResult.SUCCESS;
    }
}
