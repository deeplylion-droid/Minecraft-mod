package com.letale.item;

import com.letale.entity.LightningFlask;
import com.letale.entity.WebBall;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Things to throw (also from a dispenser): the witch's lightning in a bottle, the spider's web ball. */
public class ThrowItem extends Item implements ProjectileItem {
    private final boolean flask;

    public ThrowItem(Properties properties, boolean flask) {
        super(properties);
        this.flask = flask;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            if (this.flask) {
                Projectile.spawnProjectileFromRotation(LightningFlask::new, server, stack, player, -10.0F, 0.9F, 1.0F);
            } else {
                Projectile.spawnProjectileFromRotation(WebBall::new, server, stack, player, 0.0F, 1.3F, 1.0F);
            }
            server.playSound(null, player.getX(), player.getY(), player.getZ(),
                    this.flask ? SoundEvents.SPLASH_POTION_THROW : SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.8F, 0.6F);
        }
        stack.consume(1, player);
        player.getCooldowns().addCooldown(stack, 20);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        return this.flask ? new LightningFlask(level, pos.x(), pos.y(), pos.z(), stack) : new WebBall(level, pos.x(), pos.y(), pos.z(), stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(this.flask ? "item.letale.lightning_flask.tip" : "item.letale.web_ball.tip").withStyle(ChatFormatting.GRAY));
    }
}
