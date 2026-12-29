package com.elementi.client;

import com.elementi.data.Look;
import com.elementi.data.ModData;
import com.elementi.element.Element;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

/** The element with the name: above the head and in the player list. */
public final class NameTags {
    private NameTags() {
    }

    private static Component with(Element e, Component name) {
        return Component.empty().append(e.glyph()).append(" ").append(Component.empty().withColor(e.text).append(name));
    }

    public static void extract(Player p, AvatarRenderState state) {
        Element e = ClientGame.playing() ? ModData.element(p) : null;
        if (state.nameTag == null || e == null) {
            return;
        }
        state.nameTag = with(e, state.nameTag);
        Look look = ModData.look(p);
        MutableComponent under = null;
        if (look.pain()) {
            under = Component.translatable("elementi.tag.dolore." + e.id).withStyle(ChatFormatting.RED);
        } else if (look.charged()) {
            under = Component.translatable("elementi.tag.carico").withStyle((p.level().getGameTime() / 5 & 1) == 0 ? ChatFormatting.YELLOW : ChatFormatting.WHITE);
        }
        if (under != null) {
            // vanilla's line under the name (the one of the scoreboard)
            state.scoreText = under;
        }
    }

    public static Component inList(Component name, UUID id) {
        Minecraft mc = Minecraft.getInstance();
        var person = ClientGame.playing() && mc.level != null ? ClientGame.person(id) : null;
        Element e = person == null ? null : Element.byOrdinal(person.element());
        return e == null ? name : with(e, name);
    }
}
