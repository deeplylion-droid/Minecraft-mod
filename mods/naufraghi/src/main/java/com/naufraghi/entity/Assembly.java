package com.naufraghi.entity;

import com.naufraghi.ModSounds;
import com.naufraghi.pile.PileRecipe;
import com.naufraghi.pile.PileRecipes;
import com.naufraghi.pile.PileResults;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The pieces of a finished pile rising, spinning and fitting together; at the end it leaves what they
 * make (an item, a structure, the raft) and disappears. The client draws the pieces (AssemblyRenderer).
 */
public class Assembly extends Entity {
    public static final int DURATION = 40;
    private static final EntityDataAccessor<Integer> RECIPE = SynchedEntityData.defineId(Assembly.class, EntityDataSerializers.INT);

    public Assembly(EntityType<? extends Assembly> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static Assembly create(ServerLevel level, PileRecipe recipe, double x, double y, double z, float yaw) {
        Assembly a = new Assembly(ModEntities.ASSEMBLY, level);
        a.setPos(x, y, z);
        a.setYRot(yaw);
        a.entityData.set(RECIPE, PileRecipes.indexOf(recipe));
        level.addFreshEntity(a);
        level.playSound(null, x, y, z, ModSounds.PILE_ASSEMBLE, SoundSource.BLOCKS, 1.0F, 1.0F);
        return a;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RECIPE, 0);
    }

    public PileRecipe recipe() {
        int i = this.entityData.get(RECIPE);
        return i >= 0 && i < PileRecipes.ALL.size() ? PileRecipes.ALL.get(i) : PileRecipes.ALL.getFirst();
    }

    /** 0..1 through the animation. */
    public float progress(float partial) {
        return Math.min(1.0F, (this.tickCount + partial) / DURATION);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (this.tickCount >= DURATION) {
                PileResults.create(level, this.recipe(), this.position(), this.getYRot());
                level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.6, this.getZ(), 18, 0.35, 0.3, 0.35, 0.03);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.PILE_DONE, SoundSource.BLOCKS, 1.0F, 1.0F);
                this.discard();
            }
        } else if (this.tickCount % 2 == 0) {
            double a = this.tickCount * 0.6;
            double r = 0.9 * (1.0 - this.progress(0.0F));
            this.level().addParticle(ParticleTypes.CRIT, this.getX() + Math.cos(a) * r, this.getY() + 0.2 + this.progress(0.0F) * 0.8,
                    this.getZ() + Math.sin(a) * r, 0.0, 0.02, 0.0);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(RECIPE, input.getIntOr("recipe", 0));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("recipe", this.entityData.get(RECIPE));
    }
}
