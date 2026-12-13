package com.poliziotti.item;

import com.poliziotti.entity.Crook;
import com.poliziotti.role.Tier;
import com.poliziotti.server.Pets;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * The chicken feed (1 €) and the K9 tag (1,000,000 €). Right click: your pet comes (or is born, the first time).
 * Crouch + right click: it stays put / follows again. Right click aiming at a crook (up to 24 blocks, even on the
 * run): go get him.
 */
public class PetItem extends Item {
    private final Tier tier;

    public PetItem(Properties properties, Tier tier) {
        super(properties);
        this.tier = tier;
    }

    /** How far a pet can be sent at a crook you point at. */
    public static final double SIC_RANGE = 24.0;

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer cop) {
            // pointed at a crook (even far away, even running): go get it
            net.minecraft.world.phys.EntityHitResult aimed = player.isShiftKeyDown() ? null
                    : com.poliziotti.server.Gadgets.aim(player, SIC_RANGE, e -> e instanceof Crook c && c.isAlive());
            if (aimed != null) {
                Pets.sic(server, cop, (Crook) aimed.getEntity());
            } else if (player.isShiftKeyDown()) {
                Pets.toggleStay(server, cop);
            } else {
                Pets.call(server, cop, true);
            }
            player.getCooldowns().addCooldown(player.getItemInHand(hand), 20);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Crook crook)) {
            return InteractionResult.PASS;
        }
        if (player.level() instanceof ServerLevel server && player instanceof ServerPlayer cop) {
            Pets.sic(server, cop, crook);
        }
        return InteractionResult.SUCCESS;
    }

    public Tier tier() {
        return this.tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(this.tier.rich() ? "item.poliziotti.k9_tag.tip" : "item.poliziotti.chicken_feed.tip").withStyle(ChatFormatting.GRAY));
    }
}
