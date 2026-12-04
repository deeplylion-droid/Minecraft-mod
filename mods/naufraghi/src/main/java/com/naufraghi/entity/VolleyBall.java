package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import com.naufraghi.volley.Court;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ugo, the rag ball. It falls slowly, bounces, floats; a body under it sends it up again, a left
 * click hits it where you look (a spike if you are in the air and it is over your head), a right
 * click sets it, crouch + right click catches it. Near a volley net it is the match's ball: the
 * net keeps the score. The server moves it, the clients follow.
 */
public class VolleyBall extends Entity {
    public static final int HIT = 0;
    public static final int SET = 1;
    public static final int CATCH = 2;
    /** How far a hand reaches it (from the eyes to its middle). */
    public static final double REACH = 3.3;
    /** Ticks before the same player's body, or hand, moves it again. */
    private static final int BUMP_EVERY = 8;
    private static final int HIT_EVERY = 4;

    /** Client only: how it has turned so far. */
    public final Quaternionf spin = new Quaternionf();
    public final Quaternionf spinO = new Quaternionf();
    /** Client only: where it will come down, in how many ticks (-1: it is not flying) and in which court (-2 no net, -1 out). */
    public Vec3 land = Vec3.ZERO;
    public int landIn = -1;
    public int landCourt = -2;
    private int clientNet = -1;
    private final Map<UUID, Long> touched = new HashMap<>();
    private int netId = -1;
    private int netCheck;
    private boolean wet;
    private int still;

    public VolleyBall(EntityType<? extends VolleyBall> type, Level level) {
        super(type, level);
    }

    /** Thrown from the hand: the serve. */
    public static VolleyBall serve(ServerLevel level, ServerPlayer player) {
        VolleyBall ball = new VolleyBall(ModEntities.VOLLEY_BALL, level);
        Vec3 look = player.getLookAngle();
        Vec3 eye = player.getEyePosition();
        Vec3 at = eye.add(look.scale(0.6)).add(0.0, -Court.BALL_RADIUS, 0.0);
        ball.setPos(at.x, at.y, at.z);
        if (!level.noCollision(ball)) {
            ball.setPos(eye.x, eye.y - 0.4, eye.z);
        }
        double[] v = Court.serve(look.x, look.y, look.z);
        Vec3 carry = player.getKnownMovement();
        ball.setDeltaMovement(v[0] + carry.x * 0.5, v[1], v[2] + carry.z * 0.5);
        ball.touched.put(player.getUUID(), level.getGameTime());
        level.addFreshEntity(ball);
        level.playSound(null, at.x, at.y, at.z, ModSounds.VOLLEY_BUMP, SoundSource.PLAYERS, 0.8F, 0.85F + level.getRandom().nextFloat() * 0.1F);
        VolleyNet net = ball.net(level);
        if (net != null) {
            net.served(player, ball);
        }
        return ball;
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected Entity.MovementEmission getMovementEmission() {
        return Entity.MovementEmission.NONE;
    }

    @Override
    protected double getDefaultGravity() {
        return Court.GRAVITY;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public float getPickRadius() {
        return 0.2F;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.VOLLEY_BALL);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    /** Its middle. */
    public Vec3 centre() {
        return this.position().add(0.0, Court.BALL_RADIUS, 0.0);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.clientTick();
            return;
        }
        Vec3 v = this.getDeltaMovement();
        boolean water = this.isInWater();
        if (water && !this.wet && v.y < -0.05) {
            // into the sea
            level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.3, this.getZ(), 12, 0.2, 0.05, 0.2, 0.1);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.VOLLEY_SPLASH, SoundSource.PLAYERS, 0.8F, 0.95F + this.random.nextFloat() * 0.1F);
            VolleyNet net = this.net(level);
            if (net != null) {
                net.landed(this);
            }
        }
        this.wet = water;
        if (this.onGround() && !water && v.lengthSqr() < 0.0004) {
            // at rest: nothing to do until somebody moves it
            this.setDeltaMovement(Vec3.ZERO);
            this.still++;
            if ((this.still & 3) == 0 && !level.noCollision(this, this.getBoundingBox().move(0.0, -0.05, 0.0))) {
                this.bodies(level, false);
                return;
            }
        } else {
            this.still = 0;
        }
        if (water) {
            // rags float: up to the surface, where it bobs
            v = new Vec3(v.x * 0.9, v.y * 0.75 + 0.04, v.z * 0.9);
        } else {
            v = new Vec3(v.x * Court.AIR, (v.y - Court.GRAVITY) * Court.AIR, v.z * Court.AIR);
        }
        if (!this.intoNet(level, v)) {
            Vec3 from = this.position();
            this.move(MoverType.SELF, v);
            Vec3 moved = this.position().subtract(from);
            double vx = v.x;
            double vy = v.y;
            double vz = v.z;
            boolean thud = false;
            if (Math.abs(moved.x - v.x) > 1.0E-5) {
                thud |= Math.abs(v.x) > 0.15;
                vx = -v.x * Court.WALL;
            }
            if (Math.abs(moved.z - v.z) > 1.0E-5) {
                thud |= Math.abs(v.z) > 0.15;
                vz = -v.z * Court.WALL;
            }
            if (Math.abs(moved.y - v.y) > 1.0E-5) {
                if (v.y < 0.0) {
                    if (v.y < -0.1) {
                        this.landed(level, -v.y);
                    }
                    vy = v.y < -0.14 ? -v.y * Court.BOUNCE : 0.0;
                    vx *= Court.GROUND_GRIP;
                    vz *= Court.GROUND_GRIP;
                } else {
                    vy = -v.y * 0.3;
                }
            }
            if (thud) {
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.VOLLEY_LAND, SoundSource.PLAYERS, 0.5F, 1.2F);
            }
            this.setDeltaMovement(vx, vy, vz);
        }
        this.bodies(level, !this.onGround() && !water);
    }

    /** The client: it turns as it goes, like a ball that rolls. */
    private void clientTick() {
        this.spinO.set(this.spin);
        double dx = this.getX() - this.xo;
        double dz = this.getZ() - this.zo;
        double h = Math.sqrt(dx * dx + dz * dz);
        if (h > 1.0E-4) {
            float angle = (float) (h / Court.BALL_RADIUS * (this.onGround() ? 1.0 : 0.6));
            this.spin.premul(new Quaternionf().rotationAxis(angle, (float) (dz / h), 0.0F, (float) (-dx / h)));
            this.spin.normalize();
        }
        this.predict();
        if (!this.onGround() && h > 0.55 && (this.tickCount & 1) == 0) {
            // a spike leaves a streak
            this.level().addParticle(ParticleTypes.POOF, this.getX(), this.getY() + Court.BALL_RADIUS, this.getZ(), 0.0, 0.0, 0.0);
        }
    }

    /** Client: follow its flight ahead to where it meets the ground (or the sea). */
    private void predict() {
        this.landIn = -1;
        if (this.onGround() || this.isInWater()) {
            return;
        }
        Level level = this.level();
        Vec3 p = this.position();
        Vec3 v = this.getDeltaMovement();
        for (int i = 0; i < 140; i++) {
            v = new Vec3(v.x * Court.AIR, (v.y - Court.GRAVITY) * Court.AIR, v.z * Court.AIR);
            Vec3 q = p.add(v);
            net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(p, q,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY,
                    net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                if (hit.getDirection() != net.minecraft.core.Direction.UP) {
                    // a wall, a trunk: it will bounce, who knows where
                    return;
                }
                this.land = hit.getLocation();
                this.landIn = i;
                break;
            }
            p = q;
        }
        if (this.landIn < 3) {
            // nearly down: no time to read a mark
            this.landIn = -1;
            return;
        }
        if ((this.tickCount % 10) == 0 || this.clientNet < 0) {
            VolleyNet n = VolleyNet.near(level, this.position(), 18.0);
            this.clientNet = n == null ? -1 : n.getId();
        }
        this.landCourt = -2;
        if (this.clientNet >= 0 && level.getEntity(this.clientNet) instanceof VolleyNet n) {
            double[] at = n.toLocal(this.land);
            this.landCourt = Court.court(at[0], at[2]);
        }
    }

    private @Nullable VolleyNet net(ServerLevel level) {
        if (this.netId >= 0 && level.getEntity(this.netId) instanceof VolleyNet n && n.isAlive() && n.distanceToSqr(this) < 24.0 * 24.0) {
            return n;
        }
        if (this.netCheck > this.tickCount) {
            return null;
        }
        this.netCheck = this.tickCount + 10;
        VolleyNet n = VolleyNet.near(level, this.position(), 18.0);
        this.netId = n == null ? -1 : n.getId();
        return n;
    }

    /** The net stops a ball that flies into its band; under it the ball passes (and that is a fault). True if it was stopped. */
    private boolean intoNet(ServerLevel level, Vec3 v) {
        VolleyNet net = this.net(level);
        if (net == null) {
            return false;
        }
        Vec3 c = this.centre();
        double[] a = net.toLocal(c);
        double[] b = net.toLocal(c.add(v));
        double[] cross = Court.crossing(a[0], a[1], a[2], b[0], b[1], b[2]);
        if (cross == null) {
            return false;
        }
        int kind = Court.crossingKind(cross[0], cross[1]);
        if (kind == Court.UNDER) {
            net.under(this, Court.side(a[2]));
            return false;
        }
        if (kind != Court.NET) {
            return false;
        }
        // back on its own side of the mesh, most of its speed gone
        double sign = a[2] >= 0.0 ? 1.0 : -1.0;
        Vec3 at = net.local(cross[0], cross[1] - Court.BALL_RADIUS, sign * (Court.BALL_RADIUS * 0.7));
        this.setPos(at.x, at.y, at.z);
        Vec3 f = net.forward();
        Vec3 r = new Vec3(-f.z, 0.0, f.x);
        double vf = v.x * f.x + v.z * f.z;
        double vr = v.x * r.x + v.z * r.z;
        double nf = -vf * 0.3;
        double nr = vr * 0.6;
        this.setDeltaMovement(f.x * nf + r.x * nr, v.y > 0.0 ? v.y * 0.4 : v.y, f.z * nf + r.z * nr);
        net.shake(cross[0], vf > 0.0 ? 1 : -1, Math.abs(vf));
        level.playSound(null, at.x, at.y, at.z, ModSounds.VOLLEY_NET, SoundSource.PLAYERS, (float) Math.min(1.0, 0.4 + Math.abs(vf)),
                0.9F + this.random.nextFloat() * 0.2F);
        return true;
    }

    private void landed(ServerLevel level, double speed) {
        BlockPos below = BlockPos.containing(this.getX(), this.getY() - 0.2, this.getZ());
        BlockState state = level.getBlockState(below);
        if (!state.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), this.getX(), this.getY() + 0.05, this.getZ(),
                    4 + (int) (speed * 20.0), 0.15, 0.02, 0.15, 0.04);
        }
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.VOLLEY_LAND, SoundSource.PLAYERS, (float) Math.min(1.0, 0.35 + speed),
                0.9F + this.random.nextFloat() * 0.2F);
        VolleyNet net = this.net(level);
        if (net != null) {
            net.landed(this);
        }
    }

    /** Bodies in its way: in the air it goes up off them (a bump), on the ground it rolls ahead of their feet. */
    private void bodies(ServerLevel level, boolean inAir) {
        AABB reach = this.getBoundingBox().inflate(0.28, 0.2, 0.28);
        long now = level.getGameTime();
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, reach, pl -> pl.isAlive() && !pl.isSpectator())) {
            if (now - this.touched.getOrDefault(p.getUUID(), -100L) < BUMP_EVERY) {
                continue;
            }
            Vec3 away = this.centre().subtract(p.position().add(0.0, p.getBbHeight() * 0.55, 0.0));
            Vec3 move = p.getKnownMovement();
            if (away.horizontalDistanceSqr() < 1.0E-4) {
                Vec3 look = p.getLookAngle();
                away = new Vec3(look.x, 0.0, look.z);
            }
            if (inAir) {
                double[] v = Court.bump(away.x, away.z, move.x, move.z);
                this.setDeltaMovement(v[0], v[1], v[2]);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.VOLLEY_BUMP, SoundSource.PLAYERS, 0.7F,
                        0.95F + this.random.nextFloat() * 0.15F);
                this.touch(level, p);
            } else if (move.horizontalDistanceSqr() > 0.002) {
                Vec3 flat = new Vec3(away.x, 0.0, away.z).normalize();
                this.setDeltaMovement(flat.x * 0.12 + move.x * 1.1, 0.12, flat.z * 0.12 + move.z * 1.1);
                this.setOnGround(false);
            } else {
                continue;
            }
            this.touched.put(p.getUUID(), now);
        }
    }

    private void touch(ServerLevel level, ServerPlayer p) {
        VolleyNet net = this.net(level);
        if (net != null) {
            net.touched(p, this);
        }
    }

    // ------------------------------------------------------------------ hands

    /** A player's hand on it: a hit, a set or a catch. False if it is out of reach or too soon. */
    public boolean hand(ServerPlayer p, int kind) {
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved() || p.isSpectator()) {
            return false;
        }
        long now = level.getGameTime();
        if (now - this.touched.getOrDefault(p.getUUID(), -100L) < HIT_EVERY && kind != CATCH) {
            return false;
        }
        Vec3 c = this.centre();
        if (p.getEyePosition().distanceToSqr(c) > REACH * REACH) {
            return false;
        }
        if (kind == CATCH) {
            ItemStack stack = new ItemStack(ModItems.VOLLEY_BALL);
            if (p.getMainHandItem().isEmpty()) {
                p.setItemInHand(InteractionHand.MAIN_HAND, stack);
            } else {
                p.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            level.playSound(null, c.x, c.y, c.z, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.3F);
            VolleyNet net = this.net(level);
            if (net != null) {
                net.caught(p, this);
            }
            this.discard();
            return true;
        }
        Vec3 look = p.getLookAngle();
        boolean spike = kind == HIT && !p.onGround() && !p.isInWater() && c.y > p.getY() + 1.7;
        double[] v = kind == SET ? Court.set(look.x, look.z) : spike ? Court.spike(look.x, look.y, look.z) : Court.hit(look.x, look.y, look.z);
        if (this.onGround()) {
            // off the sand first, or the ground eats the hit
            this.setPos(this.getX(), this.getY() + 0.06, this.getZ());
            this.setOnGround(false);
        }
        this.setDeltaMovement(v[0], v[1], v[2]);
        this.still = 0;
        if (spike) {
            level.playSound(null, c.x, c.y, c.z, ModSounds.VOLLEY_SPIKE, SoundSource.PLAYERS, 1.0F, 0.95F + this.random.nextFloat() * 0.1F);
            level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 10, 0.15, 0.15, 0.15, 0.3);
            level.sendParticles(ParticleTypes.POOF, c.x, c.y, c.z, 3, 0.05, 0.05, 0.05, 0.02);
        } else {
            level.playSound(null, c.x, c.y, c.z, ModSounds.VOLLEY_BUMP, SoundSource.PLAYERS, kind == SET ? 0.6F : 0.9F,
                    (kind == SET ? 1.2F : 0.9F) + this.random.nextFloat() * 0.1F);
        }
        p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
        this.touched.put(p.getUUID(), now);
        this.touch(level, p);
        return true;
    }

    @Override
    public boolean skipAttackInteraction(Entity source) {
        if (source instanceof ServerPlayer p) {
            this.hand(p, HIT);
        }
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer p) {
            this.hand(p, p.isShiftKeyDown() ? CATCH : SET);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            this.discard();
            return true;
        }
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
