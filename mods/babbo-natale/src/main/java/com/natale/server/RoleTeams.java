package com.natale.server;

import com.natale.role.Role;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;
import org.jspecify.annotations.Nullable;

/** Every role is a scoreboard team: the badge before the name (above the head, in chat, in the list) and the name's colour. */
public final class RoleTeams {
    private RoleTeams() {
    }

    public static final FontDescription BADGES = new FontDescription.Resource(com.natale.Natale.id("badges"));
    private static final String PREFIX = "natale_";

    public static void put(MinecraftServer server, ServerPlayer player, @Nullable Role role) {
        ServerScoreboard sb = server.getScoreboard();
        String name = player.getScoreboardName();
        PlayerTeam current = sb.getPlayersTeam(name);
        if (role == null) {
            if (current != null && current.getName().startsWith(PREFIX)) {
                sb.removePlayerFromTeam(name, current);
            }
            return;
        }
        PlayerTeam team = sb.getPlayerTeam(PREFIX + role.id());
        if (team == null) {
            team = sb.addPlayerTeam(PREFIX + role.id());
        }
        team.setDisplayName(role.title());
        team.setColor(java.util.Optional.of(nearest(role.color)));
        // the space must not be in the badge font (it has no space: a missing-glyph box)
        team.setPlayerPrefix(Component.empty().append(badge(role)).append(Component.literal(" ")));
        team.setAllowFriendlyFire(true);
        if (current != team) {
            sb.addPlayerToTeam(name, team);
        }
    }

    /** The role's little hat in the badge font. */
    public static net.minecraft.network.chat.MutableComponent badge(Role role) {
        return Component.literal(String.valueOf((char) (0xE000 + role.ordinal())))
                .withStyle(Style.EMPTY.withFont(BADGES).withColor(ChatFormatting.WHITE).withBold(false).withItalic(false));
    }

    private static TeamColor nearest(int rgb) {
        TeamColor best = TeamColor.WHITE;
        double bestD = Double.MAX_VALUE;
        for (TeamColor f : TeamColor.values()) {
            if (f == TeamColor.BLACK || f == TeamColor.DARK_GRAY || f == TeamColor.GRAY) {
                continue;
            }
            int c = f.rgb();
            double dr = ((c >> 16) & 255) - ((rgb >> 16) & 255);
            double dg = ((c >> 8) & 255) - ((rgb >> 8) & 255);
            double db = (c & 255) - (rgb & 255);
            double d = dr * dr * 0.3 + dg * dg * 0.59 + db * db * 0.11;
            if (d < bestD) {
                bestD = d;
                best = f;
            }
        }
        return best;
    }
}
