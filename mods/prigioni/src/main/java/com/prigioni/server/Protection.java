package com.prigioni.server;

import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.item.BatonItem;
import com.prigioni.prison.Arrests;
import com.prigioni.prison.Complex;
import com.prigioni.prison.Places;
import com.prigioni.prison.PrisonData;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Who can change what: each prison's blocks only its directors (TNT and fire are the rival's weapons, and they
 * work); the market and the road nobody (creative aside). A baton stuns the prisoners who are players.
 */
public final class Protection {
    private Protection() {
    }

    public static void init() {
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
            if (mayChange(level, player, pos)) {
                return true;
            }
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.translatable("prigioni.protect.break").withStyle(ChatFormatting.RED));
            }
            return false;
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            ItemStack held = player.getItemInHand(hand);
            if (!(held.getItem() instanceof BlockItem) || held.is(Items.TNT)) {
                return InteractionResult.PASS;
            }
            BlockPos at = hit.getBlockPos().relative(hit.getDirection());
            if (mayChange(level, player, at)) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.translatable("prigioni.protect.place").withStyle(ChatFormatting.RED));
            }
            return InteractionResult.FAIL;
        });
        // the baton on one of your own prisoners: no damage, stars (also with PvP off, so it is done on the attack)
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            if (player instanceof ServerPlayer by && target instanceof ServerPlayer victim && batons(by, victim)) {
                Arrests.stunPlayer(victim, BATON_STUN);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer victim && source.getEntity() instanceof ServerPlayer by && batons(by, victim)) {
                Arrests.stunPlayer(victim, BATON_STUN);
                return false;
            }
            return true;
        });
    }

    /** How long the baton keeps a prisoner down: time to take the handcuffs and click. */
    public static final int BATON_STUN = 140;

    private static boolean batons(ServerPlayer by, ServerPlayer victim) {
        Side side = ModData.prisonerSide(victim);
        return side != null && ModData.directorSide(by) == side && by.getMainHandItem().getItem() instanceof BatonItem;
    }

    /** May this player break or put a block here? */
    public static boolean mayChange(Level level, Player player, BlockPos pos) {
        if (player.isCreative() || level.dimension() != Level.OVERWORLD) {
            return true;
        }
        var server = level.getServer();
        boolean protect = server == null ? true : server.overworld().getGameRules().get(ModRules.PROTECT);
        if (!protect) {
            return true;
        }
        Complex c = level.isClientSide() ? ClientComplex.get() : server == null ? null : PrisonData.get(server).complex();
        if (c == null) {
            return true;
        }
        Vec3 p = Vec3.atCenterOf(pos);
        for (Side s : Side.ALL) {
            if (c.plot(s).contains(p)) {
                return ModData.directorSide(player) == s;
            }
        }
        if (c.market().contains(p)) {
            return false;
        }
        double v = c.v(p);
        double u = c.u(p);
        return !(v >= Complex.ROAD_FROM - 0.5 && v <= Complex.ROAD_TO + 0.5 && u >= Complex.ROAD_U0 && u <= Complex.ROAD_U1 && Math.abs(p.y - c.origin().getY() - 0.5) < 1.5);
    }

    /** The complex as the client knows it (from the state packet): set by the client code. */
    public static final class ClientComplex {
        private static Complex complex;

        public static Complex get() {
            return complex;
        }

        public static void set(Complex c) {
            complex = c;
        }
    }
}
