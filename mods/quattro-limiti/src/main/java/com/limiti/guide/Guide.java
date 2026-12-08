package com.limiti.guide;

import com.limiti.Limiti;
import com.limiti.mixin.ServerPlayerAccessor;
import com.limiti.net.Net;
import com.limiti.server.ModRules;
import com.limiti.world.Challenge;
import com.limiti.world.Descent;
import com.limiti.world.Plan;
import com.limiti.world.WardenWorld;
import com.mojang.datafixers.util.Pair;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The visual guide, shared by the whole team: every second it looks at what the players carry and
 * where they are, ticks off the steps of the world's {@link Route} (to the dragon, or to the Warden in
 * the "Fino al Warden" world; a step stays done, and doing a later one also ticks off the earlier
 * ones), and tells every client the step to do, how much is missing and where to go (a beam in the
 * world and a compass at the top of the screen).
 */
public final class Guide {
    private Guide() {
    }

    public static final AttachmentType<Journey> JOURNEY = AttachmentRegistry.create(Limiti.id("journey"), b -> b.persistent(Journey.CODEC));

    private static Net.GuideState last;
    private static int ticks;
    private static long searchedFortress = -100000;
    private static long searchedStronghold = -100000;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++ticks % 20 == 0) {
                update(server, false);
            }
        });
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register(Guide::changedLevel);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Warden && entity.level() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
                MinecraftServer server = level.getServer();
                if (WardenWorld.isWarden(server)) {
                    save(server, journey(server).withWardenDown(true));
                    update(server, true);
                }
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            last = null;
            searchedFortress = -100000;
            searchedStronghold = -100000;
        });
    }

    public static Journey journey(MinecraftServer server) {
        return server.overworld().getAttachedOrElse(JOURNEY, Journey.EMPTY);
    }

    public static void save(MinecraftServer server, Journey journey) {
        server.overworld().setAttached(JOURNEY, journey);
    }

    /** Sends the guide to a player who just arrived. */
    public static void sendTo(ServerPlayer player) {
        if (last == null) {
            update(player.level().getServer(), true);
        } else if (ServerPlayNetworking.canSend(player, Net.GuideState.TYPE)) {
            ServerPlayNetworking.send(player, last);
        }
    }

    /** Remembers the portals the team used, so the guide can point back at them. */
    private static void changedLevel(ServerPlayer player, ServerLevel from, ServerLevel to) {
        MinecraftServer server = player.level().getServer();
        Journey journey = journey(server);
        if (from.dimension() == Level.OVERWORLD && to.dimension() == Level.NETHER) {
            journey = journey.withNetherPortal(player.blockPosition().asLong());
            Vec3 entered = ((ServerPlayerAccessor) player).limiti$enteredNether();
            if (entered != null) {
                journey = journey.withOverPortal(BlockPos.containing(entered).asLong());
            }
        } else if (from.dimension() == Level.NETHER && to.dimension() == Level.OVERWORLD) {
            journey = journey.withOverPortal(player.blockPosition().asLong());
        }
        save(server, journey);
        update(server, true);
    }

    /** The steps of this world: to the Warden in the "Fino al Warden" world, to the dragon everywhere else. */
    public static Route route(MinecraftServer server) {
        return WardenWorld.isWarden(server) ? Route.WARDEN : Route.DRAGON;
    }

    /** How many eyes of ender the team has to bring (the special world's portal already has half). */
    public static int eyesNeeded(MinecraftServer server) {
        return Challenge.isChallenge(server) ? 6 : 12;
    }

    public static void update(MinecraftServer server, boolean force) {
        Route route = route(server);
        Journey journey = journey(server);
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isSpectator()) {
                players.add(p);
            }
        }
        Count count = new Count(players);
        int eyes = eyesNeeded(server);
        int old = journey.done();
        int done = old;
        for (int i = 0; i < route.size(); i++) {
            if ((done & (1 << i)) == 0 && reached(route.step(i), server, journey, players, count, eyes)) {
                done |= 1 << i;
            }
        }
        if (done != 0) {
            int highest = 31 - Integer.numberOfLeadingZeros(done);
            done |= (1 << (highest + 1)) - 1;
        }
        boolean on = server.getGameRules().get(ModRules.GUIDE);
        if (done != old) {
            journey = journey.withDone(done);
            save(server, journey);
            int fresh = done & ~old;
            int step = 31 - Integer.numberOfLeadingZeros(fresh);
            if (on) {
                celebrate(server, route, step >= route.size() - 1 ? route.victory() : step);
            }
        }
        journey = locate(server, journey, players, route);
        int current = journey.current(route);
        int progress = 0;
        int max = 1;
        Step step = route.step(current);
        if (step != null) {
            max = max(step, server, players, eyes);
            progress = Math.max(0, Math.min(max, progress(step, server, players, count, eyes)));
        }
        Net.GuideState state = new Net.GuideState(route.ordinal(), done, current, progress, max, targets(server, journey, route, current, players), on);
        if (force || !state.equals(last)) {
            last = state;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (ServerPlayNetworking.canSend(p, Net.GuideState.TYPE)) {
                    ServerPlayNetworking.send(p, state);
                }
            }
        }
    }

    /** Sets the step to do by hand (command): everything before it is done, the rest not. */
    public static void setCurrent(MinecraftServer server, int current) {
        Route route = route(server);
        int c = Math.max(0, Math.min(route.victory(), current));
        Journey journey = journey(server);
        save(server, journey.withDone((1 << c) - 1).withWardenDown(c >= route.victory() && journey.wardenDown()));
        update(server, true);
    }

    private static void celebrate(MinecraftServer server, Route route, int step) {
        Net.Celebrate packet = new Net.Celebrate(route.ordinal(), step);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, Net.Celebrate.TYPE)) {
                ServerPlayNetworking.send(p, packet);
            }
        }
    }

    private static int max(Step step, MinecraftServer server, List<ServerPlayer> players, int eyes) {
        return switch (step) {
            case WOOD -> 8;
            case STONE -> 4;
            case IRON -> 3;
            case NETHER -> Challenge.isChallenge(server) ? 1 : 10;
            case BLAZE, PEARLS, EYES -> eyes;
            case DESCENT -> 10;
            case CAMP -> Math.max(1, players.size());
            case TNT -> TNT_NEEDED;
            case SHRIEK -> 4;
            case WARDEN -> WARDEN_HEALTH;
            default -> 1;
        };
    }

    /** TNT the team should carry from the camp (the chest has 16). */
    private static final int TNT_NEEDED = 12;
    private static final int WARDEN_HEALTH = 500;
    /** A Warden counts for the guide if it is this close to the middle of the city. */
    private static final double WARDEN_RANGE = 160.0;

    private static int progress(Step step, MinecraftServer server, List<ServerPlayer> players, Count c, int eyes) {
        return switch (step) {
            case DESCENT -> {
                Descent d = WardenWorld.descent(server);
                double deepest = 0.0;
                if (d != null) {
                    for (ServerPlayer p : players) {
                        if (p.level().dimension() == Level.OVERWORLD) {
                            deepest = Math.max(deepest, d.depth(p.blockPosition()));
                        }
                    }
                }
                yield (int) Math.floor(deepest * 10.0);
            }
            case CAMP -> campers(server, players);
            case TNT -> c.of(Items.TNT);
            case SHRIEK -> {
                int warning = 0;
                for (ServerPlayer p : players) {
                    warning = Math.max(warning, p.getWardenSpawnTracker().getWarningLevel());
                }
                yield warning;
            }
            case WARDEN -> {
                float lowest = WARDEN_HEALTH;
                for (Warden w : wardens(server)) {
                    lowest = Math.min(lowest, w.getHealth());
                }
                yield (int) Math.floor(WARDEN_HEALTH - lowest);
            }
            default -> progress(step, c, eyes);
        };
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

    private static boolean reached(Step step, MinecraftServer server, Journey journey, List<ServerPlayer> players, Count c, int eyes) {
        return switch (step) {
            case WOOD -> wood(c) >= 8;
            case STONE -> stonePick(c);
            case IRON -> iron(c) >= 3;
            case NETHER -> players.stream().anyMatch(p -> p.level().dimension() == Level.NETHER);
            case FORTRESS -> players.stream().anyMatch(p -> inside(p, Level.NETHER, BuiltinStructures.FORTRESS));
            case BLAZE, PEARLS, EYES -> progress(step, c, eyes) >= eyes;
            case STRONGHOLD -> players.stream().anyMatch(p -> inside(p, Level.OVERWORLD, BuiltinStructures.STRONGHOLD));
            case END -> players.stream().anyMatch(p -> p.level().dimension() == Level.END);
            case DRAGON -> {
                ServerLevel end = server.getLevel(Level.END);
                EnderDragonFight fight = end == null ? null : end.getDragonFight();
                yield fight != null && fight.hasPreviouslyKilledDragon();
            }
            case DESCENT -> {
                Descent d = WardenWorld.descent(server);
                yield d != null && players.stream().anyMatch(p -> p.level().dimension() == Level.OVERWORLD && d.atBottom(p.blockPosition()));
            }
            case CAMP -> !players.isEmpty() && campers(server, players) >= players.size();
            case TNT -> c.of(Items.TNT) >= TNT_NEEDED;
            case CITY -> players.stream().anyMatch(p -> inside(p, Level.OVERWORLD, BuiltinStructures.ANCIENT_CITY));
            case SHRIEK -> journey.wardenDown() || !wardens(server).isEmpty();
            case WARDEN -> journey.wardenDown();
        };
    }

    /** How many players have their bed in the camp. */
    private static int campers(MinecraftServer server, List<ServerPlayer> players) {
        Descent d = WardenWorld.descent(server);
        if (d == null) {
            return 0;
        }
        int n = 0;
        for (ServerPlayer p : players) {
            ServerPlayer.RespawnConfig respawn = p.getRespawnConfig();
            if (respawn != null && respawn.respawnData().dimension() == Level.OVERWORLD && d.inCamp(respawn.respawnData().pos())) {
                n++;
            }
        }
        return n;
    }

    /** The live Wardens near the city (or near the players, if there is no planned city). */
    private static List<Warden> wardens(MinecraftServer server) {
        ServerLevel over = server.overworld();
        BlockPos city = WardenWorld.city(server);
        List<Warden> list = new ArrayList<>();
        if (city != null) {
            list.addAll(over.getEntities(EntityTypes.WARDEN, AABB.ofSize(Vec3.atCenterOf(city), WARDEN_RANGE * 2, 256.0, WARDEN_RANGE * 2),
                    Warden::isAlive));
        } else {
            for (ServerPlayer p : over.players()) {
                for (Warden w : over.getEntities(EntityTypes.WARDEN, p.getBoundingBox().inflate(64.0), Warden::isAlive)) {
                    if (!list.contains(w)) {
                        list.add(w);
                    }
                }
            }
        }
        return list;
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

    /** In a normal world, finds the fortress and the stronghold when the team needs them. */
    private static Journey locate(MinecraftServer server, Journey journey, List<ServerPlayer> players, Route route) {
        if (route != Route.DRAGON || Challenge.isChallenge(server)) {
            return journey;
        }
        int current = journey.current(route);
        long now = server.overworld().getGameTime();
        if ((current == Step.FORTRESS.ordinal() || current == Step.BLAZE.ordinal()) && journey.fortress() == Journey.NONE
                && now - searchedFortress > 1200) {
            for (ServerPlayer p : players) {
                if (p.level().dimension() == Level.NETHER) {
                    searchedFortress = now;
                    ServerLevel nether = p.level();
                    Holder<Structure> holder = nether.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(BuiltinStructures.FORTRESS).orElse(null);
                    if (holder != null) {
                        Pair<BlockPos, Holder<Structure>> found = nether.getChunkSource().getGenerator()
                                .findNearestMapStructure(nether, HolderSet.direct(holder), p.blockPosition(), 40, false);
                        if (found != null) {
                            journey = journey.withFortress(found.getFirst().atY(64).asLong());
                            save(server, journey);
                        }
                    }
                    break;
                }
            }
        }
        if ((current == Step.STRONGHOLD.ordinal() || current == Step.END.ordinal()) && journey.stronghold() == Journey.NONE
                && now - searchedStronghold > 1200) {
            for (ServerPlayer p : players) {
                if (p.level().dimension() == Level.OVERWORLD) {
                    searchedStronghold = now;
                    BlockPos found = p.level().findNearestMapStructure(StructureTags.EYE_OF_ENDER_LOCATED, p.blockPosition(), 100, false);
                    if (found != null) {
                        journey = journey.withStronghold(found.atY(30).asLong());
                        save(server, journey);
                    }
                    break;
                }
            }
        }
        return journey;
    }

    private static List<Net.Target> targets(MinecraftServer server, Journey journey, Route route, int current, List<ServerPlayer> players) {
        List<Net.Target> list = new ArrayList<>();
        Step step = route.step(current);
        if (step == null) {
            return list;
        }
        if (route == Route.WARDEN) {
            wardenTargets(server, step, players, list);
            return list;
        }
        Plan plan = Challenge.plan(server);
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

    /** Where to go on the way to the Warden. */
    private static void wardenTargets(MinecraftServer server, Step step, List<ServerPlayer> players, List<Net.Target> list) {
        Descent d = WardenWorld.descent(server);
        BlockPos city = WardenWorld.city(server);
        switch (step) {
            case DESCENT -> {
                if (d != null) {
                    boolean inside = players.stream().anyMatch(p -> p.level().dimension() == Level.OVERWORLD && d.inTunnel(p.blockPosition()));
                    add(list, 0, (inside ? d.campCenter() : d.entrance()).asLong());
                }
            }
            case CAMP -> {
                if (d != null) {
                    add(list, 0, d.campCenter().asLong());
                }
            }
            case TNT -> {
                if (d != null) {
                    add(list, 0, d.campChest().asLong());
                }
            }
            case CITY, SHRIEK -> {
                if (city != null) {
                    add(list, 0, city.asLong());
                }
            }
            case WARDEN -> {
                List<Warden> wardens = wardens(server);
                if (!wardens.isEmpty()) {
                    Warden w = wardens.get(0);
                    for (Warden other : wardens) {
                        if (other.getHealth() < w.getHealth()) {
                            w = other;
                        }
                    }
                    add(list, 0, w.blockPosition().asLong());
                } else if (city != null) {
                    add(list, 0, city.asLong());
                }
            }
            default -> {
            }
        }
    }

    private static void add(List<Net.Target> list, int dim, long packed) {
        if (packed != Journey.NONE) {
            BlockPos pos = BlockPos.of(packed);
            list.add(new Net.Target(dim, pos.getX(), pos.getY(), pos.getZ()));
        }
    }

    /** Everything the team carries, item by item. */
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
