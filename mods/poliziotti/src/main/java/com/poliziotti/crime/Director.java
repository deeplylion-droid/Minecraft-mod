package com.poliziotti.crime;

import com.poliziotti.Poliziotti;
import com.poliziotti.data.ModData;
import com.poliziotti.entity.Crook;
import com.poliziotti.entity.ModEntities;
import com.poliziotti.entity.PoliceChicken;
import com.poliziotti.server.ModRules;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Decides when and where a crime happens: every {@code poliziotti:crime_seconds} (more or less), near a random
 * cop, as long as there are fewer than {@code poliziotti:max_criminals} crooks free. The crook is one of the
 * villagers around (only the "suspects", a share of them), or a stranger who arrives from afar if there are none.
 */
public final class Director {
    private Director() {
    }

    /** Where to look for targets, around the chosen cop. */
    public static final double AREA = 48.0;
    /** No crook is picked (or appears) this close to a cop. */
    public static final double NOT_UNDER_NOSE = 14.0;

    private static long nextCrime = -1;

    /** A crime to do: what, where. */
    public record Target(CrimeKind kind, Vec3 at, @Nullable BlockPos pos, @Nullable UUID entity, @Nullable Direction face) {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Director::tick);
    }

    private static void tick(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        long now = overworld.getGameTime();
        if (now % 20 != 0 || !overworld.getGameRules().get(ModRules.CRIMES)) {
            return;
        }
        List<ServerPlayer> cops = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ModData.isCop(p) && !p.isSpectator()) {
                cops.add(p);
            }
        }
        if (cops.isEmpty()) {
            return;
        }
        int every = overworld.getGameRules().get(ModRules.CRIME_SECONDS) * 20;
        if (nextCrime < 0 || nextCrime > now + every * 2L) {
            // the first one comes a bit sooner
            nextCrime = now + every / 2;
        }
        if (now < nextCrime) {
            return;
        }
        int free = 0;
        for (ServerLevel level : server.getAllLevels()) {
            free += level.getEntities(EntityTypeTest.forClass(Crook.class), c -> c.isAlive() && !c.isCaught()).size();
        }
        if (free >= overworld.getGameRules().get(ModRules.MAX_CRIMINALS)) {
            nextCrime = now + 200;
            return;
        }
        ServerPlayer cop = cops.get(overworld.getRandom().nextInt(cops.size()));
        if (start((ServerLevel) cop.level(), cop, null) != null) {
            RandomSource r = overworld.getRandom();
            nextCrime = now + (long) (every * (0.7 + r.nextDouble() * 0.6));
        } else {
            nextCrime = now + 200;
        }
    }

    /** Starts a crime near this cop now ({@code kind} null: any that can be done there). */
    public static @Nullable Crook start(ServerLevel level, ServerPlayer cop, @Nullable CrimeKind kind) {
        List<CrimeKind> kinds = new ArrayList<>(List.of(CrimeKind.values()));
        Collections.shuffle(kinds, new java.util.Random(level.getRandom().nextLong()));
        if (kind != null) {
            kinds = List.of(kind);
        }
        for (CrimeKind k : kinds) {
            Target t = find(level, cop.position(), k);
            if (t == null) {
                continue;
            }
            Crook crook = recruit(level, t);
            if (crook != null) {
                crook.plan(t.kind(), t.pos(), t.entity(), t.face());
                Poliziotti.LOG.info("Crime: {} at {} by {}", t.kind().id, BlockPos.containing(t.at()).toShortString(), crook.getUUID());
                return crook;
            }
        }
        return null;
    }

    /** A crook that has been hiding long enough strikes again, near where it is. */
    public static boolean planAgain(ServerLevel level, Crook crook) {
        List<CrimeKind> kinds = new ArrayList<>(List.of(CrimeKind.values()));
        Collections.shuffle(kinds, new java.util.Random(level.getRandom().nextLong()));
        for (CrimeKind k : kinds) {
            Target t = find(level, crook.position(), k);
            if (t != null && t.at().distanceToSqr(crook.position()) < 56 * 56) {
                crook.plan(t.kind(), t.pos(), t.entity(), t.face());
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ targets

    public static @Nullable Target find(ServerLevel level, Vec3 around, CrimeKind kind) {
        RandomSource r = level.getRandom();
        AABB box = new AABB(around, around).inflate(AREA, 24, AREA);
        switch (kind) {
            case BURGLARY -> {
                List<BlockPos> full = new ArrayList<>();
                List<BlockPos> any = new ArrayList<>();
                int cx = (int) Math.floor(around.x) >> 4;
                int cz = (int) Math.floor(around.z) >> 4;
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                        if (chunk == null) {
                            continue;
                        }
                        for (BlockEntity be : chunk.getBlockEntities().values()) {
                            if ((be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) && be instanceof Container c
                                    && Math.abs(be.getBlockPos().getY() - around.y) < 20 && farFromCops(level, Vec3.atCenterOf(be.getBlockPos()))) {
                                (c.isEmpty() ? any : full).add(be.getBlockPos());
                            }
                        }
                    }
                }
                List<BlockPos> pool = full.isEmpty() ? any : full;
                if (pool.isEmpty()) {
                    return null;
                }
                BlockPos p = pool.get(r.nextInt(pool.size()));
                return new Target(kind, Vec3.atCenterOf(p), p, null, null);
            }
            case PICKPOCKET -> {
                List<ServerPlayer> players = new ArrayList<>();
                for (ServerPlayer p : level.players()) {
                    if (!p.isSpectator() && p.isAlive() && box.contains(p.position())) {
                        players.add(p);
                    }
                }
                if (players.isEmpty()) {
                    return null;
                }
                ServerPlayer p = players.get(r.nextInt(players.size()));
                return new Target(kind, p.position(), null, p.getUUID(), null);
            }
            case RUSTLING -> {
                List<Animal> animals = level.getEntitiesOfClass(Animal.class, box, a -> (a instanceof Cow || a instanceof Sheep || a instanceof Pig
                        || a instanceof Goat || a instanceof Chicken && !(a instanceof PoliceChicken)) && !a.isBaby() && !a.isPassenger() && !a.isVehicle()
                        && !a.isLeashed() && farFromCops(level, a.position()));
                if (animals.isEmpty()) {
                    return null;
                }
                Animal a = animals.get(r.nextInt(animals.size()));
                return new Target(kind, a.position(), null, a.getUUID(), null);
            }
            case MUGGING -> {
                List<Villager> villagers = level.getEntitiesOfClass(Villager.class, box, v -> !(v instanceof Crook) && !v.isBaby() && !v.isSleeping()
                        && farFromCops(level, v.position()));
                if (villagers.size() < 2) {
                    return null;
                }
                Villager v = villagers.get(r.nextInt(villagers.size()));
                return new Target(kind, v.position(), null, v.getUUID(), null);
            }
            case VANDALISM -> {
                List<Villager> villagers = level.getEntitiesOfClass(Villager.class, box, v -> !(v instanceof Crook));
                Collections.shuffle(villagers, new java.util.Random(r.nextLong()));
                for (Villager v : villagers.subList(0, Math.min(16, villagers.size()))) {
                    BlockPos c = v.blockPosition();
                    for (BlockPos p : BlockPos.betweenClosed(c.offset(-6, -2, -6), c.offset(6, 4, 6))) {
                        if (Crook.isGlass(level.getBlockState(p)) && farFromCops(level, Vec3.atCenterOf(p)) && standable(level, p)) {
                            BlockPos g = p.immutable();
                            return new Target(kind, Vec3.atCenterOf(g), g, null, null);
                        }
                    }
                }
                return null;
            }
            case GRAFFITI -> {
                // rays out from the centre: where the ground rises by two blocks or more there is a wall
                for (int i = 0; i < 64; i++) {
                    double ang = r.nextDouble() * Math.PI * 2;
                    double cos = Math.cos(ang);
                    double sin = Math.sin(ang);
                    Direction toward = Math.abs(cos) > Math.abs(sin) ? (cos > 0 ? Direction.EAST : Direction.WEST)
                            : (sin > 0 ? Direction.SOUTH : Direction.NORTH);
                    int lastX = Integer.MIN_VALUE;
                    int lastZ = 0;
                    int lastY = 0;
                    for (double dist = 6.0; dist <= AREA; dist += 0.7) {
                        int x = (int) Math.floor(around.x + cos * dist);
                        int z = (int) Math.floor(around.z + sin * dist);
                        if (x == lastX && z == lastZ) {
                            continue;
                        }
                        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                            break;
                        }
                        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                        if (lastX != Integer.MIN_VALUE && y >= lastY + 2) {
                            BlockPos stand = new BlockPos(lastX, lastY, lastZ);
                            for (Direction d : new Direction[]{toward, toward.getClockWise(), toward.getCounterClockWise()}) {
                                BlockPos wall = stand.relative(d);
                                Direction face = d.getOpposite();
                                if (validWall(level, wall, face) && farFromCops(level, Vec3.atCenterOf(wall))) {
                                    return new Target(kind, Vec3.atCenterOf(wall), wall, null, face);
                                }
                            }
                            break;
                        }
                        lastX = x;
                        lastZ = z;
                        lastY = y;
                    }
                }
                // and a few columns at random, in case
                for (int i = 0; i < 60; i++) {
                    double ang = r.nextDouble() * Math.PI * 2;
                    double dist = 8 + r.nextDouble() * (AREA - 8);
                    int x = (int) Math.floor(around.x + Math.cos(ang) * dist);
                    int z = (int) Math.floor(around.z + Math.sin(ang) * dist);
                    if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                        continue;
                    }
                    // the free block above the ground: the crook stands there, the wall is next to it at the same height
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos stand = new BlockPos(x, y, z);
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        BlockPos wall = stand.relative(d);
                        Direction face = d.getOpposite();
                        if (validWall(level, wall, face) && farFromCops(level, Vec3.atCenterOf(wall))) {
                            return new Target(kind, Vec3.atCenterOf(wall), wall, null, face);
                        }
                    }
                }
                return null;
            }
        }
        return null;
    }

    /** A 2 x 2 graffiti fits on the face {@code face} of {@code wall} (centred on it, one block up and down). */
    public static boolean validWall(ServerLevel level, BlockPos wall, Direction face) {
        Direction side = face.getClockWise();
        for (int dy = 0; dy <= 1; dy++) {
            for (int ds = -1; ds <= 1; ds++) {
                BlockPos b = wall.above(dy).relative(side, ds);
                var state = level.getBlockState(b);
                if (!state.isFaceSturdy(level, b, face) || state.is(net.minecraft.tags.BlockTags.LEAVES) || Crook.isGlass(state)
                        || state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) {
                    return false;
                }
                if (!level.getBlockState(b.relative(face)).getCollisionShape(level, b.relative(face)).isEmpty()) {
                    return false;
                }
            }
        }
        BlockPos stand = wall.relative(face);
        return level.getBlockState(stand.below()).isFaceSturdy(level, stand.below(), Direction.UP)
                && level.getBlockState(stand.below()).getFluidState().isEmpty();
    }

    private static boolean standable(ServerLevel level, BlockPos glass) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos s = glass.relative(d);
            for (int dy = -2; dy <= 0; dy++) {
                BlockPos f = s.above(dy);
                if (level.getBlockState(f).getCollisionShape(level, f).isEmpty() && level.getBlockState(f.above()).getCollisionShape(level, f.above()).isEmpty()
                        && level.getBlockState(f.below()).isFaceSturdy(level, f.below(), Direction.UP)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean farFromCops(ServerLevel level, Vec3 at) {
        for (ServerPlayer p : level.players()) {
            if (ModData.isCop(p) && p.position().distanceToSqr(at) < 10 * 10) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ who does it

    /** Can this villager turn bad? A fixed share of them can (decided by their id); the redeemed ones never. */
    public static boolean suspect(ServerLevel level, Villager v) {
        if (v instanceof Crook || v.isBaby() || ModData.redeemed(v)) {
            return false;
        }
        UUID id = v.getUUID();
        int roll = Math.floorMod((int) (id.getMostSignificantBits() ^ id.getLeastSignificantBits() ^ (id.getLeastSignificantBits() >>> 32)), 100);
        return roll < level.getGameRules().get(ModRules.SUSPECT_PERCENT);
    }

    private static @Nullable Crook recruit(ServerLevel level, Target t) {
        Villager best = null;
        double bestD = 56 * 56;
        for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(t.at(), t.at()).inflate(56, 20, 56), v -> v.isAlive() && !v.isSleeping()
                && !v.isTrading() && !v.isPassenger() && suspect(level, v) && !v.getUUID().equals(t.entity()))) {
            double d = v.position().distanceToSqr(t.at());
            boolean safe = true;
            for (ServerPlayer p : level.players()) {
                if (ModData.isCop(p) && p.distanceToSqr(v) < NOT_UNDER_NOSE * NOT_UNDER_NOSE) {
                    safe = false;
                    break;
                }
            }
            if (safe && d > 6 * 6 && d < bestD) {
                best = v;
                bestD = d;
            }
        }
        if (best != null) {
            return Crook.fromVillager(level, best);
        }
        if (!level.getGameRules().get(ModRules.GANGS)) {
            return null;
        }
        return stranger(level, t.at());
    }

    /** Nobody suitable around: a stranger arrives from 20-36 blocks away. */
    public static @Nullable Crook stranger(ServerLevel level, Vec3 near) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < 30; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            double dist = 20 + r.nextDouble() * 16;
            int x = (int) Math.floor(near.x + Math.cos(ang) * dist);
            int z = (int) Math.floor(near.z + Math.sin(ang) * dist);
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            // only where entities tick (inside the players' simulation distance): a crook placed in a chunk that is
            // loaded but not ticking would stand there frozen, and the crime would never happen
            if (!level.isPositionEntityTicking(pos)) {
                continue;
            }
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) || !level.getFluidState(pos).isEmpty()) {
                continue;
            }
            Vec3 at = Vec3.atBottomCenterOf(pos);
            if (!farFromCops(level, at) || nearCop(level, at, 18)) {
                continue;
            }
            Crook c = ModEntities.CROOK.create(level, EntitySpawnReason.EVENT);
            if (c == null) {
                return null;
            }
            c.snapTo(at.x, at.y, at.z, r.nextFloat() * 360.0F, 0.0F);
            if (!level.noCollision(c)) {
                continue;
            }
            c.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
            var profession = r.nextBoolean() ? VillagerProfession.NITWIT : VillagerProfession.NONE;
            c.setVillagerData(c.getVillagerData().withProfession(level.registryAccess(), profession));
            c.setVillagerDataFinalized(true);
            level.addFreshEntity(c);
            com.poliziotti.Poliziotti.LOG.info("A stranger arrives at {}", pos.toShortString());
            return c;
        }
        return null;
    }

    private static boolean nearCop(ServerLevel level, Vec3 at, double r) {
        for (ServerPlayer p : level.players()) {
            if (ModData.isCop(p) && p.position().distanceToSqr(at) < r * r) {
                return true;
            }
        }
        return false;
    }

    /** For the command: the crooks of a level. */
    public static List<Crook> crooks(ServerLevel level) {
        return new ArrayList<Crook>(level.getEntities(EntityTypeTest.forClass(Crook.class), Crook::isAlive));
    }

}
