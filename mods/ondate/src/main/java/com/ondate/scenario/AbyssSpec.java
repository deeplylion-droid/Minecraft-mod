package com.ondate.scenario;

import java.util.List;
import java.util.Map;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The numbers of an "abisso" scenario ({@code "tipo": "abisso"}): a glass house sinks to the bottom of the sea stage
 * by stage. The monsters of each stage are the groups of the scenario's wave with the same index.
 *
 * @param width         side of the marked area (the platform the house stands on), blocks
 * @param height        how high the house may be, blocks
 * @param materials     given to everybody when the building starts ({@code "minecraft:glass 128"}, as in /give)
 * @param tools         given to everybody when the house goes down
 * @param descent       seconds from one stage to the next
 * @param waitIfOpen    seconds the dive waits for a house that is not closed
 * @param fragile       the blocks the pressure cracks first
 * @param resistant     the blocks the pressure never cracks
 * @param others        how often the other blocks crack, compared with the fragile ones (0 = never)
 * @param air           seconds of air once water comes in
 * @param airBack       seconds of air that come back every second, when the house is tight again
 * @param airDamage     damage a second without air
 * @param flood         how fast the water comes in from a hole (1 = a room of 9x9 fills up to the knees in half a minute)
 * @param pumps         how fast the pumps empty a closed room (1 = as fast as one hole fills it at the surface)
 * @param darkBelow     metres of depth from which only the players' lamps give light
 * @param outside       damage a second to who is outside the house, for every 1000 metres of depth
 * @param distance      the monsters appear this far from the house, blocks
 * @param stages        the stages, from the first
 * @param bossDepth     metres of depth where the boss waits
 * @param bossSeconds   the boss gives up after these seconds (0 = only if it dies)
 * @param snouts        by id (or species): blocks from the middle of a creature to the tip of its snout, at scale 1
 * @param bottomName    the name of the bottom
 * @param bottomDepth   its depth: who arrives there alive wins
 */
public record AbyssSpec(int width, int height, List<String> materials, List<String> tools, int descent, int waitIfOpen,
                        List<WeakBlock> fragile, List<WeakBlock> resistant, float others, int air, float airBack, float airDamage,
                        float flood, float pumps, int darkBelow, float outside, double distance, List<Stage> stages, int bossDepth,
                        int bossSeconds, Map<String, Float> snouts, String bottomName, int bottomDepth) {

    /**
     * One stop of the house.
     *
     * @param depth   metres
     * @param seconds how long it stays there
     * @param cracks  how many blocks crack together, every time the pressure hits
     * @param every   seconds from one time to the next
     * @param repair  seconds a cracked block holds if nobody repairs it
     */
    public record Stage(String name, int depth, int seconds, int cracks, int every, int repair) {
    }

    public boolean isResistant(BlockState state) {
        return matches(this.resistant, state);
    }

    public boolean isFragile(BlockState state) {
        return matches(this.fragile, state);
    }

    private static boolean matches(List<WeakBlock> list, BlockState state) {
        for (WeakBlock b : list) {
            if (b.matches(state)) {
                return true;
            }
        }
        return false;
    }
}
