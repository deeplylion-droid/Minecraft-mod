package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import com.naufraghi.raft.Rafts;
import com.naufraghi.raft.Sea;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The raft: a grid of one-block tiles of logs lashed together (some covered with planks), floating on
 * the sea. It never turns: it slides where the current, the sails and the paddles push it, and stops
 * against the shore or when the anchor is down. Players walk on it for real (its tiles are solid, see
 * RaftCollisionMixin) and are carried along; whatever is set down on it rides with it.
 * <p>
 * The entity stands at the centre of tile (0, 0), at the height of the water surface; the deck is
 * {@link #DECK} above that.
 */
public class Raft extends Entity {
    public static final double DECK = 0.25;
    public static final double BOTTOM = 0.22;
    public static final int MAX = 7;
    public static final int LOG = 0;
    public static final int PLANKS = 1;
    public static final int LOG_HP = 100;
    public static final int PLANKS_HP = 200;
    /** Top speed in blocks a tick (one paddler keeps about 0.28, two together reach it). */
    public static final double MAX_SPEED = 0.5;
    /** What one stroke of the paddle adds (a stroke every 8 ticks: about 5.6 blocks a second, three times the 1.x raft). */
    public static final double PADDLE_PUSH = 0.135;

    private static final EntityDataAccessor<String> TILES = SynchedEntityData.defineId(Raft.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> ANCHORED = SynchedEntityData.defineId(Raft.class, EntityDataSerializers.BOOLEAN);

    /** Tiles by key {@link #key(int, int)}: [type, hp]. */
    private final Map<Integer, int[]> tiles = new LinkedHashMap<>();
    private String parsedFrom = "";
    private AABB bounds = new AABB(0, 0, 0, 0, 0, 0);
    private Vec3 velocity = Vec3.ZERO;
    /** Paddle strokes received this tick (summed). */
    private Vec3 push = Vec3.ZERO;
    private boolean beached;
    /** Where the raft was at the end of the previous tick (client: to carry the local player). */
    public double lastX;
    public double lastY;
    public double lastZ;

    public Raft(EntityType<? extends Raft> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    public static int key(int x, int z) {
        return (x + 64) << 8 | z + 64;
    }

    public static int kx(int key) {
        return (key >> 8) - 64;
    }

    public static int kz(int key) {
        return (key & 0xFF) - 64;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TILES, "");
        builder.define(ANCHORED, false);
    }

    // ------------------------------------------------------------------ tiles

    public Map<Integer, int[]> tiles() {
        this.parse();
        return this.tiles;
    }

    private void parse() {
        String s = this.entityData.get(TILES);
        if (s.equals(this.parsedFrom)) {
            return;
        }
        this.parsedFrom = s;
        this.tiles.clear();
        if (!s.isEmpty()) {
            for (String t : s.split(";")) {
                String[] p = t.split(",");
                if (p.length == 4) {
                    this.tiles.put(key(Integer.parseInt(p[0]), Integer.parseInt(p[1])), new int[]{Integer.parseInt(p[2]), Integer.parseInt(p[3])});
                }
            }
        }
        this.updateBounds();
    }

    private void publish() {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<Integer, int[]> e : this.tiles.entrySet()) {
            if (!b.isEmpty()) {
                b.append(';');
            }
            b.append(kx(e.getKey())).append(',').append(kz(e.getKey())).append(',').append(e.getValue()[0]).append(',').append(e.getValue()[1]);
        }
        this.parsedFrom = b.toString();
        this.entityData.set(TILES, this.parsedFrom);
        this.updateBounds();
    }

    private void updateBounds() {
        int minX = 0;
        int maxX = 0;
        int minZ = 0;
        int maxZ = 0;
        boolean first = true;
        for (int k : this.tiles.keySet()) {
            int x = kx(k);
            int z = kz(k);
            if (first) {
                minX = maxX = x;
                minZ = maxZ = z;
                first = false;
            } else {
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minZ = Math.min(minZ, z);
                maxZ = Math.max(maxZ, z);
            }
        }
        this.bounds = new AABB(minX - 0.5, -BOTTOM, minZ - 0.5, maxX + 0.5, DECK, maxZ + 0.5);
    }

    /** All tiles together, in the world. */
    public AABB worldBounds() {
        this.parse();
        return this.bounds.move(this.getX(), this.getY(), this.getZ());
    }

    public boolean hasTile(int x, int z) {
        return this.tiles().containsKey(key(x, z));
    }

    /** The box of one tile in the world, at the raft's current position. */
    public AABB tileBox(int x, int z) {
        return new AABB(this.getX() + x - 0.5, this.getY() - BOTTOM, this.getZ() + z - 0.5, this.getX() + x + 0.5, this.getY() + DECK,
                this.getZ() + z + 0.5);
    }

    public double deckY() {
        return this.getY() + DECK;
    }

    /** The tile under a world point, or null. */
    public int @Nullable [] tileAt(double wx, double wz) {
        int x = Mth.floor(wx - this.getX() + 0.5);
        int z = Mth.floor(wz - this.getZ() + 0.5);
        int[] t = this.tiles().get(key(x, z));
        return t;
    }

    public int @Nullable [] gridAt(double wx, double wz) {
        int x = Mth.floor(wx - this.getX() + 0.5);
        int z = Mth.floor(wz - this.getZ() + 0.5);
        return new int[]{x, z};
    }

    /** Can a new tile go at (x, z): free, next to the raft, inside the size limit, on water. */
    public boolean canAdd(int x, int z) {
        if (Math.abs(x) > MAX || Math.abs(z) > MAX || this.hasTile(x, z)) {
            return false;
        }
        if (!this.hasTile(x + 1, z) && !this.hasTile(x - 1, z) && !this.hasTile(x, z + 1) && !this.hasTile(x, z - 1)) {
            return false;
        }
        return this.level().noBlockCollision(null, this.tileBox(x, z).deflate(0.05));
    }

    public void addTile(int x, int z, int type) {
        this.tiles().put(key(x, z), new int[]{type, type == PLANKS ? PLANKS_HP : LOG_HP});
        this.publish();
    }

    public void setTile(int x, int z, int type, int hp) {
        this.tiles().put(key(x, z), new int[]{type, hp});
        this.publish();
    }

    public boolean anchored() {
        return this.entityData.get(ANCHORED);
    }

    public void setAnchored(boolean a) {
        this.entityData.set(ANCHORED, a);
    }

    /**
     * A bite (or a blow): the tile loses health; at zero it breaks apart, what stood on it falls in the
     * sea, and parts no longer joined to the raft drift away on their own.
     */
    public void damageTile(int x, int z, int amount) {
        int[] t = this.tiles().get(key(x, z));
        if (t == null || !(this.level() instanceof ServerLevel level)) {
            return;
        }
        t[1] -= amount;
        Vec3 c = new Vec3(this.getX() + x, this.deckY(), this.getZ() + z);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), c.x, c.y, c.z, 14, 0.3, 0.1, 0.3,
                0.1);
        if (t[1] > 0) {
            this.publish();
            return;
        }
        this.tiles().remove(key(x, z));
        level.playSound(null, c.x, c.y, c.z, ModSounds.RAFT_BREAK, SoundSource.BLOCKS, 1.2F, 0.9F);
        // a log or two float away
        ItemEntity log = new ItemEntity(level, c.x, c.y, c.z, new ItemStack(com.naufraghi.block.ModBlocks.PALM_LOG.asItem()));
        level.addFreshEntity(log);
        // what stood on it goes in the water
        for (Structure s : level.getEntitiesOfClass(Structure.class, new AABB(c.x - 0.5, c.y - 0.5, c.z - 0.5, c.x + 0.5, c.y + 2, c.z + 0.5))) {
            if (s.raft() == this) {
                s.takeAway(level, false);
            }
        }
        if (this.tiles.isEmpty()) {
            this.discard();
            return;
        }
        this.split(level);
        this.publish();
    }

    /** Keeps the part joined to tile (0,0) (or the biggest part); the others become rafts of their own. */
    private void split(ServerLevel level) {
        List<List<Integer>> parts = new ArrayList<>();
        java.util.Set<Integer> left = new java.util.HashSet<>(this.tiles.keySet());
        while (!left.isEmpty()) {
            List<Integer> part = new ArrayList<>();
            java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
            int start = left.iterator().next();
            q.add(start);
            left.remove(start);
            while (!q.isEmpty()) {
                int k = q.poll();
                part.add(k);
                int x = kx(k);
                int z = kz(k);
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int n = key(x + d[0], z + d[1]);
                    if (left.remove(n)) {
                        q.add(n);
                    }
                }
            }
            parts.add(part);
        }
        if (parts.size() <= 1) {
            return;
        }
        parts.sort((a, b) -> b.size() - a.size());
        for (int i = 1; i < parts.size(); i++) {
            List<Integer> part = parts.get(i);
            int ox = kx(part.getFirst());
            int oz = kz(part.getFirst());
            Raft other = new Raft(ModEntities.RAFT, level);
            other.setPos(this.getX() + ox, this.getY(), this.getZ() + oz);
            for (int k : part) {
                int[] t = this.tiles.remove(k);
                other.tiles.put(key(kx(k) - ox, kz(k) - oz), t);
            }
            other.publish();
            level.addFreshEntity(other);
        }
    }

    // ------------------------------------------------------------------ making one

    /** Four bound logs thrown in the sea: a 2x2 raft at the water surface there. */
    public static @Nullable Raft launch(ServerLevel level, Vec3 pos) {
        double surface = surface(level, pos.x, pos.y, pos.z);
        if (Double.isNaN(surface)) {
            return null;
        }
        Raft r = new Raft(ModEntities.RAFT, level);
        r.setPos(Math.floor(pos.x) + 0.5, surface, Math.floor(pos.z) + 0.5);
        r.tiles.put(key(0, 0), new int[]{LOG, LOG_HP});
        r.tiles.put(key(1, 0), new int[]{LOG, LOG_HP});
        r.tiles.put(key(0, 1), new int[]{LOG, LOG_HP});
        r.tiles.put(key(1, 1), new int[]{LOG, LOG_HP});
        r.publish();
        level.addFreshEntity(r);
        level.playSound(null, pos.x, pos.y, pos.z, ModSounds.RAFT_BUILD, SoundSource.BLOCKS, 1.0F, 1.0F);
        return r;
    }

    /** Height of the water surface around a point (NaN if there is no water). */
    public static double surface(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y) + 2, Mth.floor(z));
        for (int i = 0; i < 8; i++) {
            if (level.getFluidState(p).is(FluidTags.WATER)) {
                // the top water block of the column
                while (level.getFluidState(p.above()).is(FluidTags.WATER)) {
                    p.move(0, 1, 0);
                }
                return p.getY() + level.getFluidState(p).getHeight(level, p);
            }
            p.move(0, -1, 0);
        }
        return Double.NaN;
    }

    /** The raft whose deck is right under this point, if any. */
    public static @Nullable Raft under(Level level, Vec3 pos) {
        for (Raft r : Rafts.near(level, new AABB(pos, pos).inflate(1.0))) {
            if (r.tileAt(pos.x, pos.z) != null && Math.abs(pos.y - r.deckY()) < 0.6) {
                return r;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ moving

    public void paddle(Vec3 dir, double strength) {
        this.push = this.push.add(dir.x * strength, 0.0, dir.z * strength);
    }

    @Override
    public void tick() {
        this.lastX = this.getX();
        this.lastY = this.getY();
        this.lastZ = this.getZ();
        super.tick();
        Rafts.track(this);
        this.parse();
        if (this.level() instanceof ServerLevel level) {
            this.serverMove(level);
        }
    }

    private void serverMove(ServerLevel level) {
        if (this.tiles.isEmpty()) {
            this.discard();
            return;
        }
        // stay on the water surface
        double surface = surface(level, this.getX(), this.getY(), this.getZ());
        double targetY = Double.isNaN(surface) ? this.getY() : surface;
        Vec3 accel = Vec3.ZERO;
        Sea sea = Sea.get(level);
        Vec3 sails = Vec3.ZERO;
        boolean anchor = false;
        for (Structure s : level.getEntitiesOfClass(Structure.class, this.worldBounds().inflate(0.5, 4.0, 0.5))) {
            if (s.raft() != this) {
                continue;
            }
            if (s instanceof Anchor a && a.down()) {
                anchor = true;
            } else if (s instanceof Sail sail && sail.raised()) {
                Vec3 h = sail.heading();
                double along = sea.wind().dot(h);
                double f = sea.windStrength() * Math.max(0.15, along);
                sails = sails.add(h.scale(0.012 * f));
            }
        }
        if (anchor != this.anchored()) {
            this.setAnchored(anchor);
        }
        if (!anchor) {
            accel = accel.add(sea.current().scale(0.08)).add(sails);
            // a storm carries off the rafts that are not anchored (or pulled up on the shore)
            float blow = com.naufraghi.server.Storm.blow(level);
            if (blow > 0.0F) {
                accel = accel.add(sea.wind().scale(0.0016 * blow));
            }
        }
        accel = accel.add(this.push);
        this.push = Vec3.ZERO;
        Vec3 v = this.velocity.scale(this.anchored() ? 0.6 : 0.94).add(accel);
        double speed = v.horizontalDistance();
        if (speed > MAX_SPEED) {
            v = v.scale(MAX_SPEED / speed);
        }
        // try each axis: the shore stops the raft on that axis
        double dx = v.x;
        double dz = v.z;
        this.beached = false;
        if (Math.abs(dx) > 1.0E-5 && !this.free(dx, 0.0)) {
            dx = 0.0;
            v = new Vec3(0.0, 0.0, v.z);
            this.beached = true;
        }
        if (Math.abs(dz) > 1.0E-5 && !this.free(dx, dz)) {
            dz = 0.0;
            v = new Vec3(v.x, 0.0, 0.0);
            this.beached = true;
        }
        double dy = Mth.clamp(targetY - this.getY(), -0.05, 0.05);
        this.velocity = new Vec3(v.x, 0.0, v.z);
        if (Math.abs(dx) > 1.0E-6 || Math.abs(dz) > 1.0E-6 || Math.abs(dy) > 1.0E-6) {
            this.setPos(this.getX() + dx, this.getY() + dy, this.getZ() + dz);
            this.carry(level, dx, dy, dz);
        }
        if (speed > 0.08 && this.tickCount % 50 == 0) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.RAFT_CREAK, SoundSource.BLOCKS, 0.6F, 0.9F + this.random.nextFloat() * 0.2F);
        }
    }

    /** Would every tile be free of blocks after moving by (dx, dz)? */
    private boolean free(double dx, double dz) {
        for (int k : this.tiles.keySet()) {
            AABB b = this.tileBox(kx(k), kz(k)).move(dx, 0.0, dz).deflate(0.02, 0.05, 0.02);
            for (VoxelShape s : this.level().getBlockCollisions(null, b)) {
                if (!s.isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Things lying on the deck move with it (players move themselves, see RaftCarry). */
    private void carry(ServerLevel level, double dx, double dy, double dz) {
        AABB area = this.worldBounds().move(-dx, -dy, -dz).inflate(0.1, 2.5, 0.1);
        for (Entity e : level.getEntities(this, area)) {
            if (e instanceof Player || e instanceof Raft || e instanceof Structure || e.isPassenger()) {
                continue;
            }
            double feet = e.getY();
            double deck = this.getY() - dy + DECK;
            if (feet < deck - 0.3 || feet > deck + 0.5 || this.tileAt(e.getX() - dx, e.getZ() - dz) == null) {
                continue;
            }
            e.setPos(e.getX() + dx, e.getY() + dy, e.getZ() + dz);
        }
    }

    public Vec3 velocity() {
        return this.velocity;
    }

    public boolean beached() {
        return this.beached;
    }

    // ------------------------------------------------------------------ misc

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160.0 * 160.0;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.BOUND_LOGS);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.tiles.clear();
        String s = input.getStringOr("tiles", "");
        this.entityData.set(TILES, s);
        this.parsedFrom = "";
        this.parse();
        this.entityData.set(ANCHORED, input.getBooleanOr("anchored", false));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putString("tiles", this.entityData.get(TILES));
        output.putBoolean("anchored", this.anchored());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (accessor == TILES) {
            this.parse();
        }
    }
}
