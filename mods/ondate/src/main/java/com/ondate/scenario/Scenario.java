package com.ondate.scenario;

import java.util.List;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * One scenario file ({@code config/ondate/<id>.json}): the waves, the boss and the rules of the game.
 *
 * @param prepMinutes   default minutes to build
 * @param pauseSeconds  default pause between two waves (to repair)
 * @param alarmSeconds  the siren sounds for these seconds before every wave
 * @param distance      the mobs appear this far from the centre of the bunker
 * @param bunkerRadius  within this distance from the centre the mobs break the weak blocks in their way
 * @param aggro         they go for the players within this distance (else for the centre)
 * @param breakBlocks   false: nobody breaks anything
 * @param dropBlocks    the broken blocks leave their item
 * @param basePlayers   the groups are written for this many players; every player more adds their {@code in_piu_per_giocatore}
 * @param problems      what was wrong in the file (shown to the director)
 * @param abyss         the house that sinks into the sea (null = the usual waves around a bunker); its stages are the waves
 */
public record Scenario(String id, String name, String description, int prepMinutes, int pauseSeconds, int alarmSeconds, double distance,
                       double bunkerRadius, double aggro, boolean breakBlocks, boolean dropBlocks, int basePlayers, List<WeakBlock> weak,
                       List<Wave> waves, @Nullable BossSpec boss, List<String> problems, @Nullable AbyssSpec abyss) {

    /** Players beyond the base number. */
    public int extra(int players) {
        return Math.max(0, players - this.basePlayers);
    }

    /** Seconds one mob takes to break this block, or -1 if it does not break. */
    public float breakSeconds(BlockState state) {
        if (!this.breakBlocks || state.isAir() || state.getBlock().defaultDestroyTime() < 0.0F) {
            // nothing the players cannot break either (bedrock, barriers: "#minecraft:impermeable" has the barrier)
            return -1.0F;
        }
        for (WeakBlock w : this.weak) {
            if (w.matches(state)) {
                return w.seconds();
            }
        }
        return -1.0F;
    }

    public boolean isWeak(BlockState state) {
        return this.breakSeconds(state) >= 0.0F;
    }

    public int waveCount() {
        return this.waves.size();
    }

    public @Nullable Wave wave(int index) {
        return index >= 0 && index < this.waves.size() ? this.waves.get(index) : null;
    }
}
