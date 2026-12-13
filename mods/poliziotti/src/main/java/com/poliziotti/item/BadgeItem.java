package com.poliziotti.item;

import com.poliziotti.ModSounds;
import com.poliziotti.entity.Crook;
import com.poliziotti.role.Tier;
import com.poliziotti.util.Fx;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Hold right click to show the badge. The golden one: every crook that sees it (12 blocks) puts its hands
 * up. The cardboard one: they laugh (one in five gives up anyway), and one may come and punch you.
 */
public class BadgeItem extends Item {
    public static final double RANGE = 12.0;
    public static final int SHOW_AT = 8;
    public static final int COOLDOWN = 100;

    private final Tier tier;

    public BadgeItem(Properties properties, Tier tier) {
        super(properties);
        this.tier = tier;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 40;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BLOCK;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (this.getUseDuration(stack, user) - remaining != SHOW_AT || !(level instanceof ServerLevel server) || !(user instanceof Player player)) {
            return;
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN);
        List<Crook> crooks = server.getEntitiesOfClass(Crook.class, player.getBoundingBox().inflate(RANGE),
                c -> !c.isCaught() && !c.isDisguised() && c.hasLineOfSight(player));
        if (this.tier.rich()) {
            server.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BADGE_SHINE, SoundSource.PLAYERS, 1.2F, 1.0F);
            Fx.send(server, Fx.BADGE, player, 1.0F);
            for (Crook c : crooks) {
                c.surrender(server, Crook.SURRENDER_TICKS);
            }
            if (crooks.isEmpty()) {
                this.villagerSays(server, player, "poliziotti.say.badge_rich");
            }
        } else {
            server.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.CARDBOARD, SoundSource.PLAYERS, 1.0F, 1.2F);
            Crook angry = null;
            for (Crook c : crooks) {
                if (server.getRandom().nextFloat() < 0.2F) {
                    c.surrender(server, Crook.SURRENDER_TICKS);
                } else {
                    c.laugh(server, player);
                    Fx.say(c, "poliziotti.say.badge_poor", 4, 50, Fx.STYLE_LAUGH);
                    if (angry == null && c.distanceToSqr(player) < 8 * 8) {
                        angry = c;
                    }
                }
            }
            if (angry != null && server.getRandom().nextBoolean()) {
                angry.provoke(server, player);
            }
            if (crooks.isEmpty()) {
                this.villagerSays(server, player, "poliziotti.say.badge_villager");
            }
        }
        user.releaseUsingItem();
    }

    private void villagerSays(ServerLevel level, Player cop, String key) {
        for (Villager v : level.getEntitiesOfClass(Villager.class, cop.getBoundingBox().inflate(8.0), v -> !(v instanceof Crook))) {
            v.getLookControl().setLookAt(cop, 30, 30);
            Fx.say(v, key, 3, 50, Fx.STYLE_SAY);
            return;
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(this.tier.rich() ? "item.poliziotti.golden_badge.tip" : "item.poliziotti.cardboard_badge.tip")
                .withStyle(ChatFormatting.GRAY));
    }
}
