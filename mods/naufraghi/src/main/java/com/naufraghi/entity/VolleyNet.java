package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import com.naufraghi.volley.Court;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The beach volley net: two courts marked with rope, and the referee. A rally begins with a serve
 * (the ball thrown from the hand) and ends where the ball lands: in a court, the point goes to the
 * other side; out, under the net or caught in the hands, it goes against whoever touched it last.
 * First to {@link Court#WIN}. Orange plays on the side the net faces, teal on the other.
 */
public class VolleyNet extends Structure {
    public static final int IDLE = 0;
    public static final int RALLY = 1;
    public static final int POINT = 2;
    public static final int WON = 3;
    /** Why a point was given. */
    public static final int IN = 0;
    public static final int OUT = 1;
    public static final int UNDER = 2;
    public static final int CAUGHT = 3;
    public static final int POINT_TICKS = 50;
    public static final int WON_TICKS = 200;
    /** Its box: the posts and the mesh, thin. */
    public static final double HALF_LENGTH = 3.8;
    public static final double HALF_THICK = 0.12;
    public static final double HEIGHT = Court.NET_TOP;
    /** Who hears about the match. */
    private static final double CROWD = 48.0;

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(VolleyNet.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(VolleyNet.class, EntityDataSerializers.LONG);
    /** Orange's points, and teal's eight bits up. */
    private static final EntityDataAccessor<Integer> SCORE = SynchedEntityData.defineId(VolleyNet.class, EntityDataSerializers.INT);
    /** The last point: who got it, and why four bits up. */
    private static final EntityDataAccessor<Integer> LAST = SynchedEntityData.defineId(VolleyNet.class, EntityDataSerializers.INT);
    /** The mesh shakes: where along it (blocks), which way and how hard; and when. */
    private static final EntityDataAccessor<Vector3fc> SHAKE = SynchedEntityData.defineId(VolleyNet.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Long> SHAKE_TIME = SynchedEntityData.defineId(VolleyNet.class, EntityDataSerializers.LONG);
    /** The ball in play (entity id, -1 none): the clients mark where it will land. */
    private static final EntityDataAccessor<Integer> BALL = SynchedEntityData.defineId(VolleyNet.class, EntityDataSerializers.INT);

    private int lastSide = -1;
    private @Nullable UUID lastToucher;
    private String lastName = "";
    private int hits;
    private int best;
    private int rest;
    private final Map<UUID, Long> hinted = new HashMap<>();
    /** Client only: how high the ground is (blocks above the net's foot) along each court's rope, looked up now and then. */
    public final float[][] ground = {new float[Court.outline(Court.ORANGE).length], new float[Court.outline(Court.TEAL).length]};
    private int groundAge;
    private float boxYaw = Float.NaN;

    public VolleyNet(EntityType<? extends VolleyNet> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, IDLE);
        builder.define(SINCE, 0L);
        builder.define(SCORE, 0);
        builder.define(LAST, 0);
        builder.define(SHAKE, new Vector3f());
        builder.define(SHAKE_TIME, -1000L);
        builder.define(BALL, -1);
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.VOLLEY_NET);
    }

    // ------------------------------------------------------------------ what everybody can read

    public int state() {
        return this.entityData.get(STATE);
    }

    /** Ticks since the state began. */
    public float stateAge(float partial) {
        return Math.max(0.0F, this.level().getGameTime() - this.entityData.get(SINCE) + partial);
    }

    public int score(int side) {
        int s = this.entityData.get(SCORE);
        return side == Court.ORANGE ? s & 0xFF : s >> 8 & 0xFF;
    }

    /** Who got the last point. */
    public int lastScorer() {
        return this.entityData.get(LAST) & 0xF;
    }

    public int lastReason() {
        return this.entityData.get(LAST) >> 4 & 0xF;
    }

    /** Where along the mesh the last ball hit it, and which way it pushed (sign) how hard. */
    public Vector3fc shake() {
        return this.entityData.get(SHAKE);
    }

    public float shakeAge(float partial) {
        return this.level().getGameTime() - this.entityData.get(SHAKE_TIME) + partial;
    }

    /** The ball in play, or -1. */
    public int ball() {
        return this.entityData.get(BALL);
    }

    /** A point of the world in the net's frame: {along the net, up from its foot, across it (orange side positive)}. */
    public double[] toLocal(Vec3 world) {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        double dx = world.x - this.getX();
        double dz = world.z - this.getZ();
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        return new double[] {dx * -fz + dz * fx, world.y - this.getY(), dx * fx + dz * fz};
    }

    /** The nearest net within {@code range} of a point. */
    public static @Nullable VolleyNet near(Level level, Vec3 pos, double range) {
        VolleyNet found = null;
        double best = range * range;
        for (VolleyNet n : level.getEntitiesOfClass(VolleyNet.class, new AABB(pos, pos).inflate(range), Entity::isAlive)) {
            double d = n.distanceToSqr(pos);
            if (d < best) {
                best = d;
                found = n;
            }
        }
        return found;
    }

    // ------------------------------------------------------------------ its shape

    @Override
    protected AABB makeBoundingBox(Vec3 p) {
        // set down square to the compass: thin across, long along
        boolean alongX = Math.abs(Mth.cos(this.getYRot() * Mth.DEG_TO_RAD)) > 0.7F;
        double hx = alongX ? HALF_LENGTH : HALF_THICK;
        double hz = alongX ? HALF_THICK : HALF_LENGTH;
        return new AABB(p.x - hx, p.y, p.z - hz, p.x + hx, p.y + HEIGHT, p.z + hz);
    }

    /** Nobody walks through it; the ball deals with the mesh itself (it passes over, and under). */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return !(other instanceof VolleyBall);
    }

    @Override
    public void tick() {
        if (this.boxYaw != this.getYRot()) {
            this.boxYaw = this.getYRot();
            this.setBoundingBox(this.makeBoundingBox());
        }
        super.tick();
    }

    // ------------------------------------------------------------------ hands

    private static MutableComponent team(int side) {
        return Component.translatable("naufraghi.volley.team." + side).withStyle(s -> s.withColor(Court.COLOURS[side]).withBold(true));
    }

    private MutableComponent scoreLine() {
        return Component.empty()
                .append(Component.literal(Integer.toString(this.score(Court.ORANGE))).withStyle(s -> s.withColor(Court.COLOURS[Court.ORANGE]).withBold(true)))
                .append(Component.literal(" - ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(Integer.toString(this.score(Court.TEAL))).withStyle(s -> s.withColor(Court.COLOURS[Court.TEAL]).withBold(true)));
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (stack.is(ModItems.VOLLEY_BALL)) {
            // the serve is the ball's own business
            return InteractionResult.PASS;
        }
        if (this.level() instanceof ServerLevel level && player instanceof ServerPlayer p) {
            if (p.isShiftKeyDown() && stack.isEmpty()) {
                this.entityData.set(SCORE, 0);
                this.entityData.set(BALL, -1);
                this.set(level, IDLE);
                this.tell(level, Component.translatable("naufraghi.volley.reset", p.getDisplayName()).withStyle(ChatFormatting.YELLOW), false);
                level.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(), ModSounds.VOLLEY_WHISTLE, SoundSource.NEUTRAL, 0.8F, 1.25F);
            } else {
                p.sendOverlayMessage(Component.translatable("naufraghi.volley.hint", Court.WIN, this.scoreLine()));
            }
        }
        return InteractionResult.SUCCESS;
    }

    private void set(ServerLevel level, int state) {
        this.entityData.set(STATE, state);
        this.entityData.set(SINCE, level.getGameTime());
    }

    /** To everybody around the court: on the action bar, or in chat. */
    private void tell(ServerLevel level, Component msg, boolean chat) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) < CROWD * CROWD) {
                if (chat) {
                    p.sendSystemMessage(msg);
                } else {
                    p.sendOverlayMessage(msg);
                }
            }
        }
    }

    // ------------------------------------------------------------------ the match (what the ball reports)

    private boolean live(VolleyBall ball) {
        return this.state() == RALLY && this.entityData.get(BALL) == ball.getId();
    }

    private int sideOf(Entity e) {
        return Court.side(this.toLocal(e.position())[2]);
    }

    /** Thrown from the hand: the rally begins (unless one is on, or the winners are still cheering). */
    public void served(ServerPlayer player, VolleyBall ball) {
        if (!(this.level() instanceof ServerLevel level) || this.state() == RALLY || this.state() == WON) {
            return;
        }
        double[] at = this.toLocal(player.position());
        if (Math.abs(at[0]) > Court.NET_HALF + 4.0 || Math.abs(at[2]) > Court.DEPTH + 5.0) {
            // thrown from far away: not a serve
            return;
        }
        this.entityData.set(BALL, ball.getId());
        this.lastSide = Court.side(at[2]);
        this.lastToucher = player.getUUID();
        this.lastName = player.getScoreboardName();
        this.hits = 1;
        this.rest = 0;
        this.set(level, RALLY);
        level.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(), ModSounds.VOLLEY_WHISTLE, SoundSource.NEUTRAL, 0.9F, 1.0F);
        if (Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[volley] serve by {} (side {})", this.lastName, this.lastSide);
        }
    }

    /** A hand or a body on the ball. */
    public void touched(ServerPlayer player, VolleyBall ball) {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (!this.live(ball)) {
            if (this.state() == IDLE) {
                // they are knocking a dead ball about: say how a point is played, once in a while
                double[] at = this.toLocal(player.position());
                long now = level.getGameTime();
                if (Math.abs(at[0]) < Court.NET_HALF + 2.0 && Math.abs(at[2]) < Court.DEPTH + 2.0
                        && now - this.hinted.getOrDefault(player.getUUID(), -10000L) > 600L) {
                    this.hinted.put(player.getUUID(), now);
                    player.sendOverlayMessage(Component.translatable("naufraghi.volley.serve_hint"));
                }
            }
            return;
        }
        this.lastSide = this.sideOf(player);
        this.lastToucher = player.getUUID();
        this.lastName = player.getScoreboardName();
        this.hits++;
        this.rest = 0;
    }

    /** The ball is down. */
    public void landed(VolleyBall ball) {
        if (!(this.level() instanceof ServerLevel level) || !this.live(ball)) {
            return;
        }
        double[] at = this.toLocal(ball.centre());
        int court = Court.court(at[0], at[2]);
        if (court >= 0) {
            this.point(level, 1 - court, IN, ball.centre());
        } else {
            this.point(level, 1 - Math.max(0, this.lastSide), OUT, ball.centre());
        }
    }

    /** The ball went under the mesh. */
    public void under(VolleyBall ball, int fromSide) {
        if (this.level() instanceof ServerLevel level && this.live(ball)) {
            this.point(level, 1 - Math.max(0, this.lastSide), UNDER, ball.centre());
        }
    }

    /** Somebody caught the ball in their hands. */
    public void caught(ServerPlayer player, VolleyBall ball) {
        if (this.level() instanceof ServerLevel level && this.live(ball)) {
            this.lastSide = this.sideOf(player);
            this.lastToucher = player.getUUID();
            this.lastName = player.getScoreboardName();
            this.point(level, 1 - this.lastSide, CAUGHT, ball.centre());
        }
    }

    /** The mesh takes a ball. */
    public void shake(double r, int dir, double strength) {
        this.entityData.set(SHAKE, new Vector3f((float) r, (float) (dir * Math.min(1.0, 0.3 + strength * 1.6)), 0.0F));
        this.entityData.set(SHAKE_TIME, this.level().getGameTime());
    }

    private void point(ServerLevel level, int side, int reason, Vec3 where) {
        int a = this.score(Court.ORANGE) + (side == Court.ORANGE ? 1 : 0);
        int b = this.score(Court.TEAL) + (side == Court.TEAL ? 1 : 0);
        this.entityData.set(SCORE, a | b << 8);
        this.entityData.set(LAST, side | reason << 4);
        this.entityData.set(BALL, -1);
        boolean won = Math.max(a, b) >= Court.WIN;
        this.set(level, won ? WON : POINT);
        // who made it (a ball put down in the other court), or whose mistake it was
        boolean made = reason == IN && this.lastSide == side;
        String who = reason == IN && !made ? "" : this.lastName;
        MutableComponent why = Component.translatable("naufraghi.volley.reason." + reason);
        if (!who.isEmpty()) {
            why = Component.translatable("naufraghi.volley.by", why, who);
        }
        MutableComponent msg = Component.translatable("naufraghi.volley.point", team(side), why.withStyle(ChatFormatting.GRAY), this.scoreLine());
        if (!won && Math.max(a, b) == Court.WIN - 1) {
            msg.append(Component.translatable(a == b ? "naufraghi.volley.match_ball_both" : "naufraghi.volley.match_ball", team(a >= b ? Court.ORANGE : Court.TEAL))
                    .withStyle(ChatFormatting.YELLOW));
        }
        this.tell(level, msg, false);
        level.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(), ModSounds.VOLLEY_WHISTLE, SoundSource.NEUTRAL, 1.0F, 0.8F);
        DustParticleOptions dust = new DustParticleOptions(Court.COLOURS[side], 1.4F);
        level.sendParticles(dust, where.x, where.y + 0.2, where.z, 18, 0.3, 0.25, 0.3, 0.02);
        if (this.hits >= 8) {
            boolean record = this.hits > this.best;
            this.tell(level, Component.translatable(record ? "naufraghi.volley.rally_record" : "naufraghi.volley.rally", this.hits)
                    .withStyle(record ? ChatFormatting.GOLD : ChatFormatting.AQUA), true);
        }
        this.best = Math.max(this.best, this.hits);
        if (Shark.DEBUG) {
            com.naufraghi.Naufraghi.LOGGER.info("[volley] point to {} ({}), {} - {}, {} touches, last {} (side {})", side, reason, a, b, this.hits, this.lastName,
                    this.lastSide);
        }
        this.hits = 0;
        if (won) {
            this.win(level, side, a, b);
        }
    }

    /** Who stands in a court right now. */
    private List<ServerPlayer> players(ServerLevel level, int side) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || Math.abs(p.getY() - this.getY()) > 5.0) {
                continue;
            }
            double[] at = this.toLocal(p.position());
            if (Math.abs(at[0]) <= Court.NET_HALF + 3.0 && Math.abs(at[2]) <= Court.DEPTH + 3.0 && Court.side(at[2]) == side) {
                out.add(p);
            }
        }
        return out;
    }

    private void win(ServerLevel level, int side, int a, int b) {
        int high = Math.max(a, b);
        int low = Math.min(a, b);
        MutableComponent msg = Component.translatable("naufraghi.volley.won", team(side), high, low).withStyle(ChatFormatting.GOLD);
        List<ServerPlayer> winners = this.players(level, side);
        if (!winners.isEmpty()) {
            MutableComponent names = Component.empty();
            for (int i = 0; i < winners.size(); i++) {
                if (i > 0) {
                    names.append(", ");
                }
                names.append(winners.get(i).getDisplayName());
            }
            msg.append(Component.translatable("naufraghi.volley.won_players", names.withStyle(ChatFormatting.WHITE)));
        }
        this.tell(level, msg, true);
        level.playSound(null, this.getX(), this.getY() + 2.0, this.getZ(), ModSounds.VOLLEY_WIN, SoundSource.NEUTRAL, 1.4F, 1.0F);
        Vec3 mid = this.local(0.0, 1.2, side == Court.ORANGE ? Court.DEPTH * 0.5 : -Court.DEPTH * 0.5);
        level.sendParticles(ParticleTypes.FIREWORK, mid.x, mid.y + 1.0, mid.z, 40, 1.6, 0.8, 1.6, 0.08);
        level.sendParticles(new DustParticleOptions(Court.COLOURS[side], 1.8F), mid.x, mid.y + 0.8, mid.z, 60, 1.8, 1.0, 1.8, 0.02);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        int state = this.state();
        float age = this.stateAge(0.0F);
        if (state == RALLY) {
            Entity e = level.getEntity(this.entityData.get(BALL));
            if (!(e instanceof VolleyBall ball) || !ball.isAlive() || ball.distanceToSqr(this) > 32.0 * 32.0) {
                // the ball is gone (burnt, in the void, carried off): nobody scores
                this.entityData.set(BALL, -1);
                this.set(level, IDLE);
                this.tell(level, Component.translatable("naufraghi.volley.lost").withStyle(ChatFormatting.GRAY), false);
            } else if (ball.onGround() || ball.isInWater()) {
                // it rolled to a stop without a thud
                if (++this.rest >= 3) {
                    this.landed(ball);
                }
            } else {
                this.rest = 0;
            }
        } else if (state == POINT && age >= POINT_TICKS) {
            this.set(level, IDLE);
        } else if (state == WON) {
            if (age >= WON_TICKS) {
                this.entityData.set(SCORE, 0);
                this.set(level, IDLE);
            } else if ((int) age % 12 == 0) {
                int side = this.lastScorer();
                Vec3 mid = this.local((this.random.nextDouble() - 0.5) * 6.0, 1.0 + this.random.nextDouble() * 2.5,
                        (side == Court.ORANGE ? 1.0 : -1.0) * (0.5 + this.random.nextDouble() * 4.0));
                level.sendParticles(ParticleTypes.FIREWORK, mid.x, mid.y, mid.z, 10, 0.2, 0.2, 0.2, 0.07);
            }
        }
    }

    @Override
    protected void clientTick() {
        if (this.groundAge-- > 0) {
            return;
        }
        this.groundAge = 40;
        Level level = this.level();
        for (int side = 0; side < 2; side++) {
            double[][] line = Court.outline(side);
            for (int i = 0; i < line.length; i++) {
                Vec3 top = this.local(line[i][0], 3.0, line[i][1]);
                net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(top, top.add(0.0, -7.0, 0.0),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
                        net.minecraft.world.phys.shapes.CollisionContext.empty()));
                this.ground[side][i] = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? 0.0F : (float) (hit.getLocation().y - this.getY());
            }
        }
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(SCORE, input.getIntOr("score", 0));
        this.best = input.getIntOr("best", 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("score", this.entityData.get(SCORE));
        output.putInt("best", this.best);
    }
}
