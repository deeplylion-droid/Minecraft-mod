package com.limiti.server;

import com.limiti.gesture.Gesture;
import com.limiti.limit.Limit;
import com.limiti.limit.ModData;
import com.limiti.net.Net;
import com.limiti.sound.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Gestures (wheel on Z): everyone nearby sees the pose and an icon over the head. "Look there"
 * plants a coloured beam where you are looking; "Noise" claps (or stomps, with tied hands) so a
 * blind friend sees you in the dark.
 */
public final class Gestures {
    private Gestures() {
    }

    /** How far a gesture can be seen. */
    public static final double RANGE = 48.0;
    /** How far you can point. */
    public static final double POINT_REACH = 160.0;
    /** Who sees a pointed spot. */
    public static final double PING_RANGE = 192.0;
    private static final Map<UUID, Long> LAST = new HashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(Net.MakeGesture.TYPE, (payload, context) -> make(context.player(), payload.gesture()));
    }

    public static void forget(UUID id) {
        LAST.remove(id);
    }

    public static void make(ServerPlayer player, int index) {
        Gesture gesture = Gesture.byOrdinal(index);
        if (gesture == null || player.isSpectator() || Chooser.isChoosing(player)) {
            return;
        }
        if (gesture.hands && Hands.tied(player)) {
            player.sendOverlayMessage(Component.translatable("limiti.msg.tied_gesture").withStyle(ChatFormatting.RED));
            return;
        }
        long now = player.level().getGameTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < 12) {
            return;
        }
        LAST.put(player.getUUID(), now);
        ServerLevel level = player.level();
        Net.ShowGesture show = new Net.ShowGesture(player.getId(), gesture.ordinal());
        for (ServerPlayer other : level.players()) {
            if ((other == player || other.distanceToSqr(player) < RANGE * RANGE) && ServerPlayNetworking.canSend(other, Net.ShowGesture.TYPE)) {
                ServerPlayNetworking.send(other, show);
            }
        }
        if (gesture == Gesture.NOISE) {
            boolean tied = Hands.tied(player);
            level.playSound(null, player.getX(), player.getY() + (tied ? 0.1 : 1.2), player.getZ(), tied ? ModSounds.STOMP : ModSounds.CLAP,
                    SoundSource.PLAYERS, 1.6F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        }
        if (gesture == Gesture.POINT) {
            point(level, player);
        }
    }

    private static void point(ServerLevel level, ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(POINT_REACH));
        BlockHitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        Vec3 hitPos = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        AABB box = player.getBoundingBox().expandTowards(look.scale(eye.distanceTo(hitPos))).inflate(1.0);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(player, eye, hitPos, box, e -> !e.isSpectator() && e.isPickable(),
                eye.distanceToSqr(hitPos));
        int target = -1;
        net.minecraft.core.BlockPos pos;
        if (entityHit != null) {
            Entity e = entityHit.getEntity();
            target = e.getId();
            pos = e.blockPosition();
        } else if (block.getType() == HitResult.Type.MISS) {
            pos = net.minecraft.core.BlockPos.containing(end);
        } else {
            pos = block.getBlockPos();
        }
        Limit limit = ModData.limit(player);
        int color = limit == null ? 0xFFFFFF : limit.color;
        Net.Ping ping = new Net.Ping(player.getId(), target, pos, color);
        for (ServerPlayer other : level.players()) {
            if (other.distanceToSqr(player) < PING_RANGE * PING_RANGE && ServerPlayNetworking.canSend(other, Net.Ping.TYPE)) {
                ServerPlayNetworking.send(other, ping);
            }
        }
        level.playSound(null, pos, ModSounds.PING, SoundSource.PLAYERS, 1.2F, 1.0F);
    }
}
