package com.dolci.npc;

import com.dolci.registry.ModEntities;
import com.dolci.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.Vec3;

/**
 * A seal of the inspector: a paper strip with a red wax stamp on a piece of furniture, or two crossed tapes
 * on the shop's door. A sealed block cannot be used; a punch tears the seal off.
 */
public class Seal extends Entity {
    public static final int STAMP = 0;
    public static final int TAPE = 1;

    private static final EntityDataAccessor<BlockPos> DATA_POS = SynchedEntityData.defineId(Seal.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Byte> DATA_FACE = SynchedEntityData.defineId(Seal.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(Seal.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> DATA_TIME = SynchedEntityData.defineId(Seal.class, EntityDataSerializers.LONG);

    public Seal(EntityType<? extends Seal> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_POS, BlockPos.ZERO);
        entityData.define(DATA_FACE, (byte) Direction.NORTH.get3DDataValue());
        entityData.define(DATA_KIND, (byte) STAMP);
        entityData.define(DATA_TIME, 0L);
    }

    public BlockPos blockPos() {
        return entityData.get(DATA_POS);
    }

    public Direction face() {
        Direction d = Direction.from3DDataValue(entityData.get(DATA_FACE));
        return d.getAxis().isHorizontal() ? d : Direction.NORTH;
    }

    public int kind() {
        return entityData.get(DATA_KIND);
    }

    /** Game time when it was put on (the stamp slams down). */
    public long placedAt() {
        return entityData.get(DATA_TIME);
    }

    private void setup(BlockPos pos, Direction face, int kind) {
        entityData.set(DATA_POS, pos.immutable());
        entityData.set(DATA_FACE, (byte) face.get3DDataValue());
        entityData.set(DATA_KIND, (byte) kind);
        entityData.set(DATA_TIME, level().getGameTime());
        place();
    }

    /**
     * Where the seal sits: a hair out of the block's real surface on that side (a register or a closed door is
     * thinner than a block: the tape of the first version ended up behind the door panel, seen through the
     * window). The tape is in the middle of the two-block door.
     */
    private void place() {
        BlockPos pos = blockPos();
        Direction face = face();
        double out = surface(pos, face) + 0.02;
        double y = kind() == TAPE ? pos.getY() + 1.0 : pos.getY() + 0.45;
        Vec3 c = new Vec3(pos.getX() + 0.5 + face.getStepX() * out, y, pos.getZ() + 0.5 + face.getStepZ() * out);
        setPos(c.x, c.y - getBbHeight() / 2.0, c.z);
        setYRot(face.toYRot());
        refreshDimensions();
    }

    /** How far the block's outline reaches from its centre towards a side (0.5 for a full block). */
    private double surface(BlockPos pos, Direction face) {
        if (!level().isLoaded(pos)) {
            return 0.5;
        }
        VoxelShape shape = level().getBlockState(pos).getShape(level(), pos);
        if (shape.isEmpty()) {
            return 0.5;
        }
        Direction.Axis axis = face.getAxis();
        double reach = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.max(axis) - 0.5 : 0.5 - shape.min(axis);
        return Mth.clamp(reach, -0.5, 0.5);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return kind() == TAPE ? EntityDimensions.fixed(1.0F, 2.0F) : EntityDimensions.fixed(0.6F, 0.5F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_KIND.equals(key) || DATA_POS.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    protected AABB makeBoundingBox() {
        Direction face = face();
        EntityDimensions d = getDimensions(Pose.STANDING);
        double half = d.width / 2.0;
        double thin = 0.08;
        double hx = face.getAxis() == Direction.Axis.X ? thin : half;
        double hz = face.getAxis() == Direction.Axis.Z ? thin : half;
        return new AABB(getX() - hx, getY(), getZ() - hz, getX() + hx, getY() + d.height, getZ() + hz);
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (!level().isClientSide && tickCount == 1) {
            place(); // after loading from the save the block may not have been there yet
        }
        if (!level().isClientSide && tickCount % 20 == 0) {
            BlockState state = level().getBlockState(blockPos());
            if (state.isAir() || (kind() == TAPE && !(state.getBlock() instanceof DoorBlock))) {
                tear(null);
            }
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (attacker instanceof Player player && !level().isClientSide) {
            tear(player);
        }
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source)) {
            return false;
        }
        if (!level().isClientSide && !isRemoved()) {
            tear(source.getEntity() instanceof Player p ? p : null);
        }
        return true;
    }

    /** Off it comes: paper bits, the sound of tearing. */
    public void tear(Player by) {
        if (level() instanceof ServerLevel level && !isRemoved()) {
            Vec3 c = getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.POOF, c.x, c.y, c.z, 6, 0.2, 0.3, 0.2, 0.01);
            level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER)), c.x, c.y, c.z, 14, 0.25, 0.4, 0.25, 0.08);
            level.playSound(null, c.x, c.y, c.z, ModSounds.TEAR.get(), SoundSource.NEUTRAL, 1.0F, 0.9F + random.nextFloat() * 0.2F);
        }
        discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(DATA_POS, NbtUtils.readBlockPos(tag.getCompound("Block")));
        entityData.set(DATA_FACE, tag.getByte("Face"));
        entityData.set(DATA_KIND, tag.getByte("Kind"));
        entityData.set(DATA_TIME, tag.getLong("Placed"));
        place();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Block", NbtUtils.writeBlockPos(blockPos()));
        tag.putByte("Face", (byte) face().get3DDataValue());
        tag.putByte("Kind", (byte) kind());
        tag.putLong("Placed", placedAt());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96;
    }

    // ------------------------------------------------------------------------------------------ helpers

    /** A stamped seal on the side of a piece of furniture that faces {@code from}. */
    public static void notice(ServerLevel level, BlockPos pos, Vec3 from) {
        double dx = from.x - (pos.getX() + 0.5);
        double dz = from.z - (pos.getZ() + 0.5);
        Direction face = Direction.getNearest(dx, 0, dz);
        if (!face.getAxis().isHorizontal()) {
            face = Direction.NORTH;
        }
        Seal seal = new Seal(ModEntities.SEAL.get(), level);
        seal.setup(pos, face, STAMP);
        level.addFreshEntity(seal);
        level.playSound(null, pos, ModSounds.STAMP.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    /** Two crossed tapes on the outside of a door. {@code door} is its lower half. */
    public static void tape(ServerLevel level, BlockPos door, Direction out) {
        Seal seal = new Seal(ModEntities.SEAL.get(), level);
        seal.setup(door, out, TAPE);
        level.addFreshEntity(seal);
        level.playSound(null, door, ModSounds.TEAR.get(), SoundSource.NEUTRAL, 0.7F, 1.5F);
        level.playSound(null, door, ModSounds.STAMP.get(), SoundSource.NEUTRAL, 1.0F, 0.8F);
    }

    /** The seals on a block (for a door: on its lower half). */
    public static List<Seal> on(Level level, BlockPos pos) {
        BlockPos p = pos;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            p = pos.below();
        }
        BlockPos target = p;
        return level.getEntitiesOfClass(Seal.class, new AABB(target).inflate(1.5), s -> s.isAlive() && s.blockPos().equals(target));
    }

    public static boolean sealed(Level level, BlockPos pos) {
        return !on(level, pos).isEmpty();
    }

    public static void tearAll(Level level, BlockPos pos) {
        for (Seal s : on(level, pos)) {
            s.tear(null);
        }
    }

    /** Takes away every seal around a shop (the director rewinds the scene). */
    public static int clearAround(Level level, Vec3 center, double radius) {
        List<Seal> seals = level.getEntitiesOfClass(Seal.class, new AABB(center, center).inflate(radius), Entity::isAlive);
        for (Seal s : seals) {
            s.tear(null);
        }
        return seals.size();
    }
}
