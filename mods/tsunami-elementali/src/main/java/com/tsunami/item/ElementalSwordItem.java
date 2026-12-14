package com.tsunami.item;

import com.tsunami.element.Element;
import com.tsunami.entity.ElementBolt;
import com.tsunami.power.Zones;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The elemental melee weapons: the sea-ice sword (it slows and freezes), the magma hammer (small but it
 * burns, throws back and, on a falling blow, opens a shockwave) and the magma trident (it burns, and the
 * right click throws a lava bolt).
 */
public class ElementalSwordItem extends Item implements ElementalWeapon {
    public enum Kind {
        ICE_SWORD, MAGMA_HAMMER, MAGMA_TRIDENT
    }

    private final Kind kind;
    private final Element element;

    public ElementalSwordItem(Kind kind, Element element, Properties properties) {
        super(properties);
        this.kind = kind;
        this.element = element;
    }

    @Override
    public Element element() {
        return this.element;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.hurtEnemy(stack, target, attacker);
        switch (this.kind) {
            case ICE_SWORD -> {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1));
                target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 30, target.getTicksFrozen() + 60));
            }
            case MAGMA_HAMMER -> {
                target.igniteForSeconds(5.0F);
                Vec3 push = target.position().subtract(attacker.position());
                push = new Vec3(push.x, 0.0, push.z);
                if (push.lengthSqr() > 1.0E-4) {
                    push = push.normalize().scale(0.9);
                    target.push(push.x, 0.35, push.z);
                    target.needsSync = true;
                }
                if (attacker instanceof ServerPlayer p && p.fallDistance > 0.6 && !p.onGround() && p.level() instanceof ServerLevel level) {
                    Zones.add(Zones.Kind.QUAKE, level, p, Element.LAVA, target.position(), 3.5F, 0, 10, 6.0F);
                }
            }
            case MAGMA_TRIDENT -> target.igniteForSeconds(4.0F);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (this.kind != Kind.MAGMA_TRIDENT) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel sl) {
            Vec3 eyes = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            ElementBolt.shoot(sl, player, Element.LAVA, ElementBolt.BOLT, eyes.add(look.scale(0.8)), eyes.add(look.scale(30.0)), 1.4F, 7.0F, 0.55F).life(40);
            sl.playSound(null, player.getX(), player.getY(), player.getZ(), com.tsunami.ModSounds.POWER_FIRE, player.getSoundSource(), 1.0F, 1.3F);
            player.getCooldowns().addCooldown(player.getItemInHand(hand), 30);
        }
        return InteractionResult.SUCCESS;
    }
}
