package com.ascensore.server;

import com.ascensore.game.Run;
import com.ascensore.lift.Layout;
import com.ascensore.people.Persona;
import com.ascensore.world.Tower;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/** In the lift there is one thing to do: the lever. Nothing breaks, nobody gets hurt; a punch is a shove. */
public final class Protection {
    private Protection() {
    }

    private static boolean here(Player p) {
        return Tower.isHere(p.level()) && !p.isCreative();
    }

    public static void init() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!Tower.isHere(level) || player.isSpectator()) {
                return InteractionResult.PASS;
            }
            if (Layout.lever(hit.getBlockPos())) {
                if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer p && Run.get() != null) {
                    Run.get().lever(p);
                }
                return InteractionResult.SUCCESS;
            }
            return player.isCreative() ? InteractionResult.PASS : InteractionResult.FAIL;
        });
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> here(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> !here(player));
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!Tower.isHere(level) || player.isSpectator()) {
                return InteractionResult.PASS;
            }
            if (entity instanceof Persona body) {
                if (player instanceof ServerPlayer p && Run.get() != null) {
                    Run.get().hit(body, p);
                }
                return InteractionResult.SUCCESS;
            }
            if (!here(player)) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer && entity instanceof ServerPlayer other && !other.isSpectator()) {
                float yaw = player.getYRot() * Mth.DEG_TO_RAD;
                other.push(-Mth.sin(yaw) * 0.55, 0.16, Mth.cos(yaw) * 0.55);
                other.connection.send(new ClientboundSetEntityMotionPacket(other));
                level.playSound(null, other.getX(), other.getY() + 1.0, other.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.7F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer p) || !Tower.isHere(p.level()) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
    }
}
