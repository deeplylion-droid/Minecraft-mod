package com.natale.entity;

import com.natale.item.ModItems;
import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The stinky sock: where it lands, a green-brown cloud that makes everybody sick for a while. */
public class StinkBomb extends ThrowableItemProjectile {
    public StinkBomb(EntityType<? extends StinkBomb> type, Level level) {
        super(type, level);
    }

    public StinkBomb(Level level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.STINK_BOMB, owner, level, stack);
    }

    public StinkBomb(Level level, double x, double y, double z, ItemStack stack) {
        super(ModEntities.STINK_BOMB, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.STINKY_SOCK;
    }

    /** A cloud of stink: nausea (and a little weakness) for whoever walks in. Also used by the reindeer poop. */
    public static AreaEffectCloud cloud(ServerLevel level, Vec3 at, float radius, int ticks, LivingEntity owner) {
        AreaEffectCloud cloud = new AreaEffectCloud(level, at.x, at.y, at.z);
        cloud.setRadius(radius);
        cloud.setRadiusPerTick(-radius / ticks * 0.5F);
        cloud.setDuration(ticks);
        cloud.setWaitTime(0);
        cloud.setCustomParticle(new DustParticleOptions(0x6B7A2A, 1.6F));
        cloud.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 160, 0));
        cloud.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
        if (owner != null) {
            cloud.setOwner(owner);
        }
        level.addFreshEntity(cloud);
        return cloud;
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            cloud(level, hit.getLocation(), 2.8F, 120, this.getOwner() instanceof LivingEntity l ? l : null);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.STINK, SoundSource.PLAYERS, 1.0F, 1.0F);
            Fx.send(level, Fx.STINK, null, null, hit.getLocation(), 1.0F, 64.0);
            this.discard();
        }
    }
}
