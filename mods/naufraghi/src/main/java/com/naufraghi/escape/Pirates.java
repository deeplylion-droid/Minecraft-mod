package com.naufraghi.escape;

import com.naufraghi.ModSounds;
import com.naufraghi.Naufraghi;
import com.naufraghi.block.ModBlocks;
import com.naufraghi.entity.ModEntities;
import com.naufraghi.entity.Pirate;
import com.naufraghi.entity.PirateCannon;
import com.naufraghi.entity.Tobia;
import com.naufraghi.layout.PirateLayout;
import com.naufraghi.net.Net;
import com.naufraghi.quest.Drawings;
import com.naufraghi.quest.QuestBook;
import com.naufraghi.server.Days;
import com.naufraghi.wreck.Wreck;
import com.naufraghi.wreck.WreckData;
import com.naufraghi.wreck.WreckMask;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The pirates (2.1): the morning after somebody finds their treasure in the jungle's cave, their black
 * brig comes in from the horizon and drops anchor off the camp, broadside to the beach. Crew with
 * cutlasses, gunners with pistols, the captain (with his parrot) and six cannons. Board it and beat them:
 * when the captain falls the ship, holed by the fight, takes water; ninety seconds to grab what you can
 * (his key opens the powder room: the two kegs are what the wreck's reef needs), then it goes down, and
 * what is left lies on the sea bed.
 */
public final class Pirates {
    private Pirates() {
    }

    public static final int NONE = 0, SCHEDULED = 1, SAILING = 2, ANCHORED = 3, SINKING = 4, GOING_DOWN = 5, SUNK = 6;
    /** The time of day they appear on the horizon, and how long they take to come in. */
    public static final int APPEAR_TIME = 1500;
    public static final int SAIL_TICKS = 2400;
    /** How far out they appear. */
    public static final double SAIL_FROM = 300.0;
    /** From the captain's fall to the ship going under; how long the drawn ship takes to sink out of sight. */
    public static final int SINK_DELAY = 1800;
    public static final int GO_DOWN_TICKS = 320;
    /** Where the anchor may be, from the camp (blocks), and how deep the water must be under all of the hull. */
    public static final double ANCHOR_MIN = 40.0, ANCHOR_MAX = 150.0;
    public static final int MIN_DEPTH = 14;
    /** The template point the drawn model's origin stands for (blocks: middle of the hull, at the water line). */
    public static final double[] MODEL_POINT = {20.0, PirateLayout.WATERLINE + 0.875, PirateLayout.CENTRE_Z + 0.5};
    /** How far the cannons stand out of their cells, into the gun ports (blocks): the muzzles poke out of the hull. */
    public static final double RUN_OUT = 0.875;

    public static final ResourceKey<LootTable> HIDEOUT_TREASURE = ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
            Naufraghi.id("chests/hideout_treasure"));

    private static @Nullable TicketType ticket;
    private static boolean held;

    public static void init() {
        ticket = Registry.register(BuiltInRegistries.TICKET_TYPE, Naufraghi.id("pirates"), new TicketType(0L, TicketType.FLAG_LOADING));
    }

    // ------------------------------------------------------------------ what everybody reads

    public static Rotation rotation(EscapeData d) {
        return Rotation.values()[Math.floorMod(d.pirateRot, 4)];
    }

    public static @Nullable BlockPos origin(EscapeData d) {
        return EscapeData.pos(d.pirateOrigin);
    }

    /** A cell of the ship's template in the world (while it is afloat). */
    public static @Nullable BlockPos world(EscapeData d, int[] t) {
        BlockPos o = origin(d);
        return o == null ? null : WreckMask.toWorld(o, rotation(d), t[0], t[1], t[2]);
    }

    public static @Nullable Vec3 centre(EscapeData d, int[] t) {
        BlockPos o = origin(d);
        return o == null ? null : WreckMask.cellCentre(o, rotation(d), t[0], t[1], t[2]);
    }

    /** The ship's box (while afloat), a little larger. */
    public static @Nullable AABB box(EscapeData d) {
        BlockPos o = origin(d);
        if (o == null) {
            return null;
        }
        BlockPos a = WreckMask.toWorld(o, rotation(d), 0, 0, 0);
        BlockPos b = WreckMask.toWorld(o, rotation(d), PirateLayout.SIZE_X - 1, PirateLayout.SIZE_Y - 1, PirateLayout.SIZE_Z - 1);
        return AABB.encapsulatingFullBlocks(a, b).inflate(1.0);
    }

    /** The heading of a ship laid with this rotation (the template's bow is at +x). */
    public static float yawOf(Rotation r) {
        return switch (r) {
            case CLOCKWISE_90 -> 0.0F;
            case CLOCKWISE_180 -> 90.0F;
            case COUNTERCLOCKWISE_90 -> 180.0F;
            default -> -90.0F;
        };
    }

    private static float heading(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(-(to.x - from.x), to.z - from.z) * Mth.RAD_TO_DEG);
    }

    // ------------------------------------------------------------------ the treasure

    /** Somebody opened the pirates' treasure: they come the next morning. */
    public static void treasureFound(ServerLevel level, ServerPlayer player) {
        EscapeData data = EscapeData.get(level.getServer());
        if (!data.hideout) {
            data.hideout = true;
            data.hideoutDay = Days.day(level);
            data.setDirty();
        }
        if (data.pirates == NONE) {
            schedule(level, data, 1);
            Naufraghi.LOGGER.info("{} found the pirates' treasure: they come on day {}", player.getName().getString(), data.pirateDay);
        }
    }

    /** They come {@code days} days from today (0 = this morning, if it is not too late). */
    public static void schedule(ServerLevel level, EscapeData data, int days) {
        data.pirates = SCHEDULED;
        data.pirateDay = Days.day(level) + days;
        data.pirateTime = APPEAR_TIME;
        data.setDirty();
    }

    // ------------------------------------------------------------------ the clock

    public static void tick(ServerLevel level, EscapeData data) {
        long now = level.getGameTime();
        switch (data.pirates) {
            case SCHEDULED -> {
                int tod = Lighthouse.timeOfDay(level);
                if (Days.day(level) >= data.pirateDay && tod >= data.pirateTime && tod < 11000) {
                    start(level, data);
                }
            }
            case SAILING -> {
                long left = data.pirateStart + SAIL_TICKS - now;
                if (left < 400) {
                    hold(level, data);
                }
                if (left <= 0 && loaded(level, data)) {
                    anchor(level, data);
                }
                if (now % 100 == 0) {
                    send(level.getServer(), data);
                }
            }
            case ANCHORED -> anchored(level, data, now);
            case SINKING -> sinking(level, data, now);
            case GOING_DOWN -> {
                if (now - data.sunkAt >= GO_DOWN_TICKS) {
                    hold(level, data);
                    if (loaded(level, data)) {
                        placeWreck(level, data);
                    }
                }
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ in from the horizon

    /** Where they drop anchor: the nearest deep water off the camp, broadside to it. */
    private record Site(Vec3 centre, Rotation rot, double dist) {
    }

    private static @Nullable Site site(ServerLevel level, Vec3 camp) {
        WreckData wd = WreckData.get(level.getServer());
        Vec3 wreck = wd.placed ? WreckMask.toWorld(wd.origin(), wd.rot(), Wreck.MID_X + 0.5, 4.0, 7.5) : null;
        for (double dist = ANCHOR_MIN; dist <= ANCHOR_MAX; dist += 5.0) {
            for (int k = 0; k < 36; k++) {
                double a = k * Math.PI / 18.0;
                Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
                Vec3 at = camp.add(dir.scale(dist));
                if (wreck != null && Math.hypot(at.x - wreck.x, at.z - wreck.z) < 70.0) {
                    continue;
                }
                if (com.naufraghi.world.Islands.near(level.getServer(), at.x, at.z, 30.0)) {
                    continue;
                }
                // broadside to the camp: the bow along the shore
                Direction bow = Direction.getApproximateNearest(-dir.z, 0.0, dir.x);
                Rotation rot = Wreck.rotationFor(bow);
                if (fits(level, at, rot)) {
                    return new Site(at, rot, dist);
                }
            }
        }
        return null;
    }

    /** The template's origin that puts the model point (middle of the hull) on {@code centre} at the sea's level. */
    public static BlockPos originFor(ServerLevel level, Vec3 centre, Rotation rot) {
        BlockPos mid = StructureTemplate.transform(new BlockPos((int) MODEL_POINT[0], 0, PirateLayout.CENTRE_Z), Mirror.NONE, rot, BlockPos.ZERO);
        int y0 = level.getSeaLevel() - 1 - PirateLayout.WATERLINE;
        return new BlockPos(Mth.floor(centre.x) - mid.getX(), y0, Mth.floor(centre.z) - mid.getZ());
    }

    /** Open, deep water under all the hull (and a block round it). */
    private static boolean fits(ServerLevel level, Vec3 centre, Rotation rot) {
        BlockPos origin = originFor(level, centre, rot);
        int sea = level.getSeaLevel() - 1;
        for (int x = -1; x <= PirateLayout.SIZE_X; x += 3) {
            int hw = PirateLayout.HALF_WIDTH[Mth.clamp(x, 0, PirateLayout.SIZE_X - 1)];
            if (hw < 0) {
                hw = 1;
            }
            for (int z = PirateLayout.CENTRE_Z - hw - 1; z <= PirateLayout.CENTRE_Z + hw + 1; z += Math.max(1, hw)) {
                BlockPos w = WreckMask.toWorld(origin, rot, x, 0, z);
                if (!Wreck.wet(level, w.getX(), w.getZ()) || sea - Wreck.floor(level, w.getX(), w.getZ()) < MIN_DEPTH) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The sails on the horizon: the ship comes in, Tobia sees it and hides. */
    public static boolean start(ServerLevel level, EscapeData data) {
        QuestBook book = QuestBook.get(level.getServer());
        BlockPos campPos = book.camp();
        Vec3 camp = campPos != null ? Vec3.atCenterOf(campPos) : Vec3.atCenterOf(level.getRespawnData().globalPos().pos());
        Site site = site(level, camp);
        if (site == null) {
            // no deep water near enough: try again tomorrow
            Naufraghi.LOGGER.error("The pirates find no deep water to anchor off the camp at {}", BlockPos.containing(camp).toShortString());
            schedule(level, data, 1);
            return false;
        }
        Vec3 out = site.centre().subtract(camp).multiply(1, 0, 1).normalize();
        Vec3 from = site.centre().add(out.scale(SAIL_FROM)).add(out.yRot(Mth.HALF_PI).scale(60.0));
        data.pirates = SAILING;
        data.pirateStart = level.getGameTime();
        data.pirateFrom = BlockPos.containing(from.x, level.getSeaLevel(), from.z).asLong();
        data.pirateAt = BlockPos.containing(site.centre().x, level.getSeaLevel(), site.centre().z).asLong();
        data.pirateRot = site.rot().ordinal();
        data.pirateOrigin = originFor(level, site.centre(), site.rot()).asLong();
        data.pirateVisits++;
        data.setDirty();
        send(level.getServer(), data);
        Tobia tobia = Tobia.find(level);
        if (tobia != null) {
            tobia.pointAt(from, 100);
            tobia.sign(com.naufraghi.tobia.Pictos.pirates(), 120, Tobia.SAD);
            tobia.hide(site.centre(), 20 * 60 * 40);
        }
        Naufraghi.LOGGER.info("The pirates come in from {} to anchor at {} ({} blocks off the camp, {})",
                BlockPos.of(data.pirateFrom).toShortString(), BlockPos.of(data.pirateAt).toShortString(), (int) site.dist(), site.rot());
        return true;
    }

    /** What the clients draw (the ship in from the horizon, or going down). */
    public static Net.PirateShip state(EscapeData d) {
        if (d.pirates == SAILING && d.pirateFrom != EscapeData.NONE && d.pirateAt != EscapeData.NONE) {
            BlockPos a = BlockPos.of(d.pirateFrom);
            Vec3 b = modelAt(d);
            float yaw1 = yawOf(rotation(d));
            float yaw0 = heading(Vec3.atCenterOf(a), b);
            return new Net.PirateShip(SAILING, d.pirateStart, SAIL_TICKS, a.getX() + 0.5, a.getZ() + 0.5, b.x, b.z, yaw0, yaw1);
        }
        if (d.pirates == GOING_DOWN) {
            Vec3 b = modelAt(d);
            float yaw = yawOf(rotation(d));
            return new Net.PirateShip(GOING_DOWN, d.sunkAt, GO_DOWN_TICKS, b.x, b.z, b.x, b.z, yaw, yaw);
        }
        return new Net.PirateShip(NONE, 0L, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Where the model's origin is once anchored (the world point of {@link #MODEL_POINT}). */
    private static Vec3 modelAt(EscapeData d) {
        BlockPos o = origin(d);
        if (o == null) {
            BlockPos at = BlockPos.of(d.pirateAt);
            return Vec3.atCenterOf(at);
        }
        return WreckMask.toWorld(o, rotation(d), MODEL_POINT[0], MODEL_POINT[1], MODEL_POINT[2]);
    }

    public static void send(net.minecraft.server.MinecraftServer server, EscapeData d) {
        Net.PirateShip s = state(d);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Net.send(p, s);
        }
    }

    public static void sync(ServerPlayer p) {
        Net.send(p, state(EscapeData.get(p.level().getServer())));
    }

    // ------------------------------------------------------------------ at anchor

    private static void hold(ServerLevel level, EscapeData d) {
        BlockPos at = EscapeData.pos(d.pirateAt);
        if (!held && at != null && ticket != null) {
            held = true;
            level.getChunkSource().addTicketWithRadius(ticket, ChunkPos.containing(at), 3);
        }
    }

    private static void release(ServerLevel level, EscapeData d) {
        BlockPos at = EscapeData.pos(d.pirateAt);
        if (held && at != null && ticket != null) {
            held = false;
            level.getChunkSource().removeTicketWithRadius(ticket, ChunkPos.containing(at), 3);
        }
    }

    private static boolean loaded(ServerLevel level, EscapeData d) {
        BlockPos at = EscapeData.pos(d.pirateAt);
        if (at == null) {
            return false;
        }
        for (int cx = (at.getX() - 32) >> 4; cx <= (at.getX() + 32) >> 4; cx++) {
            for (int cz = (at.getZ() - 32) >> 4; cz <= (at.getZ() + 32) >> 4; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** It drops anchor: the drawn ship becomes blocks, the crew and the cannons come aboard. */
    public static void anchor(ServerLevel level, EscapeData d) {
        StructureTemplate t = level.getStructureTemplateManager().get(Naufraghi.id("pirate_ship")).orElse(null);
        BlockPos origin = origin(d);
        if (t == null || t.getSize().getX() == 0 || origin == null) {
            Naufraghi.LOGGER.error("The pirate ship's template is missing");
            d.pirates = NONE;
            d.setDirty();
            send(level.getServer(), d);
            return;
        }
        Rotation rot = rotation(d);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rot).setMirror(Mirror.NONE).setRotationPivot(BlockPos.ZERO)
                .setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        t.placeInWorld(level, origin, origin, settings, level.getRandom(), Block.UPDATE_CLIENTS);
        d.pirates = ANCHORED;
        d.setDirty();
        crew(level, d);
        // the WANTED poster in the captain's cabin
        int[] f = PirateLayout.POSTER_FRAME[0];
        BlockPos fp = world(d, f);
        if (fp != null) {
            Direction facing = WreckMask.toWorld(rot, switch (f[3]) {
                case 0 -> Direction.NORTH;
                case 2 -> Direction.WEST;
                case 3 -> Direction.EAST;
                default -> Direction.SOUTH;
            });
            ItemStack poster = Drawings.poster(level, Drawings.WANTED);
            if (!poster.isEmpty()) {
                ItemFrame frame = new ItemFrame(level, fp, facing);
                frame.setItem(poster, false);
                level.addFreshEntity(frame);
            }
        }
        Vec3 bell = centre(d, PirateLayout.BELL[0]);
        if (bell != null) {
            level.playSound(null, bell.x, bell.y, bell.z, ModSounds.SHIP_BELL, SoundSource.HOSTILE, 4.0F, 0.9F);
        }
        send(level.getServer(), d);
        release(level, d);
        Naufraghi.LOGGER.info("The pirates dropped anchor at {} ({}): {} pirates and {} cannons aboard", origin.toShortString(), rot,
                d.crew.size() + (d.captain != null ? 1 : 0), PirateLayout.CANNONS.length);
    }

    /** The crew, the gunners, the captain and the cannons (fewer pirates when fewer castaways are playing). */
    private static void crew(ServerLevel level, EscapeData d) {
        d.crew.clear();
        int players = Math.max(1, level.getServer().getPlayerList().getPlayerCount());
        int sailors = Math.min(PirateLayout.CREW.length, 2 + 2 * players);
        int gunners = Math.min(PirateLayout.GUNNERS.length, 1 + players);
        Vec3 mid = centre(d, new int[]{(int) MODEL_POINT[0], PirateLayout.DECK + 1, PirateLayout.CENTRE_Z});
        for (int i = 0; i < sailors; i++) {
            Pirate p = spawn(level, d, PirateLayout.CREW[i], Pirate.CREW, i, mid);
            if (p != null) {
                d.crew.add(p.getUUID());
            }
        }
        for (int i = 0; i < gunners; i++) {
            Pirate p = spawn(level, d, PirateLayout.GUNNERS[i], Pirate.GUNNER, i, mid);
            if (p != null) {
                d.crew.add(p.getUUID());
            }
        }
        Pirate captain = spawn(level, d, PirateLayout.CAPTAIN[0], Pirate.CAPTAIN, 0, mid);
        d.captain = captain != null ? captain.getUUID() : null;
        float yaw = yawOf(rotation(d));
        for (int[] c : PirateLayout.CANNONS) {
            Vec3 at = centre(d, c);
            if (at == null) {
                continue;
            }
            PirateCannon gun = new PirateCannon(ModEntities.PIRATE_CANNON, level);
            // side 0 fires towards the template's -z, 1 towards +z: the ship's left or right of the heading
            float fire = yaw + (c[3] == 0 ? -90.0F : 90.0F);
            // run out: the carriage in the port, the muzzle 0.25 blocks out of the hull
            Vec3 out = WreckMask.toWorld(origin(d), rotation(d), c[0] + 0.5, c[1], c[2] + 0.5 + (c[3] == 0 ? -RUN_OUT : RUN_OUT));
            gun.snapTo(out.x, out.y, out.z, fire, 0.0F);
            level.addFreshEntity(gun);
        }
        d.setDirty();
    }

    private static @Nullable Pirate spawn(ServerLevel level, EscapeData d, int[] cell, int kind, int i, @Nullable Vec3 home) {
        Vec3 at = centre(d, cell);
        if (at == null) {
            return null;
        }
        Pirate p = ModEntities.PIRATE.create(level, EntitySpawnReason.EVENT);
        if (p == null) {
            return null;
        }
        // on the floor of the cell (half a block lower they fell through the deck into the hold)
        p.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        p.setup(kind, i, home != null ? BlockPos.containing(home) : BlockPos.containing(at), 15);
        level.addFreshEntity(p);
        return p;
    }

    private static void anchored(ServerLevel level, EscapeData d, long now) {
        if (now % 20 != 0) {
            return;
        }
        Vec3 bell = centre(d, PirateLayout.BELL[0]);
        if (bell == null || !level.isLoaded(BlockPos.containing(bell))) {
            return;
        }
        // the captain is gone (killed while his chunk was saved, or by a command): the ship goes down
        Entity cap = d.captain != null ? level.getEntity(d.captain) : null;
        if (d.captain == null || cap == null && now % 200 == 0 && !captainAboard(level, d)) {
            captainDied(level, d);
        }
    }

    private static boolean captainAboard(ServerLevel level, EscapeData d) {
        AABB box = box(d);
        if (box == null) {
            return false;
        }
        for (Pirate p : level.getEntitiesOfClass(Pirate.class, box)) {
            if (p.kind() == Pirate.CAPTAIN && p.isAlive()) {
                d.captain = p.getUUID();
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ the ship takes water

    /** The captain is dead: the holed ship starts to sink. */
    public static void captainDied(ServerLevel level, EscapeData d) {
        if (d.pirates != ANCHORED) {
            return;
        }
        d.pirates = SINKING;
        d.fuseAt = level.getGameTime() + SINK_DELAY;
        d.piratesBeaten = true;
        d.setDirty();
        Vec3 bell = centre(d, PirateLayout.BELL[0]);
        for (ServerPlayer p : level.players()) {
            if (bell != null && p.position().distanceTo(bell) < 160) {
                p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("naufraghi.pirates.sinking")
                        .withStyle(net.minecraft.ChatFormatting.GOLD));
            }
        }
        Tobia tobia = Tobia.find(level);
        if (tobia != null) {
            tobia.stopHiding();
            if (bell != null) {
                tobia.pointAt(bell, 120);
            }
        }
        Naufraghi.LOGGER.info("The pirate captain is dead: the ship goes down in {} s", SINK_DELAY / 20);
    }

    private static void sinking(ServerLevel level, EscapeData d, long now) {
        long left = d.fuseAt - now;
        Vec3 bell = centre(d, PirateLayout.BELL[0]);
        AABB box = box(d);
        if (bell != null && box != null && level.isLoaded(BlockPos.containing(bell))) {
            if (now % (left < 400 ? 20 : 60) == 0) {
                level.playSound(null, bell.x, bell.y, bell.z, ModSounds.SHIP_BELL, SoundSource.HOSTILE, 3.0F, 0.85F);
            }
            if (now % 70 == 0) {
                level.playSound(null, bell.x, bell.y - 4, bell.z, ModSounds.WRECK_CREAK, SoundSource.BLOCKS, 3.0F, 0.6F + level.getRandom().nextFloat() * 0.2F);
            }
            if (now % 4 == 0) {
                // water pouring in all along the hull
                for (int i = 0; i < 3; i++) {
                    double x = Mth.lerp(level.getRandom().nextDouble(), box.minX, box.maxX);
                    double z = Mth.lerp(level.getRandom().nextDouble(), box.minZ, box.maxZ);
                    level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, x, level.getSeaLevel() - 1.0, z, 4, 0.4, 0.2, 0.4, 0.1);
                    level.sendParticles(ParticleTypes.SPLASH, x, level.getSeaLevel(), z, 6, 0.5, 0.1, 0.5, 0.2);
                }
            }
            if (now % 20 == 0 && left > 0) {
                int s = (int) (left / 20);
                for (ServerPlayer p : level.players()) {
                    if (box.inflate(12).contains(p.position())) {
                        p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("naufraghi.pirates.sinking_in", s)
                                .withStyle(s <= 15 ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GOLD));
                    }
                }
            }
        }
        if (left <= 0) {
            hold(level, d);
            if (loaded(level, d)) {
                goDown(level, d);
            }
        }
    }

    /** What the ship's chests held when it went down, by template cell: the wreck on the bottom keeps it. */
    private record Hold(int[] cell, @Nullable ResourceKey<LootTable> table, List<ItemStack> items) {
    }

    private static final List<Hold> HOLDS = new ArrayList<>();
    private static final List<int[]> KEGS_LEFT = new ArrayList<>();

    /** It goes under: the blocks go, the drawn ship sinks heeling over, the pirates still aboard drown. */
    public static void goDown(ServerLevel level, EscapeData d) {
        BlockPos origin = origin(d);
        if (origin == null) {
            return;
        }
        Rotation rot = rotation(d);
        HOLDS.clear();
        List<int[]> chests = new ArrayList<>(List.of(PirateLayout.CHESTS));
        chests.add(PirateLayout.CAPTAIN_CHEST[0]);
        for (int[] c : chests) {
            BlockPos p = WreckMask.toWorld(origin, rot, c[0], c[1], c[2]);
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof RandomizableContainerBlockEntity rc) {
                ResourceKey<LootTable> table = rc.getLootTable();
                List<ItemStack> items = new ArrayList<>();
                if (table == null) {
                    for (int i = 0; i < rc.getContainerSize(); i++) {
                        items.add(rc.getItem(i).copy());
                    }
                }
                HOLDS.add(new Hold(c, table, items));
                if (table == null) {
                    rc.clearContent();
                }
            } else if (be instanceof Container cont) {
                cont.clearContent();
            }
        }
        KEGS_LEFT.clear();
        for (int[] k : PirateLayout.KEGS) {
            if (level.getBlockState(WreckMask.toWorld(origin, rot, k[0], k[1], k[2])).is(ModBlocks.POWDER_KEG)) {
                KEGS_LEFT.add(k);
            }
        }
        // the pirates still aboard and the guns go down with it
        AABB box = box(d);
        if (box != null) {
            for (Entity e : level.getEntities((Entity) null, box.inflate(4), e -> e instanceof Pirate || e instanceof PirateCannon
                    || e instanceof ItemFrame)) {
                e.discard();
            }
        }
        int removed = clearBlocks(level, origin, rot);
        d.pirates = GOING_DOWN;
        d.sunkAt = level.getGameTime();
        d.setDirty();
        send(level.getServer(), d);
        Vec3 mid = modelAt(d);
        level.playSound(null, mid.x, mid.y, mid.z, ModSounds.SHIP_SINK, SoundSource.BLOCKS, 6.0F, 0.7F);
        level.sendParticles(ParticleTypes.SPLASH, mid.x, mid.y + 1, mid.z, 300, 10.0, 1.0, 10.0, 0.6);
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, mid.x, mid.y - 2, mid.z, 200, 10.0, 2.0, 5.0, 0.3);
        Naufraghi.LOGGER.info("The pirate ship goes down ({} blocks), {} chests and {} kegs go with it", removed, HOLDS.size(), KEGS_LEFT.size());
    }

    /** Takes the ship's blocks out of the sea (water below the sea line, air above), dropping nothing. */
    public static int clearBlocks(ServerLevel level, BlockPos origin, Rotation rot) {
        int sea = level.getSeaLevel() - 1;
        int removed = 0;
        for (int x = 0; x < PirateLayout.SIZE_X; x++) {
            for (int y = 0; y < PirateLayout.SIZE_Y; y++) {
                for (int z = 0; z < PirateLayout.SIZE_Z; z++) {
                    BlockPos p = WreckMask.toWorld(origin, rot, x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (s.isAir() || s.is(Blocks.WATER)) {
                        continue;
                    }
                    if (level.getBlockEntity(p) instanceof Container c) {
                        c.clearContent();
                    }
                    // no shape updates (ladders, lanterns, doors and the bell would drop as items) and no spilling chests
                    level.setBlock(p, p.getY() <= sea ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
                    removed++;
                }
            }
        }
        return removed;
    }

    /** The ship as blocks in the sea: anchored, or burning before it goes down. */
    public static boolean shipInWorld(EscapeData d) {
        return d.pirates == ANCHORED || d.pirates == SINKING;
    }

    /** On the bottom: the sunken template on the sea bed, with what was aboard. */
    public static void placeWreck(ServerLevel level, EscapeData d) {
        BlockPos origin = origin(d);
        if (origin == null) {
            return;
        }
        Rotation rot = rotation(d);
        StructureTemplate t = level.getStructureTemplateManager().get(Naufraghi.id("pirate_wreck")).orElse(null);
        BlockPos mid = WreckMask.toWorld(origin, rot, (int) MODEL_POINT[0], 0, PirateLayout.CENTRE_Z);
        int bed = Wreck.floor(level, mid.getX(), mid.getZ());
        // the keel on the sand, never higher than afloat, and all of it under water (buried a little in shallow water)
        int keel = Math.min(Math.min(origin.getY(), bed + 1), level.getSeaLevel() - 1 - PirateLayout.WRECK_TOP - 1);
        BlockPos low = new BlockPos(origin.getX(), keel, origin.getZ());
        if (t != null && t.getSize().getX() > 0) {
            StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rot).setMirror(Mirror.NONE).setRotationPivot(BlockPos.ZERO)
                    .setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
            t.placeInWorld(level, low, low, settings, level.getRandom(), Block.UPDATE_CLIENTS);
            for (Hold h : HOLDS) {
                BlockPos p = WreckMask.toWorld(low, rot, h.cell()[0], h.cell()[1], h.cell()[2]);
                if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity rc) {
                    if (h.table() != null) {
                        rc.setLootTable(h.table(), level.getRandom().nextLong());
                    } else {
                        for (int i = 0; i < h.items().size() && i < rc.getContainerSize(); i++) {
                            rc.setItem(i, h.items().get(i));
                        }
                    }
                }
            }
            for (int[] k : KEGS_LEFT) {
                level.setBlock(WreckMask.toWorld(low, rot, k[0], k[1], k[2]), ModBlocks.POWDER_KEG.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            washAway(level, low, rot, t.getSize());
            Naufraghi.LOGGER.info("The pirate wreck lies on the sea bed at {} ({})", low.toShortString(), rot);
        } else {
            Naufraghi.LOGGER.error("The pirate wreck's template is missing");
        }
        HOLDS.clear();
        KEGS_LEFT.clear();
        d.pirates = SUNK;
        Escape.tobiaSays(level, com.naufraghi.tobia.Pictos.piratesSunk(), Tobia.WAVE);
        d.pirateOrigin = low.asLong();
        d.setDirty();
        send(level.getServer(), d);
        release(level, d);
    }

    /**
     * Carpets and skulls can't stay under water: the sea would wash them off at its first tick and they'd float up
     * as items over the wreck. They go before that, as the sea would take them.
     */
    private static void washAway(ServerLevel level, BlockPos low, Rotation rot, net.minecraft.core.Vec3i size) {
        int washed = 0;
        for (int x = 0; x < size.getX(); x++) {
            for (int y = 0; y < size.getY(); y++) {
                for (int z = 0; z < size.getZ(); z++) {
                    BlockPos p = WreckMask.toWorld(low, rot, x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (s.isAir() || !s.getFluidState().isEmpty() || !s.is(net.minecraft.tags.BlockTags.WASHED_AWAY_BY_FLUIDS)
                            || s.getBlock() instanceof net.minecraft.world.level.block.LiquidBlockContainer) {
                        continue;
                    }
                    level.setBlock(p, p.getY() < level.getSeaLevel() ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                    washed++;
                }
            }
        }
        if (washed > 0) {
            Naufraghi.LOGGER.info("The sea took {} carpets and skulls off the pirate wreck", washed);
        }
    }

    // ------------------------------------------------------------------ the powder room

    /** The captain's key on the powder room's iron door: it opens (and stays open). */
    public static boolean openPowderRoom(ServerLevel level, BlockPos pos) {
        EscapeData d = EscapeData.get(level.getServer());
        if (d.pirates != ANCHORED && d.pirates != SINKING) {
            return false;
        }
        BlockPos lower = world(d, PirateLayout.POWDER_DOOR[0]);
        if (lower == null || !(pos.equals(lower) || pos.equals(lower.above()))) {
            return false;
        }
        BlockState s = level.getBlockState(lower);
        if (s.getBlock() instanceof DoorBlock door) {
            door.setOpen(null, level, s, lower, true);
            Vec3 c = Vec3.atCenterOf(lower);
            level.playSound(null, c.x, c.y, c.z, ModSounds.POWDER_DOOR, SoundSource.BLOCKS, 1.2F, 0.9F);
            Naufraghi.LOGGER.info("The pirates' powder room is open");
            return true;
        }
        return false;
    }

    /** For the commands: everything about the pirates in one line. */
    public static String status(ServerLevel level) {
        EscapeData d = EscapeData.get(level.getServer());
        int alive = 0;
        for (UUID u : d.crew) {
            if (level.getEntity(u) instanceof Pirate p && p.isAlive()) {
                alive++;
            }
        }
        Entity cap = d.captain != null ? level.getEntity(d.captain) : null;
        return "phase " + d.pirates + " day " + d.pirateDay + " visits " + d.pirateVisits + " origin "
                + (origin(d) == null ? "-" : origin(d).toShortString()) + " rot " + rotation(d) + " crew " + alive + "/" + d.crew.size()
                + " captain " + (cap instanceof Pirate p ? (int) p.getHealth() + " hp" : "-") + " beaten " + d.piratesBeaten
                + (d.pirates == SINKING ? " sinks in " + (d.fuseAt - level.getGameTime()) / 20 + " s" : "");
    }
}
