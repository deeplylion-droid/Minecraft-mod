package com.naufraghi.quest;

import com.naufraghi.ModSounds;
import com.naufraghi.entity.Anaconda;
import com.naufraghi.entity.Raft;
import com.naufraghi.entity.Sail;
import com.naufraghi.entity.Shark;
import com.naufraghi.entity.SignalPyre;
import com.naufraghi.entity.Tobia;
import com.naufraghi.item.ModItems;
import com.naufraghi.net.Net;
import com.naufraghi.quest.Chapters.Chapter;
import com.naufraghi.quest.Chapters.Daily;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tobia's missions, shared by the whole group: deliveries (right click on him or on the board with
 * the thing he wants, or with a shell), goals he sees by himself (things built near the board, the
 * raft, the pyre), rewards, the request of the day. Everything goes through here.
 */
public final class Quests {
    private Quests() {
    }

    /** Tobia comes out of the trees this long after the first player (ticks). */
    public static final int ARRIVE_AFTER = 20 * 60;
    /** A completed chapter stays stamped on the board this long before the next one. */
    public static final int ADVANCE_AFTER = 20 * 8;
    /** Things count as "at the camp" within this many blocks of the board. */
    public static final double CAMP_RADIUS = 24.0;

    public static final int TROPHY_SHARK = 1;
    public static final int TROPHY_ANACONDA = 2;
    public static final int TROPHY_PEARL = 4;
    public static final int TROPHY_COLLECTION = 8;
    public static final int TROPHY_RESCUE = 16;
    /** Thrown into the sky by the whale. */
    public static final int TROPHY_WHALE = 32;
    /** Most of a nest of turtles seen safely to the sea. */
    public static final int TROPHY_TURTLE = 64;
    public static final int TROPHIES = 7;
    /** What lies on the board's shelf for each trophy bit. */
    public static Item trophyItem(int index) {
        return switch (index) {
            case 0 -> ModItems.SHARK_TOOTH;
            case 1 -> ModItems.ANACONDA_SKIN;
            case 2 -> ModItems.PEARL;
            case 3 -> ModItems.SHELL_CROWN;
            case 5 -> ModItems.AMBERGRIS;
            case 6 -> Items.TURTLE_EGG;
            default -> Items.SPYGLASS;
        };
    }

    // ------------------------------------------------------------------ tick

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level.players().isEmpty()) {
            return;
        }
        Chapters.init();
        QuestBook book = QuestBook.get(server);
        long now = level.getGameTime();
        if (book.firstSeen < 0 || book.firstSeen > now) {
            book.firstSeen = now;
            book.setDirty();
        }
        if (book.completedAt > now) {
            book.completedAt = now; // (the world's clock was set back)
        }
        if (!level.getGameRules().get(ModRules.TOBIA)) {
            return;
        }
        if (now % 40 == 3) {
            Tobia.ensure(level, book, now);
        }
        if (book.completedAt >= 0 && now - book.completedAt >= ADVANCE_AFTER) {
            advance(level, book);
        }
        if (now % 20 == 11 && book.completedAt < 0 && book.arrived) {
            checkState(level, book);
        }
        long day = Days.day(level);
        long time = level.getOverworldClockTime() % 24000L;
        if (book.arrived && book.camp() != null && book.dailyDay != day && time >= 300 && time < 11000) {
            newDaily(level, book, day);
        }
    }

    // ------------------------------------------------------------------ goals Tobia sees by himself

    private static void checkState(ServerLevel level, QuestBook book) {
        Chapter c = Chapters.current(book);
        if (c == null) {
            return;
        }
        int progress;
        switch (c.goal()) {
            case Chapters.Pin pin -> progress = book.shellCount();
            case Chapters.Built built -> progress = built(level, book, built.types());
            case Chapters.RaftSail sail -> progress = raftWithSail(level) ? 1 : 0;
            case Chapters.PyreReady pyre -> progress = pyreReady(level, book) ? 1 : 0;
            case Chapters.Rescue rescue -> progress = book.rescued || com.naufraghi.wreck.WreckData.get(level.getServer()).placed ? 1 : 0;
            case Chapters.EscapeStep e -> progress = com.naufraghi.escape.Escape.progress(level, e.step());
            case Chapters.WreckStep w -> {
                com.naufraghi.wreck.WreckData d = com.naufraghi.wreck.WreckData.get(level.getServer());
                progress = switch (w.step()) {
                    case 0 -> d.boarded ? 1 : 0;
                    case 1 -> d.cabinOpen ? 1 : 0;
                    case 2 -> d.patchedCount();
                    default -> d.drained;
                };
            }
            default -> {
                return;
            }
        }
        progress = Math.min(progress, c.count());
        if (progress != book.progress) {
            boolean more = progress > book.progress;
            book.progress = progress;
            book.setDirty();
            if (progress >= c.count()) {
                complete(level, book, null);
            } else {
                if (more) {
                    Tobia t = Tobia.find(level);
                    if (t != null) {
                        t.sign(com.naufraghi.tobia.Pictos.progress(progress, c.count()), 60, Tobia.NOD);
                    }
                }
                sync(level.getServer());
            }
        }
    }

    private static int built(ServerLevel level, QuestBook book, List<EntityType<?>> types) {
        BlockPos camp = book.camp();
        if (camp == null) {
            return 0;
        }
        AABB box = new AABB(camp).inflate(CAMP_RADIUS, 12.0, CAMP_RADIUS);
        Map<EntityType<?>, Integer> wanted = new HashMap<>();
        for (EntityType<?> t : types) {
            wanted.merge(t, 1, Integer::sum);
        }
        int done = 0;
        for (Map.Entry<EntityType<?>, Integer> e : wanted.entrySet()) {
            int found = level.getEntities(e.getKey(), box, Entity::isAlive).size();
            done += Math.min(found, e.getValue());
        }
        return done;
    }

    private static boolean raftWithSail(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            for (Sail sail : level.getEntitiesOfClass(Sail.class, p.getBoundingBox().inflate(48.0, 16.0, 48.0))) {
                Raft raft = sail.raft();
                if (raft != null && raft.tiles().size() >= 4) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean pyreReady(ServerLevel level, QuestBook book) {
        for (ServerPlayer p : level.players()) {
            for (SignalPyre pyre : level.getEntitiesOfClass(SignalPyre.class, p.getBoundingBox().inflate(64.0, 24.0, 64.0))) {
                if (pyre.stage() >= 2) {
                    return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ deliveries

    /**
     * A player right-clicked Tobia or the board holding {@code stack}. True if it was something for the
     * missions (a shell, something he asked for).
     */
    public static boolean interact(ServerPlayer player, ItemStack stack, @Nullable Tobia tobia, Vec3 where) {
        ServerLevel level = player.level();
        QuestBook book = QuestBook.get(level.getServer());
        Chapters.init();
        if (tobia == null) {
            tobia = Tobia.find(level);
            if (tobia != null && tobia.position().distanceToSqr(where) > 40.0 * 40.0) {
                tobia = null;
            }
        }
        ShellKind kind = ShellKind.of(stack);
        if (kind != null) {
            pin(level, book, player, stack, kind, tobia, where);
            return true;
        }
        if (stack.is(ModItems.AMBERGRIS)) {
            ambergris(level, book, player, stack, tobia, where);
            return true;
        }
        Chapter c = Chapters.current(book);
        if (c != null && book.completedAt < 0 && c.accepts(stack)) {
            int take = Math.min(c.count() - book.progress, stack.getCount());
            if (take > 0) {
                stack.shrink(take);
                book.progress += take;
                book.setDirty();
                delivered(level, player, tobia, where, book.progress, c.count(), c.icon());
                if (book.progress >= c.count()) {
                    if (c.id().equals("pearls")) {
                        book.trophies |= TROPHY_PEARL;
                    }
                    complete(level, book, player);
                } else {
                    sync(level.getServer());
                }
                return true;
            }
        }
        Daily d = Chapters.daily(book);
        if (d != null && !book.dailyDone && d.accepts(stack)) {
            int take = Math.min(d.count() - book.dailyProgress, stack.getCount());
            if (take > 0) {
                stack.shrink(take);
                book.dailyProgress += take;
                book.setDirty();
                delivered(level, player, tobia, where, book.dailyProgress, d.count(), d.icon());
                if (book.dailyProgress >= d.count()) {
                    completeDaily(level, book, player, tobia, where);
                }
                sync(level.getServer());
                return true;
            }
        }
        return false;
    }

    private static void delivered(ServerLevel level, ServerPlayer player, @Nullable Tobia tobia, Vec3 where, int progress, int count, @Nullable Item icon) {
        level.playSound(null, where.x, where.y, where.z, ModSounds.QUEST_TICK, SoundSource.PLAYERS, 0.9F, 0.9F + 0.5F * progress / Math.max(1, count));
        player.sendOverlayMessage(Component.translatable("naufraghi.quest.delivered", progress, count).withStyle(ChatFormatting.GOLD));
        if (tobia != null && progress < count) {
            tobia.listenTo(player);
            tobia.sign(com.naufraghi.tobia.Pictos.more(icon, count - progress), 50, Tobia.NOD);
        }
    }

    // ------------------------------------------------------------------ the collection

    private static void pin(ServerLevel level, QuestBook book, ServerPlayer player, ItemStack stack, ShellKind kind, @Nullable Tobia tobia, Vec3 where) {
        if (book.has(kind)) {
            player.sendOverlayMessage(Component.translatable("naufraghi.shell.already", stack.getHoverName()));
            if (tobia != null) {
                tobia.listenTo(player);
                tobia.sign(com.naufraghi.tobia.Pictos.shellAlready(kind), 60, Tobia.TALK);
            }
            return;
        }
        Component name = stack.getHoverName().copy().withStyle(kind.tier.rarity.color());
        stack.shrink(1);
        book.shells |= kind.bit();
        book.lastPinned = kind.ordinal();
        book.lastPinnedAt = level.getGameTime();
        book.setDirty();
        int count = book.shellCount();
        level.playSound(null, where.x, where.y, where.z, ModSounds.SHELL_PIN, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.WAX_OFF, where.x, where.y + 1.6, where.z, 14, 0.5, 0.4, 0.5, 0.02);
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("naufraghi.shell.pinned", player.getDisplayName(), name, count, ShellKind.COUNT).withStyle(ChatFormatting.GRAY), false);
        if (tobia != null) {
            tobia.listenTo(player);
            tobia.sign(com.naufraghi.tobia.Pictos.shell(kind), 70, kind.tier == ShellKind.Tier.LEGENDARY ? Tobia.WAVE : Tobia.TALK);
        }
        // a whole row: a reward
        int row = kind.row();
        if ((book.shells & ShellKind.rowBits(row)) == ShellKind.rowBits(row) && (book.rows & (1 << row)) == 0) {
            book.rows |= 1 << row;
            level.playSound(null, where.x, where.y, where.z, ModSounds.SHELL_ROW, SoundSource.PLAYERS, 1.0F, 1.0F);
            List<ItemStack> rewards = switch (row) {
                case 0 -> List.of(new ItemStack(ModItems.BRANCH_BOW), new ItemStack(Items.ARROW, 16));
                case 1 -> List.of(new ItemStack(ModItems.PEARL, 2), new ItemStack(ModItems.FLARE, 2));
                default -> List.of(new ItemStack(Items.TRIDENT));
            };
            give(level, book, rewards, tobia, player, where);
            if (tobia != null) {
                tobia.cheer(60);
                tobia.sign(com.naufraghi.tobia.Pictos.reward(rewards), 80, Tobia.TALK);
            }
        }
        if (book.shells == ShellKind.FULL && (book.rows & 8) == 0) {
            book.rows |= 8;
            book.trophies |= TROPHY_COLLECTION;
            level.playSound(null, where.x, where.y, where.z, ModSounds.COLLECTION_COMPLETE, SoundSource.PLAYERS, 1.5F, 1.0F);
            level.sendParticles(ParticleTypes.FIREWORK, where.x, where.y + 2.0, where.z, 80, 1.2, 1.0, 1.2, 0.15);
            level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("naufraghi.shell.complete").withStyle(ChatFormatting.GOLD), false);
            // a crown of shells for everybody
            for (ServerPlayer p : level.players()) {
                give(level, book, List.of(new ItemStack(ModItems.SHELL_CROWN)), tobia, p, where);
            }
            if (tobia != null) {
                tobia.cheer(160);
                tobia.sign(com.naufraghi.tobia.Pictos.collection(), 110, Tobia.WAVE);
            }
        }
        Chapter c = Chapters.current(book);
        if (c != null && c.goal() instanceof Chapters.Pin && book.completedAt < 0) {
            checkState(level, book);
        }
        sync(level.getServer());
    }

    // ------------------------------------------------------------------ chapters

    private static void complete(ServerLevel level, QuestBook book, @Nullable ServerPlayer by) {
        Chapter c = Chapters.current(book);
        if (c == null) {
            return;
        }
        book.progress = c.count();
        book.completedAt = level.getGameTime();
        book.setDirty();
        Tobia tobia = Tobia.find(level);
        BlockPos camp = book.camp();
        Vec3 where = tobia != null ? tobia.position() : camp != null ? Vec3.atBottomCenterOf(camp) : by != null ? by.position() : null;
        if (where != null) {
            level.playSound(null, where.x, where.y, where.z, ModSounds.QUEST_DONE, SoundSource.PLAYERS, 1.4F, 1.0F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, where.x, where.y + 1.2, where.z, 24, 0.8, 0.7, 0.8, 0.02);
            ServerPlayer to = by != null ? by : (ServerPlayer) level.getNearestPlayer(where.x, where.y, where.z, 64.0, false);
            List<ItemStack> rewards = new ArrayList<>();
            for (Chapters.Reward r : c.rewards()) {
                rewards.add(r.stack());
            }
            if (c.id().equals("anaconda") && to != null) {
                ItemStack map = com.naufraghi.item.TreasureMaps.create(level, to.blockPosition());
                if (!map.isEmpty()) {
                    rewards.add(map);
                }
            }
            give(level, book, rewards, tobia, to, where);
        }
        if (tobia != null) {
            if (by != null) {
                tobia.listenTo(by);
            }
            tobia.cheer(50);
            tobia.sign(com.naufraghi.tobia.Pictos.done(c), 90, Tobia.TALK);
        }
        level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("naufraghi.quest.completed",
                Component.translatable("naufraghi.chapter." + c.id() + ".title")).withStyle(ChatFormatting.GOLD), false);
        if (c.id().equals("pyre")) {
            com.naufraghi.rescue.Ships.soon(level, book);
        }
        sync(level.getServer());
    }

    private static void advance(ServerLevel level, QuestBook book) {
        book.chapter++;
        book.progress = 0;
        book.completedAt = -1;
        book.setDirty();
        Chapter c = Chapters.current(book);
        Tobia tobia = Tobia.find(level);
        if (tobia != null) {
            level.playSound(null, tobia.getX(), tobia.getY(), tobia.getZ(), ModSounds.QUEST_NEW, SoundSource.PLAYERS, 1.0F, 1.0F);
            tobia.announceSign(com.naufraghi.tobia.Pictos.ask(c), 110, Tobia.TALK);
        }
        sync(level.getServer());
        if (c != null) {
            checkState(level, book);
        }
    }

    /** Tobia says again what he wants (a player talked to him): the chapter, then the request of the day, then a story. */
    public static void talk(ServerPlayer player, Tobia tobia) {
        QuestBook book = QuestBook.get(player.level().getServer());
        Chapters.init();
        tobia.listenTo(player);
        int turn = tobia.nextTalk();
        Chapter c = Chapters.current(book);
        Daily d = Chapters.daily(book);
        if (turn % 3 == 0 || (turn % 3 == 1 && (d == null || book.dailyDone))) {
            if (book.completedAt >= 0 && c != null) {
                tobia.sign(com.naufraghi.tobia.Pictos.done(c), 90, Tobia.TALK);
            } else {
                tobia.sign(com.naufraghi.tobia.Pictos.ask(c), 110, Tobia.TALK);
            }
        } else if (turn % 3 == 1) {
            tobia.sign(com.naufraghi.tobia.Pictos.daily(d), 90, Tobia.TALK);
        } else {
            tobia.sign(com.naufraghi.tobia.Pictos.chat(player.getRandom(), com.naufraghi.wreck.WreckData.get(player.level().getServer()).placed), 100, Tobia.TALK);
        }
    }

    // ------------------------------------------------------------------ the request of the day

    private static void newDaily(ServerLevel level, QuestBook book, long day) {
        RandomSource r = level.getRandom();
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < Chapters.DAILIES.size(); i++) {
            Daily d = Chapters.DAILIES.get(i);
            // nothing he cannot have yet: pearls and urchins once the diving has begun
            boolean diving = d.id().equals("pearl") || d.id().equals("urchins");
            if (i != book.daily && (!diving || book.chapter >= 6)) {
                pool.add(i);
            }
        }
        book.daily = pool.get(r.nextInt(pool.size()));
        book.dailyProgress = 0;
        book.dailyDone = false;
        book.dailyDay = day;
        book.setDirty();
        Tobia tobia = Tobia.find(level);
        if (tobia != null) {
            tobia.announceSign(com.naufraghi.tobia.Pictos.daily(Chapters.DAILIES.get(book.daily)), 100, Tobia.TALK);
        }
        sync(level.getServer());
    }

    private static void completeDaily(ServerLevel level, QuestBook book, ServerPlayer player, @Nullable Tobia tobia, Vec3 where) {
        book.dailyDone = true;
        book.setDirty();
        level.playSound(null, where.x, where.y, where.z, ModSounds.QUEST_DONE, SoundSource.PLAYERS, 1.0F, 1.2F);
        RandomSource r = level.getRandom();
        List<ItemStack> rewards = new ArrayList<>();
        // a shell from his own stash that the board still lacks (never the three special ones)
        List<ShellKind> missing = new ArrayList<>();
        for (ShellKind k : ShellKind.ALL) {
            if (!book.has(k) && k != ShellKind.STORM && k != ShellKind.GHOST && k != ShellKind.GOLDEN
                    && (k.tier != ShellKind.Tier.RARE || r.nextInt(4) == 0)) {
                missing.add(k);
            }
        }
        rewards.add(missing.isEmpty() ? new ItemStack(ModItems.PEARL) : new ItemStack(missing.get(r.nextInt(missing.size())).item()));
        rewards.add(switch (r.nextInt(6)) {
            case 0 -> new ItemStack(ModItems.ROPE, 3);
            case 1 -> new ItemStack(Items.ARROW, 6);
            case 2 -> new ItemStack(ModItems.COCONUT_OIL, 2);
            case 3 -> new ItemStack(com.naufraghi.block.ModBlocks.TIKI_TORCH.asItem(), 2);
            case 4 -> new ItemStack(ModItems.FLARE, 1);
            default -> new ItemStack(ModItems.BANANA, 3);
        });
        give(level, book, rewards, tobia, player, where);
        if (tobia != null) {
            tobia.listenTo(player);
            tobia.sign(com.naufraghi.tobia.Pictos.dailyDone(rewards), 80, Tobia.TALK);
        }
    }

    // ------------------------------------------------------------------ rewards

    /** Tobia throws the rewards to the player (if he is there), else they appear at the board. */
    /** Ambergris is worth more than gold: Tobia pays for it with a shell the board still lacks (the rarest first), or with pearls. */
    private static void ambergris(ServerLevel level, QuestBook book, ServerPlayer player, ItemStack stack, @Nullable Tobia tobia, Vec3 where) {
        ShellKind pay = null;
        for (int i = ShellKind.COUNT - 1; i >= 0; i--) {
            ShellKind k = ShellKind.byIndex(i);
            if (!book.has(k) && !player.getInventory().contains(new ItemStack(k.item()))) {
                pay = k;
                break;
            }
        }
        stack.shrink(1);
        ItemStack reward = pay != null ? new ItemStack(pay.item()) : new ItemStack(ModItems.PEARL, 2);
        give(level, book, List.of(reward), tobia, player, where);
        sound(level, where, ModSounds.QUEST_TICK, 1.0F);
        if (tobia != null) {
            tobia.sign(com.naufraghi.tobia.Pictos.ambergris(reward), 90, Tobia.NOD);
        } else {
            player.sendOverlayMessage(Component.translatable("naufraghi.whale.ambergris_paid", reward.getHoverName()));
        }
    }

    public static void give(ServerLevel level, QuestBook book, List<ItemStack> stacks, @Nullable Tobia tobia, @Nullable ServerPlayer to, Vec3 where) {
        int i = 0;
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) {
                continue;
            }
            if (tobia != null && to != null && tobia.distanceToSqr(to) < 24.0 * 24.0) {
                tobia.throwTo(to, stack, 12 + 14 * i++);
            } else {
                ItemEntity e = new ItemEntity(level, where.x, where.y + 1.2, where.z, stack, 0.0, 0.25, 0.0);
                e.setPickUpDelay(10);
                level.addFreshEntity(e);
            }
        }
    }

    // ------------------------------------------------------------------ what happens on the island

    public static void onDeath(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        boolean shark = entity instanceof Shark;
        boolean anaconda = entity instanceof Anaconda;
        boolean player = entity instanceof ServerPlayer;
        if (!shark && !anaconda && !player) {
            return;
        }
        QuestBook book = QuestBook.get(level.getServer());
        if (shark) {
            book.sharks++;
            book.trophies |= TROPHY_SHARK;
        } else if (anaconda) {
            book.anacondas++;
            book.trophies |= TROPHY_ANACONDA;
        } else {
            book.deaths++;
        }
        book.setDirty();
        sync(level.getServer());
        Tobia tobia = Tobia.find(level);
        if (tobia != null && tobia.distanceToSqr(entity) < 48.0 * 48.0) {
            tobia.announceSign(shark ? com.naufraghi.tobia.Pictos.sharkDead() : anaconda ? com.naufraghi.tobia.Pictos.anacondaDead() : com.naufraghi.tobia.Pictos.death(), 90,
                    player ? Tobia.SAD : Tobia.WAVE);
        }
    }

    // ------------------------------------------------------------------ to the clients

    public static Net.QuestState state(MinecraftServer server) {
        QuestBook b = QuestBook.get(server);
        return new Net.QuestState(b.chapter, b.progress, b.completedAt >= 0, b.shells, b.rows, b.daily, b.dailyProgress, b.dailyDone,
                (int) Days.day(server.overworld()), b.trophies, b.sharks, b.anacondas, b.deaths, b.rescued,
                server.overworld().getGameTime() - b.lastPinnedAt < 40 ? b.lastPinned : -1, Drawings.givenCount(b));
    }

    public static void sync(MinecraftServer server) {
        Net.QuestState state = state(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Net.send(p, state);
        }
    }

    public static void sync(ServerPlayer player) {
        Net.send(player, state(player.level().getServer()));
    }

    public static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, 1.0F);
    }
}
