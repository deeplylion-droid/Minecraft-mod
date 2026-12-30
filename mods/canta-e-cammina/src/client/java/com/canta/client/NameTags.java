package com.canta.client;

import com.canta.client.hud.Art;
import com.canta.client.hud.HeartsHud;
import com.canta.net.Net;
import java.util.UUID;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

/** Over the heads: the traffic light (or the microphone) with the name, the hearts lost under it. In the player list too. */
public final class NameTags {
    private NameTags() {
    }

    private static MutableComponent light() {
        return Art.glyph(ClientShow.green() || !ClientShow.counts() ? Art.GO : Art.STOP);
    }

    public static void extract(Player p, AvatarRenderState state) {
        if (state.nameTag == null || !(ClientShow.counts() || ClientShow.phase() == com.canta.game.ShowData.Phase.FINISHED)) {
            return;
        }
        if (ClientShow.isSinger(p.getUUID())) {
            state.nameTag = Component.empty().append(Art.glyph(Art.MIC)).append(" ").append(state.nameTag.copy().withColor(0xFFB0E8));
            if (state.nameTagAttachment != null) {
                // over the bow
                state.nameTagAttachment = state.nameTagAttachment.add(0.0, 0.12 * p.getScale(), 0.0);
            }
            if (ClientShow.counts()) {
                state.scoreText = Component.translatable(ClientShow.green() ? "canta.testa.canta" : "canta.testa.zitta").withColor(ClientShow.green() ? 0x80FF90 : 0xFF8078);
            }
            return;
        }
        Net.Person who = ClientShow.person(p.getUUID());
        if (who == null) {
            return;
        }
        state.nameTag = Component.empty().append(light()).append(" ").append(state.nameTag);
        if (who.hearts() > 0.0F) {
            state.scoreText = Component.literal("-" + HeartsHud.hearts(who.hearts()) + " ").withColor(0xFF8078).append(Art.glyph(Art.LOST));
        }
    }

    public static Component inList(Component name, UUID id) {
        if (ClientShow.isSinger(id)) {
            return Component.empty().append(Art.glyph(Art.MIC)).append(" ").append(name);
        }
        Net.Person who = ClientShow.person(id);
        return who == null || !ClientShow.counts() ? name
                : Component.empty().append(light()).append(" ").append(name).append(Component.literal("  -" + HeartsHud.hearts(who.hearts()) + " ").withColor(0xFF8078)).append(Art.glyph(Art.LOST));
    }
}
