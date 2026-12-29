package com.catena.guide;

import com.catena.config.Settings;
import com.catena.game.Couple;
import com.catena.game.Match;
import com.catena.game.MatchData;
import com.catena.game.Member;
import com.catena.mishap.Mishap;
import com.catena.mixin.ServerPlayerAccessor;
import com.catena.net.Fx;
import com.catena.net.Net;
import com.catena.world.FastWorld;
import com.catena.world.Plan;
import com.mojang.datafixers.util.Pair;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The visual guide, one for each couple: every second it looks at what the two carry and where they are, ticks off the
 * steps of the {@link Route} to the dragon (a step stays done, and doing a later one also ticks off the earlier ones),
 * and tells them the step to do, how much is missing and where to go (a beam in the world and a compass at the top of
 * the screen). The others see how far each couple is.
 */
public final class Guide {
    private Guide() {
    }

    private static final Map<Integer, Net.GuideState> LAST = new HashMap<>();
    private static final Map<Integer, Long> SEARCHED_FORTRESS = new HashMap<>();
    private static final Map<Integer, Long> SEARCHED_STRONGHOLD = new HashMap<>();
    private static int ticks;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++ticks % 20 == 0) {
                updateAll(server, false);
            }
        });
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register(Guide::changedLevel);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> forget());
    }

    /** A new race: every couple starts from the first step. */
    public static void forget() {
        LAST.clear();
        SEARCHED_FORTRESS.clear();
        SEARCHED_STRONGHOLD.clear();
    }

    /** Sends his couple's guide to a player who just arrived (or an empty one). */
    public static void sendTo(ServerPlayer player) {
        MatchData d = MatchData.get(player.level().getServer());
        Couple c = d.coupleOf(player.getUUID());
        Net.GuideState state = c == null ? null : LAST.get(c.id);
        Net.send(player, state == null ? OFF : state);
    }

    private static final Net.GuideState OFF = new Net.GuideState(0, 0, 0, 0, 1, List.of(), false);

    /** Nobody is guided (the race is closed or over). */
    public static void off(MinecraftServer server) {
        LAST.clear();
        Net.sendAll(server, OFF);
    }

    /** Remembers the portals the couple used, so the guide can point back at them. */
    private static void changedLevel(ServerPlayer player, ServerLevel from, ServerLevel to) {
        MinecraftServer server = player.level().getServer();
        MatchData d = MatchData.get(server);
        Couple c = d.coupleOf(player.getUUID());
        if (c == null || !d.running()) {
            return;
        }
        Journey journey = c.journey;
        if (from.dimension() == Level.OVERWORLD && to.dimension() == Level.NETHER) {
            journey = journey.withNetherPortal(player.blockPosition().asLong());
            Vec3 entered = ((ServerPlayerAccessor) player).catena$enteredNether();
            if (entered != null) {
                journey = journey.withOverPortal(BlockPos.containing(entered).asLong());
            }
        } else if (from.dimension() == Level.NETHER && to.dimension() == Level.OVERWORLD) {
            journey = journey.withOverPortal(player.blockPosition().asLong());
        }
        if (to.dimension() == Level.END && !d.endOpen) {
            d.endOpen = true;
            Fx.all(server, Fx.END_OPEN, c.id, 0, c.people());
        }
        c.journey = journey;
        d.changed();
        updateAll(server, false);
    }

    public static Route route(MinecraftServer server) {
        return Route.DRAGON;
    }

    /** How many eyes of ender are needed (the special world's portal already has half). */
    public static int eyesNeeded(MinecraftServer server) {
        return FastWorld.plan(server) != null ? 6 : 12;
    }

    public static void updateAll(MinecraftServer server, boolean force) {
        MatchData d = MatchData.get(server);
        if (!d.running()) {
            return;
        }
        for (Couple c : d.couples) {
            update(server, d, c, force);
        }
    }

    private static List<ServerPlayer> players(MinecraftServer server, Couple c) {
        List<ServerPlayer> players = new ArrayList<>();
        for (Member m : c.members) {
            ServerPlayer p = server.getPlayerList().getPlayer(m.id);
            if (p != null && !p.isSpectator()) {
                players.add(p);
            }
        }
        return players;
    }

    private static void update(MinecraftServer server, MatchData d, Couple c, boolean force) {
        Route route = route(server);
        Journey journey = c.journey;
        List<ServerPlayer> players = players(server, c);
        Count count = new Count(players);
        int eyes = eyesNeeded(server);
        int old = journey.done();
        int done = old;
        // in a swap or in the pile they are where somebody else got to: it does not count
        boolean guests = d.active() == Mishap.SWAP || d.active() == Mishap.PILE;
        for (int i = 0; i < route.size() && !guests; i++) {
            if ((done & (1 << i)) == 0 && reached(route.step(i), server, d, journey, players, count, eyes)) {
                done |= 1 << i;
            }
        }
        if (done != 0) {
            int highest = 31 - Integer.numberOfLeadingZeros(done);
            done |= (1 << (highest + 1)) - 1;
        }
        boolean on = Settings.get().guide;
        if (done != old) {
            journey = journey.withDone(done);
            c.journey = journey;
            d.changed();
            int fresh = done & ~old;
            int step = 31 - Integer.numberOfLeadingZeros(fresh);
            Match.reached(server, c, step);
            if (on) {
                Net.Celebrate packet = new Net.Celebrate(route.ordinal(), step >= route.size() - 1 ? route.victory() : step);
                for (ServerPlayer p : players) {
                    Net.send(p, packet);
                }
            }
        }
        journey = locate(server, d, c, players, route);
        int current = journey.current(route);
        int progress = 0;
        int max = 1;
        Step step = route.step(current);
        if (step != null) {
            max = max(step, server, players, eyes);
            progress = Math.max(0, Math.min(max, progress(step, server, players, count, eyes)));
        }
        if (c.current != current || c.progress != progress || c.max != max) {
            c.current = current;
            c.progress = progress;
            c.max = max;
            Match.syncSoon();
        }
        Net.GuideState state = new Net.GuideState(route.ordinal(), done, current, progress, max, targets(server, journey, route, current, players), on);
        if (force || !state.equals(LAST.get(c.id))) {
            LAST.put(c.id, state);
            for (ServerPlayer p : players) {
                Net.send(p, state);
            }
        }
    }

    /** Sets the step a couple has to do by hand (command): everything before it is done, the rest not. */
    public static void setCurrent(MinecraftServer server, Couple c, int current) {
        Route route = route(server);
        int to = Math.max(0, Math.min(route.victory() - 1, current));
        c.journey = c.journey.withDone((1 << to) - 1);
        MatchData.get(server).changed();
        updateAll(server, true);
    }

    private static int max(Step step, MinecraftServer server, List<ServerPlayer> players, int eyes) {
        return switch (step) {
            case WOOD -> 8;
            case STONE -> 4;
            case IRON -> 3;
            case NETHER -> FastWorld.plan(server) != null ? 1 : 10;
            case BLAZE, PEARLS, EYES -> eyes;
            default -> 1;
        };
    }

    private static int progress(Step step, MinecraftServer server, List<ServerPlayer> players, Count c, int eyes) {
        return progress(step, c, eyes);
    }

    private static int progress(Step step, Count c, int eyes) {
        return switch (step) {
            case WOOD -> wood(c);
            case STONE -> stonePick(c) ? 4 : Math.min(3, c.tag(ItemTags.STONE_TOOL_MATERIALS));
            case IRON -> iron(c);
            case NETHER -> c.of(Items.OBSIDIAN);
            case BLAZE -> 2 * c.of(Items.BLAZE_ROD) + c.of(Items.BLAZE_POWDER) + c.of(Items.ENDER_EYE);
            case PEARLS -> c.of(Items.ENDER_PEARL) + c.of(Items.ENDER_EYE);
            case EYES -> c.of(Items.ENDER_EYE);
            default -> 0;
        };
    }

    private static boolean reached(Step step, MinecraftServer server, MatchData d, Journey journey, List<ServerPlayer> players, Count c, int eyes) {
        if (d.endOpen && step.ordinal() <= Step.EYES.ordinal()) {
            // the portal is open for everybody: straight to the stronghold
            return true;
        }
        return switch (step) {
            case WOOD -> wood(c) >= 8;
            case STONE -> stonePick(c);
            case IRON -> iron(c) >= 3;
            case NETHER -> players.stream().anyMatch(p -> p.level().dimension() == Level.NETHER);
            case FORTRESS -> players.stream().anyMatch(p -> inside(p, Level.NETHER, BuiltinStructures.FORTRESS));
            case BLAZE, PEARLS, EYES -> progress(step, c, eyes) >= eyes;
            case STRONGHOLD -> players.stream().anyMatch(p -> inside(p, Level.OVERWORLD, BuiltinStructures.STRONGHOLD));
            case END -> players.stream().anyMatch(p -> p.level().dimension() == Level.END);
            case DRAGON -> journey.dragonDown();
        };
    }

    private static int wood(Count c) {
        return c.tag(ItemTags.LOGS) + c.tag(ItemTags.PLANKS) / 4 + c.of(Items.CRAFTING_TABLE) + 2 * c.of(Items.WOODEN_PICKAXE)
                + 2 * c.of(Items.WOODEN_AXE) + c.of(Items.WOODEN_SWORD) + (c.of(Items.STICK) >= 4 ? 1 : 0);
    }

    private static boolean stonePick(Count c) {
        return c.of(Items.STONE_PICKAXE) + c.of(Items.IRON_PICKAXE) + c.of(Items.DIAMOND_PICKAXE) + c.of(Items.NETHERITE_PICKAXE) > 0;
    }

    private static int iron(Count c) {
        return c.of(Items.IRON_INGOT) + c.of(Items.RAW_IRON) + 9 * c.of(Items.IRON_BLOCK) + 9 * c.of(Items.RAW_IRON_BLOCK)
                + 3 * (c.of(Items.IRON_PICKAXE) + c.of(Items.IRON_AXE) + c.of(Items.DIAMOND_PICKAXE) + c.of(Items.BUCKET)
                + c.of(Items.WATER_BUCKET) + c.of(Items.LAVA_BUCKET) + c.of(Items.MILK_BUCKET) + c.of(Items.POWDER_SNOW_BUCKET))
                + 2 * (c.of(Items.IRON_SWORD) + c.of(Items.IRON_HOE)) + c.of(Items.IRON_SHOVEL) + c.of(Items.SHIELD)
                + c.of(Items.FLINT_AND_STEEL) + 5 * c.of(Items.IRON_HELMET) + 8 * c.of(Items.IRON_CHESTPLATE)
                + 7 * c.of(Items.IRON_LEGGINGS) + 4 * c.of(Items.IRON_BOOTS);
    }

    private static boolean inside(ServerPlayer player, ResourceKey<Level> dimension, ResourceKey<Structure> structure) {
        if (player.level().dimension() != dimension) {
            return false;
        }
        ServerLevel level = player.level();
        Holder<Structure> holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(structure).orElse(null);
        return holder != null && level.structureManager().getStructureWithPieceAt(player.blockPosition(), HolderSet.direct(holder)).isValid();
    }

    /** In a normal world, finds the fortress and the stronghold when the couple needs them. */
    private static Journey locate(MinecraftServer server, MatchData d, Couple c, List<ServerPlayer> players, Route route) {
        Journey journey = c.journey;
        if (FastWorld.plan(server) != null) {
            return journey;
        }
        int current = journey.current(route);
        long now = server.overworld().getGameTime();
        if ((current == Step.FORTRESS.ordinal() || current == Step.BLAZE.ordinal()) && journey.fortress() == Journey.NONE
                && now - SEARCHED_FORTRESS.getOrDefault(c.id, -100000L) > 1200) {
            for (ServerPlayer p : players) {
                if (p.level().dimension() == Level.NETHER) {
                    SEARCHED_FORTRESS.put(c.id, now);
                    ServerLevel nether = p.level();
                    Holder<Structure> holder = nether.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(BuiltinStructures.FORTRESS).orElse(null);
                    if (holder != null) {
                        Pair<BlockPos, Holder<Structure>> found = nether.getChunkSource().getGenerator()
                                .findNearestMapStructure(nether, HolderSet.direct(holder), p.blockPosition(), 40, false);
                        if (found != null) {
                            journey = journey.withFortress(found.getFirst().atY(64).asLong());
                        }
                    }
                    break;
                }
            }
        }
        if ((current == Step.STRONGHOLD.ordinal() || current == Step.END.ordinal()) && journey.stronghold() == Journey.NONE
                && now - SEARCHED_STRONGHOLD.getOrDefault(c.id, -100000L) > 1200) {
            for (ServerPlayer p : players) {
                if (p.level().dimension() == Level.OVERWORLD) {
                    SEARCHED_STRONGHOLD.put(c.id, now);
                    BlockPos found = p.level().findNearestMapStructure(StructureTags.EYE_OF_ENDER_LOCATED, p.blockPosition(), 100, false);
                    if (found != null) {
                        journey = journey.withStronghold(found.atY(30).asLong());
                    }
                    break;
                }
            }
        }
        if (journey != c.journey) {
            c.journey = journey;
            d.changed();
        }
        return journey;
    }

    private static List<Net.Target> targets(MinecraftServer server, Journey journey, Route route, int current, List<ServerPlayer> players) {
        List<Net.Target> list = new ArrayList<>();
        Step step = route.step(current);
        if (step == null) {
            return list;
        }
        Plan plan = FastWorld.plan(server);
        long overPortal = plan != null && plan.portal() != Journey.NONE ? plan.portal() : journey.overPortal();
        long fortress = plan != null && plan.throne() != Journey.NONE ? plan.throne() : journey.fortress();
        long stronghold = plan != null && plan.portalRoom() != Journey.NONE ? plan.portalRoom() : journey.stronghold();
        switch (step) {
            case NETHER -> add(list, 0, overPortal);
            case FORTRESS, BLAZE -> {
                add(list, 0, overPortal);
                add(list, 1, fortress);
            }
            case PEARLS, EYES -> add(list, 1, journey.netherPortal());
            case STRONGHOLD, END -> {
                add(list, 0, stronghold);
                add(list, 1, journey.netherPortal());
            }
            case DRAGON -> {
                ServerLevel end = server.getLevel(Level.END);
                int y = end == null ? 64 : Math.max(60, end.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
                list.add(new Net.Target(2, 0, y, 0));
            }
            default -> {
            }
        }
        return list;
    }

    private static void add(List<Net.Target> list, int dim, long packed) {
        if (packed != Journey.NONE) {
            BlockPos pos = BlockPos.of(packed);
            list.add(new Net.Target(dim, pos.getX(), pos.getY(), pos.getZ()));
        }
    }

    /** Everything the couple carries, item by item. */
    private static final class Count {
        private final Map<Item, Integer> items = new HashMap<>();
        private final List<ItemStack> stacks = new ArrayList<>();

        Count(List<ServerPlayer> players) {
            for (ServerPlayer p : players) {
                var inv = p.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack stack = inv.getItem(i);
                    if (!stack.isEmpty()) {
                        this.items.merge(stack.getItem(), stack.getCount(), Integer::sum);
                        this.stacks.add(stack);
                    }
                }
                ItemStack carried = p.containerMenu.getCarried();
                if (!carried.isEmpty()) {
                    this.items.merge(carried.getItem(), carried.getCount(), Integer::sum);
                    this.stacks.add(carried);
                }
            }
        }

        int of(Item item) {
            return this.items.getOrDefault(item, 0);
        }

        int tag(TagKey<Item> tag) {
            int n = 0;
            for (ItemStack stack : this.stacks) {
                if (stack.is(tag)) {
                    n += stack.getCount();
                }
            }
            return n;
        }
    }
}
