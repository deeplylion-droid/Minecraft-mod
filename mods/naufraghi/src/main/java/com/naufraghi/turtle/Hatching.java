package com.naufraghi.turtle;

import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.entity.Crab;
import com.naufraghi.entity.Hatchling;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.entity.Seagull;
import com.naufraghi.entity.Shark;
import com.naufraghi.entity.Tobia;
import com.naufraghi.item.ModItems;
import com.naufraghi.quest.QuestBook;
import com.naufraghi.quest.Quests;
import com.naufraghi.server.Days;
import com.naufraghi.server.ModRules;
import com.naufraghi.shell.ShellKind;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TurtleEggBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The evening of the turtles. Every few days a turtle leaves a nest on the beach near the camp
 * (real turtle eggs: mind where you step). They crack through the day and at sunset they open,
 * one little turtle after another, and each one makes for the sea across the open sand: gulls
 * dive for them (stand by one and the gull gives up; hit a gull that has one and it drops it),
 * crabs come sideways for them, and after dark the zombies. How many reach the water is the
 * score: scutes from Tobia, a pearl and a trophy for the board if most of them make it.
 */
public final class Hatching {
    /** Sunset: the eggs open. */
    public static final int SUNSET = 12100;
    /** Somebody must be this near the nest for the eggs to open (else they wait till morning and hatch alone). */
    public static final double WATCHERS = 72.0;
    /** The sea must be this far from the nest: the crawl is the whole point. */
    public static final int CRAWL_MIN = 9;
    public static final int CRAWL_MAX = 17;
    /** Between one egg and the next (ticks). */
    public static final int HATCH_EVERY = 60;
    public static final int HATCH_SPREAD = 70;
    /** The whole thing never lasts longer than this. */
    public static final int LIMIT = 4800;

    private static @Nullable MinecraftServer owner;
    private static @Nullable Run run;
    /** Asked for by command: the eggs open now, whatever the hour. */
    private static boolean forced;

    private Hatching() {
    }

    /** A nest and its way to the sea. */
    public record Nest(BlockPos pos, Vec3 sea, Vec3 shore, int crawl) {
    }

    private static final class Run {
        final BlockPos nest;
        final Vec3 sea;
        /** Unit vector from the nest to the sea. */
        final Vec3 shore;
        final long startedAt;
        final List<Hatchling> out = new ArrayList<>();
        int born;
        int saved;
        int lost;
        int scared;
        long nextHatch;
        long nextGull;
        boolean cheered;
        boolean cursed;

        Run(Nest nest, long now) {
            this.nest = nest.pos();
            this.sea = nest.sea();
            this.shore = nest.shore();
            this.startedAt = now;
            this.nextHatch = now + 60;
            this.nextGull = now + 200;
        }
    }

    private static void log(String what, Object... args) {
        if (Shark.DEBUG) {
            Naufraghi.LOGGER.info("[turtles] " + what, args);
        }
    }

    public static boolean running() {
        return run != null;
    }

    // ------------------------------------------------------------------ the days

    public static void tick(ServerLevel level) {
        MinecraftServer server = level.getServer();
        if (owner != server) {
            owner = server;
            run = null;
            forced = false;
        }
        long now = level.getGameTime();
        QuestBook book = QuestBook.get(server);
        if (run != null) {
            step(level, book, run, now);
            return;
        }
        if (now % 40 != 13) {
            return;
        }
        int every = level.getGameRules().get(ModRules.TURTLE_DAYS);
        if (every <= 0 && !book.turtleLaid) {
            return;
        }
        List<ServerPlayer> players = players(level);
        if (players.isEmpty()) {
            return;
        }
        long day = Days.day(level);
        long time = level.getOverworldClockTime() % 24000L;
        RandomSource r = level.getRandom();
        if (!book.turtleLaid) {
            if (book.turtleDay <= 0) {
                // the first nest: tomorrow or the day after
                book.turtleDay = day + 1 + r.nextInt(2);
                book.setDirty();
                return;
            }
            if (day > book.turtleDay) {
                book.turtleDay = day;
                book.setDirty();
            }
            if (day == book.turtleDay && time >= 700 && time < 8000 && now % 400 == 13 && !com.naufraghi.server.Storm.raging(level)) {
                BlockPos camp = book.camp();
                ServerPlayer someone = players.get(r.nextInt(players.size()));
                BlockPos around = camp != null && someone.blockPosition().closerThan(camp, 96.0) ? camp : someone.blockPosition();
                lay(level, book, around, 12, 40, true);
            }
            return;
        }
        BlockPos nest = book.turtleNest();
        if (nest == null || !level.isLoaded(nest)) {
            return;
        }
        int eggs = countEggs(level, nest);
        if (eggs == 0) {
            // somebody broke them, or took them
            log("the nest at {} is empty", nest.toShortString());
            book.turtleLaid = false;
            book.turtleWarned = false;
            book.turtleDay = day + Math.max(1, every);
            book.setDirty();
            forced = false;
            tell(level, Vec3.atCenterOf(nest), 96.0, Component.translatable("naufraghi.turtles.gone").withStyle(ChatFormatting.RED), false);
            Tobia t = tobia(level, nest);
            if (t != null) {
                t.announceSign(com.naufraghi.tobia.Pictos.turtleGone(), 90, Tobia.SAD);
            }
            return;
        }
        boolean today = day == book.turtleDay;
        if (today && time >= 6000) {
            crack(level, nest, time >= 11000 ? 2 : 1);
        }
        if (today && time >= 11000 && !book.turtleWarned) {
            book.turtleWarned = true;
            book.setDirty();
            Tobia t = tobia(level, nest);
            if (t != null) {
                t.pointAt(Vec3.atCenterOf(nest), 100);
                t.announceSign(com.naufraghi.tobia.Pictos.turtleSoon(), 100, Tobia.POINT);
            }
        }
        if (!forced && today && time < SUNSET) {
            return;
        }
        boolean watched = false;
        for (ServerPlayer p : players) {
            watched |= p.position().distanceToSqr(Vec3.atCenterOf(nest)) < WATCHERS * WATCHERS;
        }
        if (watched) {
            start(level, book, nest, now);
        } else if (!today && time >= 1000 && time < 6000) {
            // nobody came all night: they hatched by themselves
            log("the nest at {} hatched alone", nest.toShortString());
            clearEggs(level, nest);
            book.turtleLaid = false;
            book.turtleWarned = false;
            book.turtleDay = day + Math.max(1, every);
            book.setDirty();
            Tobia t = tobia(level, nest);
            if (t != null) {
                t.announceSign(com.naufraghi.tobia.Pictos.turtleMissed(), 90, Tobia.SAD);
            }
        }
    }

    private static List<ServerPlayer> players(ServerLevel level) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && p.isAlive()) {
                list.add(p);
            }
        }
        return list;
    }

    private static @Nullable Tobia tobia(ServerLevel level, BlockPos nest) {
        Tobia t = Tobia.find(level);
        return t != null && t.position().distanceToSqr(Vec3.atCenterOf(nest)) < 96.0 * 96.0 ? t : null;
    }

    private static void tell(ServerLevel level, Vec3 at, double range, Component msg, boolean overlay) {
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(at) < range * range) {
                if (overlay) {
                    p.sendOverlayMessage(msg);
                } else {
                    p.sendSystemMessage(msg);
                }
            }
        }
    }

    /** "23 blocks to the north-east", as that player sees it. */
    private static Component where(ServerPlayer p, BlockPos nest) {
        double dx = nest.getX() + 0.5 - p.getX();
        double dz = nest.getZ() + 0.5 - p.getZ();
        int dir = Math.floorMod(Math.round((float) (Mth.atan2(dx, -dz) * Mth.RAD_TO_DEG) / 45.0F), 8);
        return Component.translatable("naufraghi.turtles.where", (int) Math.round(Math.sqrt(dx * dx + dz * dz)), Component.translatable("naufraghi.dir." + dir));
    }

    // ------------------------------------------------------------------ the nest

    private static boolean sand(ServerLevel level, BlockPos top) {
        return level.getBlockState(top.below()).is(BlockTags.SAND) && level.getBlockState(top).isAir() && level.canSeeSky(top);
    }

    private static int ground(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static boolean sea(ServerLevel level, int x, int z) {
        int s = level.getSeaLevel();
        return level.getFluidState(new BlockPos(x, s - 1, z)).is(FluidTags.WATER) && ground(level, x, z) <= s;
    }

    /** The way from this spot to the nearest sea: over gentle ground, far enough to be a journey. */
    public static @Nullable Nest wayToSea(ServerLevel level, BlockPos top, int min, int max) {
        Nest best = null;
        for (int dir = 0; dir < 16; dir++) {
            double a = dir * Math.PI / 8.0;
            double dx = Math.cos(a), dz = Math.sin(a);
            int last = top.getY();
            for (int d = 1; d <= max + 1; d++) {
                int x = Mth.floor(top.getX() + 0.5 + dx * d);
                int z = Mth.floor(top.getZ() + 0.5 + dz * d);
                if (!level.isLoaded(new BlockPos(x, top.getY(), z))) {
                    break;
                }
                if (sea(level, x, z)) {
                    int x3 = Mth.floor(top.getX() + 0.5 + dx * (d + 3));
                    int z3 = Mth.floor(top.getZ() + 0.5 + dz * (d + 3));
                    if (d >= min && d <= max && sea(level, x3, z3) && (best == null || d < best.crawl())) {
                        Vec3 shore = new Vec3(dx, 0.0, dz);
                        Vec3 water = new Vec3(top.getX() + 0.5 + dx * (d + 3), level.getSeaLevel() - 0.4, top.getZ() + 0.5 + dz * (d + 3));
                        best = new Nest(top, water, shore, d);
                    }
                    break;
                }
                int y = ground(level, x, z);
                if (Math.abs(y - last) > 1 || y > top.getY() + 1) {
                    // a ledge, a trunk: not that way
                    break;
                }
                last = y;
            }
        }
        return best;
    }

    /** A place for a nest near here: open sand a little above the water, a short crawl from the sea. */
    public static @Nullable Nest findNest(ServerLevel level, BlockPos around, RandomSource r, int min, int max) {
        int s = level.getSeaLevel();
        Nest best = null;
        for (int tries = 0; tries < 140; tries++) {
            double a = r.nextDouble() * Math.PI * 2.0;
            double d = min + r.nextDouble() * (max - min);
            int x = Mth.floor(around.getX() + 0.5 + Math.cos(a) * d);
            int z = Mth.floor(around.getZ() + 0.5 + Math.sin(a) * d);
            if (!level.isLoaded(new BlockPos(x, s, z))) {
                continue;
            }
            BlockPos top = new BlockPos(x, ground(level, x, z), z);
            if (top.getY() < s + 1 || top.getY() > s + 5 || !sand(level, top)) {
                continue;
            }
            if (!level.getEntitiesOfClass(Entity.class, new AABB(top).inflate(2.5), e -> !(e instanceof Player) && e.isPickable()).isEmpty()) {
                // not under the board, a structure, a raft
                continue;
            }
            Nest n = wayToSea(level, top, CRAWL_MIN, CRAWL_MAX);
            if (n != null && (best == null || Math.abs(n.crawl() - 13) < Math.abs(best.crawl() - 13))) {
                best = n;
                if (Math.abs(n.crawl() - 13) <= 1) {
                    break;
                }
            }
        }
        return best;
    }

    /** The turtle has been in the night: eggs in the sand, and the word goes round. */
    public static @Nullable BlockPos lay(ServerLevel level, QuestBook book, BlockPos around, int min, int max, boolean tellEverybody) {
        RandomSource r = level.getRandom();
        Nest nest = findNest(level, around, r, min, max);
        if (nest == null) {
            log("no place for a nest around {}", around.toShortString());
            return null;
        }
        List<ServerPlayer> players = players(level);
        // side by side along the beach, across the way to the sea
        int sx = (int) Math.round(-nest.shore().z), sz = (int) Math.round(nest.shore().x);
        if (sx == 0 && sz == 0) {
            sx = 1;
        }
        List<BlockPos> spots = new ArrayList<>();
        spots.add(nest.pos());
        for (BlockPos p : new BlockPos[] {nest.pos().offset(sx, 0, sz), nest.pos().offset(-sx, 0, -sz), nest.pos().offset(sz, 0, -sx)}) {
            if (sand(level, p)) {
                spots.add(p);
            }
        }
        int blocks = Math.min(spots.size(), players.size() >= 3 ? 3 : 2);
        for (int i = 0; i < blocks; i++) {
            level.setBlock(spots.get(i), Blocks.TURTLE_EGG.defaultBlockState().setValue(TurtleEggBlock.EGGS, 4), 3);
        }
        book.setTurtleNest(nest.pos());
        book.turtleLaid = true;
        book.turtleWarned = false;
        book.turtleDay = Days.day(level);
        book.setDirty();
        log("a nest of {} eggs at {}, {} blocks from the sea", blocks * 4, nest.pos().toShortString(), nest.crawl());
        if (tellEverybody) {
            for (ServerPlayer p : players) {
                if (p.blockPosition().closerThan(nest.pos(), 160.0)) {
                    p.sendSystemMessage(Component.translatable("naufraghi.turtles.nest", where(p, nest.pos())).withStyle(ChatFormatting.GREEN));
                }
            }
            Tobia t = tobia(level, nest.pos());
            if (t != null) {
                t.pointAt(Vec3.atCenterOf(nest.pos()), 120);
                t.announceSign(com.naufraghi.tobia.Pictos.turtleNest(), 120, Tobia.POINT);
            }
        }
        return nest.pos();
    }

    /** The eggs of a nest: the nest's own block and the ones beside it. */
    private static List<BlockPos> eggBlocks(ServerLevel level, BlockPos nest) {
        List<BlockPos> list = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos p = nest.offset(dx, dy, dz);
                    if (level.getBlockState(p).is(Blocks.TURTLE_EGG)) {
                        list.add(p);
                    }
                }
            }
        }
        return list;
    }

    private static int countEggs(ServerLevel level, BlockPos nest) {
        int n = 0;
        for (BlockPos p : eggBlocks(level, nest)) {
            n += level.getBlockState(p).getValue(TurtleEggBlock.EGGS);
        }
        return n;
    }

    private static void clearEggs(ServerLevel level, BlockPos nest) {
        for (BlockPos p : eggBlocks(level, nest)) {
            level.removeBlock(p, false);
        }
    }

    /** The eggs crack as the day goes by. */
    private static void crack(ServerLevel level, BlockPos nest, int hatch) {
        for (BlockPos p : eggBlocks(level, nest)) {
            BlockState s = level.getBlockState(p);
            if (s.getValue(TurtleEggBlock.HATCH) < hatch) {
                level.setBlock(p, s.setValue(TurtleEggBlock.HATCH, hatch), 2);
                level.playSound(null, p, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS, 0.9F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            }
        }
    }

    // ------------------------------------------------------------------ the evening

    /** For the command: a nest near the player that opens at once. */
    public static @Nullable BlockPos force(ServerLevel level, ServerPlayer player, boolean open) {
        QuestBook book = QuestBook.get(level.getServer());
        if (run != null) {
            return null;
        }
        BlockPos nest = book.turtleLaid ? book.turtleNest() : null;
        if (nest == null || !level.isLoaded(nest) || countEggs(level, nest) == 0) {
            nest = lay(level, book, player.blockPosition(), 4, 26, !open);
        }
        if (nest != null && open) {
            forced = true;
        }
        return nest;
    }

    public static String status(ServerLevel level) {
        QuestBook book = QuestBook.get(level.getServer());
        Run r = run;
        String now = r == null ? "nessuna schiusa" : "schiusa: nate " + r.born + ", in mare " + r.saved + ", perse " + r.lost + ", fuori " + r.out.size()
                + ", gabbiani scacciati " + r.scared;
        BlockPos nest = book.turtleNest();
        return "Tartarughe: " + now + "; " + (book.turtleLaid && nest != null ? "nido a " + nest.toShortString() + " con " + countEggs(level, nest) + " uova"
                : "prossimo nido il giorno " + book.turtleDay) + "; serate " + book.turtleNights + ", salvate in tutto " + book.turtlesSaved;
    }

    private static void start(ServerLevel level, QuestBook book, BlockPos nest, long now) {
        Nest way = wayToSea(level, nest, 1, 40);
        if (way == null) {
            // the sea has gone (somebody built a wall?): they hatch where they are and stay turtles of the island
            log("no way to the sea from {}", nest.toShortString());
            clearEggs(level, nest);
            book.turtleLaid = false;
            book.turtleDay = Days.day(level) + Math.max(1, level.getGameRules().get(ModRules.TURTLE_DAYS));
            book.setDirty();
            forced = false;
            return;
        }
        forced = false;
        run = new Run(way, now);
        crack(level, nest, 2);
        Vec3 at = Vec3.atCenterOf(nest);
        level.playSound(null, nest, SoundEvents.TURTLE_EGG_CRACK, SoundSource.NEUTRAL, 3.0F, 0.8F);
        for (ServerPlayer p : players(level)) {
            if (p.position().distanceToSqr(at) < 160.0 * 160.0) {
                p.sendSystemMessage(Component.translatable("naufraghi.turtles.start", where(p, nest)).withStyle(ChatFormatting.GOLD));
                p.sendOverlayMessage(Component.translatable("naufraghi.turtles.start_short").withStyle(ChatFormatting.GOLD));
            }
        }
        Tobia t = tobia(level, nest);
        if (t != null) {
            t.pointAt(at, 140);
            t.sign(com.naufraghi.tobia.Pictos.turtleNow(), 100, Tobia.POINT);
        }
        // the crabs have smelled them too
        RandomSource r = level.getRandom();
        int crabs = Math.min(3, 1 + players(level).size() / 2);
        Vec3 side = new Vec3(-way.shore().z, 0.0, way.shore().x);
        for (int i = 0; i < crabs; i++) {
            double along = way.crawl() * (0.35 + r.nextDouble() * 0.4);
            double off = (i % 2 == 0 ? 1.0 : -1.0) * (7.0 + r.nextDouble() * 3.0);
            int x = Mth.floor(at.x + way.shore().x * along + side.x * off);
            int z = Mth.floor(at.z + way.shore().z * along + side.z * off);
            BlockPos top = new BlockPos(x, ground(level, x, z), z);
            if (!level.getFluidState(top).isEmpty() || !level.getFluidState(top.below()).isEmpty()) {
                continue;
            }
            Crab crab = ModEntities.CRAB.create(level, EntitySpawnReason.EVENT);
            if (crab != null) {
                crab.snapTo(x + 0.5, top.getY(), z + 0.5, r.nextFloat() * 360.0F, 0.0F);
                if (level.noCollision(crab)) {
                    level.addFreshEntity(crab);
                }
            }
        }
        log("the nest at {} opens: {} eggs, {} blocks to the sea", nest.toShortString(), countEggs(level, nest), way.crawl());
    }

    private static void step(ServerLevel level, QuestBook book, Run run, long now) {
        RandomSource r = level.getRandom();
        for (Iterator<Hatchling> it = run.out.iterator(); it.hasNext();) {
            Hatchling h = it.next();
            if (h.hunter != null && (!h.hunter.isAlive() || !h.hunter.after(h))) {
                h.hunter = null;
            }
            if (h.isRemoved()) {
                if (!h.counted) {
                    h.counted = true;
                    run.lost++;
                }
                it.remove();
            }
        }
        boolean loaded = level.isLoaded(run.nest);
        int eggs = loaded ? countEggs(level, run.nest) : 0;
        if (eggs > 0 && now >= run.nextHatch) {
            run.nextHatch = now + HATCH_EVERY + r.nextInt(HATCH_SPREAD);
            hatchOne(level, run, r);
            eggs--;
        }
        if (now >= run.nextGull) {
            int watching = 0;
            for (ServerPlayer p : players(level)) {
                if (p.blockPosition().closerThan(run.nest, 48.0)) {
                    watching++;
                }
            }
            run.nextGull = now + Math.max(70, 170 - 25 * watching) + r.nextInt(50);
            sendGull(level, run, r, 1 + watching / 2);
        }
        if (eggs == 0 && run.out.isEmpty() || now - run.startedAt > LIMIT) {
            finish(level, book, run);
        }
    }

    private static void hatchOne(ServerLevel level, Run run, RandomSource r) {
        List<BlockPos> blocks = eggBlocks(level, run.nest);
        if (blocks.isEmpty()) {
            return;
        }
        BlockPos p = blocks.get(r.nextInt(blocks.size()));
        BlockState s = level.getBlockState(p);
        int eggs = s.getValue(TurtleEggBlock.EGGS);
        level.levelEvent(2001, p, Block.getId(s));
        level.playSound(null, p, SoundEvents.TURTLE_EGG_HATCH, SoundSource.BLOCKS, 1.2F, 0.9F + r.nextFloat() * 0.2F);
        if (eggs <= 1) {
            level.removeBlock(p, false);
        } else {
            level.setBlock(p, s.setValue(TurtleEggBlock.EGGS, eggs - 1), 2);
        }
        Hatchling h = ModEntities.HATCHLING.create(level, EntitySpawnReason.EVENT);
        if (h == null) {
            return;
        }
        float yaw = (float) (Mth.atan2(run.shore.z, run.shore.x) * Mth.RAD_TO_DEG) - 90.0F;
        // out of the sand on the side of the sea
        h.snapTo(p.getX() + 0.5 + run.shore.x * 0.72 + (r.nextDouble() - 0.5) * 0.3, p.getY() + 0.05, p.getZ() + 0.5 + run.shore.z * 0.72 + (r.nextDouble() - 0.5) * 0.3,
                yaw + (r.nextFloat() - 0.5F) * 50.0F, 0.0F);
        h.setHomePos(run.nest);
        // each one its own way down the beach
        Vec3 side = new Vec3(-run.shore.z, 0.0, run.shore.x);
        h.setSea(run.sea.add(side.scale((r.nextDouble() - 0.5) * 7.0)), Vec3.atCenterOf(run.nest));
        h.setDeltaMovement(run.shore.x * 0.08, 0.22, run.shore.z * 0.08);
        level.addFreshEntity(h);
        run.out.add(h);
        run.born++;
        log("one hatches ({} born, {} eggs left)", run.born, countEggs(level, run.nest));
    }

    /** A gull goes for the little one nobody is looking after. */
    private static void sendGull(ServerLevel level, Run run, RandomSource r, int most) {
        int hunting = 0;
        for (Hatchling h : run.out) {
            if (h.hunter != null) {
                hunting++;
            }
        }
        if (hunting >= most) {
            return;
        }
        Hatchling prey = null;
        double alone = -1.0;
        for (Hatchling h : run.out) {
            if (!h.onLand() || h.hunter != null || h.tickCount < 40) {
                continue;
            }
            Player near = level.getNearestPlayer(h.getX(), h.getY(), h.getZ(), 64.0, e -> !e.isSpectator());
            double d = near == null ? 64.0 : near.distanceTo(h);
            if (d > alone) {
                alone = d;
                prey = h;
            }
        }
        if (prey == null) {
            return;
        }
        AABB sky = new AABB(run.nest).inflate(72.0, 48.0, 72.0);
        List<Seagull> gulls = level.getEntitiesOfClass(Seagull.class, sky, Entity::isAlive);
        Seagull gull = null;
        for (Seagull g : gulls) {
            if (!g.busy() && g.distanceToSqr(prey) < 60.0 * 60.0 && (gull == null || g.distanceToSqr(prey) < gull.distanceToSqr(prey))) {
                gull = g;
            }
        }
        if (gull == null && gulls.size() < 6) {
            // one more comes in from the sea
            Vec3 side = new Vec3(-run.shore.z, 0.0, run.shore.x);
            Vec3 at = run.sea.add(run.shore.scale(20.0)).add(side.scale((r.nextDouble() - 0.5) * 30.0));
            Seagull g = ModEntities.SEAGULL.create(level, EntitySpawnReason.EVENT);
            if (g != null) {
                g.snapTo(at.x, level.getSeaLevel() + 14.0, at.z, r.nextFloat() * 360.0F, 0.0F);
                level.addFreshEntity(g);
                gull = g;
            }
        }
        if (gull != null && gull.hunt(prey)) {
            log("a gull goes for one ({} blocks from anybody)", String.format(java.util.Locale.ROOT, "%.1f", alone));
        }
    }

    // ------------------------------------------------------------------ what becomes of them

    private static @Nullable Run of(Hatchling h) {
        Run r = run;
        return r != null && r.out.contains(h) && !h.counted ? r : null;
    }

    private static Component score(Run r, ServerLevel level) {
        return Component.translatable("naufraghi.turtles.score", r.saved, r.born + (level.isLoaded(r.nest) ? countEggs(level, r.nest) : 0));
    }

    /** It is in the sea. */
    public static void saved(ServerLevel level, Hatchling h) {
        Run r = of(h);
        if (r == null) {
            return;
        }
        h.counted = true;
        r.saved++;
        level.playSound(null, h.getX(), h.getY(), h.getZ(), ModSounds.QUEST_TICK, SoundSource.NEUTRAL, 1.0F, 1.25F + level.getRandom().nextFloat() * 0.3F);
        level.sendParticles(ParticleTypes.SPLASH, h.getX(), level.getSeaLevel() + 0.1, h.getZ(), 12, 0.2, 0.05, 0.2, 0.1);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, h.getX(), level.getSeaLevel() + 0.4, h.getZ(), 5, 0.25, 0.2, 0.25, 0.0);
        tell(level, h.position(), 64.0, score(r, level).copy().withStyle(ChatFormatting.AQUA), true);
        log("one is in the sea ({} of {}) {} s after hatching", r.saved, r.born, String.format(java.util.Locale.ROOT, "%.1f", h.tickCount / 20.0));
        if (!r.cheered) {
            r.cheered = true;
            Tobia t = tobia(level, r.nest);
            if (t != null) {
                t.sign(com.naufraghi.tobia.Pictos.turtleGo(), 60, Tobia.WAVE);
            }
        }
    }

    /** Something killed it on the sand. */
    public static void died(ServerLevel level, Hatchling h, DamageSource source) {
        Run r = of(h);
        if (r == null) {
            return;
        }
        h.counted = true;
        r.lost++;
        Entity by = source.getEntity();
        Component msg = by instanceof Crab ? Component.translatable("naufraghi.turtles.lost_crab")
                : by instanceof Player p ? Component.translatable("naufraghi.turtles.lost_player", p.getDisplayName())
                : by != null ? Component.translatable("naufraghi.turtles.lost_mob", by.getDisplayName())
                : Component.translatable("naufraghi.turtles.lost");
        tell(level, h.position(), 64.0, msg.copy().withStyle(ChatFormatting.RED), true);
        log("one dies ({})", by == null ? source.getMsgId() : by.getType().toShortString());
    }

    /** A gull has it in its claws: there is still time. */
    public static void snatched(ServerLevel level, Hatchling h, Seagull gull) {
        Run r = run;
        tell(level, h.position(), 64.0, Component.translatable("naufraghi.turtles.snatched").withStyle(ChatFormatting.YELLOW), true);
        log("a gull has one");
        if (r != null && !r.cursed) {
            r.cursed = true;
            Tobia t = tobia(level, r.nest);
            if (t != null) {
                t.sign(com.naufraghi.tobia.Pictos.turtleGull(), 60, Tobia.ANGRY);
            }
        }
    }

    /** The gull is gone with it. */
    public static void taken(ServerLevel level, Hatchling h, Seagull gull) {
        Run r = of(h);
        if (r == null) {
            return;
        }
        h.counted = true;
        r.lost++;
        tell(level, Vec3.atCenterOf(r.nest), 96.0, Component.translatable("naufraghi.turtles.lost_gull").withStyle(ChatFormatting.RED), true);
        log("a gull is away with one");
    }

    /** Somebody hit the gull and it let go. */
    public static void dropped(ServerLevel level, Seagull gull, @Nullable Entity by) {
        tell(level, gull.position(), 64.0, Component.translatable("naufraghi.turtles.dropped").withStyle(ChatFormatting.GREEN), true);
        log("a gull drops one");
    }

    /** A gull gave up: somebody was standing by. */
    public static void scared(ServerLevel level, Seagull gull, Player guard) {
        Run r = run;
        if (r != null) {
            r.scared++;
        }
        log("a gull gives up ({} was there)", guard.getGameProfile().name());
    }

    private static void finish(ServerLevel level, QuestBook book, Run r) {
        run = null;
        int total = r.born;
        for (Hatchling h : r.out) {
            // (the time ran out)
            h.discard();
        }
        if (level.isLoaded(r.nest)) {
            clearEggs(level, r.nest);
        }
        int every = level.getGameRules().get(ModRules.TURTLE_DAYS);
        book.turtleLaid = false;
        book.turtleWarned = false;
        book.turtleDay = Days.day(level) + Math.max(1, every);
        book.turtleNights++;
        book.turtlesSaved += r.saved;
        book.setDirty();
        boolean all = total >= 4 && r.saved == total;
        boolean most = total > 0 && r.saved * 4 >= total * 3;
        String grade = r.saved == 0 ? "none" : all ? "all" : most ? "most" : "some";
        log("the evening is over: {} of {} in the sea, {} lost, {} gulls scared off ({})", r.saved, total, r.lost, r.scared, grade);
        Component msg = Component.translatable("naufraghi.turtles.result." + grade, r.saved, total)
                .withStyle(r.saved == 0 ? ChatFormatting.GRAY : most ? ChatFormatting.GOLD : ChatFormatting.AQUA);
        level.getServer().getPlayerList().broadcastSystemMessage(msg, false);
        Vec3 at = Vec3.atCenterOf(r.nest);
        List<ItemStack> rewards = new ArrayList<>();
        if (r.saved > 0) {
            rewards.add(new ItemStack(Items.TURTLE_SCUTE, (r.saved + 1) / 2));
            level.playSound(null, r.nest, ModSounds.QUEST_DONE, SoundSource.NEUTRAL, 1.2F, 1.0F);
        }
        if (most) {
            rewards.add(new ItemStack(ModItems.PEARL));
            if ((book.trophies & Quests.TROPHY_TURTLE) == 0) {
                book.trophies |= Quests.TROPHY_TURTLE;
                book.setDirty();
                Quests.sync(level.getServer());
            }
        }
        if (all) {
            // not one lost: a shell the board still lacks, from Tobia's own stash
            RandomSource rnd = level.getRandom();
            List<ShellKind> missing = new ArrayList<>();
            for (ShellKind k : ShellKind.ALL) {
                if (!book.has(k) && k != ShellKind.STORM && k != ShellKind.GHOST && k != ShellKind.GOLDEN) {
                    missing.add(k);
                }
            }
            rewards.add(missing.isEmpty() ? new ItemStack(ModItems.PEARL) : new ItemStack(missing.get(rnd.nextInt(missing.size())).item()));
        }
        Tobia t = tobia(level, r.nest);
        ServerPlayer to = null;
        for (ServerPlayer p : players(level)) {
            if (p.position().distanceToSqr(at) < 96.0 * 96.0 && (to == null || p.position().distanceToSqr(at) < to.position().distanceToSqr(at))) {
                to = p;
            }
        }
        if (!rewards.isEmpty()) {
            Quests.give(level, book, rewards, t, to, at);
        }
        if (t != null) {
            if (to != null) {
                t.listenTo(to);
            }
            if (r.saved > 0) {
                t.cheer(60);
            }
            t.sign(com.naufraghi.tobia.Pictos.turtleResult(r.saved, total), 100, r.saved == 0 ? Tobia.SAD : Tobia.NOD);
        }
    }
}
