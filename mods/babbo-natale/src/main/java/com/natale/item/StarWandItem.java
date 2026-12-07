package com.natale.item;

import com.natale.entity.StarBolt;
import com.natale.sound.ModSounds;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The star of the Christmas tree on a stick: every right click costs one stardust and shoots a star that
 * flies toward the creature in front of you (the Giant Reindeer too), {@link StarBolt#DAMAGE} damage.
 */
public class StarWandItem extends Item {
    public static final int COOLDOWN = 14;
    public static final double SEEK = 64.0;

    public StarWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isCreative() && !hasDust(player)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("natale.star_wand.empty").withStyle(ChatFormatting.YELLOW));
            }
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            if (!player.isCreative()) {
                useDust(player);
            }
            StarBolt star = new StarBolt(server, player, target(server, player));
            Vec3 look = player.getLookAngle();
            star.setPos(player.getEyePosition().add(look.scale(0.6)).add(0.0, -0.15, 0.0));
            star.setDeltaMovement(look.scale(StarBolt.SPEED));
            server.addFreshEntity(star);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.STAR_SHOT, SoundSource.PLAYERS, 1.0F, 0.95F + server.getRandom().nextFloat() * 0.15F);
            stack.hurtAndBreak(1, player, hand);
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        return InteractionResult.SUCCESS;
    }

    /** The creature closest to where the player looks (within 25 degrees), or none. */
    public static @Nullable Entity target(ServerLevel level, Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Entity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity e : level.getEntities(player, new AABB(eye, eye).inflate(SEEK), e -> e.isAlive() && (e instanceof Enemy || e instanceof EnderDragon
                || e instanceof EnderDragonPart || (e instanceof LivingEntity && !(e instanceof Player))))) {
            if (e instanceof EnderDragonPart) {
                continue;
            }
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            if (d < 1.0 || d > SEEK) {
                continue;
            }
            double cos = to.normalize().dot(look);
            if (cos < 0.9) {
                continue;
            }
            // closer to the aim first, then nearer; monsters before animals
            double score = (1.0 - cos) * 40.0 + d * 0.02 + (e instanceof Enemy || e instanceof EnderDragon ? 0.0 : 2.0);
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    private static boolean hasDust(Player p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).is(ModItems.STARDUST)) {
                return true;
            }
        }
        return false;
    }

    private static void useDust(Player p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(ModItems.STARDUST)) {
                s.shrink(1);
                return;
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("natale.star_wand.tip").withStyle(ChatFormatting.GRAY));
    }
}
