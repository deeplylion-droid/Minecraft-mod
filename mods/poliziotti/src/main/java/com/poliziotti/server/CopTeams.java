package com.poliziotti.server;

import com.poliziotti.Poliziotti;
import com.poliziotti.role.Tier;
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
import org.jspecify.annotations.Nullable;

/**
 * Each kind of cop is a scoreboard team: its badge (cardboard or gold) before the name, above the head, in chat and
 * in the player list, and the colour of the name (grey for 1 €, gold for 1,000,000 €). Friendly fire stays on: the
 * cops can whack each other with the newspaper if they want.
 */
public final class CopTeams {
    private CopTeams() {
    }

    public static final FontDescription BADGES = new FontDescription.Resource(Poliziotti.id("badges"));
    private static final String PREFIX = "poliziotti_";

    public static void put(MinecraftServer server, ServerPlayer player, @Nullable Tier tier) {
        ServerScoreboard sb = server.getScoreboard();
        String name = player.getScoreboardName();
        PlayerTeam current = sb.getPlayersTeam(name);
        if (tier == null) {
            if (current != null && current.getName().startsWith(PREFIX)) {
                sb.removePlayerFromTeam(name, current);
            }
            return;
        }
        PlayerTeam team = sb.getPlayerTeam(PREFIX + tier.id());
        if (team == null) {
            team = sb.addPlayerTeam(PREFIX + tier.id());
        }
        team.setDisplayName(tier.title());
        team.setColor(Optional.of(tier.rich() ? TeamColor.GOLD : TeamColor.GRAY));
        // the space must not be in the badge font (it has no space: a missing-glyph box)
        team.setPlayerPrefix(Component.empty().append(badge(tier)).append(Component.literal(" ")));
        team.setAllowFriendlyFire(true);
        if (current != team) {
            sb.addPlayerToTeam(name, team);
        }
    }

    /** The little badge in the badge font: U+E000 cardboard, U+E001 gold. */
    public static MutableComponent badge(Tier tier) {
        return Component.literal(String.valueOf((char) (0xE000 + tier.ordinal())))
                .withStyle(Style.EMPTY.withFont(BADGES).withColor(ChatFormatting.WHITE).withBold(false).withItalic(false));
    }
}
