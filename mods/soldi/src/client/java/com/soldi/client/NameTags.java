package com.soldi.client;

import com.soldi.Soldi;
import com.soldi.net.Net;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** The balance with the name: above the head and in the player list. */
public final class NameTags {
    private NameTags() {
    }

    private static final FontDescription ICONS = new FontDescription.Resource(Soldi.id("icone"));

    private static @Nullable MutableComponent balance(UUID id) {
        Net.MatchState s = ClientMatch.state();
        Net.Entry e = ClientMatch.entry(id);
        if (s == null || e == null || e.watcher() || !ClientMatch.running()) {
            return null;
        }
        if (e.out()) {
            return Component.empty().append(glyph("\uE003")).append(Component.literal(" " + Component.translatable("soldi.ranking.out").getString()).withStyle(ChatFormatting.RED));
        }
        // green, then yellow, then red as it runs out
        ChatFormatting colour = e.balance() <= s.broke() ? ChatFormatting.RED : e.balance() <= s.broke() * 3 ? ChatFormatting.YELLOW : ChatFormatting.GREEN;
        return Component.empty().append(glyph("\uE000")).append(Component.literal(" " + ClientMatch.euros(e.balance())).withStyle(colour));
    }

    private static Component glyph(String c) {
        return Component.literal(c).withStyle(st -> st.withFont(ICONS));
    }

    public static void extract(Avatar entity, AvatarRenderState state) {
        if (state.nameTag == null || !(entity instanceof Player)) {
            return;
        }
        Component c = balance(entity.getUUID());
        if (c != null) {
            // vanilla's line under the name (the one of the scoreboard)
            state.scoreText = c;
        }
    }

    public static Component withBalance(Component name, UUID id) {
        MutableComponent c = balance(id);
        return c == null ? name : Component.empty().append(name).append("  ").append(c);
    }
}
