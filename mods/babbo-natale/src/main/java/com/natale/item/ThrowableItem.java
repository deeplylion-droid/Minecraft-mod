package com.natale.item;

import com.natale.entity.BaubleBomb;
import com.natale.entity.StinkBomb;
import com.natale.sound.ModSounds;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Things to throw: the bauble bomb and the stinky sock (also from a dispenser). */
public class ThrowableItem extends Item implements ProjectileItem {
    public enum Kind {
        BAUBLE, SOCK
    }

    private final Kind kind;

    public ThrowableItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    private ThrowableItemProjectile make(Level level, LivingEntity owner, ItemStack stack) {
        return this.kind == Kind.BAUBLE ? new BaubleBomb(level, owner, stack) : new StinkBomb(level, owner, stack);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            Projectile.spawnProjectileFromRotation((l, o, s) -> this.make(l, o, s), server, stack, player, 0.0F, 1.25F, 1.0F);
            server.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.THROW_WHOOSH, SoundSource.PLAYERS, 0.8F, 0.9F + server.getRandom().nextFloat() * 0.2F);
        }
        stack.consume(1, player);
        player.getCooldowns().addCooldown(stack, 10);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        ThrowableItemProjectile p = this.kind == Kind.BAUBLE ? new BaubleBomb(level, pos.x(), pos.y(), pos.z(), stack) : new StinkBomb(level, pos.x(), pos.y(), pos.z(), stack);
        return p;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(this.kind == Kind.BAUBLE ? "natale.bauble_bomb.tip" : "natale.stinky_sock.tip").withStyle(ChatFormatting.GRAY));
    }
}
