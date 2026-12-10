package com.naufraghi.quest;

import com.mojang.serialization.Codec;
import com.naufraghi.Naufraghi;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What the whole group has done on the island (one per world, shared by everybody): Tobia's chapter
 * and its progress, the shells pinned on the board, the request of the day, where the camp is, the
 * trophies, the numbers for the ending, and the calendar of the sea (tides, storms, ships).
 */
public final class QuestBook extends SavedData {
    public static final Codec<QuestBook> CODEC = CompoundTag.CODEC.xmap(QuestBook::new, QuestBook::save);
    public static final SavedDataType<QuestBook> TYPE = new SavedDataType<>(Naufraghi.id("quests"), QuestBook::new, CODEC, null);
    private static final long NONE = Long.MIN_VALUE;

    // ------------------------------------------------------------------ Tobia's chapters
    /** The chapter in course ({@code Chapters.ALL.size()} when they are all done). */
    public int chapter;
    public int progress;
    /** Game time when the chapter in course was completed (it stays stamped on the board a few seconds), or -1. */
    public long completedAt = -1;
    // ------------------------------------------------------------------ the collection
    public int shells;
    /** Rows already rewarded (bits 0-2) and the whole collection (bit 3). */
    public int rows;
    // ------------------------------------------------------------------ the request of the day
    public int daily = -1;
    public int dailyProgress;
    public boolean dailyDone;
    public long dailyDay = -1;
    // ------------------------------------------------------------------ the camp
    private long camp = NONE;
    public float campYaw;
    /** Tobia has come out of the trees (he arrives a minute after the first players). */
    public boolean arrived;
    /** He has introduced himself (said once). */
    public boolean met;
    public long firstSeen = -1;
    // ------------------------------------------------------------------ trophies and numbers
    public int trophies;
    public int sharks;
    public int anacondas;
    public int deaths;
    public int shipsSeen;
    public boolean rescued;
    public long rescuedDay;
    /** Tobia's stories round the fire: how many he has told, and the day of the last one. */
    public int stories;
    public long storyDay = -1;
    /** Tobia's drawings (2.0, instead of the stories): which ones he has given (bits), and the map of each. */
    public int drawings;
    public final int[] drawingMaps = new int[32];
    // ------------------------------------------------------------------ the sea's calendar
    public long tideDay = -1;
    public long ghostDay = -1;
    /** Day of the next storm (0 = not drawn yet). */
    public long stormDay;
    /** The morning the sea gives back what the last storm took (0 = none). */
    public long stormWash;
    /** Day of the next ship (0 = not drawn yet) and the time of day it comes. */
    public long shipDay;
    public int shipTime;
    /** Day of the next whale (0 = not drawn yet), the time of day it comes, and how many have passed. */
    public long whaleDay;
    public int whaleTime;
    public int whalesSeen;
    /**
     * The turtles: the day of the next nest (0 = not drawn yet), or of the one laid; whether a nest lies
     * in the sand now and where; whether Tobia has said they are about to hatch; how many evenings and
     * how many little ones got to the sea.
     */
    public long turtleDay;
    public boolean turtleLaid;
    private long turtleNest;
    public boolean turtleWarned;
    public int turtleNights;
    public int turtlesSaved;
    /** Where the tide has left shells (so it does not heap them up). */
    private final List<Long> spots = new ArrayList<>();

    // not saved: the last shell pinned (for the animation on the board)
    public int lastPinned = -1;
    public long lastPinnedAt;

    public QuestBook() {
    }

    private QuestBook(CompoundTag t) {
        this.chapter = t.getIntOr("chapter", 0);
        // since 2.0 the chapter is saved by name too: a list that changes keeps the group where it was
        // ("after:<id>" when all were done: chapters added later after that one still come)
        String id = t.getStringOr("chapter_id", "");
        boolean legacy = id.isEmpty();
        if (!legacy) {
            Chapters.init();
            int at = id.startsWith("after:") ? Chapters.indexOf(id.substring(6)) + 1 : Chapters.indexOf(id);
            if (at >= 0) {
                this.chapter = at;
            }
        }
        this.progress = t.getIntOr("progress", 0);
        this.completedAt = t.getLongOr("completed_at", -1);
        this.shells = t.getIntOr("shells", 0);
        this.rows = t.getIntOr("rows", 0);
        this.daily = t.getIntOr("daily", -1);
        this.dailyProgress = t.getIntOr("daily_progress", 0);
        this.dailyDone = t.getBooleanOr("daily_done", false);
        this.dailyDay = t.getLongOr("daily_day", -1);
        this.camp = t.getLongOr("camp", NONE);
        this.campYaw = t.getFloatOr("camp_yaw", 0.0F);
        this.arrived = t.getBooleanOr("arrived", false);
        this.met = t.getBooleanOr("met", this.camp != NONE);
        this.firstSeen = t.getLongOr("first_seen", -1);
        this.trophies = t.getIntOr("trophies", 0);
        this.sharks = t.getIntOr("sharks", 0);
        this.anacondas = t.getIntOr("anacondas", 0);
        this.deaths = t.getIntOr("deaths", 0);
        this.shipsSeen = t.getIntOr("ships_seen", 0);
        this.rescued = t.getBooleanOr("rescued", false);
        this.rescuedDay = t.getLongOr("rescued_day", 0);
        if (legacy && this.rescued) {
            // a world of 1.x where the ship took everybody home: in 2.0 the ship comes again (and runs aground)
            Chapters.init();
            this.rescued = false;
            this.chapter = Math.max(0, Chapters.indexOf("rescue"));
            this.progress = 0;
            this.completedAt = -1;
        }
        this.stories = t.getIntOr("stories", 0);
        this.storyDay = t.getLongOr("story_day", -1);
        this.drawings = t.getIntOr("drawings", 0);
        t.getIntArray("drawing_maps").ifPresent(a -> System.arraycopy(a, 0, this.drawingMaps, 0, Math.min(a.length, this.drawingMaps.length)));
        this.tideDay = t.getLongOr("tide_day", -1);
        this.ghostDay = t.getLongOr("ghost_day", -1);
        this.stormDay = t.getLongOr("storm_day", 0);
        this.stormWash = t.getLongOr("storm_wash", 0);
        this.shipDay = t.getLongOr("ship_day", 0);
        this.shipTime = t.getIntOr("ship_time", 6000);
        this.whaleDay = t.getLongOr("whale_day", 0);
        this.whaleTime = t.getIntOr("whale_time", 6000);
        this.whalesSeen = t.getIntOr("whales_seen", 0);
        this.turtleDay = t.getLongOr("turtle_day", 0);
        this.turtleLaid = t.getBooleanOr("turtle_laid", false);
        this.turtleNest = t.getLongOr("turtle_nest", 0);
        this.turtleWarned = t.getBooleanOr("turtle_warned", false);
        this.turtleNights = t.getIntOr("turtle_nights", 0);
        this.turtlesSaved = t.getIntOr("turtles_saved", 0);
        t.getLongArray("spots").ifPresent(a -> {
            for (long l : a) {
                this.spots.add(l);
            }
        });
    }

    private CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("chapter", this.chapter);
        Chapters.init();
        if (this.chapter >= 0 && this.chapter < Chapters.ALL.size()) {
            t.putString("chapter_id", Chapters.ALL.get(this.chapter).id());
        } else if (!Chapters.ALL.isEmpty()) {
            t.putString("chapter_id", "after:" + Chapters.ALL.get(Chapters.ALL.size() - 1).id());
        }
        t.putInt("progress", this.progress);
        t.putLong("completed_at", this.completedAt);
        t.putInt("shells", this.shells);
        t.putInt("rows", this.rows);
        t.putInt("daily", this.daily);
        t.putInt("daily_progress", this.dailyProgress);
        t.putBoolean("daily_done", this.dailyDone);
        t.putLong("daily_day", this.dailyDay);
        t.putLong("camp", this.camp);
        t.putFloat("camp_yaw", this.campYaw);
        t.putBoolean("arrived", this.arrived);
        t.putBoolean("met", this.met);
        t.putLong("first_seen", this.firstSeen);
        t.putInt("trophies", this.trophies);
        t.putInt("sharks", this.sharks);
        t.putInt("anacondas", this.anacondas);
        t.putInt("deaths", this.deaths);
        t.putInt("ships_seen", this.shipsSeen);
        t.putBoolean("rescued", this.rescued);
        t.putLong("rescued_day", this.rescuedDay);
        t.putInt("stories", this.stories);
        t.putLong("story_day", this.storyDay);
        t.putInt("drawings", this.drawings);
        t.putIntArray("drawing_maps", this.drawingMaps);
        t.putLong("tide_day", this.tideDay);
        t.putLong("ghost_day", this.ghostDay);
        t.putLong("storm_day", this.stormDay);
        t.putLong("storm_wash", this.stormWash);
        t.putLong("ship_day", this.shipDay);
        t.putInt("ship_time", this.shipTime);
        t.putLong("whale_day", this.whaleDay);
        t.putInt("whale_time", this.whaleTime);
        t.putInt("whales_seen", this.whalesSeen);
        t.putLong("turtle_day", this.turtleDay);
        t.putBoolean("turtle_laid", this.turtleLaid);
        t.putLong("turtle_nest", this.turtleNest);
        t.putBoolean("turtle_warned", this.turtleWarned);
        t.putInt("turtle_nights", this.turtleNights);
        t.putInt("turtles_saved", this.turtlesSaved);
        long[] a = new long[this.spots.size()];
        for (int i = 0; i < a.length; i++) {
            a[i] = this.spots.get(i);
        }
        t.putLongArray("spots", a);
        return t;
    }

    public static QuestBook get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable BlockPos turtleNest() {
        return this.turtleLaid ? BlockPos.of(this.turtleNest) : null;
    }

    public void setTurtleNest(BlockPos pos) {
        this.turtleNest = pos.asLong();
    }

    public @Nullable BlockPos camp() {
        return this.camp == NONE ? null : BlockPos.of(this.camp);
    }

    public void setCamp(@Nullable BlockPos pos, float yaw) {
        this.camp = pos == null ? NONE : pos.asLong();
        this.campYaw = yaw;
        this.setDirty();
    }

    public List<Long> spots() {
        return this.spots;
    }

    public boolean has(com.naufraghi.shell.ShellKind kind) {
        return (this.shells & kind.bit()) != 0;
    }

    public int shellCount() {
        return Integer.bitCount(this.shells);
    }
}
