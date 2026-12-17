package com.prigioni.prison;

import com.prigioni.ModSounds;
import com.prigioni.Prigioni;
import com.prigioni.block.ModBlocks;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.defense.Turret;
import com.prigioni.event.Fires;
import com.prigioni.event.Raids;
import com.prigioni.event.Riots;
import com.prigioni.market.Market;
import com.prigioni.net.Net;
import com.prigioni.net.Sync;
import com.prigioni.npc.Guard;
import com.prigioni.npc.Prisoner;
import com.prigioni.server.ModRules;
import com.prigioni.util.Fx;
import com.prigioni.util.Labels;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The two prisons as a game: the complex is prepared once, each prison changes level by rebuilding itself, the
 * terminal sells the next level, the alarms sound, the guards share out the searches and the posts.
 */
public final class Prisons {
    private Prisons() {
    }

    public static final String JOB_GROUND = "ground";
    public static final String JOB_MARKET = "market";
    /** How long a level takes to build itself, by level (seconds). */
    public static final float[] BUILD_SECONDS = {4.0F, 10.0F, 14.0F, 18.0F, 20.0F, 22.0F, 26.0F};
    /** An alarm lasts this long (ticks) unless the escapees are all back. */
    public static final int ALARM_TICKS = 20 * 40;
    /** Reward for an escapee caught by a director, per level. */
    public static final long CATCH_REWARD = 1_000L;
    /** A block of the prison put back by the terminal's repair. */
    public static final long REPAIR_PER_BLOCK = 20L;

    public static String job(Side side) {
        return "prison_" + side.id();
    }

    // ------------------------------------------------------------------ the complex

    /** Builds the whole complex in front of the player: the road at their feet, the plots beyond it. */
    public static void prepare(ServerPlayer player) {
        Direction facing = player.getDirection();
        BlockPos feet = player.blockPosition().below();
        Direction right = facing.getClockWise();
        // the player ends up on the road's near edge, in front of the market
        BlockPos origin = feet.relative(facing, 9).relative(right, -(Complex.MARKET_U + Complex.MARKET_W / 2));
        prepare(player.level().getServer(), origin, facing);
    }

    public static void prepare(MinecraftServer server, BlockPos origin, Direction facing) {
        PrisonData data = PrisonData.get(server);
        ServerLevel level = server.overworld();
        data.built = true;
        data.origin = origin;
        data.facing = facing;
        for (Side side : Side.ALL) {
            Prison p = data.prison(side);
            p.tier = 0;
            p.cash = side == Side.RICH ? level.getGameRules().get(ModRules.START_RICH_CASH) : 0L;
            p.earned = 0;
            p.cells.clear();
            p.supers.clear();
            p.anger = 0;
            p.rioting = false;
            p.alarmUntil = 0;
            p.boss = null;
            p.raidUntil = 0;
            p.busCount = 0;
        }
        data.changed();
        Complex c = data.complex();
        // the old people of a previous complex go away
        AABB all = c.area(Complex.ROAD_U0, Complex.ROAD_U1 - Complex.ROAD_U0 + 1, Complex.ROAD_FROM - 4, Complex.PLOT_D + 4, 4, 40);
        for (Entity e : level.getEntitiesOfClass(Entity.class, all, e -> e instanceof com.prigioni.npc.Npc || e instanceof Turret
                || e.entityTags().contains(Labels.TAG))) {
            e.discard();
        }
        Fx.banner(server, "prigioni.banner.preparing", 0xFFD84A, 80, Fx.SOUND_UPGRADE);
        Builder.start(Builder.ground(JOB_GROUND, level, c, 40), () -> afterGround(server));
        Sync.dirty();
    }

    private static void afterGround(MinecraftServer server) {
        ServerLevel level = server.overworld();
        int poor = Math.max(1, Math.min(6, level.getGameRules().get(ModRules.START_POOR)));
        int rich = Math.max(1, Math.min(6, level.getGameRules().get(ModRules.START_RICH)));
        setTier(server, Side.POOR, poor, 8.0F);
        setTier(server, Side.RICH, rich, 10.0F);
        buildMarket(server);
    }

    public static void buildMarket(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Complex c = Places.complex(server);
        Layout l = Places.marketLayout(server);
        if (c == null || l == null) {
            return;
        }
        Map<BlockPos, Builder.Put> target = Builder.blocks(level, "market", c, Complex.MARKET_U, Complex.MARKET_W, l.groundY);
        if (target == null) {
            return;
        }
        Labels.clear(level, c.market().inflate(2.0), "market");
        Builder.start(Builder.rebuild(JOB_MARKET, level, target, 6.0F), () -> Market.ready(server));
    }

    // ------------------------------------------------------------------ levels

    public static float buildProgress(Side side) {
        return Builder.progress(job(side));
    }

    /**
     * Turns a prison into another level: everybody inside walks out to the road and waits, the prison rebuilds
     * itself (a few seconds), then the prisoners walk back to their cells. False if the template is missing.
     */
    public static boolean setTier(MinecraftServer server, Side side, int tier, float seconds) {
        ServerLevel level = server.overworld();
        Complex c = Places.complex(server);
        Tier t = Tier.of(tier);
        if (c == null || t.template == null) {
            return false;
        }
        Layout l = Layout.get(server, t.template);
        if (l == null) {
            Prigioni.LOG.error("Missing layout {}", t.template);
            return false;
        }
        Map<BlockPos, Builder.Put> target = Builder.blocks(level, t.template, c, Complex.plotU(side), Complex.PLOT_W, l.groundY);
        if (target == null) {
            return false;
        }
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        // what has to survive the rebuild: the canteen's food, the turrets, the furniture players bought
        List<ItemStack> food = takeCanteen(server, side);
        List<ItemStack> furniture = takeFurniture(level, c, side, target);
        int turrets = packTurrets(level, c, side);
        evacuate(server, level, c, side);
        Labels.clear(level, c.plot(side).inflate(2.0, 8.0, 2.0), "prison_" + side.id());
        p.buildTo = tier;
        p.buildStart = level.getGameTime();
        p.rioting = false;
        p.alarmUntil = 0;
        data.changed();
        Sync.dirty();
        Builder.start(Builder.rebuild(job(side), level, target, seconds), () -> finishTier(server, side, tier, food, furniture, turrets));
        return true;
    }

    private static void finishTier(MinecraftServer server, Side side, int tier, List<ItemStack> food, List<ItemStack> furniture, int turrets) {
        ServerLevel level = server.overworld();
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        Tier t = Tier.of(tier);
        int old = p.tier;
        p.tier = tier;
        p.buildTo = -1;
        Layout l = Places.layout(server, side);
        int supers = l == null ? 0 : l.superCells.size();
        int cells = l == null ? t.cells : Math.min(t.cells, l.cells.size());
        List<UUID> outOfRoom = p.resize(cells, supers);
        data.changed();
        Complex c = Places.complex(server);
        // the people waiting on the road go back in (those without room go home)
        for (Prisoner pr : level.getEntitiesOfClass(Prisoner.class, c.plot(side).inflate(4.0, 6.0, 16.0), e -> e.side() == side)) {
            if (outOfRoom.contains(pr.getUUID())) {
                pr.release(level, server);
            } else if (pr.state() == Prisoner.State.OUTSIDE) {
                int i = pr.superCell() ? p.superOf(pr.getUUID()) : p.cellOf(pr.getUUID());
                pr.assign(i, pr.superCell() && i >= 0);
                pr.goToCell();
            }
        }
        for (Guard g : level.getEntitiesOfClass(Guard.class, c.plot(side).inflate(4.0, 6.0, 16.0), e -> e.side() == side)) {
            g.resetPost();
        }
        Inmates.afterRebuild(server, side);
        if (old == 0 && food.isEmpty()) {
            // a new prison (or one rebuilt from the ruins) starts with a couple of meals in the canteen
            food = starterFood(t, cells);
        }
        putCanteen(server, side, food);
        placeTurrets(level, c, side, turrets);
        giveBack(server, side, furniture);
        nameLabel(server, side);
        Census.refresh(server);
        Vec3 centre = Places.centre(c, side);
        Fx.send(level, Fx.UPGRADE, null, null, centre, 30.0F, 160.0);
        level.playSound(null, centre.x, centre.y, centre.z, ModSounds.UPGRADE_DONE, SoundSource.BLOCKS, 3.0F, 1.0F);
        if (tier > old && old > 0) {
            Fx.banner(server, "prigioni.banner.upgraded", side.colour, 90, Fx.SOUND_UPGRADE, side.prisonKey(), t.key());
        } else if (old == 0 && tier > 0 && data.nukeAt > 0) {
            Fx.banner(server, "prigioni.banner.rebuilt", side.colour, 90, Fx.SOUND_UPGRADE, side.prisonKey());
        }
        Sync.dirty();
    }

    /** The name of the prison floating over its gate. */
    public static void nameLabel(MinecraftServer server, Side side) {
        ServerLevel level = server.overworld();
        Complex c = Places.complex(server);
        Layout l = Places.layout(server, side);
        if (c == null || l == null || l.nameSpot == null) {
            return;
        }
        Prison p = PrisonData.get(server).prison(side);
        Vec3 at = Places.stand(c, side, l, l.nameSpot).add(0.0, 0.2, 0.0);
        Labels.clear(level, new AABB(at, at).inflate(3.0), "prison_" + side.id());
        Component name = Component.translatable("prigioni.prison_name", side.prisonName(), p.tierEnum().title())
                .withStyle(s -> s.withColor(side.colour).withBold(true));
        Labels.put(level, at, name, "prison_" + side.id(), 2.2F, 0x60000000);
    }

    /** The prisoners and guards wait on the road while the prison rebuilds itself; players inside are taken out. */
    private static void evacuate(MinecraftServer server, ServerLevel level, Complex c, Side side) {
        AABB plot = c.plot(side).inflate(1.0, 4.0, 1.0);
        int u0 = Complex.plotU(side) + 2;
        int k = 0;
        for (Prisoner p : level.getEntitiesOfClass(Prisoner.class, plot, e -> e.side() == side)) {
            if (p.state() == Prisoner.State.RIDING || p.isPassenger()) {
                continue;
            }
            int row = k / 52;
            p.evacuate(c.point(u0 + k % 52, 1.0, -1.5 - row));
            k++;
        }
        int g = 0;
        for (Guard guard : level.getEntitiesOfClass(Guard.class, plot, e -> e.side() == side)) {
            guard.poofTo(c.point(u0 + 1 + (g * 3) % 52, 1.0, -3.5));
            guard.resetPost();
            g++;
        }
        for (ServerPlayer sp : level.players()) {
            if (plot.contains(sp.position()) && !sp.isSpectator()) {
                Vec3 to = c.point(c.u(sp.position()), 1.0, ModData.prisonerSide(sp) == side ? -1.5 : -5.5);
                sp.teleportTo(to.x, to.y, to.z);
                if (ModData.prisonerSide(sp) == side) {
                    Inmates.waitOutside(sp);
                }
            }
        }
    }

    // ------------------------------------------------------------------ what survives a rebuild

    private static List<ItemStack> takeCanteen(MinecraftServer server, Side side) {
        List<ItemStack> out = new ArrayList<>();
        BlockPos pos = Places.canteen(server, side);
        if (pos == null) {
            return out;
        }
        BlockEntity be = server.overworld().getBlockEntity(pos);
        if (be instanceof Container box) {
            for (int i = 0; i < box.getContainerSize(); i++) {
                ItemStack s = box.removeItemNoUpdate(i);
                if (!s.isEmpty()) {
                    out.add(s);
                }
            }
            box.setChanged();
        }
        return out;
    }

    /** A full prison's two meals (at least 16): baked potatoes in the poor levels, pizza from the Diamante up. */
    private static List<ItemStack> starterFood(Tier t, int cells) {
        List<ItemStack> out = new ArrayList<>();
        net.minecraft.world.item.Item what = t.level >= 5 ? com.prigioni.item.ModItems.PIZZA : net.minecraft.world.item.Items.BAKED_POTATO;
        int left = Math.max(16, cells * 2);
        while (left > 0) {
            int n = Math.min(left, 64);
            out.add(new ItemStack(what, n));
            left -= n;
        }
        return out;
    }

    private static void putCanteen(MinecraftServer server, Side side, List<ItemStack> food) {
        BlockPos pos = Places.canteen(server, side);
        if (pos == null || food.isEmpty()) {
            return;
        }
        BlockEntity be = server.overworld().getBlockEntity(pos);
        if (be instanceof Container box) {
            int i = 0;
            for (ItemStack s : food) {
                while (i < box.getContainerSize() && !box.getItem(i).isEmpty()) {
                    i++;
                }
                if (i >= box.getContainerSize()) {
                    break;
                }
                box.setItem(i, s);
            }
            box.setChanged();
        }
    }

    /** The mod's furniture that players put in the prison (not in the level's template) goes back to them. */
    private static List<ItemStack> takeFurniture(ServerLevel level, Complex c, Side side, Map<BlockPos, Builder.Put> target) {
        List<ItemStack> out = new ArrayList<>();
        List<BlockPos> found = new ArrayList<>();
        Census.scan(level, c.plot(side), s -> s.is(ModBlocks.LASER_EMITTER) || s.is(ModBlocks.SECURITY_CAMERA) || s.is(ModBlocks.BENCH_PRESS)
                || s.is(ModBlocks.TREADMILL) || s.is(ModBlocks.MONITOR), found, 256);
        Layout old = Places.layout(level.getServer(), side);
        Map<BlockPos, Builder.Put> before = old == null ? Map.of()
                : Builder.blocks(level, old.name, c, Complex.plotU(side), Complex.PLOT_W, old.groundY);
        if (before == null) {
            before = Map.of();
        }
        for (BlockPos b : found) {
            BlockState s = level.getBlockState(b);
            Builder.Put was = before.get(b);
            if (was != null && was.state().getBlock() == s.getBlock()) {
                continue;
            }
            out.add(new ItemStack(s.getBlock().asItem()));
        }
        return out;
    }

    private static void giveBack(MinecraftServer server, Side side, List<ItemStack> items) {
        if (items.isEmpty()) {
            return;
        }
        List<ServerPlayer> directors = directors(server, side);
        Vec3 spawn = Places.spawn(server, side);
        for (ItemStack s : items) {
            if (!directors.isEmpty()) {
                ServerPlayer to = directors.get(0);
                if (!to.getInventory().add(s)) {
                    to.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
                }
            } else if (spawn != null) {
                net.minecraft.world.entity.item.ItemEntity ie = new net.minecraft.world.entity.item.ItemEntity(server.overworld(), spawn.x, spawn.y + 0.5,
                        spawn.z, s);
                server.overworld().addFreshEntity(ie);
            }
        }
        for (ServerPlayer d : directors) {
            d.sendSystemMessage(Component.translatable("prigioni.rebuild.furniture_back", items.size()).withStyle(ChatFormatting.GRAY));
        }
    }

    /** The turrets are taken down before a rebuild (their number is kept) and put on the new level's mounts. */
    private static int packTurrets(ServerLevel level, Complex c, Side side) {
        int n = 0;
        for (Turret t : level.getEntitiesOfClass(Turret.class, c.plot(side).inflate(2.0, 8.0, 2.0), e -> e.side() == side)) {
            t.discard();
            n++;
        }
        return n;
    }

    private static void placeTurrets(ServerLevel level, Complex c, Side side, int n) {
        if (n <= 0) {
            return;
        }
        List<BlockPos> mounts = Places.turretMounts(level.getServer(), side);
        Vec3 centre = Places.centre(c, side);
        int placed = 0;
        for (BlockPos m : mounts) {
            if (placed >= n) {
                break;
            }
            if (Staff.spawnTurret(level, side, m.above(), centre)) {
                placed++;
            }
        }
        if (placed < n) {
            giveBack(level.getServer(), side, List.of(new ItemStack(com.prigioni.item.ModItems.TURRET, n - placed)));
        }
    }

    // ------------------------------------------------------------------ the bomb

    /** What the bomb does to a prison: ruins, nobody left, a free Baracca from the terminal. */
    public static void ruin(MinecraftServer server, Side side) {
        ServerLevel level = server.overworld();
        Complex c = Places.complex(server);
        if (c == null) {
            return;
        }
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        Layout l = Places.layout(server, side);
        AABB plot = c.plot(side).inflate(2.0, 10.0, 2.0);
        for (Entity e : level.getEntitiesOfClass(Entity.class, plot, e -> e instanceof Prisoner pr && pr.side() == side
                || e instanceof Guard g && g.side() == side || e instanceof Turret t && t.side() == side)) {
            e.discard();
        }
        Labels.clear(level, plot, "prison_" + side.id());
        Inmates.freeAll(server, side);
        p.cells.clear();
        p.supers.clear();
        p.boss = null;
        p.rioting = false;
        p.anger = 0;
        p.alarmUntil = 0;
        p.raidUntil = 0;
        p.tier = 0;
        p.buildTo = -1;
        p.ruinedAt = level.getGameTime();
        data.changed();
        int groundY = l == null ? 3 : l.groundY;
        Builder.start(Builder.ruins(job(side), level, c, Complex.plotU(side), Complex.PLOT_W, Complex.PLOT_D, groundY, 40), () -> {
            Census.refresh(server);
            Sync.dirty();
        });
        Sync.dirty();
    }

    // ------------------------------------------------------------------ the terminal

    public static final int ACTION_UPGRADE = 0;
    public static final int ACTION_REPAIR = 1;
    public static final int ACTION_WITHDRAW = 2;
    public static final int ACTION_NUKE = 3;

    public static void openTerminal(ServerPlayer sp, BlockPos pos) {
        MinecraftServer server = sp.level().getServer();
        Side side = Places.plotAt(server, Vec3.atCenterOf(pos));
        if (side == null) {
            side = ModData.directorSide(sp);
        }
        if (side == null || ModData.directorSide(sp) != side && !sp.isCreative()) {
            denied(sp, "prigioni.terminal.not_yours");
            return;
        }
        sp.level().playSound(null, pos, ModSounds.TYPING, SoundSource.BLOCKS, 0.8F, 1.0F);
        openTerminal(sp, side);
    }

    public static void openTerminal(ServerPlayer sp, Side side) {
        MinecraftServer server = sp.level().getServer();
        int missing = missingBlocks(server, side).size();
        long cost = REPAIR_PER_BLOCK * missing;
        if (ServerPlayNetworking.canSend(sp, Net.OpenTerminal.TYPE)) {
            ServerPlayNetworking.send(sp, new Net.OpenTerminal(side.ordinal(), cost, missing));
        }
    }

    private static List<Builder.Put> missingBlocks(MinecraftServer server, Side side) {
        Complex c = Places.complex(server);
        Layout l = Places.layout(server, side);
        Prison p = PrisonData.get(server).prison(side);
        if (c == null || l == null || p.building()) {
            return List.of();
        }
        Map<BlockPos, Builder.Put> target = Builder.blocks(server.overworld(), l.name, c, Complex.plotU(side), Complex.PLOT_W, l.groundY);
        return target == null ? List.of() : Builder.missing(server.overworld(), target);
    }

    /** Puts back what is broken, for free (the command): how many blocks. */
    public static int repairFree(MinecraftServer server, Side side) {
        List<Builder.Put> missing = missingBlocks(server, side);
        if (!missing.isEmpty()) {
            Builder.start(Builder.repair(job(side) + "_repair", server.overworld(), missing), () -> {
                Census.refresh(server);
                Sync.dirty();
            });
        }
        return missing.size();
    }

    /** A button of the terminal. */
    public static void terminal(ServerPlayer sp, int action, long amount) {
        MinecraftServer server = sp.level().getServer();
        Side side = ModData.directorSide(sp);
        if (side == null) {
            denied(sp, "prigioni.terminal.not_yours");
            return;
        }
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        switch (action) {
            case ACTION_UPGRADE -> {
                if (p.building() || Builder.busy(job(side))) {
                    denied(sp, "prigioni.terminal.busy");
                    return;
                }
                if (p.tier >= 6) {
                    denied(sp, "prigioni.terminal.max");
                    return;
                }
                long cost = p.tier == 0 ? 0L : p.tierEnum().upgrade;
                if (!Money.pay(server, side, cost)) {
                    denied(sp, "prigioni.money.not_enough");
                    return;
                }
                int next = p.tier + 1;
                if (setTier(server, side, next, BUILD_SECONDS[next])) {
                    Fx.banner(server, "prigioni.banner.building", side.colour, 70, Fx.SOUND_CASH, side.prisonKey(), Tier.of(next).key());
                } else {
                    Money.add(server, side, cost, false);
                    denied(sp, "prigioni.terminal.missing_template");
                }
            }
            case ACTION_REPAIR -> {
                List<Builder.Put> missing = missingBlocks(server, side);
                if (missing.isEmpty()) {
                    denied(sp, "prigioni.terminal.nothing_to_repair");
                    return;
                }
                long cost = REPAIR_PER_BLOCK * missing.size();
                if (!Money.pay(server, side, cost)) {
                    denied(sp, "prigioni.money.not_enough");
                    return;
                }
                Builder.start(Builder.repair(job(side) + "_repair", server.overworld(), missing), () -> {
                    Census.refresh(server);
                    Sync.dirty();
                });
                sp.sendOverlayMessage(Component.translatable("prigioni.terminal.repairing", missing.size()).withStyle(ChatFormatting.GREEN));
            }
            case ACTION_WITHDRAW -> {
                long want = Math.max(0L, Math.min(amount, p.cash));
                want -= want % 100;
                if (want <= 0 || !Money.pay(server, side, want)) {
                    denied(sp, "prigioni.money.not_enough");
                    return;
                }
                for (ItemStack s : Money.notes(want)) {
                    if (!sp.getInventory().add(s)) {
                        sp.drop(s, false, net.minecraft.util.Prediction.SERVER_ONLY);
                    }
                }
                sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.CASH, SoundSource.PLAYERS, 1.0F, 1.1F);
                sp.sendOverlayMessage(Component.translatable("prigioni.money.withdrawn", Money.format(want)).withStyle(ChatFormatting.GREEN));
            }
            case ACTION_NUKE -> com.prigioni.event.Finale.deal(sp, side);
            default -> {
            }
        }
        Sync.dirty();
        openTerminal(sp, side);
    }

    // ------------------------------------------------------------------ cells and doors

    /** A free cell for {@code who} (it is booked at once); -1 if none. */
    public static int claimCell(MinecraftServer server, Side side, UUID who, boolean superCell) {
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        List<@Nullable UUID> list = superCell ? p.supers : p.cells;
        int have = list.indexOf(who);
        if (have >= 0) {
            return have;
        }
        if (superCell && p.supers.isEmpty()) {
            return claimCell(server, side, who, false);
        }
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == null) {
                list.set(i, who);
                data.changed();
                Sync.dirty();
                return i;
            }
        }
        return -1;
    }

    /** Who opens a cell door by hand: the directors of that prison (prisoners and the rival never). */
    public static boolean mayOpenDoor(ServerPlayer sp, BlockPos pos) {
        if (sp.isCreative()) {
            return true;
        }
        Side side = Places.plotAt(sp.level().getServer(), Vec3.atCenterOf(pos));
        return side != null && ModData.directorSide(sp) == side;
    }

    public static void denied(ServerPlayer sp, String key) {
        sp.sendOverlayMessage(Component.translatable(key).withStyle(ChatFormatting.RED));
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.UI_ERROR, SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    // ------------------------------------------------------------------ alarms

    public static void alarm(MinecraftServer server, Side side, Entity who) {
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        long now = server.overworld().getGameTime();
        boolean was = p.alarmUntil > now;
        p.alarmUntil = now + ALARM_TICKS;
        data.changed();
        Sync.dirty();
        if (!was) {
            Fx.banner(server, "prigioni.banner.escape", 0xFF3030, 70, Fx.SOUND_ALARM, side.prisonKey());
            // the siren itself is a loop every client plays while the alarm is on (client.sound.Loops)
        }
    }

    /** An escapee got away: the prison loses face and a fine. */
    public static void escaped(MinecraftServer server, Side side, Entity who) {
        Prison p = PrisonData.get(server).prison(side);
        long fine = Money.scaled(server, p.tierEnum().income);
        p.cash = Math.max(0L, p.cash - fine);
        PrisonData.get(server).changed();
        String name = who instanceof Prisoner pr ? pr.nick() : who.getName().getString();
        Fx.banner(server, "prigioni.banner.escaped", 0xFF5050, 70, Fx.SOUND_ERROR, name, side.prisonKey(), Money.format(fine));
        endAlarmIfQuiet(server, side);
        Sync.dirty();
    }

    /** An escapee was caught: a reward to the prison if a director did it. */
    public static void caught(MinecraftServer server, Side side, Entity who, @Nullable Entity by) {
        Prison p = PrisonData.get(server).prison(side);
        p.caught++;
        if (by instanceof Player pl && ModData.directorSide(pl) == side) {
            long reward = Money.scaled(server, CATCH_REWARD * Math.max(1, p.tier));
            Money.income(server, side, reward, who);
        }
        String name = who instanceof Prisoner pr ? pr.nick() : who.getName().getString();
        Fx.banner(server, "prigioni.banner.caught", 0x55FF55, 50, Fx.SOUND_NONE, name);
        endAlarmIfQuiet(server, side);
        PrisonData.get(server).changed();
        Sync.dirty();
    }

    public static void endAlarmIfQuiet(MinecraftServer server, Side side) {
        Complex c = Places.complex(server);
        if (c == null) {
            return;
        }
        ServerLevel level = server.overworld();
        boolean any = !level.getEntitiesOfClass(Prisoner.class, c.plot(side).inflate(90.0, 20.0, 90.0), e -> e.side() == side && e.isEscaping()).isEmpty();
        for (ServerPlayer sp : level.players()) {
            if (ModData.prisonerSide(sp) == side && ModData.onTheRun(sp)) {
                any = true;
            }
        }
        if (!any) {
            Prison p = PrisonData.get(server).prison(side);
            p.alarmUntil = 0;
            PrisonData.get(server).changed();
            Sync.dirty();
        }
    }

    private static final Map<Side, List<Vec3>> GAPS = new HashMap<>();
    private static long gapsAt;

    /** The nearest hole in the perimeter wall (made by TNT or a spoon), or null. */
    public static @Nullable Vec3 nearestGap(MinecraftServer server, Side side, Vec3 from) {
        long now = server.overworld().getGameTime();
        if (now - gapsAt > 40) {
            gapsAt = now;
            GAPS.clear();
        }
        List<Vec3> gaps = GAPS.computeIfAbsent(side, s -> findGaps(server, s));
        Vec3 best = null;
        double bd = Double.MAX_VALUE;
        for (Vec3 g : gaps) {
            double d = g.distanceToSqr(from);
            if (d < bd) {
                bd = d;
                best = g;
            }
        }
        return best;
    }

    private static List<Vec3> findGaps(MinecraftServer server, Side side) {
        List<Vec3> out = new ArrayList<>();
        Complex c = Places.complex(server);
        Layout l = Places.layout(server, side);
        if (c == null || l == null) {
            return out;
        }
        ServerLevel level = server.overworld();
        for (BlockPos local : l.wall) {
            if (local.getY() != l.groundY + 1) {
                continue;
            }
            BlockPos w = Places.block(c, side, l, local);
            if (level.getBlockState(w).getCollisionShape(level, w).isEmpty() && level.getBlockState(w.above()).getCollisionShape(level, w.above()).isEmpty()) {
                out.add(Vec3.atBottomCenterOf(w));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ guards

    private static final Map<UUID, UUID> SEARCHES = new HashMap<>();

    public static boolean searchTaken(Entity prisoner, Guard g) {
        UUID by = SEARCHES.get(prisoner.getUUID());
        if (by == null || by.equals(g.getUUID())) {
            return false;
        }
        Entity other = ((ServerLevel) g.level()).getEntity(by);
        return other instanceof Guard og && og.isAlive() && og.distanceToSqr(prisoner) < 40.0 * 40.0;
    }

    public static void takeSearch(Entity prisoner, Guard g) {
        SEARCHES.put(prisoner.getUUID(), g.getUUID());
        if (SEARCHES.size() > 256) {
            SEARCHES.clear();
        }
    }

    /** The post with the fewest guards on it. */
    public static int freePost(MinecraftServer server, Side side, boolean armed, Guard who) {
        List<BlockPos> posts = Places.guardPosts(server, side, armed);
        if (posts.isEmpty()) {
            return 0;
        }
        int[] use = new int[posts.size()];
        Complex c = Places.complex(server);
        if (c != null) {
            for (Guard g : server.overworld().getEntitiesOfClass(Guard.class, c.plot(side).inflate(4.0), e -> e != who && e.side() == side
                    && e.armed() == armed)) {
                if (g.post() >= 0 && g.post() < use.length) {
                    use[g.post()]++;
                }
            }
        }
        int best = 0;
        for (int i = 1; i < use.length; i++) {
            if (use[i] < use[best]) {
                best = i;
            }
        }
        return best;
    }

    public static void guardDown(MinecraftServer server, Side side, Guard g) {
        for (ServerPlayer d : directors(server, side)) {
            d.sendOverlayMessage(Component.translatable(g.armed() ? "prigioni.guard.armed_down" : "prigioni.guard.down").withStyle(ChatFormatting.RED));
        }
        Sync.dirty();
    }

    // ------------------------------------------------------------------ the yard

    /** A bench or treadmill nobody is using, near the prisoner. */
    public static @Nullable BlockPos freeEquipment(ServerLevel level, Side side, Prisoner who) {
        List<BlockPos> all = Census.equipment(side);
        if (all.isEmpty()) {
            return null;
        }
        List<BlockPos> free = new ArrayList<>();
        for (BlockPos b : all) {
            if (level.getEntitiesOfClass(Prisoner.class, new AABB(b).inflate(0.2, 1.0, 0.2), e -> e != who).isEmpty()) {
                free.add(b);
            }
        }
        return free.isEmpty() ? null : free.get(who.getRandom().nextInt(free.size()));
    }

    // ------------------------------------------------------------------ people

    public static List<ServerPlayer> directors(MinecraftServer server, Side side) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ModData.directorSide(p) == side) {
                out.add(p);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ every tick

    public static void tick(MinecraftServer server) {
        Builder.tick(server);
        PrisonData data = PrisonData.get(server);
        if (!data.built) {
            Sync.tick(server);
            return;
        }
        Census.tick(server);
        com.prigioni.defense.Lasers.tickFences(server);
        long now = server.overworld().getGameTime();
        for (Side side : Side.ALL) {
            Prison p = data.prison(side);
            if (p.alarmUntil > 0 && p.alarmUntil <= now) {
                p.alarmUntil = 0;
                Sync.dirty();
            }
        }
        Riots.tick(server);
        Meals.tick(server);
        Fires.tick(server);
        Raids.tick(server);
        Inmates.tick(server);
        Sync.tick(server);
    }
}
