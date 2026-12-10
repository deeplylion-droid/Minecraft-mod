package com.naufraghi.server;

import com.naufraghi.ModDamage;
import com.naufraghi.ModSounds;
import com.naufraghi.block.HangingCoconutBlock;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.entity.Debris;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.entity.Parasol;
import com.naufraghi.entity.Raft;
import com.naufraghi.entity.Tobia;
import com.naufraghi.item.ModItems;
import com.naufraghi.net.Net;
import com.naufraghi.quest.QuestBook;
import com.naufraghi.raft.Sea;
import com.naufraghi.shell.Tide;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The tropical storm. Tobia smells it in the morning; after noon the sky comes down for five
 * minutes: rain, thunder, and gusts that push whoever stands in the open (each client moves its own
 * player, see StormFx), blow away hats, parasols and whatever lies on the ground, shake the coconuts
 * off the palms, carry rafts without an anchor out to sea and throw things at who does not take
 * cover. The morning after the beach is full of shells and wreckage.
 */
public final class Storm {
    private Storm() {
    }

    /** Time of day of Tobia's warning, of the first rain, and how long it lasts. */
    public static final int WARN_AT = 3500;
    public static final int START_AT = 6500;
    public static final int LENGTH = 6000;
    /** Ticks to grow to full strength (and to die down at the end). */
    public static final int RAMP = 500;
    /** The wind between two gusts, compared with a gust. */
    public static final float LULL = 0.3F;
    /** Strength sent to the clients for the warning (a far rumble, nothing else). */
    public static final float WARNING = -1.0F;

    private static @Nullable MinecraftServer owner;
    private static long startedAt = -1;
    private static long endsAt;
    private static long warnedDay = -1;
    private static long gustUntil;
    private static long nextGust;
    private static long nextBolt;
    private static long nextShout;
    private static float strength;

    private static void log(String what, Object... args) {
        if (com.naufraghi.entity.Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[storm] " + what, args);
        }
    }

    private static void reset() {
        startedAt = -1;
        endsAt = 0;
        warnedDay = -1;
        gustUntil = 0;
        nextGust = 0;
        nextBolt = 0;
        nextShout = 0;
        strength = 0.0F;
    }

    private static boolean mine(ServerLevel level) {
        return level.getServer() == owner && level.dimension() == Level.OVERWORLD;
    }

    public static boolean raging(ServerLevel level) {
        return mine(level) && startedAt >= 0;
    }

    /** 0 no storm, 1 the worst of it. */
    public static float strength(ServerLevel level) {
        return raging(level) ? strength : 0.0F;
    }

    public static boolean gusting(ServerLevel level) {
        return raging(level) && level.getGameTime() < gustUntil;
    }

    /** How hard the wind blows right now (gusts and lulls), 0-1. */
    public static float blow(ServerLevel level) {
        return strength(level) * (level.getGameTime() < gustUntil ? 1.0F : LULL);
    }

    public static long left(ServerLevel level) {
        return raging(level) ? endsAt - level.getGameTime() : 0;
    }

    public static void tick(ServerLevel level) {
        MinecraftServer server = level.getServer();
        if (owner != server) {
            // another world in the same game (single player): nothing of the old one counts
            owner = server;
            reset();
        }
        long now = level.getGameTime();
        QuestBook book = QuestBook.get(server);
        if (startedAt < 0) {
            if (now % 20 == 3 && !level.players().isEmpty()) {
                schedule(level, book);
            }
            return;
        }
        long left = endsAt - now;
        if (left <= 0) {
            stop(level, true);
            return;
        }
        long age = now - startedAt;
        strength = Mth.clamp(Math.min(age, left) / (float) RAMP, 0.0F, 1.0F);
        RandomSource r = level.getRandom();
        if (now % 100 == 0 && (!level.isRaining() || !level.isThundering())) {
            // somebody slept, or used /weather: the storm is not over
            server.setWeatherParameters(0, (int) left + 200, true, true);
        }
        if (now >= nextGust && strength > 0.3F && left > 80) {
            gustUntil = now + 50 + r.nextInt(50);
            nextGust = gustUntil + 60 + r.nextInt(140);
            log("gust for {} ticks, strength {}", gustUntil - now, strength);
            gust(level, r);
            send(level);
        } else if (now % 10 == 0 || now == gustUntil) {
            send(level);
        }
        boolean gust = now < gustUntil;
        Vec3 wind = Sea.get(level).wind();
        float blow = strength * (gust ? 1.0F : LULL);
        if (now % 2 == 0) {
            blowItems(level, wind, blow);
        }
        if (gust && now % 40 == 11) {
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator() || !p.isAlive()) {
                    continue;
                }
                coconuts(level, p, r);
                if (!p.isCreative() && exposed(level, p) && !p.isCrouching() && !p.isPassenger() && r.nextInt(4) == 0) {
                    // something the wind has picked up
                    if (p.hurtServer(level, level.damageSources().source(ModDamage.STORM), 1.0F)) {
                        log("hit {}", p.getGameProfile().name());
                        p.sendSystemMessage(Component.translatable("naufraghi.storm.shelter").withStyle(ChatFormatting.RED), true);
                    }
                }
            }
        }
        if (now >= nextBolt) {
            nextBolt = now + 50 + r.nextInt(170);
            bolt(level, r);
        }
        if (now >= nextShout) {
            nextShout = now + 500 + r.nextInt(400);
            Tobia t = Tobia.find(level);
            if (t != null && !t.speaking() && age > 200) {
                t.sign(com.naufraghi.tobia.Pictos.stormShout(r.nextInt(SHOUTS)), 70, Tobia.ANGRY);
            }
        }
    }

    public static final int SHOUTS = 5;

    // ------------------------------------------------------------------ the calendar

    private static void schedule(ServerLevel level, QuestBook book) {
        int every = level.getGameRules().get(ModRules.STORM_DAYS);
        if (every <= 0) {
            return;
        }
        long day = Days.day(level);
        long time = level.getOverworldClockTime() % 24000L;
        if (book.stormDay <= 0 || book.stormDay < day || book.stormDay == day && time >= START_AT + 3000) {
            // never drawn, or it passed while nobody was here (or the time was skipped)
            book.stormDay = draw(level, day, every);
            book.setDirty();
            return;
        }
        if (book.stormDay != day) {
            return;
        }
        if (time >= WARN_AT && time < START_AT && warnedDay != day) {
            warnedDay = day;
            warn(level);
        } else if (time >= START_AT) {
            start(level, LENGTH);
        }
    }

    private static long draw(ServerLevel level, long day, int every) {
        return day + Math.max(2, every - 1 + level.getRandom().nextInt(3));
    }

    /** The far rumble and Tobia's nose: the storm comes this afternoon. */
    public static void warn(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.translatable("naufraghi.storm.warning").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            if (ServerPlayNetworking.canSend(p, Net.Storm.TYPE)) {
                ServerPlayNetworking.send(p, new Net.Storm(WARNING, Sea.get(level).windAngle(), false));
            }
        }
        Tobia t = Tobia.find(level);
        if (t != null) {
            t.announceSign(com.naufraghi.tobia.Pictos.stormWarn(), 110, Tobia.POINT);
        }
    }

    public static void start(ServerLevel level, int length) {
        MinecraftServer server = level.getServer();
        if (owner != server) {
            owner = server;
            reset();
        }
        long now = level.getGameTime();
        QuestBook book = QuestBook.get(server);
        long day = Days.day(level);
        startedAt = now;
        endsAt = now + Math.max(length, 2 * RAMP + 200);
        gustUntil = 0;
        nextGust = now + 160;
        nextBolt = now + 60;
        nextShout = now + 260;
        strength = 0.0F;
        int every = level.getGameRules().get(ModRules.STORM_DAYS);
        book.stormDay = every > 0 ? draw(level, day, every) : 0;
        book.stormWash = day + 1;
        book.setDirty();
        server.setWeatherParameters(0, (int) (endsAt - now) + 200, true, true);
        log("start, {} ticks, next on day {}", endsAt - now, book.stormDay);
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.translatable("naufraghi.storm.start").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        }
        Tobia t = Tobia.find(level);
        if (t != null) {
            t.announceSign(com.naufraghi.tobia.Pictos.stormStart(), 90, Tobia.ANGRY);
        }
        send(level);
    }

    /** The end: by itself (the sky clears, Tobia breathes again) or cut short. */
    public static void stop(ServerLevel level, boolean clear) {
        if (!raging(level)) {
            return;
        }
        startedAt = -1;
        strength = 0.0F;
        gustUntil = 0;
        log("end");
        send(level);
        if (clear) {
            level.getServer().setWeatherParameters(8000 + level.getRandom().nextInt(8000), 0, false, false);
        }
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(Component.translatable("naufraghi.storm.end").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        Tobia t = Tobia.find(level);
        if (t != null) {
            t.announceSign(com.naufraghi.tobia.Pictos.stormEnd(), 80, Tobia.TALK);
        }
    }

    private static void send(ServerLevel level) {
        Net.Storm packet = new Net.Storm(strength, Sea.get(level).windAngle(), level.getGameTime() < gustUntil);
        for (ServerPlayer p : level.players()) {
            if (ServerPlayNetworking.canSend(p, Net.Storm.TYPE)) {
                ServerPlayNetworking.send(p, packet);
            }
        }
    }

    // ------------------------------------------------------------------ what the wind does

    /** Under the open sky (a roof, a cave, the leaves of a palm are shelter). */
    public static boolean exposed(ServerLevel level, net.minecraft.world.entity.Entity e) {
        return level.canSeeSky(BlockPos.containing(e.getX(), e.getY() + e.getBbHeight() * 0.9, e.getZ()));
    }

    /** A gust begins: hats and parasols fly. */
    private static void gust(ServerLevel level, RandomSource r) {
        Vec3 wind = Sea.get(level).wind();
        List<Parasol> seen = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !p.isAlive()) {
                continue;
            }
            ItemStack hat = p.getItemBySlot(EquipmentSlot.HEAD);
            if (hat.is(ModItems.STRAW_HAT) && exposed(level, p) && !p.isCrouching() && !p.isCreative() && strength > 0.6F && r.nextInt(4) == 0) {
                p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                fling(level, hat.copy(), p.getX(), p.getY() + p.getBbHeight() + 0.1, p.getZ(), wind, r, 0.55, 0.38);
                level.playSound(null, p.getX(), p.getY() + p.getBbHeight(), p.getZ(), ModSounds.STRUCTURE_BLOWN,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.3F);
                p.sendSystemMessage(Component.translatable("naufraghi.storm.hat").withStyle(ChatFormatting.YELLOW), true);
                log("hat of {}", p.getGameProfile().name());
            }
            for (Parasol parasol : level.getEntitiesOfClass(Parasol.class, p.getBoundingBox().inflate(40.0, 16.0, 40.0))) {
                if (!seen.contains(parasol)) {
                    seen.add(parasol);
                }
            }
        }
        for (Parasol parasol : seen) {
            if (parasol.isAlive() && strength > 0.6F && exposed(level, parasol) && r.nextInt(3) == 0) {
                fling(level, parasol.item(), parasol.getX(), parasol.getY() + 1.6, parasol.getZ(), wind, r, 0.7, 0.5);
                level.playSound(null, parasol.getX(), parasol.getY(), parasol.getZ(), ModSounds.STRUCTURE_BLOWN,
                        net.minecraft.sounds.SoundSource.BLOCKS, 1.2F, 1.0F);
                parasol.discard();
                log("parasol blown away");
            }
        }
    }

    private static void fling(ServerLevel level, ItemStack stack, double x, double y, double z, Vec3 wind, RandomSource r, double along, double up) {
        ItemEntity item = new ItemEntity(level, x, y, z, stack);
        item.setDeltaMovement(wind.x * along + (r.nextDouble() - 0.5) * 0.12, up, wind.z * along + (r.nextDouble() - 0.5) * 0.12);
        item.setPickUpDelay(30);
        level.addFreshEntity(item);
    }

    /** Whatever lies on the ground under the open sky slides away with the wind. */
    private static void blowItems(ServerLevel level, Vec3 wind, float blow) {
        if (blow < 0.25F) {
            return;
        }
        List<ItemEntity> done = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(32.0, 12.0, 32.0))) {
                if (done.contains(item) || item.isInWater() || !exposed(level, item)) {
                    continue;
                }
                done.add(item);
                double k = 0.05 * blow;
                item.push(wind.x * k, item.onGround() && blow > 0.8F && level.getRandom().nextInt(12) == 0 ? 0.18 : 0.0, wind.z * k);
            }
        }
    }

    /** The palms near a player let go of a coconut. */
    private static void coconuts(ServerLevel level, ServerPlayer p, RandomSource r) {
        if (r.nextInt(5) < 2) {
            return;
        }
        BlockPos base = p.blockPosition();
        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                for (int dy = 1; dy <= 14; dy++) {
                    m.set(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
                    if (level.getBlockState(m).is(ModBlocks.HANGING_COCONUT)) {
                        found.add(m.immutable());
                    }
                }
            }
        }
        if (!found.isEmpty()) {
            BlockPos pos = found.get(r.nextInt(found.size()));
            BlockState state = level.getBlockState(pos);
            HangingCoconutBlock.drop(level, pos, state);
            log("coconut at {}", pos.toShortString());
        }
    }

    /** Lightning that only shows (the storm does not burn the camp down). */
    private static void bolt(ServerLevel level, RandomSource r) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            return;
        }
        ServerPlayer p = players.get(r.nextInt(players.size()));
        float a = r.nextFloat() * Mth.TWO_PI;
        double dist = 26.0 + r.nextDouble() * 50.0;
        int x = Mth.floor(p.getX() + Mth.cos(a) * dist);
        int z = Mth.floor(p.getZ() + Mth.sin(a) * dist);
        BlockPos column = new BlockPos(x, level.getSeaLevel(), z);
        if (!level.isLoaded(column)) {
            return;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (bolt != null) {
            bolt.snapTo(x + 0.5, y, z + 0.5);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
    }

    // ------------------------------------------------------------------ the morning after

    /** Called by the tide the morning after: more shells (and the storm shell), and wreckage in the shallows. */
    public static void morning(ServerLevel level, QuestBook book, ServerPlayer p, boolean first) {
        RandomSource r = level.getRandom();
        Tide.wash(level, book, p, 14, 5, true);
        int left = 3 + r.nextInt(3);
        for (int tries = 0; tries < 60 && left > 0; tries++) {
            Tide.Spot s = Tide.spot(level, p.blockPosition(), r, 6, 34);
            if (s == null || s.depth() < 1 || s.depth() > 3) {
                continue;
            }
            double x = s.pos().getX() + 0.5;
            double z = s.pos().getZ() + 0.5;
            BlockPos top = BlockPos.containing(x, level.getSeaLevel() - 1, z);
            if (!level.getFluidState(top).is(FluidTags.WATER) || !level.getBlockState(top.above()).isAir()) {
                continue;
            }
            double surface = Raft.surface(level, x, level.getSeaLevel(), z);
            if (Double.isNaN(surface) || !level.getEntitiesOfClass(Debris.class, new net.minecraft.world.phys.AABB(top).inflate(2.0)).isEmpty()) {
                continue;
            }
            Debris d = new Debris(ModEntities.DEBRIS, level);
            d.setKind(Debris.Kind.random(r));
            d.setPos(x, surface - 0.12, z);
            d.setYRot(r.nextFloat() * 360.0F);
            level.addFreshEntity(d);
            log("wreckage at {}", top.toShortString());
            left--;
        }
        p.sendSystemMessage(Component.translatable("naufraghi.storm.morning").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        if (first) {
            Tobia t = Tobia.find(level);
            if (t != null) {
                t.announceSign(com.naufraghi.tobia.Pictos.stormMorning(), 90, Tobia.POINT);
            }
        }
    }
}
