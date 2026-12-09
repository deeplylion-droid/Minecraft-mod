package com.dolci.director;

import com.dolci.network.Net;
import com.dolci.npc.Cast;
import com.dolci.npc.Customer;
import com.dolci.npc.RivalStall;
import com.dolci.npc.Seal;
import com.dolci.registry.ModEntities;
import com.dolci.shop.Later;
import com.dolci.shop.Shop;
import com.dolci.sweet.Effects;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The plot twists of the director's remote. Everything starts from the cash register closest to the
 * director: customers come in from outside the door (or from the street in front) and line up in front of it.
 */
public final class Scenes {
    /** How far from the director the shop's register may be. */
    public static final double SHOP_RANGE = 64;
    /** Customers in a "queue". */
    public static final int QUEUE_SIZE = 4;
    /** Ticks between two customers of a queue. */
    public static final int QUEUE_GAP = 30;

    private Scenes() {
    }

    /** Sends the remote's screen to the director, with what is going on around the shop. */
    public static void openFor(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos reg = Shop.nearestRegister(level, player.position(), SHOP_RANGE);
        AABB area = reg == null ? player.getBoundingBox().inflate(SHOP_RANGE) : new AABB(reg).inflate(SHOP_RANGE);
        int customers = 0;
        boolean rival = !level.getEntitiesOfClass(RivalStall.class, area, Entity::isAlive).isEmpty();
        boolean thief = false;
        for (Customer c : level.getEntitiesOfClass(Customer.class, area, Entity::isAlive)) {
            if (c.role() == Customer.Role.RIVAL) {
                rival = true;
            } else {
                customers++;
            }
            if (c.role() == Customer.Role.THIEF && c.carrying()) {
                thief = true;
            }
        }
        int seals = level.getEntitiesOfClass(Seal.class, area, Entity::isAlive).size();
        Net.toPlayer(player, new Net.OpenDirector(reg != null, customers, rival, thief, seals));
    }

    /** A button of the remote. Only the director may press them. */
    public static void run(ServerPlayer player, DirectorAction action) {
        DirectorData data = DirectorData.get(player.server);
        if (!data.isDirector(player)) {
            player.displayClientMessage(Component.translatable("dolci.director.not_yours", data.ownerName()).withStyle(ChatFormatting.RED), true);
            return;
        }
        String error = start(player.serverLevel(), player.position(), action);
        // nothing on screen when it works (the takes stay clean): only what went wrong
        if (error != null) {
            player.displayClientMessage(Component.translatable(error).withStyle(ChatFormatting.RED), true);
        }
    }

    /** Starts a twist near a point; returns the key of what went wrong, or null. */
    public static @Nullable String start(ServerLevel level, Vec3 near, DirectorAction action) {
        if (action == DirectorAction.RESET) {
            reset(level, near);
            return null;
        }
        if (action == DirectorAction.LEAVE) {
            return leaveAll(level, near) ? null : "dolci.director.nobody";
        }
        BlockPos register = Shop.nearestRegister(level, near, SHOP_RANGE);
        if (register == null) {
            return "dolci.director.no_shop";
        }
        Vec3 entrance = Shop.entrance(level, register);
        return switch (action) {
            case QUEUE -> queue(level, register, entrance, QUEUE_SIZE);
            case CUSTOMER -> queue(level, register, entrance, 1);
            case SICK -> special(level, register, entrance, "malato", Customer.Role.SICK);
            case INSPECTOR -> special(level, register, entrance, "ispettore", Customer.Role.INSPECTOR);
            case THIEF -> special(level, register, entrance, "ladro", Customer.Role.THIEF);
            case RICH -> special(level, register, entrance, "ricco", Customer.Role.RICH);
            case RIVAL -> rival(level, register, entrance);
            default -> null;
        };
    }

    private static List<Customer> around(Level level, BlockPos register) {
        return level.getEntitiesOfClass(Customer.class, new AABB(register).inflate(SHOP_RANGE), Entity::isAlive);
    }

    private static @Nullable String queue(ServerLevel level, BlockPos register, Vec3 entrance, int count) {
        List<String> present = new ArrayList<>();
        for (Customer c : around(level, register)) {
            present.add(c.profileName());
        }
        List<Cast.Profile> profiles = Cast.get().pick(count, level.random, present);
        if (profiles.isEmpty()) {
            return "dolci.director.no_customers";
        }
        DirectorData data = DirectorData.get(level.getServer());
        for (int i = 0; i < profiles.size(); i++) {
            Cast.Profile profile = profiles.get(i);
            long ticket = data.nextTicket();
            Later.run(i * QUEUE_GAP, () -> spawn(level, profile, Customer.Role.NORMAL, register, entrance, ticket));
        }
        return null;
    }

    private static @Nullable String special(ServerLevel level, BlockPos register, Vec3 entrance, String key, Customer.Role role) {
        if (role == Customer.Role.THIEF || role == Customer.Role.INSPECTOR) {
            for (Customer c : around(level, register)) {
                if (c.role() == role && c.state() != Customer.State.LEAVE) {
                    return role == Customer.Role.THIEF ? "dolci.director.thief_busy" : "dolci.director.inspector_busy";
                }
            }
        }
        Cast cast = Cast.get();
        Cast.Profile profile = cast.special(key);
        if (profile == null) {
            List<Cast.Profile> any = cast.pick(1, level.random, List.of());
            if (any.isEmpty()) {
                return "dolci.director.no_customers";
            }
            profile = any.get(0);
        }
        spawn(level, profile, role, register, entrance, DirectorData.get(level.getServer()).nextTicket());
        return null;
    }

    public static @Nullable Customer spawn(ServerLevel level, Cast.Profile profile, Customer.Role role, BlockPos register, Vec3 entrance,
            long ticket) {
        if (!level.getBlockState(register).hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING)) {
            return null;
        }
        Customer c = new Customer(level);
        float yaw = (float) (Mth.atan2(register.getZ() + 0.5 - entrance.z, register.getX() + 0.5 - entrance.x) * Mth.RAD_TO_DEG) - 90.0F;
        c.moveTo(entrance.x, entrance.y, entrance.z, yaw, 0.0F);
        c.setYHeadRot(yaw);
        c.setYBodyRot(yaw);
        c.setup(role, profile, register, entrance, ticket);
        level.addFreshEntity(c);
        return c;
    }

    private static @Nullable String rival(ServerLevel level, BlockPos register, Vec3 entrance) {
        AABB area = new AABB(register).inflate(SHOP_RANGE);
        if (!level.getEntitiesOfClass(RivalStall.class, area, s -> s.isAlive() && !s.closing()).isEmpty()) {
            return "dolci.director.rival_busy";
        }
        Direction facing = Shop.facing(level, register);
        Vec3 reg = Vec3.atBottomCenterOf(register);
        Vec3 dir = new Vec3(entrance.x - reg.x, 0, entrance.z - reg.z);
        if (dir.lengthSqr() < 1.0) {
            dir = new Vec3(facing.getStepX(), 0, facing.getStepZ());
        }
        dir = dir.normalize();
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        Vec3 spot = null;
        search:
        for (int d = 7; d <= 14; d++) {
            for (int s : new int[] {0, 2, -2, 4, -4}) {
                Vec3 g = Shop.ground(level, entrance.x + dir.x * d + side.x * s, entrance.z + dir.z * d + side.z * s,
                        Mth.floor(entrance.y), true);
                if (g != null && roomy(level, g, dir, side)) {
                    spot = g;
                    break search;
                }
            }
        }
        if (spot == null) {
            spot = Shop.ground(level, entrance.x + dir.x * 8, entrance.z + dir.z * 8, Mth.floor(entrance.y), false);
        }
        if (spot == null) {
            return "dolci.director.no_room";
        }
        Cast.Profile profile = Cast.get().special("rivale");
        if (profile == null) {
            return "dolci.director.no_customers";
        }
        // the stall looks back at the shop
        float yaw = (float) (Mth.atan2(-dir.z, -dir.x) * Mth.RAD_TO_DEG) - 90.0F;
        RivalStall stall = new RivalStall(ModEntities.RIVAL_STALL.get(), level);
        stall.moveTo(spot.x, spot.y, spot.z, yaw, 0.0F);
        stall.setup(profile.shop == null || profile.shop.isBlank() ? Customer.shopName() : profile.shop, yaw);
        level.addFreshEntity(stall);
        Vec3 home = stall.vendorSpot();
        Vec3 standing = Shop.ground(level, home.x, home.z, Mth.floor(spot.y), false);
        Vec3 at = standing != null ? standing : home;
        Customer rival = new Customer(level);
        rival.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        rival.setYHeadRot(yaw);
        rival.setYBodyRot(yaw);
        rival.setup(Customer.Role.RIVAL, profile, register, entrance, DirectorData.get(level.getServer()).nextTicket());
        rival.setupVendor(stall.getUUID(), at);
        rival.setInvisible(true);
        level.addFreshEntity(rival);
        stall.setVendor(rival.getUUID());
        // he pops up behind the counter when the stall is open
        Later.run(RivalStall.OPEN_TICKS - 8, () -> {
            if (rival.isAlive()) {
                rival.setInvisible(false);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, rival.getX(), rival.getY() + 1.0, rival.getZ(),
                        10, 0.3, 0.5, 0.3, 0.02);
            }
        });
        return null;
    }

    /** A 3 × 2 patch of ground where the stall fits (feet and head free, ground below). */
    private static boolean roomy(Level level, Vec3 g, Vec3 dir, Vec3 side) {
        for (int s = -1; s <= 1; s++) {
            for (int d = -1; d <= 1; d++) {
                BlockPos p = BlockPos.containing(g.x + side.x * s + dir.x * d * 0.7, g.y + 0.1, g.z + side.z * s + dir.z * d * 0.7);
                if (!Shop.standable(level, p) || !level.getBlockState(p.above(2)).getCollisionShape(level, p.above(2)).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Everyone goes home, saying goodbye; the rival packs up. */
    private static boolean leaveAll(ServerLevel level, Vec3 near) {
        AABB area = new AABB(near, near).inflate(SHOP_RANGE + 16);
        boolean any = false;
        for (Customer c : level.getEntitiesOfClass(Customer.class, area, Entity::isAlive)) {
            any = true;
            if (Effects.get(c) != null) {
                Effects.end(c);
            }
            if (c.state() == Customer.State.FLEE || c.state() == Customer.State.TAUNT) {
                c.vanish();
                continue;
            }
            if (c.state() != Customer.State.LEAVE) {
                c.say(c.line("addio"), 50, c.bubbleStyle());
                c.setState(Customer.State.LEAVE);
            }
        }
        for (RivalStall s : level.getEntitiesOfClass(RivalStall.class, area, Entity::isAlive)) {
            any = true;
            s.close();
        }
        return any;
    }

    /** Rewind: customers, seals and the rival's stall vanish at once; a stolen register goes back. */
    private static void reset(ServerLevel level, Vec3 near) {
        AABB area = new AABB(near, near).inflate(SHOP_RANGE + 32);
        for (Customer c : level.getEntitiesOfClass(Customer.class, area, Entity::isAlive)) {
            if (Effects.get(c) != null) {
                Effects.end(c);
            }
            c.vanish();
        }
        for (RivalStall s : level.getEntitiesOfClass(RivalStall.class, area, Entity::isAlive)) {
            s.vanish();
        }
        Seal.clearAround(level, near, SHOP_RANGE + 32);
    }
}
