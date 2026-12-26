package com.troll.arena;

import com.troll.creature.CreatureFile;
import com.troll.entity.ModEntities;
import com.troll.entity.Shark;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Who lives in the arena: fish and hostile sharks when it is flooded; monsters at night and a few animals when it is
 * not (vanilla never makes monsters within 24 blocks of a player, and here everybody is within 24 blocks).
 */
final class Dwellers {
    private Dwellers() {
    }

    private static int fishIn;
    private static int sharkIn;
    private static int monsterIn = 200;
    private static int animalIn = 100;

    static void reset() {
        fishIn = 0;
        sharkIn = 0;
        monsterIn = 200;
        animalIn = 100;
    }

    /** The water reached the top: the first fish and sharks. */
    static void waterReady(MinecraftServer server, ArenaData d) {
        ArenaFile f = ArenaFile.get();
        for (int i = 0; i < f.mostFish / 2; i++) {
            fish(server.overworld(), d);
        }
        for (int i = 0; i < f.sharksAtStart; i++) {
            shark(server.overworld(), d);
        }
        fishIn = f.fishEvery;
        sharkIn = f.sharkEvery;
    }

    static void tick(MinecraftServer server, ArenaData d) {
        ServerLevel level = server.overworld();
        ArenaFile f = ArenaFile.get();
        ArenaData.Square s = d.squares.get(Level.OVERWORLD);
        if (level.players().isEmpty() || level.getChunkSource().getChunkNow(s.minX() >> 4, s.minZ() >> 4) == null) {
            return;
        }
        if (d.water) {
            if (Flood.rising(d)) {
                return;
            }
            if (--fishIn <= 0) {
                fishIn = f.fishEvery;
                if (count(level, s, f.fish) < f.mostFish) {
                    fish(level, d);
                }
            }
            if (--sharkIn <= 0) {
                sharkIn = f.sharkEvery;
                if (sharks(level, s) < f.mostSharks) {
                    shark(level, d);
                }
            }
            return;
        }
        if (--monsterIn <= 0) {
            monsterIn = f.monsterEvery;
            if (level.getDifficulty() != Difficulty.PEACEFUL && count(level, s, f.monsters) < f.mostMonsters) {
                monster(level, s, f);
            }
        }
        if (--animalIn <= 0) {
            animalIn = f.animalEvery;
            if (count(level, s, f.animals) < f.mostAnimals) {
                animal(level, s, f);
            }
        }
    }

    private static AABB box(ServerLevel level, ArenaData.Square s) {
        return new AABB(s.minX(), level.getMinY(), s.minZ(), s.minX() + ArenaData.SIZE, level.getMaxY(), s.minZ() + ArenaData.SIZE);
    }

    private static int count(ServerLevel level, ArenaData.Square s, Map<EntityType<?>, Integer> types) {
        return level.getEntitiesOfClass(Mob.class, box(level, s), e -> e.isAlive() && types.containsKey(e.getType())).size();
    }

    static int sharks(ServerLevel level, ArenaData.Square s) {
        return level.getEntitiesOfClass(Shark.class, box(level, s), e -> e.isAlive() && e.owner() == null).size();
    }

    private static @Nullable EntityType<?> pick(RandomSource random, Map<EntityType<?>, Integer> types) {
        int all = types.values().stream().mapToInt(Integer::intValue).sum();
        if (all <= 0) {
            return null;
        }
        int n = random.nextInt(all);
        for (Map.Entry<EntityType<?>, Integer> e : types.entrySet()) {
            n -= e.getValue();
            if (n < 0) {
                return e.getKey();
            }
        }
        return null;
    }

    private static void fish(ServerLevel level, ArenaData d) {
        ArenaData.Square s = d.squares.get(Level.OVERWORLD);
        EntityType<?> type = pick(level.getRandom(), ArenaFile.get().fish);
        List<Vec3> at = Shark.placesAround(level, middle(level, d, s), 1, 0.0, 9.0);
        if (type == null || at.isEmpty()) {
            return;
        }
        Entity e = type.spawn(level, BlockPos.containing(at.get(0)), EntitySpawnReason.EVENT);
        if (e instanceof Mob m) {
            m.setPersistenceRequired();
        }
    }

    /** One more hostile shark: it comes out of the blue with a burst of bubbles. */
    static @Nullable Shark shark(ServerLevel level, ArenaData d) {
        ArenaData.Square s = d.squares.get(Level.OVERWORLD);
        List<Integer> sizes = ArenaFile.get().sharkSizes;
        int stage = Mth.clamp(sizes.get(level.getRandom().nextInt(sizes.size())), 0, CreatureFile.server().last());
        List<Vec3> at = List.of();
        // far from the people, if there is room
        for (int i = 0; i < 6 && at.isEmpty(); i++) {
            List<Vec3> some = Shark.placesAround(level, middle(level, d, s), 1, 0.0, 10.0);
            int tries = i;
            at = some.stream().filter(p -> level.players().stream().noneMatch(o -> !o.isSpectator() && o.position().distanceTo(p) < 7.0 - tries)).toList();
        }
        if (at.isEmpty()) {
            return null;
        }
        Vec3 p = at.get(0);
        Shark shark = ModEntities.SHARK.create(level, EntitySpawnReason.EVENT);
        if (shark == null) {
            return null;
        }
        shark.setup(stage, null, -1);
        shark.snapTo(p.x, p.y, p.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        shark.setPersistenceRequired();
        level.addFreshEntity(shark);
        level.sendParticles(ParticleTypes.BUBBLE, p.x, p.y + 0.5, p.z, 50, 1.0, 0.6, 1.0, 0.2);
        return shark;
    }

    /** A random height of the water. */
    private static Vec3 middle(ServerLevel level, ArenaData d, ArenaData.Square s) {
        int top = d.waterTop;
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, (int) s.midX(), (int) s.midZ());
        return new Vec3(s.midX(), Mth.lerp(level.getRandom().nextDouble(), Math.min(floor + 2, top - 2), top - 2), s.midZ());
    }

    private static void monster(ServerLevel level, ArenaData.Square s, ArenaFile f) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < 30; i++) {
            EntityType<?> type = pick(r, f.monsters);
            if (type == null) {
                return;
            }
            int x = s.minX() + 1 + r.nextInt(ArenaData.SIZE - 2);
            int z = s.minZ() + 1 + r.nextInt(ArenaData.SIZE - 2);
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            // half of the times near a player who is underground
            ServerPlayer near = level.players().get(r.nextInt(level.players().size()));
            int y = near.getY() < top - 6 ? Mth.floor(near.getY()) + r.nextInt(9) - 4 : top;
            BlockPos p = new BlockPos(x, y, z);
            boolean dark = level.getBrightness(LightLayer.BLOCK, p) <= 1 && (level.isDarkOutside() || level.getBrightness(LightLayer.SKY, p) <= 4);
            if (!dark || !fits(level, type, p) || !far(level, p, f.monsterDistance)) {
                continue;
            }
            Entity e = type.spawn(level, p, EntitySpawnReason.EVENT);
            if (e != null) {
                level.sendParticles(ParticleTypes.SMOKE, e.getX(), e.getY() + 0.8, e.getZ(), 16, 0.3, 0.6, 0.3, 0.02);
                return;
            }
        }
    }

    private static void animal(ServerLevel level, ArenaData.Square s, ArenaFile f) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < 20; i++) {
            EntityType<?> type = pick(r, f.animals);
            if (type == null) {
                return;
            }
            int x = s.minX() + 1 + r.nextInt(ArenaData.SIZE - 2);
            int z = s.minZ() + 1 + r.nextInt(ArenaData.SIZE - 2);
            BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (fits(level, type, p) && far(level, p, 3.0) && type.spawn(level, p, EntitySpawnReason.EVENT) instanceof Mob m) {
                m.setPersistenceRequired();
                return;
            }
        }
    }

    private static boolean fits(ServerLevel level, EntityType<?> type, BlockPos p) {
        return level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP) && level.getFluidState(p).isEmpty()
                && level.noCollision(type.getSpawnAABB(p.getX() + 0.5, p.getY(), p.getZ() + 0.5));
    }

    private static boolean far(ServerLevel level, BlockPos p, double least) {
        for (ServerPlayer o : level.players()) {
            if (!o.isSpectator() && o.distanceToSqr(Vec3.atBottomCenterOf(p)) < least * least) {
                return false;
            }
        }
        return true;
    }

    /** The arena opens (or dries up): the hostile sharks go with the water. */
    static void sendAway(ServerLevel level) {
        for (Entity e : level.getAllEntities()) {
            if (e instanceof Shark s && s.owner() == null) {
                s.goAway();
            }
        }
    }
}
