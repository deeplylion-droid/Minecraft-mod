package com.prigioni.server;

import com.prigioni.Prigioni;
import com.prigioni.data.Role;
import com.prigioni.data.Side;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;

/**
 * One scoreboard team per role (director or prisoner of each prison): its badge before the name, over the head,
 * in chat and in the player list, and the side's colour.
 */
public final class Teams {
    private Teams() {
    }

    public static final FontDescription BADGES = new FontDescription.Resource(Prigioni.id("badges"));
    private static final String PREFIX = "prigioni_";

    public static void put(MinecraftServer server, ServerPlayer player, Role role) {
        ServerScoreboard sb = server.getScoreboard();
        String name = player.getScoreboardName();
        PlayerTeam current = sb.getPlayersTeam(name);
        Side side = role.side();
        if (side == null) {
            if (current != null && current.getName().startsWith(PREFIX)) {
                sb.removePlayerFromTeam(name, current);
            }
            return;
        }
        String id = PREFIX + side.id() + (role.prisoner() ? "_detenuto" : "_direttore");
        PlayerTeam team = sb.getPlayerTeam(id);
        if (team == null) {
            team = sb.addPlayerTeam(id);
        }
        team.setDisplayName(Component.translatable(role.prisoner() ? "prigioni.role.prisoner" : "prigioni.role.director", side.title()));
        team.setColor(Optional.of(side == Side.RICH ? TeamColor.YELLOW : TeamColor.GOLD));
        team.setPlayerPrefix(Component.empty().append(badge(role.prisoner() ? side.prisonerBadge : side.directorBadge)).append(Component.literal(" ")));
        team.setAllowFriendlyFire(true);
        if (current != team) {
            sb.addPlayerToTeam(name, team);
        }
    }

    public static MutableComponent badge(char glyph) {
        return Component.literal(String.valueOf(glyph))
                .withStyle(Style.EMPTY.withFont(BADGES).withColor(ChatFormatting.WHITE).withBold(false).withItalic(false));
    }
}
