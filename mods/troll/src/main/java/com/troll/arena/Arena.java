package com.troll.arena;

import com.troll.ModSounds;
import com.troll.Troll;
import com.troll.creature.Creatures;
import com.troll.guide.Guide;
import com.troll.net.Net;
import com.troll.server.Fx;
import com.troll.server.Joining;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The one-chunk arena: the world ends at the edges of a chunk, in the overworld, in the Nether and in the End. The
 * wall itself is Minecraft's own world border (one per dimension, so everything respects it), drawn by the mod; whoever
 * is out is brought in; the water stays in (see {@link Flood}); small helps make it possible to reach the dragon from
 * one chunk ({@link Rooms}, {@link Dwellers}). Everything is put back by {@link #stop}.
 */
public final class Arena {
    private Arena() {
    }

    /** The squares of the arena in force, for the checks made at every block and fluid (empty = no arena). */
    private static final Map<ResourceKey<Level>, ArenaData.Square> LIVE = new HashMap<>();
    /** On the clients: may the arrows fly over the border? (set by the server's packet) */
    public static boolean clientArrows;

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ArenaData d = ArenaData.get(server);
            live(server, d);
            if (d.on) {
                Troll.LOGGER.info("The one-chunk arena is on: {}", d.squares);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            LIVE.clear();
            Flood.reset();
            Dwellers.reset();
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((old, now, alive) -> {
            if (keepIn(now)) {
                now.setDeltaMovement(Vec3.ZERO);
            }
        });
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((p, from, to) -> {
            keepIn(p);
            tell(p);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof EnderDragon && entity.level() instanceof ServerLevel level && ArenaData.get(level.getServer()).on) {
                Guide.dragonDown(level.getServer());
            }
        });
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (LIVE.isEmpty() || !ArenaFile.get().sureDrops) {
                return;
            }
            table.unwrapKey().ifPresent(key -> {
                String path = key.identifier().getPath();
                if (path.equals("entities/blaze")) {
                    atLeastOne(drops, new ItemStack(Items.BLAZE_ROD));
                } else if (path.equals("entities/enderman")) {
                    atLeastOne(drops, new ItemStack(Items.ENDER_PEARL));
                }
            });
        });
    }

    private static void atLeastOne(List<ItemStack> drops, ItemStack stack) {
        for (ItemStack drop : drops) {
            if (drop.is(stack.getItem())) {
                return;
            }
        }
        drops.add(stack);
    }

    private static void live(MinecraftServer server, ArenaData d) {
        LIVE.clear();
        if (d.on || d.draining) {
            LIVE.putAll(d.squares);
        }
    }

    /** The squares in force changed (the water finished going down). */
    static void refresh(MinecraftServer server) {
        live(server, ArenaData.get(server));
    }

    public static boolean isOn(MinecraftServer server) {
        return ArenaData.get(server).on;
    }

    // ------------------------------------------------------------------ on and off

    /** Closes the world in the chunk around {@code at}. Returns what is wrong, or null. */
    public static @Nullable Component start(ServerLevel where, Vec3 at) {
        MinecraftServer server = where.getServer();
        ArenaData d = ArenaData.get(server);
        if (d.on) {
            return Component.translatable("troll.arena.already");
        }
        if (d.draining) {
            Flood.drainAll(server, d);
        }
        ServerLevel over = server.overworld();
        double x = at.x;
        double z = at.z;
        if (where.dimension() == Level.NETHER) {
            x *= 8.0;
            z *= 8.0;
        } else if (where.dimension() == Level.END) {
            BlockPos s = over.getRespawnData().pos();
            x = s.getX() + 0.5;
            z = s.getZ() + 0.5;
        }
        d.squares.clear();
        square(d, over, Mth.floor(x / 16.0) * 16, Mth.floor(z / 16.0) * 16);
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether != null) {
            if (where == nether) {
                square(d, nether, Mth.floor(at.x / 16.0) * 16, Mth.floor(at.z / 16.0) * 16);
            } else {
                square(d, nether, Mth.floor(x / 8.0 / 16.0) * 16, Mth.floor(z / 8.0 / 16.0) * 16);
            }
        }
        ServerLevel end = server.getLevel(Level.END);
        if (end != null) {
            // around the podium, where the dragon comes down
            square(d, end, -ArenaData.SIZE / 2, -ArenaData.SIZE / 2);
        }
        if (where != over && where != nether && where != end) {
            square(d, where, Mth.floor(at.x / 16.0) * 16, Mth.floor(at.z / 16.0) * 16);
        }
        LevelData.RespawnData old = over.getRespawnData();
        d.oldSpawn = old.pos().asLong();
        d.oldYaw = old.yaw();
        d.oldSpawnLevel = old.dimension().identifier().toString();
        d.on = true;
        d.water = false;
        d.cagesOpen = false;
        ArenaData.Square sq = d.squares.get(over.dimension());
        BlockPos start = safe(over, sq);
        d.start = start.asLong();
        over.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, start, 0.0F, 0.0F));
        for (Map.Entry<ResourceKey<Level>, ArenaData.Square> e : d.squares.entrySet()) {
            ServerLevel level = server.getLevel(e.getKey());
            if (level != null) {
                close(level, e.getValue());
            }
        }
        live(server, d);
        ArenaFile f = ArenaFile.get();
        long key = ArenaData.key(sq);
        if (f.endPortal && !d.endPortals.containsKey(key)) {
            BlockPos room = Rooms.endPortal(over, sq, start);
            if (room != null) {
                d.endPortals.put(key, room.asLong());
            }
        }
        if (f.chest && !d.chests.containsKey(key)) {
            BlockPos chest = Rooms.chest(over, sq, start);
            if (chest != null) {
                d.chests.put(key, chest.asLong());
            }
        }
        d.wantBlaze = f.blazeSpawner && nether != null && !d.blazeRooms.containsKey(ArenaData.key(d.squares.get(nether.dimension())));
        d.changed();
        Guide.reset(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            keepIn(p);
        }
        Joining.sendArenaToAll(server);
        Fx.soundToAll(server, ModSounds.ARENA_CLOSE, 1.0F, 1.0F);
        Troll.LOGGER.info("One-chunk arena on: overworld {} {}, nether {}, start {}", sq.minX(), sq.minZ(),
                nether == null ? "-" : d.squares.get(nether.dimension()).minX() + " " + d.squares.get(nether.dimension()).minZ(), start.toShortString());
        return null;
    }

    private static void square(ArenaData d, ServerLevel level, int minX, int minZ) {
        WorldBorder b = level.getWorldBorder();
        d.squares.put(level.dimension(), new ArenaData.Square(minX, minZ, b.getCenterX(), b.getCenterZ(), b.getSize(), b.getDamagePerBlock(), b.getSafeZone(),
                b.getWarningBlocks()));
    }

    private static void close(ServerLevel level, ArenaData.Square s) {
        WorldBorder b = level.getWorldBorder();
        b.setCenter(s.midX(), s.midZ());
        b.setSize(ArenaData.SIZE);
        b.setDamagePerBlock(0.0);
        b.setSafeZone(0.0);
        b.setWarningBlocks(0);
    }

    /** Opens the world again: borders, spawn, water, sharks, all as before. */
    public static @Nullable Component stop(MinecraftServer server) {
        ArenaData d = ArenaData.get(server);
        if (!d.on) {
            return Component.translatable("troll.arena.none");
        }
        for (Map.Entry<ResourceKey<Level>, ArenaData.Square> e : d.squares.entrySet()) {
            ServerLevel level = server.getLevel(e.getKey());
            if (level != null) {
                ArenaData.Square s = e.getValue();
                WorldBorder b = level.getWorldBorder();
                b.setCenter(s.borderX(), s.borderZ());
                b.setSize(s.borderSize());
                b.setDamagePerBlock(s.damage());
                b.setSafeZone(s.safe());
                b.setWarningBlocks(s.warning());
                Dwellers.sendAway(level);
            }
        }
        if (d.oldSpawn != ArenaData.NONE) {
            ResourceKey<Level> dim = Level.OVERWORLD;
            for (ServerLevel l : server.getAllLevels()) {
                if (l.dimension().identifier().toString().equals(d.oldSpawnLevel)) {
                    dim = l.dimension();
                }
            }
            server.overworld().setRespawnData(new LevelData.RespawnData(GlobalPos.of(dim, BlockPos.of(d.oldSpawn)), d.oldYaw, 0.0F));
        }
        d.on = false;
        d.wantBlaze = false;
        d.draining = d.anyFilled();
        d.water = false;
        d.changed();
        live(server, d);
        Guide.update(server, true);
        Joining.sendArenaToAll(server);
        Fx.soundToAll(server, ModSounds.ARENA_OPEN, 1.0F, 1.0F);
        Troll.LOGGER.info("One-chunk arena off{}", d.draining ? ", the water is going down" : "");
        return null;
    }

    /** Fills the overworld's square with water (closing the arena first, if it is not there). */
    public static @Nullable Component flood(ServerLevel where, Vec3 at) {
        MinecraftServer server = where.getServer();
        ArenaData d = ArenaData.get(server);
        if (!d.on) {
            Component wrong = start(where, at);
            if (wrong != null) {
                return wrong;
            }
        }
        if (d.water) {
            return Component.translatable("troll.arena.water_already");
        }
        Flood.begin(server, d);
        Joining.sendArenaToAll(server);
        Guide.update(server, true);
        return null;
    }

    /** Only the water goes, the arena stays. */
    public static @Nullable Component dry(MinecraftServer server) {
        ArenaData d = ArenaData.get(server);
        if (!d.on || !d.water) {
            return Component.translatable("troll.arena.no_water");
        }
        d.water = false;
        d.draining = d.anyFilled();
        d.changed();
        for (ServerLevel l : server.getAllLevels()) {
            Dwellers.sendAway(l);
        }
        live(server, d);
        Joining.sendArenaToAll(server);
        Guide.update(server, true);
        return null;
    }

    // ------------------------------------------------------------------ every tick

    public static void tick(MinecraftServer server) {
        if (ArenaFile.changed()) {
            reload(server, null);
        }
        ArenaData d = ArenaData.get(server);
        if (d.draining || d.water) {
            Flood.tick(server, d);
        }
        if (!d.on) {
            return;
        }
        if (server.getTickCount() % 5 == 0) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                keepIn(p);
            }
        }
        Dwellers.tick(server, d);
        if (server.getTickCount() % 20 == 0) {
            Rooms.pending(server, d);
        }
        Guide.tick(server);
    }

    public static @Nullable String reload(MinecraftServer server, @Nullable ServerPlayer who) {
        String error = ArenaFile.load();
        Joining.sendArenaToAll(server);
        List<String> say = new ArrayList<>(ArenaFile.get().problems);
        if (error != null) {
            say.add(0, error);
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p == who || server.getPlayerList().isOp(p.nameAndId())) {
                for (String line : say) {
                    p.sendSystemMessage(Component.literal("⚠ Troll: " + line).withStyle(ChatFormatting.GOLD));
                }
            }
        }
        return error;
    }

    /** What a client must know about the dimension he is in. */
    public static Net.Arena state(ServerPlayer p) {
        ArenaData d = ArenaData.get(p.level().getServer());
        ArenaData.Square s = d.on ? d.squares.get(p.level().dimension()) : null;
        ArenaFile f = ArenaFile.get();
        return new Net.Arena(s != null, s == null ? 0 : s.minX(), s == null ? 0 : s.minZ(), f.colour, f.arrowsOut, d.on && d.water,
                d.water ? d.waterTop : 0);
    }

    public static void tell(ServerPlayer p) {
        if (ServerPlayNetworking.canSend(p, Net.Arena.TYPE)) {
            ServerPlayNetworking.send(p, state(p));
        }
    }

    // ------------------------------------------------------------------ who is out comes in

    /** Brings a player back in if he is out of the square of his dimension. Spectators are free. */
    public static boolean keepIn(ServerPlayer p) {
        ArenaData.Square s = LIVE.get(p.level().dimension());
        if (s == null || !ArenaData.get(p.level().getServer()).on || p.isSpectator() || !p.isAlive() || s.has(p.getX(), p.getZ())) {
            return false;
        }
        ServerLevel level = p.level();
        Entity ride = p.getVehicle();
        if (ride != null) {
            p.stopRiding();
        }
        Vec3 to;
        double dx = Math.max(Math.max(s.minX() - p.getX(), p.getX() - (s.minX() + ArenaData.SIZE)), 0.0);
        double dz = Math.max(Math.max(s.minZ() - p.getZ(), p.getZ() - (s.minZ() + ArenaData.SIZE)), 0.0);
        double half = p.getBbWidth() * 0.5 + 0.05;
        Vec3 near = new Vec3(Mth.clamp(p.getX(), s.minX() + half, s.minX() + ArenaData.SIZE - half), p.getY(),
                Mth.clamp(p.getZ(), s.minZ() + half, s.minZ() + ArenaData.SIZE - half));
        if (Math.max(dx, dz) < 3.0 && level.noCollision(p, p.getDimensions(p.getPose()).makeBoundingBox(near))) {
            // just over the line (a pearl, a push): the nearest point inside
            to = near;
        } else {
            to = Vec3.atBottomCenterOf(safe(level, s));
            // a few people arriving together do not stand in the same spot
            for (int i = 0; i < 12; i++) {
                Vec3 v = to;
                if (level.getEntitiesOfClass(Player.class, new AABB(v, v).inflate(0.7, 1.0, 0.7), o -> o != p && !o.isSpectator()).isEmpty()) {
                    break;
                }
                BlockPos other = BlockPos.containing(to).offset(level.getRandom().nextInt(5) - 2, 0, level.getRandom().nextInt(5) - 2);
                if (s.has(other.getX() + 0.5, other.getZ() + 0.5) && standable(level, other)) {
                    to = Vec3.atBottomCenterOf(other);
                }
            }
        }
        p.teleportTo(level, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
        p.fallDistance = 0.0;
        Troll.LOGGER.info("{} brought into the arena at {} {} {}", p.getPlainTextName(), Mth.floor(to.x), Mth.floor(to.y), Mth.floor(to.z));
        return true;
    }

    /** Somewhere to stand in the square: on the ground near its middle, on the water if there is only water. */
    public static BlockPos safe(ServerLevel level, ArenaData.Square s) {
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        boolean end = level.dimension() == Level.END;
        boolean roof = level.dimensionType().hasCeiling();
        // the chunk must be there before asking for its heights
        level.getChunk(s.minX() >> 4, s.minZ() >> 4);
        for (int x = s.minX() + 1; x < s.minX() + ArenaData.SIZE - 1; x++) {
            for (int z = s.minZ() + 1; z < s.minZ() + ArenaData.SIZE - 1; z++) {
                level.getChunk(x >> 4, z >> 4);
                double far = Math.hypot(x + 0.5 - s.midX(), z + 0.5 - s.midZ());
                double score = end ? Math.abs(far - 6.0) : far;
                if (roof) {
                    for (int y = 100; y > level.getMinY() + 4; y--) {
                        BlockPos p = new BlockPos(x, y, z);
                        if (standable(level, p)) {
                            double sc = score + (y < 33 ? 20.0 : 0.0);
                            if (sc < bestScore) {
                                bestScore = sc;
                                best = p;
                            }
                        }
                    }
                } else {
                    BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                    if (standable(level, p)) {
                        if (score < bestScore) {
                            bestScore = score;
                            best = p;
                        }
                    } else if (level.getFluidState(p.below()).is(FluidTags.WATER) && score + 100.0 < bestScore) {
                        bestScore = score + 100.0;
                        best = p;
                    }
                }
            }
        }
        if (best != null) {
            return best;
        }
        // nowhere (solid rock, lava, the void): a small platform in the middle
        BlockPos mid = new BlockPos(s.minX() + 8, roof ? 64 : Math.max(level.getSeaLevel() + 1, 64), s.minZ() + 8);
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-1, -1, -1), mid.offset(1, 2, 1))) {
            level.setBlockAndUpdate(p, p.getY() < mid.getY() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        return mid;
    }

    private static boolean standable(ServerLevel level, BlockPos p) {
        BlockState below = level.getBlockState(p.below());
        return below.isFaceSturdy(level, p.below(), Direction.UP) && !below.is(Blocks.MAGMA_BLOCK) && !below.is(Blocks.CACTUS)
                && free(level, p) && free(level, p.above());
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getCollisionShape(level, p).isEmpty() && s.getFluidState().isEmpty() && !s.is(Blocks.FIRE) && !s.is(Blocks.SOUL_FIRE);
    }

    // ------------------------------------------------------------------ asked by the mixins and the creature

    /** Does this fluid step cross the edge of the arena? Then it stays where it is. */
    public static boolean stopsFluid(Level level, BlockPos to, Direction direction) {
        ArenaData.Square s = LIVE.isEmpty() ? null : LIVE.get(level.dimension());
        if (s == null || level.isClientSide() || direction.getAxis().isVertical()) {
            return false;
        }
        BlockPos from = to.relative(direction.getOpposite());
        return s.has(to.getX(), to.getZ()) != s.has(from.getX(), from.getZ());
    }

    /** May an arrow fly over the border here? */
    public static boolean arrowsOut(Level level) {
        return level.isClientSide() ? clientArrows : !LIVE.isEmpty() && LIVE.containsKey(level.dimension()) && ArenaFile.get().arrowsOut;
    }

    /** May the creature's jaws break this block? Not outside the arena, nor the rooms made for finishing the game. */
    public static boolean mayBreak(ServerLevel level, BlockPos pos) {
        ArenaData.Square s = LIVE.get(level.dimension());
        if (s == null) {
            return level.getWorldBorder().isWithinBounds(pos);
        }
        return s.has(pos.getX() + 0.5, pos.getZ() + 0.5) && !level.getBlockState(pos).is(Blocks.SPAWNER);
    }

    /** No blocks within {@code r} of a point. */
    public static boolean clear(ServerLevel level, Vec3 p, double r) {
        return level.noCollision(new AABB(p, p).inflate(r));
    }

    /** Is the whole game about reaching the dragon here (no creature, no water)? For the guide's "auto". */
    public static boolean plain(MinecraftServer server) {
        return !ArenaData.get(server).water && Creatures.all(server).isEmpty();
    }
}
