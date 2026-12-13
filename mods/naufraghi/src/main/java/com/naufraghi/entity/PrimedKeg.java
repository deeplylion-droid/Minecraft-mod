package com.naufraghi.entity;

import com.naufraghi.block.ModBlocks;
import com.naufraghi.block.PowderKegBlock;
import com.naufraghi.escape.Reef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;

/** A lit powder keg: the fuse sputters for four seconds, then it goes off (and sets off the kegs round it). */
public class PrimedKeg extends PrimedTnt {
    public static final int FUSE = 80;
    public static final float POWER = 3.2F;
    private @Nullable LivingEntity by;

    public PrimedKeg(EntityType<? extends PrimedKeg> type, Level level) {
        super(type, level);
        this.setBlockState(ModBlocks.POWDER_KEG.defaultBlockState());
    }

    public PrimedKeg(Level level, double x, double y, double z, @Nullable LivingEntity by) {
        this(ModEntities.PRIMED_KEG, level);
        this.setPos(x, y, z);
        this.setDeltaMovement(0.0, 0.12, 0.0);
        this.setFuse(FUSE);
        this.xo = x;
        this.yo = y;
        this.zo = z;
        this.by = by;
    }

    @Override
    public @Nullable LivingEntity getOwner() {
        return this.by;
    }

    @Override
    public void tick() {
        this.handlePortal();
        this.applyGravity();
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.applyEffectsFromBlocks();
        this.setDeltaMovement(this.getDeltaMovement().scale(this.isInWater() ? 0.6 : 0.98));
        if (this.onGround()) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.7, -0.5, 0.7));
        }
        int fuse = this.getFuse() - 1;
        this.setFuse(fuse);
        if (fuse <= 0) {
            this.discard();
            if (this.level() instanceof ServerLevel level) {
                this.blowUp(level);
            }
        } else if (this.level().isClientSide()) {
            // sparks running down the fuse
            double top = this.getY() + 0.95 + 0.2 * fuse / FUSE;
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), top + 0.1, this.getZ(), 0.0, 0.01, 0.0);
            if (this.random.nextInt(2) == 0) {
                this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getX() + (this.random.nextDouble() - 0.5) * 0.1, top,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 0.1, 0.0, 0.02, 0.0);
            }
        }
    }

    private void blowUp(ServerLevel level) {
        boolean blocks = level.getGameRules().get(GameRules.TNT_EXPLODES);
        level.explode(this, Explosion.getDefaultDamageSource(level, this), null, this.getX(), this.getY(0.0625), this.getZ(), POWER, false,
                blocks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
        // the kegs stacked round it go off too, one after the other
        BlockPos at = this.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, -3, -4), at.offset(4, 3, 4))) {
            if (level.getBlockState(p).is(ModBlocks.POWDER_KEG)) {
                PowderKegBlock.prime(level, p.immutable(), this.by, 6 + this.random.nextInt(14));
            }
        }
        Reef.kegExploded(level, this.position(), this.by);
    }
}
