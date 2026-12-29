package com.catena.client;

import com.catena.Catena;
import com.catena.data.ModData;
import com.catena.data.PlayerState;
import com.catena.game.MatchData;
import com.catena.net.Net;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

/** The couple with the name: its colour, its silly name, and what is happening to him; above the head and in the player list. */
public final class NameTags {
    private NameTags() {
    }

    private static final FontDescription ICONS = new FontDescription.Resource(Catena.id("icone"));
    public static final String CHAIN = "\uE000";
    public static final String SKULL = "\uE001";
    public static final String CROWN = "\uE002";
    public static final String SNAPPED = "\uE003";
    public static final String BALL = "\uE004";
    public static final String BOLT = "\uE005";
    public static final String POOP = "\uE006";
    public static final String FLAG = "\uE007";

    public static MutableComponent glyph(String c) {
        return Component.literal(c).withStyle(st -> st.withFont(ICONS).withColor(0xFFFFFF));
    }

    public static MutableComponent glyph(String c, int rgb) {
        return Component.literal(c).withStyle(st -> st.withFont(ICONS).withColor(rgb));
    }

    /** "chain Marigi" in the couple's colour (a crown for who won). */
    public static MutableComponent couple(Net.Team t) {
        int rgb = ClientGame.rgb(t.id());
        MutableComponent c = Component.empty().append(t.winner() ? glyph(CROWN) : glyph(CHAIN, rgb));
        if (!t.ship().isEmpty()) {
            c.append(Component.literal(" " + t.ship()).withColor(rgb));
        }
        return c;
    }

    /** Nearer than this your partner's name is not shown. */
    private static final double CLOSE = 2.7;

    public static void extract(Player p, AvatarRenderState state) {
        if (state.nameTag == null) {
            return;
        }
        Net.Team t = ClientGame.team(p.getUUID());
        if (t == null || ClientGame.phase() == MatchData.Phase.DRAW) {
            return;
        }
        int rgb = ClientGame.rgb(t.id());
        state.nameTag = Component.empty().withColor(rgb).append(state.nameTag);
        PlayerState s = ModData.state(p);
        MutableComponent under = couple(t);
        if (s.need() > 0) {
            // the others must know: do not look
            under = Component.empty().append(glyph(POOP)).append(Component.literal(" " + Math.min(100, s.need() - 1) + "%").withStyle(
                    s.watched() ? ChatFormatting.RED : ChatFormatting.YELLOW));
        } else {
            if (s.ball()) {
                under.append(" ").append(glyph(BALL));
            }
            if (s.stink()) {
                under.append(" ").append(glyph(POOP));
            }
        }
        Player me = Minecraft.getInstance().player;
        if (me != null && me != p && s.need() == 0 && me.distanceToSqr(p) < CLOSE * CLOSE && ClientGame.mates(me.getUUID()).contains(p.getUUID())) {
            // cheek to cheek with your partner: a name as big as the screen would hide everything
            state.nameTag = null;
            state.scoreText = null;
            return;
        }
        // vanilla's line under the name (the one of the scoreboard)
        state.scoreText = under;
    }

    public static Component inList(Component name, UUID id) {
        Net.Team t = ClientGame.team(id);
        if (t == null) {
            return name;
        }
        MutableComponent c = Component.empty().append(Component.empty().withColor(ClientGame.rgb(t.id())).append(name)).append("  ").append(couple(t));
        int faults = 0;
        for (Net.Person p : t.people()) {
            if (p.id().equals(id)) {
                faults = p.faults();
            }
        }
        if (faults > 0) {
            c.append("  ").append(glyph(SKULL)).append(Component.literal(" " + faults).withStyle(ChatFormatting.RED));
        }
        return c;
    }
}
