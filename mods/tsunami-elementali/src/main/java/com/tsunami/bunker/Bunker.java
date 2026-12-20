package com.tsunami.bunker;

import com.tsunami.ModSounds;
import com.tsunami.Tsunami;
import com.tsunami.block.AirlockBlock;
import com.tsunami.block.DomeGlassBlock;
import com.tsunami.block.LitBlock;
import com.tsunami.block.ModBlocks;
import com.tsunami.element.Element;
import com.tsunami.game.Game;
import com.tsunami.game.Phase;
import com.tsunami.game.TsunamiData;
import com.tsunami.net.Net;
import com.tsunami.util.Fx;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The bunker: building it, its door, its pads and console, buying upgrades, the cracks of the glass and
 * the holes of a breach. Everything is placed relative to the centre and the door's direction (see
 * {@link Layout}).
 */
public final class Bunker {
    private Bunker() {
    }

    // ------------------------------------------------------------------ building

    /** Builds a new bunker here (the old one, if any, stays where it is: it is just not the bunker any more). */
    /** True when (x, z) is on the bunker's platform or within {@code margin} blocks of its edge. */
    public static boolean onPlatform(net.minecraft.world.level.Level level, double x, double z, double margin) {
        if (level.getServer() == null || level != level.getServer().overworld()) {
            return false;
        }
        TsunamiData d = TsunamiData.get(level.getServer());
        if (d == null || !d.bunker) {
            return false;
        }
        double dx = x - (d.cx + 0.5);
        double dz = z - (d.cz + 0.5);
        double r = Layout.PLATFORM + margin;
        return dx * dx + dz * dz < r * r;
    }

    public static void create(ServerLevel level, BlockPos centre, Direction facing) {
        MinecraftServer server = level.getServer();
        TsunamiData d = TsunamiData.get(server);
        d.bunker = true;
        d.cx = centre.getX();
        d.base = centre.getY();
        d.cz = centre.getZ();
        d.facing = facing;
        d.townYaw = townYaw(level, centre);
        d.upgrades = 0;
        d.building.clear();
        d.holes.clear();
        d.doorOpen = false;
        d.clearRound();
        d.building.add("bunker");
        d.changed();
        Construction.start("bunker", level, domeBlocks(level, centre, facing), 160, centre.getX() + 0.5, centre.getZ() + 0.5, Layout.R + 0.5F, () -> {
            d.building.remove("bunker");
            d.changed();
            Game.bunkerReady(server);
        });
        Game.sync(server);
    }

    /** A village farther than this from the bunker does not count: it would stand behind the titan. */
    public static final double TOWN_REACH = 130.0;

    /**
     * The direction (a yaw, like the titan's) of a village near the bunker, or NaN: the first titan rises behind
     * it, so the wave runs over the village before it hits the dome.
     */
    private static float townYaw(ServerLevel level, BlockPos centre) {
        try {
            BlockPos town = level.findNearestMapStructure(net.minecraft.tags.StructureTags.VILLAGE, centre, 1, false);
            if (town == null) {
                return Float.NaN;
            }
            double dx = town.getX() - centre.getX();
            double dz = town.getZ() - centre.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist < Layout.PLATFORM + 4 || dist > TOWN_REACH) {
                return Float.NaN;
            }
            Tsunami.LOG.info("A village {} blocks from the bunker: the first titan rises behind it", Math.round(dist));
            return (float) Math.toDegrees(Math.atan2(-dx, dz));
        } catch (RuntimeException e) {
            Tsunami.LOG.warn("Could not look for a village near the bunker", e);
            return Float.NaN;
        }
    }

    /** Puts back a job that was cut short by a stop of the server. */
    public static void resume(MinecraftServer server) {
        TsunamiData d = TsunamiData.get(server);
        if (!d.bunker || d.building.isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        for (String id : new ArrayList<>(d.building)) {
            if (id.equals("bunker")) {
                d.building.remove(id);
                create(level, d.centre(), d.facing);
                return;
            }
            Upgrade u = Upgrade.byId(id);
            if (u != null) {
                d.building.remove(id);
                d.upgrades &= ~u.bit();
                build(level, d, u);
            }
        }
    }

    private static boolean replaceable(BlockState s) {
        return s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)
                || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SNOW);
    }

    /** The platform, its feet in the ground, the dome, the door, the keypads, the console and the dome's pads. */
    static List<Construction.Place> domeBlocks(ServerLevel level, BlockPos c, Direction f) {
        List<Construction.Place> out = new ArrayList<>();
        BlockState plate = ModBlocks.PLATE.defaultBlockState();
        BlockState wall = ModBlocks.WALL.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int r = Layout.PLATFORM;
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                double dist = Math.sqrt(x * x + z * z);
                if (dist > r + 0.5) {
                    continue;
                }
                // the feet: down to solid ground (at most 24 blocks)
                for (int y = -2; y >= -26; y--) {
                    BlockPos p = Layout.world(c, f, x, y, z);
                    if (!replaceable(level.getBlockState(p))) {
                        break;
                    }
                    if (dist > r - 1.5 || (Math.abs(x) % 6 == 0 && Math.abs(z) % 6 == 0) || y == -2) {
                        out.add(new Construction.Place(p, wall));
                    }
                }
                boolean rim = dist > r - 0.5;
                boolean light = !rim && Math.abs(dist - 8.0) < 0.5 && (x == 0 || z == 0 || Math.abs(x) == Math.abs(z));
                out.add(new Construction.Place(Layout.world(c, f, x, -1, z), rim ? wall : light ? ModBlocks.LIGHT.defaultBlockState() : plate));
                // clear above the platform
                for (int y = 0; y <= Layout.R + 6; y++) {
                    if (!Layout.shell(x, y, z)) {
                        out.add(new Construction.Place(Layout.world(c, f, x, y, z), air));
                    }
                }
            }
        }
        // the dome
        Direction.Axis doorAxis = f.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z;
        for (int y = 0; y < Layout.R; y++) {
            for (int x = -Layout.R; x <= Layout.R; x++) {
                for (int z = -Layout.R; z <= Layout.R; z++) {
                    if (!Layout.shell(x, y, z)) {
                        continue;
                    }
                    BlockState s;
                    if (Layout.door(x, y, z)) {
                        s = ModBlocks.DOOR.defaultBlockState().setValue(AirlockBlock.PART, doorPart(c, f, x, y, doorAxis)).setValue(AirlockBlock.AXIS, doorAxis)
                                .setValue(AirlockBlock.OPEN, false);
                    } else if (Layout.frame(x, y, z)) {
                        s = ModBlocks.FRAME.defaultBlockState();
                    } else {
                        s = ModBlocks.GLASS.defaultBlockState();
                    }
                    out.add(new Construction.Place(Layout.world(c, f, x, y, z), s));
                }
            }
        }
        // keypads, console, the dome's pads
        out.add(new Construction.Place(at(c, f, Layout.KEYPAD_OUT),
                ModBlocks.KEYPAD.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f)));
        out.add(new Construction.Place(at(c, f, Layout.KEYPAD_IN),
                ModBlocks.KEYPAD.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f.getOpposite())));
        out.add(new Construction.Place(at(c, f, Layout.CONSOLE),
                ModBlocks.CONSOLE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f.getCounterClockWise())));
        for (int p = 1; p < 4; p++) {
            out.add(new Construction.Place(at(c, f, Layout.pad(0, p)), ModBlocks.PAD.defaultBlockState()));
        }
        return out;
    }

    private static BlockPos at(BlockPos c, Direction f, int[] local) {
        return Layout.world(c, f, local[0], local[1], local[2]);
    }

    /** An underground floor: floor, walls, ceiling with lights, pads, the shaft and its pads, the elevator panel. */
    static List<Construction.Place> floorBlocks(BlockPos c, Direction f, int floor, boolean lights) {
        List<Construction.Place> out = new ArrayList<>();
        int feet = Layout.feet(floor);
        int inner = Layout.inner(floor);
        int top = feet + Layout.height(floor);
        BlockState plate = ModBlocks.PLATE.defaultBlockState();
        BlockState wall = ModBlocks.WALL.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState light = ModBlocks.LIGHT.defaultBlockState().setValue(LitBlock.LIT, lights);
        for (int x = -inner - 1; x <= inner + 1; x++) {
            for (int z = -inner - 1; z <= inner + 1; z++) {
                double dist = Math.sqrt(x * x + z * z);
                if (dist > inner + 1.5) {
                    continue;
                }
                boolean in = dist <= inner + 0.5;
                boolean shaft = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                for (int y = feet - 1; y <= top; y++) {
                    BlockState s;
                    if (!in) {
                        s = wall;
                    } else if (y == feet - 1) {
                        s = shaft ? elevatorPad(x, z) : plate;
                    } else if (y == top) {
                        boolean lamp = !shaft && ((Math.abs(dist - (inner - 3)) < 0.5 && (x == 0 || z == 0 || Math.abs(x) == Math.abs(z)))
                                || (Math.abs(x) == 2 && Math.abs(z) == 2));
                        s = shaft ? air : lamp ? light : plate;
                    } else {
                        s = air;
                    }
                    out.add(new Construction.Place(Layout.world(c, f, x, y, z), s));
                }
            }
        }
        // the slab between this floor and the one above: the shaft goes through it
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                int above = Layout.feet(floor - 1) - 1;
                for (int y = top + 1; y < above; y++) {
                    out.add(new Construction.Place(Layout.world(c, f, x, y, z), air));
                }
                out.add(new Construction.Place(Layout.world(c, f, x, above, z), elevatorPad(x, z)));
            }
            // walls round the shaft through the slab
        }
        for (int p = 0; p < 4; p++) {
            out.add(new Construction.Place(at(c, f, Layout.pad(floor, p)), ModBlocks.PAD.defaultBlockState()));
        }
        out.add(new Construction.Place(Layout.world(c, f, Layout.PANEL[0], feet, Layout.PANEL[2]),
                ModBlocks.ELEVATOR_PANEL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f.getCounterClockWise())));
        if (floor == 1) {
            out.add(new Construction.Place(Layout.world(c, f, Layout.PANEL[0], 0, Layout.PANEL[2]),
                    ModBlocks.ELEVATOR_PANEL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f.getCounterClockWise())));
        }
        return out;
    }

    private static BlockState elevatorPad(int x, int z) {
        return ModBlocks.ELEVATOR_PAD.defaultBlockState().setValue(com.tsunami.block.ElevatorPadBlock.CENTER, x == 0 && z == 0);
    }

    // ------------------------------------------------------------------ buying

    /** What happens when an upgrade is bought: rooms and floors build themselves, the rest switches on. */
    static void build(ServerLevel level, TsunamiData d, Upgrade u) {
        MinecraftServer server = level.getServer();
        BlockPos c = d.centre();
        Direction f = d.facing;
        d.upgrades |= u.bit();
        d.changed();
        Runnable done = () -> {
            d.building.remove(u.id);
            d.changed();
            finished(level, d, u);
            Game.syncTeam(server);
            Game.sync(server);
        };
        int floor = u.digsFloor();
        if (floor > 0) {
            d.building.add(u.id);
            Construction.start(u.id, level, floorBlocks(c, f, floor, d.has(Upgrade.LUCI)), 220, c.getX() + 0.5, c.getZ() + 0.5,
                    Layout.inner(floor) + 0.5F, done);
        } else if (u.floor >= 0) {
            d.building.add(u.id);
            List<Construction.Place> places = new ArrayList<>();
            for (int pad : u.pads()) {
                places.addAll(RoomTemplates.place(server, u, c, f, pad));
            }
            int[] p0 = Layout.pad(u.floor, u.pads()[0]);
            BlockPos at = Layout.world(c, f, p0[0], p0[1], p0[2]);
            Construction.start(u.id, level, places, 6, at.getX() + 0.5, at.getZ() + 0.5, 3.5F, done);
        } else {
            switch (u) {
                case VETRO -> {
                    d.building.add(u.id);
                    List<Construction.Place> glass = new ArrayList<>();
                    forShell(d, (x, y, z) -> {
                        BlockPos p = Layout.world(c, f, x, y, z);
                        if (level.getBlockState(p).is(ModBlocks.GLASS)) {
                            glass.add(new Construction.Place(p, ModBlocks.REINFORCED_GLASS.defaultBlockState()));
                        }
                    });
                    Construction.start(u.id, level, glass, 14, c.getX() + 0.5, c.getZ() + 0.5, Layout.R + 0.6F, done);
                }
                case ALLARME -> {
                    d.building.add(u.id);
                    List<Construction.Place> sirens = new ArrayList<>();
                    for (int[] s : Layout.SIRENS) {
                        sirens.add(new Construction.Place(at(c, f, s), ModBlocks.SIREN.defaultBlockState()));
                    }
                    Construction.start(u.id, level, sirens, 1, c.getX() + 0.5, c.getZ() + 0.5, Layout.PLATFORM, done);
                }
                default -> done.run();
            }
        }
        Game.syncTeam(server);
        Game.sync(server);
    }

    /** After a job: lights, turrets, the reactor... */
    private static void finished(ServerLevel level, TsunamiData d, Upgrade u) {
        switch (u) {
            case LUCI -> lights(level, d, true);
            case TORRETTE -> Turrets.place(level, d);
            case REATTORE -> Rooms.reactor(level, d);
            case GENERATORE -> Rooms.light(level, d, Upgrade.GENERATORE, ModBlocks.GENERATOR, true);
            case LETTI -> Rooms.bedsReady(level, d);
            default -> {
            }
        }
        if (u.digsFloor() > 0) {
            lights(level, d, d.has(Upgrade.LUCI));
        }
        Boosts.built(level, d, u);
    }

    public static MutableComponent price(int[] cost) {
        MutableComponent c = Component.empty();
        boolean first = true;
        for (int i = 0; i < cost.length; i++) {
            if (cost[i] > 0) {
                if (!first) {
                    c.append(" ");
                }
                first = false;
                c.append(Element.byIndex(i).amount(cost[i]));
            }
        }
        return c;
    }

    private static final java.util.ArrayDeque<Upgrade> GRANTS = new java.util.ArrayDeque<>();

    /** Gives an upgrade for free, after what it needs (the command); one job at a time. Returns how many were queued. */
    public static int grant(ServerLevel level, Upgrade u) {
        TsunamiData d = TsunamiData.get(level.getServer());
        if (!d.bunker || d.has(u) || GRANTS.contains(u)) {
            return 0;
        }
        int n = 0;
        if (u.needs != null) {
            n += grant(level, u.needs);
        }
        GRANTS.add(u);
        return n + 1;
    }

    /** The free upgrades of the command start one after the other (a room must not be built while its floor is). */
    public static void tickGrants(ServerLevel level) {
        if (GRANTS.isEmpty() || Construction.anyBusy()) {
            return;
        }
        TsunamiData d = TsunamiData.get(level.getServer());
        Upgrade u = GRANTS.poll();
        if (d.bunker && !d.has(u)) {
            build(level, d, u);
        }
    }

    /** Tries to buy; tells the player why not. */
    public static boolean buy(ServerPlayer player, Upgrade u) {
        MinecraftServer server = player.level().getServer();
        TsunamiData d = TsunamiData.get(server);
        if (!d.bunker) {
            return false;
        }
        if (d.has(u)) {
            player.sendOverlayMessage(Component.translatable("tsunami.buy.already", Component.translatable(u.key())));
            return false;
        }
        if (u.needs != null && !d.has(u.needs)) {
            player.sendOverlayMessage(Component.translatable("tsunami.buy.needs", Component.translatable(u.needs.key())).withStyle(ChatFormatting.RED));
            return false;
        }
        if (u.needs != null && d.building.contains(u.needs.id)) {
            player.sendOverlayMessage(Component.translatable("tsunami.buy.wait", Component.translatable(u.needs.key())).withStyle(ChatFormatting.YELLOW));
            return false;
        }
        if (!d.canPay(u.cost())) {
            player.sendOverlayMessage(Component.translatable("tsunami.buy.poor", price(u.cost())).withStyle(ChatFormatting.RED));
            player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7F, 1.0F);
            return false;
        }
        if (d.phase.flooded() && u.floor < 0 && u != Upgrade.LUCI) {
            player.sendOverlayMessage(Component.translatable("tsunami.buy.not_now").withStyle(ChatFormatting.RED));
            return false;
        }
        d.pay(u.cost());
        build(server.overworld(), d, u);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.translatable("tsunami.buy.done", player.getDisplayName(), Component.translatable(u.key()).withStyle(ChatFormatting.AQUA)));
        }
        server.overworld().playSound(null, player.blockPosition(), ModSounds.BUY, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    // ------------------------------------------------------------------ the pads and the console

    /**
     * The door's part in the world: row 0 at the top; column 0 at the lowest x (door along x) or the lowest z
     * (along z), because the models of the side columns carry the frame on their outer edge.
     */
    static int doorPart(BlockPos c, Direction f, int x, int y, Direction.Axis axis) {
        BlockPos here = Layout.world(c, f, x, y, Layout.DOOR_Z);
        BlockPos middle = Layout.world(c, f, 0, y, Layout.DOOR_Z);
        int col = (axis == Direction.Axis.X ? here.getX() - middle.getX() : here.getZ() - middle.getZ()) + 1;
        return (2 - y) * 3 + col;
    }

    public static void usePad(ServerPlayer player, BlockPos pos) {
        TsunamiData d = TsunamiData.get(player.level().getServer());
        if (!d.bunker) {
            return;
        }
        int[] l = Layout.local(d.centre(), d.facing, pos);
        int floor = Layout.floorAt(l[1] + 1);
        if (floor < 0) {
            return;
        }
        int slot = Layout.padSlot(floor, l[0], l[2]);
        Upgrade u = slot < 0 ? null : Upgrade.at(floor, slot);
        if (u == null) {
            return;
        }
        if (d.has(u)) {
            if (!d.building.contains(u.id)) {
                player.sendOverlayMessage(Component.translatable("tsunami.buy.already", Component.translatable(u.key())));
            }
            return;
        }
        if (player.isShiftKeyDown()) {
            buy(player, u);
        } else {
            player.sendOverlayMessage(Component.translatable("tsunami.pad.info", Component.translatable(u.key()).withStyle(ChatFormatting.AQUA),
                    price(u.cost())));
            player.level().playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6F, 1.6F);
        }
    }

    public static void openConsole(ServerPlayer player) {
        Game.syncTeam(player.level().getServer());
        Net.send(player, new Net.OpenScreen(Screens.CONSOLE));
        player.level().playSound(null, player.blockPosition(), ModSounds.CONSOLE_OPEN, SoundSource.BLOCKS, 0.7F, 1.0F);
    }

    // ------------------------------------------------------------------ the door

    public static boolean doorLocked(TsunamiData d, long now) {
        if (d.phase == Phase.WAVE || d.phase == Phase.FLOOD) {
            return true;
        }
        return d.phase == Phase.RECEDE && Game.level(d, now) > d.base + 1.0F;
    }

    public static void toggleDoor(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        TsunamiData d = TsunamiData.get(server);
        if (!d.bunker) {
            return;
        }
        ServerLevel level = server.overworld();
        if (doorLocked(d, level.getGameTime()) && !d.doorOpen) {
            player.sendOverlayMessage(Component.translatable("tsunami.door.locked").withStyle(ChatFormatting.RED));
            level.playSound(null, player.blockPosition(), ModSounds.KEYPAD_ERROR, SoundSource.BLOCKS, 1.0F, 1.0F);
            return;
        }
        setDoor(level, d, !d.doorOpen);
        level.playSound(null, player.blockPosition(), ModSounds.KEYPAD, SoundSource.BLOCKS, 0.8F, 1.0F);
    }

    public static void setDoor(ServerLevel level, TsunamiData d, boolean open) {
        d.doorOpen = open;
        d.changed();
        BlockPos c = d.centre();
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 2; y++) {
                BlockPos p = Layout.world(c, d.facing, x, y, Layout.DOOR_Z);
                BlockState s = level.getBlockState(p);
                if (s.is(ModBlocks.DOOR)) {
                    level.setBlock(p, s.setValue(AirlockBlock.OPEN, open), Block.UPDATE_ALL);
                }
            }
        }
        BlockPos mid = Layout.world(c, d.facing, 0, 1, Layout.DOOR_Z);
        level.playSound(null, mid, open ? ModSounds.DOOR_OPEN : ModSounds.DOOR_CLOSE, SoundSource.BLOCKS, 1.2F, 1.0F);
        level.sendParticles(ParticleTypes.CLOUD, mid.getX() + 0.5, mid.getY() + 0.5, mid.getZ() + 0.5, 12, 0.8, 1.0, 0.8, 0.02);
        Game.sync(level.getServer());
    }

    // ------------------------------------------------------------------ lights

    public static void lights(ServerLevel level, TsunamiData d, boolean on) {
        BlockPos c = d.centre();
        for (int y = Layout.feet(Layout.DEEPEST) - 1; y <= Layout.R; y++) {
            for (int x = -Layout.PLATFORM; x <= Layout.PLATFORM; x++) {
                for (int z = -Layout.PLATFORM; z <= Layout.PLATFORM; z++) {
                    BlockPos p = c.offset(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (s.is(ModBlocks.LIGHT) && s.getValue(LitBlock.LIT) != on) {
                        level.setBlock(p, s.setValue(LitBlock.LIT, on), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ cracks and breaches

    interface ShellVisitor {
        void visit(int x, int y, int z);
    }

    static void forShell(TsunamiData d, ShellVisitor v) {
        for (int y = 0; y < Layout.R; y++) {
            for (int x = -Layout.R; x <= Layout.R; x++) {
                for (int z = -Layout.R; z <= Layout.R; z++) {
                    if (Layout.shell(x, y, z) && !Layout.door(x, y, z)) {
                        v.visit(x, y, z);
                    }
                }
            }
        }
    }

    /** The glass of the dome in a fixed order for this round (so the same panes keep cracking). */
    private static List<BlockPos> glassInOrder(ServerLevel level, TsunamiData d) {
        List<BlockPos> glass = new ArrayList<>();
        BlockPos c = d.centre();
        forShell(d, (x, y, z) -> {
            BlockPos p = Layout.world(c, d.facing, x, y, z);
            if (DomeGlassBlock.isGlass(level.getBlockState(p).getBlock())) {
                glass.add(p);
            }
        });
        // the side of the titan cracks first
        double tx = d.tx - (c.getX() + 0.5);
        double tz = d.tz - (c.getZ() + 0.5);
        double tl = Math.max(1e-3, Math.sqrt(tx * tx + tz * tz));
        long seed = d.tsunamis * 31L + 7;
        glass.sort(Comparator.comparingDouble(p -> {
            double px = p.getX() + 0.5 - (c.getX() + 0.5);
            double pz = p.getZ() + 0.5 - (c.getZ() + 0.5);
            double pl = Math.max(1e-3, Math.sqrt(px * px + pz * pz));
            double facingTitan = (px * tx + pz * tz) / (pl * tl);
            long h = Mth.getSeed(p.getX(), p.getY(), p.getZ()) ^ seed;
            return -facingTitan + (((h >>> 16) & 1023) / 1023.0) * 1.2;
        }));
        return glass;
    }

    private static final int CRACK_ID = -2_000_000;
    private static final int MOST_CRACKS = 64;
    private static int shownCracks;

    /** Shows the cracks for the dome's integrity (call it every few seconds: the clients forget them after 20 s). */
    public static void cracks(ServerLevel level, TsunamiData d) {
        float damage = 100.0F - d.integrity;
        int n = damage <= 3.0F ? 0 : Math.min(MOST_CRACKS, (int) (damage / 100.0F * MOST_CRACKS) + 2);
        List<BlockPos> glass = glassInOrder(level, d);
        n = Math.min(n, glass.size());
        for (int i = 0; i < n; i++) {
            // the first panes crack more
            int stage = Mth.clamp((int) (damage / 10.0F) - i / 12 + (i % 3 == 0 ? 1 : 0), 0, 9);
            level.destroyBlockProgress(CRACK_ID - i, glass.get(i), stage);
        }
        for (int i = n; i < shownCracks; i++) {
            if (i < glass.size()) {
                level.destroyBlockProgress(CRACK_ID - i, glass.get(i), -1);
            }
        }
        shownCracks = n;
    }

    public static void clearCracks(ServerLevel level, TsunamiData d) {
        List<BlockPos> glass = glassInOrder(level, d);
        for (int i = 0; i < Math.min(Math.max(shownCracks, MOST_CRACKS), glass.size()); i++) {
            level.destroyBlockProgress(CRACK_ID - i, glass.get(i), -1);
        }
        shownCracks = 0;
    }

    /** The dome gives way: a cluster of panes on the titan's side blows in. */
    public static void breach(ServerLevel level, TsunamiData d) {
        List<BlockPos> glass = glassInOrder(level, d);
        BlockPos c = d.centre();
        // the weakest pane at mid height, and the glass around it
        BlockPos centre = null;
        for (BlockPos p : glass) {
            int y = p.getY() - c.getY();
            if (y >= 2 && y <= 6) {
                centre = p;
                break;
            }
        }
        if (centre == null && !glass.isEmpty()) {
            centre = glass.get(0);
        }
        if (centre == null) {
            return;
        }
        final BlockPos hole = centre;
        glass.sort(Comparator.comparingDouble(p -> p.distSqr(hole)));
        int n = 8 + level.getRandom().nextInt(6);
        for (int i = 0; i < Math.min(n, glass.size()); i++) {
            BlockPos p = glass.get(i);
            if (p.distSqr(hole) > 9) {
                break;
            }
            level.destroyBlockProgress(CRACK_ID - 500 - i, p, -1);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            d.holes.add(p);
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.GLASS.defaultBlockState()),
                    p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 20, 0.4, 0.4, 0.4, 0.2);
        }
        level.playSound(null, hole, ModSounds.GLASS_BREACH, SoundSource.BLOCKS, 3.0F, 0.8F);
        level.playSound(null, hole, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 3.0F, 0.6F);
        d.changed();
        Tsunami.LOG.info("The dome gave way at {} ({} panes)", hole.toShortString(), d.holes.size());
    }

    /** After the flood: the glass grows back, the cracks close. */
    public static void repair(ServerLevel level, TsunamiData d) {
        BlockState glass = d.has(Upgrade.VETRO) ? ModBlocks.REINFORCED_GLASS.defaultBlockState() : ModBlocks.GLASS.defaultBlockState();
        List<Construction.Place> places = new ArrayList<>();
        for (BlockPos p : d.holes) {
            places.add(new Construction.Place(p, glass));
        }
        d.holes.clear();
        clearCracks(level, d);
        d.integrity = 100.0F;
        d.changed();
        if (!places.isEmpty()) {
            BlockPos c = d.centre();
            Construction.start("repair", level, places, 1, c.getX() + 0.5, c.getZ() + 0.5, Layout.R + 0.5F, null);
        }
    }

    /** Is a position part of the bunker (the waves and the town's damage leave it alone)? */
    public static boolean protects(TsunamiData d, BlockPos pos) {
        if (!d.bunker) {
            return false;
        }
        int dx = pos.getX() - d.cx;
        int dz = pos.getZ() - d.cz;
        int dy = pos.getY() - d.base;
        return dx * dx + dz * dz <= (Layout.PLATFORM + 2) * (Layout.PLATFORM + 2) && dy >= Layout.feet(Layout.DEEPEST) - 3 && dy <= Layout.R + 8;
    }

    /** The ground height where a bunker would stand at (x, z). */
    public static int groundAt(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Sends a ring of white light round the bunker (a nice touch when it is done). */
    public static void glow(ServerLevel level, TsunamiData d) {
        Fx.ring(level, d.cx + 0.5, d.base + 0.2, d.cz + 0.5, Layout.PLATFORM);
    }
}
