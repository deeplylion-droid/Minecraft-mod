package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.item.ModItems;
import com.naufraghi.server.Sleep;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A hammock between two driftwood posts: right click to lie in it (everybody sees you lying there,
 * swinging), crouch to get out. By night, when enough castaways are in their hammocks, the night
 * passes (see {@link Sleep}); the last hammock you lay in is where you come back after dying.
 */
public class Hammock extends Structure {
    /** Half length along the posts, half width, height of the box that can be clicked. */
    private static final double HALF_LENGTH = 1.35;
    private static final double HALF_WIDTH = 0.5;
    private static final double BOX_HEIGHT = 1.0;
    /** The rider's feet over the hammock's base: the lying body (drawn turned about its middle) rests in the net. */
    public static final double RIDER_Y = 13.0 / 16.0 - 0.9;
    /** Height of the line between the tops of the posts, which the net swings about (blocks over the base). */
    public static final float PIVOT_Y = 22.0F / 16.0F;
    private float boxYaw = Float.NaN;
    // client: the swing (degrees) and how hard it rocks
    public float swing;
    public float swingO;
    private float rock;
    private int age;
    private boolean wasOccupied;

    public Hammock(EntityType<? extends Hammock> type, Level level) {
        super(type, level);
    }

    @Override
    public ItemStack item() {
        return new ItemStack(ModItems.HAMMOCK);
    }

    public boolean occupied() {
        return !this.getPassengers().isEmpty();
    }

    /** The yaw the lying body is drawn with: on its back, head towards the hammock's right post. */
    public float lyingYaw() {
        return this.getYRot() - 90.0F;
    }

    @Override
    protected InteractionResult use(Player player, InteractionHand hand, ItemStack stack) {
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        if (this.occupied()) {
            sp.sendOverlayMessage(Component.translatable("naufraghi.hammock.taken"));
            return InteractionResult.SUCCESS;
        }
        if (sp.isPassenger()) {
            return InteractionResult.PASS;
        }
        if (sp.startRiding(this, true, true)) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.HAMMOCK_IN, net.minecraft.sounds.SoundSource.PLAYERS, 0.9F, 1.0F);
            Sleep.lieDown(sp, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty() && passenger instanceof Player;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        move.accept(passenger, this.getX(), this.getY() + RIDER_Y, this.getZ());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 front = this.local(0.0, 0.1, 1.1);
        return this.level().noCollision(passenger, passenger.getBoundingBox().move(front.subtract(passenger.position()))) ? front : this.local(0.0, 0.1, -1.1);
    }

    @Override
    public boolean hurtServer(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (this.occupied() && source.getEntity() instanceof Player) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    /** A box along the hammock (it can stand at any angle). */
    @Override
    protected AABB makeBoundingBox(Vec3 pos) {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        double c = Math.abs(Mth.cos(yaw)), s = Math.abs(Mth.sin(yaw));
        double hx = c * HALF_LENGTH + s * HALF_WIDTH;
        double hz = s * HALF_LENGTH + c * HALF_WIDTH;
        return new AABB(pos.x - hx, pos.y, pos.z - hz, pos.x + hx, pos.y + BOX_HEIGHT, pos.z + hz);
    }

    @Override
    public void tick() {
        if (this.boxYaw != this.getYRot()) {
            this.boxYaw = this.getYRot();
            this.setBoundingBox(this.makeBoundingBox(this.position()));
        }
        super.tick();
    }

    @Override
    protected void clientTick() {
        this.age++;
        this.swingO = this.swing;
        boolean occupied = this.occupied();
        if (occupied != this.wasOccupied) {
            // getting in or out sets it rocking
            this.rock = 1.0F;
            this.wasOccupied = occupied;
        }
        float floor = occupied ? 0.28F : 0.06F;
        this.rock += (floor - this.rock) * 0.012F;
        this.swing = Mth.sin(this.age * 0.085F) * 14.0F * this.rock;
        if (occupied && this.age % 74 == 0 && this.random.nextInt(2) == 0) {
            this.level().playLocalSound(this.getX(), this.getY() + 0.8, this.getZ(), ModSounds.HAMMOCK_CREAK, net.minecraft.sounds.SoundSource.BLOCKS,
                    0.35F, 0.9F + this.random.nextFloat() * 0.2F, false);
        }
    }

    @Override
    public void renderValues(float[] out, float partial) {
        out[0] = this.occupied() ? 1.0F : 0.0F;
        out[1] = Mth.lerp(partial, this.swingO, this.swing);
    }
}
