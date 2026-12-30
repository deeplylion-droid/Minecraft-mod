package com.chiride.client;

import com.chiride.client.hud.Art;
import com.chiride.game.MatchData;
import com.chiride.game.Temptation;
import com.chiride.net.Net;
import java.util.UUID;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

/** Over the heads: the hearts left, and a face that gives him away when he is about to burst. In the player list too. */
public final class NameTags {
    private NameTags() {
    }

    private static boolean shown() {
        return ClientMatch.phase() == MatchData.Phase.RUNNING || ClientMatch.phase() == MatchData.Phase.FINISHED;
    }

    private static MutableComponent hearts(Net.Person p) {
        if (p.is(Net.OUT)) {
            return Component.empty().append(Art.glyph(Art.CLOWN)).append(Component.literal(" ").append(Component.translatable("chiride.testa.fuori")).withColor(0xC0A8C8));
        }
        int c = p.hearts() * 10 <= ClientMatch.hearts() * 3 ? 0xFF5048 : 0xFFFFFF;
        return Component.empty().append(Art.glyph(Art.HEART)).append(Component.literal(" " + p.hearts()).withColor(c));
    }

    public static void extract(Player p, AvatarRenderState state, float partial) {
        if (state.nameTag == null || !shown()) {
            return;
        }
        Net.Person who = ClientMatch.person(p.getUUID());
        if (who == null) {
            return;
        }
        float m = ClientMatch.meter(p.getUUID(), partial);
        MutableComponent tag = Component.empty();
        if (ClientMatch.counts() && !who.is(Net.OUT)) {
            tag.append(Art.glyph(Art.face(m))).append(" ");
        }
        state.nameTag = tag.append(state.nameTag);
        state.scoreText = hearts(who);
        if (state.nameTagAttachment != null) {
            // over the daisy of the little hat, over the giant heads
            double up = who.pieces() >= 10 ? 0.45 : who.pieces() >= 6 ? 0.08 : 0.0;
            if (ClientMatch.tempted(Temptation.HEADS)) {
                up += 0.75 * ClientMatch.heads(partial);
            }
            state.nameTagAttachment = state.nameTagAttachment.add(0.0, up * p.getScale(), 0.0);
        }
    }

    public static Component inList(Component name, UUID id) {
        Net.Person who = shown() ? ClientMatch.person(id) : null;
        return who == null ? name : Component.empty().append(name).append("  ").append(hearts(who));
    }
}
