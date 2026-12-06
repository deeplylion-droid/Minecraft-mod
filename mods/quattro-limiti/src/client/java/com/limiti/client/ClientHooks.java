package com.limiti.client;

import com.limiti.client.render.Visuals;
import com.limiti.item.ModItems;
import com.limiti.limit.Limit;
import com.limiti.limit.ModData;
import com.limiti.server.Chooser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Glue called from the client mixins. */
public final class ClientHooks {
    private ClientHooks() {
    }

    /** The big icons over the heads (same pictures as the badges, twice as big). */
    public static final FontDescription BUBBLE_FONT = new FontDescription.Resource(com.limiti.Limiti.id("bubbles"));

    /** Everyone's limit, from the server (players far away have no entity to read it from). */
    private static Map<UUID, Integer> roster = new HashMap<>();

    public static void setRoster(Map<UUID, Integer> limits) {
        roster = new HashMap<>(limits);
    }

    public static Limit rosterLimit(UUID id) {
        Integer i = roster.get(id);
        return i == null ? null : Limit.byOrdinal(i);
    }

    /** Fills the visuals of a player about to be drawn. */
    public static void extract(Avatar entity, AvatarRenderState state, float partial) {
        if (!(entity instanceof Player player) || player.isSpectator()) {
            state.setData(Visuals.KEY, null);
            return;
        }
        Visuals v = new Visuals();
        v.limit = ModData.choice(player).settled() ? ModData.limit(player) : null;
        v.cane = player.getMainHandItem().is(ModItems.WHITE_CANE);
        Bubbles.Gesturing gesturing = Bubbles.gesturing(player.getId());
        if (gesturing != null) {
            v.gesture = gesturing.gesture();
            v.gestureTime = Me.now() - gesturing.start() + partial;
            v.bubble = Component.literal(String.valueOf(gesturing.gesture().glyph()))
                    .withStyle(Style.EMPTY.withFont(BUBBLE_FONT).withColor(ChatFormatting.WHITE));
        }
        state.setData(Visuals.KEY, v);
        if (v.limit == Limit.TIED && !player.isCreative()) {
            // tied hands hold nothing (whatever is in the hotbar stays there)
            state.rightHandItemState.clear();
            state.rightHandItemStack = ItemStack.EMPTY;
            state.leftHandItemState.clear();
            state.leftHandItemStack = ItemStack.EMPTY;
        }

        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null && player != me && Me.has(Limit.BLIND)
                && Math.sqrt(state.distanceToCameraSq) > Fx.blindRadius(partial) + 1.0 && !Fx.echoing(player)) {
            // the blind do not see names (nor gestures) beyond the darkness
            state.nameTag = null;
            state.scoreText = null;
            v.bubble = null;
            return;
        }
        if (state.nameTag != null && v.limit != null) {
            state.nameTag = Component.empty().append(state.nameTag).append(Component.literal(" "))
                    .append(Chooser.badge(String.valueOf(v.limit.glyph())));
        }
    }

    /** Tab list: the limit's icon after the name. */
    public static Component tabName(Component name, UUID id) {
        Limit limit = rosterLimit(id);
        if (limit == null) {
            return name;
        }
        return Component.empty().append(name).append(Component.literal(" ")).append(Chooser.badge(String.valueOf(limit.glyph())));
    }
}
