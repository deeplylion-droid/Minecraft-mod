package com.natale.entity;

import com.natale.ModDamage;
import com.natale.item.ModItems;
import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/**
 * A Christmas bauble full of gunpowder: it bursts where it lands, {@link #DAMAGE} damage within
 * {@link #RADIUS} blocks (players take a third), glass and glitter everywhere, no broken blocks.
 */
public class BaubleBomb extends ThrowableItemProjectile {
    public static final float DAMAGE = 10.0F;
    public static final double RADIUS = 3.5;

    public BaubleBomb(EntityType<? extends BaubleBomb> type, Level level) {
        super(type, level);
    }

    public BaubleBomb(Level level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.BAUBLE_BOMB, owner, level, stack);
    }

    public BaubleBomb(Level level, double x, double y, double z, ItemStack stack) {
        super(ModEntities.BAUBLE_BOMB, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.BAUBLE_BOMB;
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            Blast.blast(level, hit.getLocation(), RADIUS, DAMAGE, 0.9, 0.35F, level.damageSources().source(ModDamage.BAUBLE, this, this.getOwner()), null);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.BAUBLE_EXPLODE, SoundSource.PLAYERS, 1.6F, 0.9F + level.getRandom().nextFloat() * 0.2F);
            Fx.send(level, Fx.BAUBLE, null, null, hit.getLocation(), level.getRandom().nextInt(6), 96.0);
            this.discard();
        }
    }
}
