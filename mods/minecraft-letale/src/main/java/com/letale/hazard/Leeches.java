package com.letale.hazard;

import com.letale.ModDamage;
import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.util.Fx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Fresh water is not clean: leeches stick to you (rivers, lakes, swamps; not the sea), and an open
 * wound in dirty water brings fever. Burn the leeches off with a torch (sneak + right click), a fire or
 * a campfire: pulled off on their own they leave a fever behind one time in four.
 */
public final class Leeches {
    private Leeches() {
    }

    public static final float CHANCE = 0.07F;
    public static final float EARLY_CHANCE = 0.1F;
    public static final int MOST = 5;
    public static final int TICKS = 1600;
    public static final float FEVER_AFTER = 0.25F;
    public static final float WOUND_FEVER = 0.1F;
    public static final int FEVER_TICKS = 1200;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Leeches::tick);
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (player.isShiftKeyDown() && (stack.is(Items.TORCH) || stack.is(Items.SOUL_TORCH)) && player.hasEffect(ModEffects.LEECHES)) {
                if (player instanceof ServerPlayer p) {
                    burnOff(p);
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    public static void burnOff(ServerPlayer p) {
        int n = ModEffects.count(p, ModEffects.LEECHES);
        p.removeEffect(ModEffects.LEECHES);
        ModDamage.hurt(p, ModDamage.LEECHES, 1.0F);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.LEECH_BURN, SoundSource.PLAYERS, 1.0F, 1.0F);
        Fx.send(p.level(), Fx.LEECH_OFF, p, n);
        Hazards.warn(p, "letale.leech.burnt", n);
    }

    public static void attach(ServerLevel level, ServerPlayer p) {
        ModEffects.stack(p, ModEffects.LEECHES, 1, MOST, TICKS);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.LEECH_ATTACH, SoundSource.PLAYERS, 1.0F, 1.0F);
        Hazards.warn(p, "letale.leech.on", ModEffects.count(p, ModEffects.LEECHES));
    }

    private static boolean nearFire(ServerLevel level, BlockPos at) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 1, 2))) {
            BlockState s = level.getBlockState(pos);
            if (s.is(BlockTags.FIRE) || s.is(Blocks.LAVA) || (s.is(BlockTags.CAMPFIRES) && s.getValue(CampfireBlock.LIT))) {
                return true;
            }
        }
        return false;
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 40 != 0) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel level = p.level();
            MobEffectInstance leeches = p.getEffect(ModEffects.LEECHES);
            if (leeches != null) {
                if (p.isOnFire() || nearFire(level, p.blockPosition())) {
                    burnOff(p);
                    continue;
                }
                if (leeches.getDuration() <= 45) {
                    p.removeEffect(ModEffects.LEECHES);
                    if (level.getRandom().nextFloat() < FEVER_AFTER) {
                        p.addEffect(ModEffects.quiet(ModEffects.FEVER, FEVER_TICKS, 0));
                        Hazards.warn(p, "letale.leech.fever");
                    } else {
                        Hazards.warn(p, "letale.leech.gone");
                    }
                }
            }
            if (!p.isInWater() || !Hazards.exposed(p)) {
                continue;
            }
            boolean sea = level.getBiome(p.blockPosition()).is(BiomeTags.IS_OCEAN);
            if (!sea && level.getRandom().nextFloat() < (Hazards.early(level) ? EARLY_CHANCE : CHANCE)) {
                attach(level, p);
            }
            if (p.hasEffect(ModEffects.BLEEDING) && !p.hasEffect(ModEffects.FEVER) && level.getRandom().nextFloat() < WOUND_FEVER) {
                p.addEffect(ModEffects.quiet(ModEffects.FEVER, FEVER_TICKS, 0));
                Hazards.warn(p, "letale.water.fever");
            }
        }
    }
}
