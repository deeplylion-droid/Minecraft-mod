package com.vincoli.client;

import com.vincoli.client.render.BodyLayers;
import com.vincoli.data.ModData;
import com.vincoli.rule.Rules;
import com.vincoli.vincolo.Vincolo;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

/** The constraints with the name: above the head (symbol, and under it the name of the constraint) and in the player list. */
public final class NameTags {
    private NameTags() {
    }

    /** "SPACCATUTTO + MURATORE", each in its colour. */
    public static MutableComponent titles(int mask) {
        MutableComponent c = Component.empty();
        boolean first = true;
        for (Vincolo v : Vincolo.list(mask)) {
            if (!first) {
                c.append(Component.literal(" + ").withColor(0xB0B0B0));
            }
            c.append(v.title());
            first = false;
        }
        return c;
    }

    public static void extract(Player p, AvatarRenderState state) {
        int mask = Rules.mask(p);
        if (state.nameTag == null || mask == 0) {
            return;
        }
        state.nameTag = Component.empty().append(Vincolo.glyphs(mask)).append(" ").append(state.nameTag);
        float up = (BodyLayers.top(mask) - 36.5F) * 0.0586F * p.getScale();
        if (up > 0.0F && state.nameTagAttachment != null) {
            // over the hats
            state.nameTagAttachment = state.nameTagAttachment.add(0.0, up, 0.0);
        }
        long nope = p.level().getGameTime() - ModData.nope(p);
        // vanilla's line under the name (the one of the scoreboard)
        state.scoreText = nope >= 0 && nope < 24 ? Component.translatable("vincoli.non_puoi").withStyle((nope / 4 & 1) == 0 ? ChatFormatting.RED : ChatFormatting.WHITE) : titles(mask);
    }

    public static Component inList(Component name, UUID id) {
        var person = ClientGame.paused() ? null : ClientGame.person(id);
        return person == null || person.mask() == 0 ? name : Component.empty().append(Vincolo.glyphs(person.mask())).append(" ").append(name);
    }
}
