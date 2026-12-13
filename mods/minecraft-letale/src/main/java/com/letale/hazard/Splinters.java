package com.letale.hazard;

import com.letale.ModDamage;
import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.util.Fx;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;

/**
 * Punching a tree: a splinter can go into the hand (half a heart, then it stings now and then and the
 * hand is clumsy). Three splinters, or bad luck, and the hand bleeds. A bandage pulls them out.
 */
public final class Splinters {
    private Splinters() {
    }

    public static final float EARLY_CHANCE = 0.35F;
    public static final float CHANCE = 0.22F;
    public static final int MOST = 5;
    public static final int TICKS = 900;
    public static final float BLEED_CHANCE = 0.4F;
    public static final int BLEED_TICKS = 200;

    /** A bare fist: nothing in the hand, or something that is not a tool nor a weapon. */
    public static boolean fist(ItemStack hand) {
        return hand.isEmpty() || !(hand.has(DataComponents.TOOL) || hand.has(DataComponents.WEAPON));
    }

    public static void init() {
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (!(player instanceof ServerPlayer p) || !(level instanceof ServerLevel server) || !state.is(BlockTags.LOGS)
                    || !fist(p.getMainHandItem()) || !Hazards.exposed(p)) {
                return;
            }
            if (server.getRandom().nextFloat() < (Hazards.early(server) ? EARLY_CHANCE : CHANCE)) {
                splinter(server, p);
            }
        });
    }

    public static void splinter(ServerLevel level, ServerPlayer p) {
        ModEffects.stack(p, ModEffects.SPLINTERS, 1, MOST, TICKS);
        ModDamage.hurt(p, ModDamage.SPLINTERS, 1.0F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SPLINTER, SoundSource.PLAYERS, 1.0F, 1.0F);
        Fx.send(level, Fx.SPLINTER, p, 0.0F);
        int n = ModEffects.count(p, ModEffects.SPLINTERS);
        if (n >= 3 || level.getRandom().nextFloat() < BLEED_CHANCE) {
            if (!p.hasEffect(ModEffects.BLEEDING)) {
                p.addEffect(ModEffects.quiet(ModEffects.BLEEDING, BLEED_TICKS, 0));
            }
            Hazards.warn(p, "letale.splinter.bleeding", n);
        } else {
            Hazards.warn(p, "letale.splinter.in", n);
        }
    }
}
